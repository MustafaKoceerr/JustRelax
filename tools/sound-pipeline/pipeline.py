"""Builds the v2 sound pack (sounds-v2.json + Ogg Opus clips) from a manifest, measures it and writes a review page.

    python3 tools/sound-pipeline/pipeline.py <manifest.json> <pack_dir> [--report-dir DIR] [--draft]
    python3 tools/sound-pipeline/pipeline.py <manifest.json> --suggest-loops

Beds become one crossfaded loop, events become short clips (cut by hand or found by loudness).
Every file is loudness-normalised with a single gain, so loops keep their seam. Every clip is then
measured (loudness, true peak, loop seam, bursts, gaps, noise floor); a clip over its limits fails
the build and the pack directory is left as it was. --draft accepts "TODO" licenses. Needs curl and
ffmpeg with libopus. The pure functions at the top are unit tested in test_pipeline.py.
"""
import argparse
import base64
import html
import json
import math
import re
import shutil
import subprocess
import sys
import tempfile
from array import array
from pathlib import Path

# Mirrors core:model (SoundCategory, SoundKind, EventFrequency, License, SoundIcon).
CATEGORIES = {"RAIN", "WATER", "NATURE", "AIR", "CITY", "TRAVEL", "NOISE", "ASMR", "ZEN", "MUSIC"}
KINDS = {"BED", "EVENT"}
FREQUENCIES = {"RARE", "NORMAL", "OFTEN"}
# EventFrequency's wait between two occurrences, in ms (the review page plays events with these).
FREQUENCY_INTERVALS_MS = {"RARE": [40000, 120000], "NORMAL": [15000, 45000], "OFTEN": [5000, 15000]}
FIRST_EVENT_MIN_MS = 1000  # EventScheduler: the first occurrence comes between this and the minimum interval
LICENSES = {"CC0", "CC_BY_3_0", "CC_BY_4_0", "OWN"}
ATTRIBUTION_LICENSES = {"CC_BY_3_0", "CC_BY_4_0"}
ICONS = {
    "RAIN", "THUNDER", "WATER_DROP", "WAVES", "STREAM", "WIND", "STORM", "SNOW",
    "FIRE", "FIREPLACE", "FOREST", "LEAF", "GRASS", "BIRD", "INSECT", "ANIMAL", "NIGHT",
    "CITY", "CAFE", "TRAIN", "CAR", "PLANE", "BOAT",
    "NOISE", "FAN", "KEYBOARD", "ASMR", "BELL", "MEDITATION", "MUSIC", "PIANO", "MIC",
}
UNCONFIRMED_LICENSE = "TODO"
# The app's catalog mapper and downloader accept only these ids (SAFE_SOUND_ID).
SAFE_ID = re.compile(r"^[a-z0-9_-]{1,64}$")
V1_PREFIX = "v1:"

START_ABOVE_FLOOR_DB = 10  # a segment needs a peak this far over the quiet floor...
KEEP_ABOVE_FLOOR_DB = 4  # ...and lasts while the level stays this far over it (a thunder's rumble)
BRIDGED_GAP = 0.3  # seconds; quieter dips shorter than this stay inside one segment
PAD_BEFORE = 0.15  # seconds kept before a segment, so the attack is not cut
PAD_AFTER = 0.4  # seconds kept after it; the clip fades out over this tail
SILENCE_DB = -120.0
PEAK_CEILING_DB = -1.0

# Measurement limits. Every limit is the largest value its metric may have; a sound can loosen one
# in the manifest ("limits") when its nature needs it (waves swell, music has rests), with a "note".
COMMON_LIMITS = {
    "true_peak_db": -0.5,  # Opus may lift the -1 dBTP ceiling a little, never this much
    "lufs_shortfall_db": 6.0,  # how far under its target a peak-limited file may stay
}
BED_LIMITS = {
    **COMMON_LIMITS,
    "seam_level_db": 3.0,  # level of the loop's last vs first half second
    "seam_jump": 3.0,  # sample step across the seam / the sound's own 99.9th percentile step
    "seam_step_db": 3.0,  # biggest 100 ms level step at the seam, over the loop's own 99th percentile step
    "burst_db": 12.0,  # loudest 400 ms over the median: a bang, a voice, a passing car
    "dropout_db": 15.0,  # median over the quietest 2 % of 400 ms windows: a gap in the loop
    "end_padding_ms": 0.0,  # what ExoPlayer would play after the loop: must be nothing
}
EVENT_LIMITS = {
    **COMMON_LIMITS,
    "lead_silence_s": 0.4,  # the sound must start right away
    "floor_below_peak_db": -10.0,  # the clip's background must sit this far under its loudest moment
}
RHYTHM_LIMITS = {"rhythm_seam_pct": 3.0}  # beat interval across the seam vs the median interval
KNOWN_LIMITS = set(BED_LIMITS) | set(EVENT_LIMITS) | set(RHYTHM_LIMITS)

SEAM_WINDOW = 0.5
STEP_WINDOW = 0.1
BURST_WINDOW = 0.4
EVENT_WINDOW = 0.05
LEAD_BELOW_PEAK_DB = 15
JUMP_STRIDE = 3  # the step percentile is taken on every third sample; it is a statistic, not a search


def find_event_segments(envelope, window, count, min_length, max_length):
    """Finds the [count] loudest moments in an RMS [envelope] (dB per [window] seconds).

    Returns padded (start, length) pairs in seconds, in time order. Moments shorter than
    [min_length] are ignored and lengths are capped at [max_length].
    """
    if not envelope:
        return []
    floor = sorted(envelope)[len(envelope) // 5]

    regions = []  # [first, last] window indexes
    for i, db in enumerate(envelope):
        if db < floor + KEEP_ABOVE_FLOOR_DB:
            continue
        if regions and (i - regions[-1][1] - 1) * window < BRIDGED_GAP:
            regions[-1][1] = i
        else:
            regions.append([i, i])
    peak = floor + START_ABOVE_FLOOR_DB
    regions = [r for r in regions if max(envelope[r[0]:r[1] + 1]) >= peak]

    total = len(envelope) * window
    candidates = []
    for first, last in regions:
        start, end = first * window, (last + 1) * window
        if end - start < min_length:
            continue
        level = sum(envelope[first:last + 1]) / (last - first + 1)
        padded_start = max(0.0, start - PAD_BEFORE)
        length = min(end + PAD_AFTER, total) - padded_start
        candidates.append((level, padded_start, min(length, max_length)))

    loudest = sorted(candidates, key=lambda c: c[0], reverse=True)[:count]
    return sorted((start, length) for _, start, length in loudest)


def validate_manifest(manifest, allow_unconfirmed=False):
    """Returns one message per problem in [manifest]; empty when it can be built."""
    errors = []
    seen = set()
    licenses = LICENSES | ({UNCONFIRMED_LICENSE} if allow_unconfirmed else set())
    for sound in manifest.get("sounds", []):
        sid = sound.get("id", "")
        if not SAFE_ID.match(sid):
            errors.append(f"{sid!r}: id must be lowercase letters, digits, '_' or '-'")
        elif sid in seen:
            errors.append(f"{sid}: duplicate id")
        seen.add(sid)

        if sound.get("category") not in CATEGORIES:
            errors.append(f"{sid}: unknown category {sound.get('category')!r}")
        if sound.get("icon") is not None and sound["icon"] not in ICONS:
            errors.append(f"{sid}: unknown icon {sound['icon']!r}")
        frequency = sound.get("default_frequency")
        if frequency is not None and frequency not in FREQUENCIES:
            errors.append(f"{sid}: unknown default_frequency {frequency!r}")

        license_ = sound.get("license")
        if license_ not in licenses:
            errors.append(f"{sid}: license {license_!r} is not confirmed")
        if license_ in ATTRIBUTION_LICENSES and not sound.get("attribution"):
            errors.append(f"{sid}: {license_} needs an attribution")

        if not str(sound.get("source", "")).startswith(V1_PREFIX) and not sound.get("names", {}).get("en"):
            errors.append(f"{sid}: a sound not from v1 needs names.en")

        if sound.get("peak_ceiling_db", PEAK_CEILING_DB) >= 0:
            errors.append(f"{sid}: peak_ceiling_db must be below 0 dBTP")
        for key in sound.get("limits") or {}:
            if key not in KNOWN_LIMITS:
                errors.append(f"{sid}: unknown limit {key!r}")

        kind = sound.get("kind")
        if kind not in KINDS:
            errors.append(f"{sid}: unknown kind {kind!r}")
        elif kind == "BED" and not sound.get("bed"):
            errors.append(f"{sid}: a bed needs a 'bed' loop (start, length, crossfade)")
        elif kind == "BED" and sound["bed"].get("crossfade", 0) < 0:
            errors.append(f"{sid}: a crossfade cannot be negative")
        elif kind == "EVENT" and not sound.get("clips") and not sound.get("detect"):
            errors.append(f"{sid}: an event needs 'clips' or 'detect'")
    return errors


def catalog_entry(sound, names, clips):
    """One sounds-v2.json entry (core:network NetworkSound). [clips]: (file name, ms, bytes)."""
    entry = {
        "id": sound["id"],
        "names": names,
        "category": sound["category"],
        "kind": sound["kind"],
        "license": sound["license"],
        "clips": [
            {"url": f"audio/{name}", "duration_ms": duration_ms, "size_bytes": size_bytes}
            for name, duration_ms, size_bytes in clips
        ],
    }
    for key in ("icon", "tags", "attribution"):
        if sound.get(key):
            entry[key] = sound[key]
    if sound["kind"] == "EVENT" and sound.get("default_frequency"):
        entry["default_frequency"] = sound["default_frequency"]
    if sound.get("is_initial"):
        entry["is_initial"] = True
    return entry


def parse_loudnorm(stderr):
    """The measurements from ffmpeg's loudnorm=print_format=json, named as its second pass wants."""
    report = json.loads(stderr[stderr.rindex("{"):stderr.rindex("}") + 1])
    return {
        "measured_I": float(report["input_i"]),
        "measured_TP": float(report["input_tp"]),
        "measured_LRA": float(report["input_lra"]),
        "measured_thresh": float(report["input_thresh"]),
        "offset": float(report["target_offset"]),
    }


def parse_ebur128(stderr):
    """Integrated loudness and true peak from the summary of ffmpeg's ebur128=peak=true."""
    summary = stderr[stderr.rindex("Summary:"):]
    return {
        "lufs": float(re.search(r"I:\s+(-?[\d.]+|-inf) LUFS", summary).group(1)),
        "true_peak_db": float(re.search(r"Peak:\s+(-?[\d.]+|-inf) dBFS", summary).group(1)),
    }


def parse_rms_envelope(text):
    """RMS levels (dB) from ffmpeg's astats + ametadata=print output; silence becomes a floor."""
    values = []
    for line in text.splitlines():
        if line.startswith("lavfi.astats.Overall.RMS_level="):
            value = float(line.split("=", 1)[1])
            values.append(value if value > SILENCE_DB else SILENCE_DB)
    return values


def normalization_gain(measured, target, peak_ceiling=PEAK_CEILING_DB):
    """The one gain (dB) that brings [measured] loudness to [target] without clipping its peak."""
    return min(target - measured["measured_I"], peak_ceiling - measured["measured_TP"])


# --- Measurement: pure functions over decoded samples or level lists. ---

def percentile(values, p):
    """The nearest-rank value at fraction [p] (0..1) of [values]."""
    ordered = sorted(values)
    return ordered[min(len(ordered) - 1, max(0, round(p * (len(ordered) - 1))))]


def _db(power):
    return 10 * math.log10(power) if power > 1e-12 else SILENCE_DB


def rms_db(samples):
    return _db(sum(x * x for x in samples) / len(samples)) if len(samples) else SILENCE_DB


def window_levels(samples, rate, window):
    """RMS level (dB) of each whole [window]-second slice of [samples]."""
    n = max(1, round(rate * window))
    return [rms_db(samples[i:i + n]) for i in range(0, len(samples) - n + 1, n)]


def pool_levels(levels, factor):
    """Joins every [factor] neighbouring levels into one, averaging their power."""
    return [_db(sum(10 ** (db / 10) for db in levels[i:i + factor]) / factor)
            for i in range(0, len(levels) - factor + 1, factor)]


def steadiness_cost(levels):
    """Low for an even sound: its spread plus how far its loudest moment stands out."""
    median = percentile(levels, 0.5)
    return (percentile(levels, 0.9) - percentile(levels, 0.1)) + 0.5 * (max(levels) - median) \
        + 0.5 * (median - min(levels))


SEAM_MATCH_WEIGHT = 2  # a level jump across the crossfade costs twice a dB of unevenness
SEAM_MATCH_SPAN = 1.0  # seconds on each side of the crossfade whose levels are compared
LOOP_COST_TOLERANCE = 1.0


def best_loop(levels, window, length, crossfade, earliest=0.0, slack=0.0):
    """The (start, length) in seconds of the best loop in [levels]: an even stretch whose level just
    before the crossfade (at start + length) matches the level just after it (at start + crossfade).
    Lengths from length - slack to length are tried; the longest loop within LOOP_COST_TOLERANCE of
    the best one wins, since a longer loop repeats less often."""
    fade = round(crossfade / window)
    edge = max(1, round(SEAM_MATCH_SPAN / window))
    best = {}  # count -> (cost, first)
    for count in range(round((length - slack) / window), round(length / window) + 1):
        for first in range(round(earliest / window), len(levels) - count - fade + 1):
            before = pool_levels(levels[first + count - edge:first + count], edge)[0]
            after = pool_levels(levels[first + fade:first + fade + edge], edge)[0]
            cost = steadiness_cost(levels[first:first + count + fade]) + SEAM_MATCH_WEIGHT * abs(before - after)
            best[count] = min(best.get(count, (cost, first)), (cost, first))
    lowest = min(cost for cost, _ in best.values())
    count = max(c for c, (cost, _) in best.items() if cost <= lowest + LOOP_COST_TOLERANCE)
    return best[count][1] * window, count * window


def bed_metrics(samples, rate, crossfade):
    """Seam, burst, gap and floor measurements of a decoded loop (see BED_LIMITS)."""
    seam = round(rate * SEAM_WINDOW)
    # Rotated by half, the seam sits in the middle and the 100 ms windows see both of its sides.
    half = len(samples) // 2
    rotated = list(samples[half:]) + list(samples[:half])
    wrap = len(samples) - half

    stride_steps = [abs(rotated[i + 1] - rotated[i]) for i in range(0, len(rotated) - 1, JUMP_STRIDE)]
    reference_step = percentile(stride_steps, 0.999) or 1e-9

    step_levels = window_levels(rotated, rate, STEP_WINDOW)
    steps = [abs(b - a) for a, b in zip(step_levels, step_levels[1:])]
    zone_first = max(0, math.floor((wrap / rate - crossfade - 0.2) / STEP_WINDOW))
    zone_last = math.ceil((wrap / rate + 0.2) / STEP_WINDOW)
    zone = steps[zone_first:zone_last]
    elsewhere = steps[:zone_first] + steps[zone_last:] or [0.0]

    burst_levels = window_levels(samples, rate, BURST_WINDOW)
    median = percentile(burst_levels, 0.5)
    # The crossfade fills the loop's last [crossfade] seconds; what plays just before it meets what
    # plays just after it (the start of the file).
    before = len(samples) - round(rate * crossfade)
    return {
        "seam_level_db": abs(rms_db(samples[before - seam:before]) - rms_db(samples[:seam])),
        "seam_jump": abs(samples[0] - samples[-1]) / reference_step,
        "seam_step_db": max(0.0, max(zone or [0.0]) - percentile(elsewhere, 0.99)),
        "burst_db": max(burst_levels) - median,
        "dropout_db": median - percentile(burst_levels, 0.02),
        "floor_db": percentile(window_levels(samples, rate, STEP_WINDOW), 0.1),
    }


def event_metrics(samples, rate):
    """How late a decoded clip starts and how loud its background is (see EVENT_LIMITS)."""
    levels = window_levels(samples, rate, EVENT_WINDOW)
    peak = max(levels)
    lead = next(i for i, db in enumerate(levels) if db >= peak - LEAD_BELOW_PEAK_DB)
    edge = round(PAD_AFTER / EVENT_WINDOW)  # the faded edges are quiet on purpose
    inner = levels[edge:-edge] if len(levels) > 4 * edge else levels
    floor = percentile(inner, 0.1)
    return {"lead_silence_s": lead * EVENT_WINDOW, "floor_below_peak_db": floor - peak, "floor_db": floor}


ONSET_LOOKBACK = 0.02  # seconds; a tick's attack may spread over a few short windows
ONSET_REFRACTORY = 0.1  # seconds; one attack is one onset
ONSET_BELOW_PEAK_DB = 20  # quieter blips are not beats


def onset_times(levels, window, rise_db=15):
    """Times (s) where the level rises at least [rise_db] over its last ONSET_LOOKBACK to within
    ONSET_BELOW_PEAK_DB of the loudest level: ticks, beats."""
    back = max(1, round(ONSET_LOOKBACK / window))
    loud = max(levels) - ONSET_BELOW_PEAK_DB
    onsets = []
    for i in range(1, len(levels)):
        if levels[i] >= loud and levels[i] - min(levels[max(0, i - back):i]) >= rise_db \
                and (not onsets or i * window - onsets[-1] >= ONSET_REFRACTORY):
            onsets.append(i * window)
    return onsets


def rhythm_seam_pct(onsets, length):
    """How much the interval across a loop's seam differs from its usual interval, in percent."""
    intervals = [b - a for a, b in zip(onsets, onsets[1:])]
    usual = percentile(intervals, 0.5)
    across = onsets[0] + length - onsets[-1]
    return abs(across - usual) / usual * 100


def ogg_crc(data):
    """The Ogg page checksum: CRC-32, polynomial 0x04C11DB7, no reflection, zero start, no final xor."""
    crc = 0
    for byte in data:
        crc ^= byte << 24
        for _ in range(8):
            crc = ((crc << 1) ^ 0x04C11DB7) if crc & 0x80000000 else crc << 1
            crc &= 0xFFFFFFFF
    return crc


def _opus_head_offset(stream):
    segments = stream[26]
    return 27 + segments  # the first page holds only the OpusHead packet


def opus_pre_skip(stream):
    """The pre-skip (samples at 48 kHz the decoder drops) in an Ogg Opus stream's OpusHead."""
    head = _opus_head_offset(stream)
    assert stream[head:head + 8] == b"OpusHead"
    return int.from_bytes(stream[head + 10:head + 12], "little")


def with_extra_pre_skip(stream, extra):
    """[stream] with [extra] more samples skipped at its start, so a primed encoder's pre-roll is not played."""
    head = _opus_head_offset(stream)
    page_end = head + sum(stream[27:head])
    page = bytearray(stream[:page_end])
    page[head + 10:head + 12] = (opus_pre_skip(stream) + extra).to_bytes(2, "little")
    page[22:26] = bytes(4)
    page[22:26] = ogg_crc(bytes(page)).to_bytes(4, "little")
    return bytes(page) + stream[page_end:]


def ogg_pages(stream):
    """The pages of an Ogg stream, as bytes."""
    pages, at = [], 0
    while at < len(stream):
        segments = stream[at + 26]
        end = at + 27 + segments + sum(stream[at + 27:at + 27 + segments])
        pages.append(stream[at:end])
        at = end
    return pages


def _sealed(page, granule, end_of_stream):
    page = bytearray(page)
    page[6:14] = granule.to_bytes(8, "little")
    if end_of_stream:
        page[5] |= 4
    page[22:26] = bytes(4)
    page[22:26] = ogg_crc(bytes(page)).to_bytes(4, "little")
    return bytes(page)


def without_last_packet(stream, granule):
    """[stream] without its last packet, ending at [granule]. The packet held a frame encoded only so
    the frame before it saw real lookahead; a player that does not trim the end would play it."""
    pages = ogg_pages(stream)
    last = pages[-1]
    lacing = list(last[27:27 + last[26]])
    starts = [0] + [i + 1 for i, size in enumerate(lacing[:-1]) if size < 255]
    keep = starts[-1]  # segments before the last packet
    if keep == 0:
        assert not last[5] & 1, "the last packet starts on an earlier page"
        return b"".join(pages[:-2]) + _sealed(pages[-2], granule, end_of_stream=True)
    body = last[27 + len(lacing):27 + len(lacing) + sum(lacing[:keep])]
    page = last[:26] + bytes([keep]) + bytes(lacing[:keep]) + body
    return b"".join(pages[:-1]) + _sealed(page, granule, end_of_stream=True)


OPUS_FRAME = 960  # 20 ms, ffmpeg's libopus default
OPUS_LOOKAHEAD = 312  # libopus' encoder delay, the stream's own pre-skip
PRE_ROLL = 3840  # 80 ms at 48 kHz, the convergence time RFC 7845 gives for Opus


def aligned_loop_length(n):
    """The sample count nearest to [n] for which a loop encoded after its PRE_ROLL fills whole Opus
    frames. ExoPlayer does not trim the end of an Ogg Opus stream, so any padding in the last frame
    would play as a short gap every time the loop starts over."""
    rest = (n + PRE_ROLL + OPUS_LOOKAHEAD) % OPUS_FRAME
    return n - rest if rest <= OPUS_FRAME // 2 else n + OPUS_FRAME - rest


def check_metrics(metrics, limits):
    """One message per metric over its limit; metrics without a limit and limits without a metric pass."""
    return [f"{key} {metrics[key]:.1f} > {limit:g}"
            for key, limit in limits.items() if key in metrics and metrics[key] > limit]


# --- The app's sources the review page reads, so scenes are defined in one place. ---

PRESET_RE = re.compile(r'preset\(\s*"([a-z0-9_]+)",\s*SceneMood\.([A-Z]+),(.*?)\n\s*\),', re.S)
LAYER_RE = re.compile(r'(bed|event)\("([a-z0-9_-]+)",\s*([\d.]+)f(?:,\s*EventFrequency\.([A-Z]+))?\)')


def parse_preset_scenes(kotlin):
    """The scenes in core:data's PresetScenes.kt: id, mood and layers with their volume and frequency."""
    scenes = []
    for scene_id, mood, body in PRESET_RE.findall(kotlin):
        layers = []
        for kind, sound, volume, frequency in LAYER_RE.findall(body):
            layer = {"sound": sound, "kind": kind.upper(), "volume": float(volume)}
            if kind == "event":
                layer["frequency"] = frequency or "NORMAL"
            layers.append(layer)
        scenes.append({"id": scene_id, "mood": mood, "layers": layers})
    return scenes


def parse_string_resources(xml, prefix):
    """Android string resources whose name starts with [prefix], keyed by the rest of the name."""
    result = {}
    for name, text in re.findall(r'<string name="([^"]+)">(.*?)</string>', xml, re.S):
        if name.startswith(prefix):
            result[name[len(prefix):]] = html.unescape(text).replace("\\'", "'").replace('\\"', '"')
    return result


# --- Report and review page. ---

REPORT_COLUMNS = [
    ("lufs", "LUFS"), ("true_peak_db", "dBTP"), ("seam_level_db", "seam dB"), ("seam_jump", "jump"),
    ("seam_step_db", "step dB"), ("burst_db", "burst dB"), ("dropout_db", "gap dB"), ("floor_db", "floor dBFS"),
    ("rhythm_seam_pct", "rhythm %"), ("end_padding_ms", "pad ms"), ("lead_silence_s", "lead s"), ("floor_below_peak_db", "floor-peak dB"),
]


def _fmt(value):
    return "" if value is None else f"{value:.1f}" if isinstance(value, float) else str(value)


def report_markdown(rows):
    """A Markdown table of every sound's measurements (worst clip per metric) and the list of failures."""
    total = sum(r["bytes"] for r in rows)
    lines = [
        "# Sound pack report", "",
        f"{len(rows)} sounds, {total / 1_000_000:.2f} MB. Limits: see BED_LIMITS / EVENT_LIMITS in pipeline.py "
        "and each sound's \"limits\" in manifest.json.", "",
        "| id | kind | s | KB | " + " | ".join(label for _, label in REPORT_COLUMNS) + " | ok |",
        "|---|---|---|---|" + "---|" * len(REPORT_COLUMNS) + "---|",
    ]
    for r in rows:
        cells = [_fmt(r["metrics"].get(key)) for key, _ in REPORT_COLUMNS]
        lines.append(f"| {r['id']} | {r['kind']} | {r['duration_ms'] / 1000:.1f} | {r['bytes'] // 1000} | "
                     + " | ".join(cells) + f" | {'no' if r['failures'] else 'yes'} |")
    failures = [f for r in rows for f in r["failures"]]
    lines += ["", "## Failures", ""] + ([f"- {f}" for f in failures] or ["None."])
    return "\n".join(lines) + "\n"


def _script_json(value):
    """JSON that is safe inside a <script> element."""
    return json.dumps(value, ensure_ascii=False, indent=None).replace("</", "<\\/")


MOOD_NAMES = {"SLEEP": "Uyku", "FOCUS": "Odak", "UNWIND": "Dinlen"}
REVIEW_TEMPLATE = Path(__file__).with_name("review_template.html")


def review_page(sounds, scenes, scene_names):
    """One self-contained page (audio embedded, works from file://) to listen to scenes and single sounds.

    [sounds]: id, name, kind, crossfade (s), clips (base64 Ogg Opus), metrics (short text).
    """
    data = {
        "sounds": sounds,
        "scenes": [{**s, "name": scene_names.get(s["id"], s["id"])} for s in scenes],
        "moods": MOOD_NAMES,
        "intervals": FREQUENCY_INTERVALS_MS,
        "firstEventMinMs": FIRST_EVENT_MIN_MS,
    }
    return REVIEW_TEMPLATE.read_text().replace("/*DATA*/null", _script_json(data))


# --- I/O: ffmpeg and the v1 CDN. Checked by running the pipeline, not by unit tests. ---

V1_BASE_URL = "https://cdn.mustafakoceerr.com/"
SAMPLE_RATE = 48000
ENVELOPE_WINDOW = 0.05
BED_TARGET_LUFS = -24
EVENT_TARGET_LUFS = -20
BED_BITRATE = "64k"
EVENT_BITRATE = "48k"
EVENT_FADE_IN = 0.02
MONO_48K = f"aformat=sample_rates={SAMPLE_RATE}:channel_layouts=mono"
REPO = Path(__file__).resolve().parents[2]
PRESET_SCENES_KT = REPO / "core/data/src/commonMain/kotlin/com/mustafakoceerr/justrelax/core/data/preset/PresetScenes.kt"
SCENE_NAMES_XML = REPO / "core/ui/src/main/res/values-tr/strings.xml"


def ffmpeg(*args):
    return subprocess.run(["ffmpeg", "-hide_banner", "-nostdin", "-y", *args],
                          check=True, capture_output=True, text=True)


def fetch(url, destination):
    if not destination.exists():
        destination.parent.mkdir(parents=True, exist_ok=True)
        subprocess.run(["curl", "-fsS", "-o", str(destination), url], check=True)
    return destination


def resolve_source(sound, manifest_dir, cache):
    source = sound["source"]
    if source.startswith(V1_PREFIX):
        v1_id = source.removeprefix(V1_PREFIX)
        return fetch(f"{V1_BASE_URL}audio/{v1_id}.mp3", cache / "v1" / f"{v1_id}.mp3")
    return (manifest_dir / source).resolve()


def v1_names(cache):
    catalog = fetch(f"{V1_BASE_URL}config/sounds.json", cache / "v1" / "sounds.json")
    return {s["id"]: s["names"] for s in json.loads(catalog.read_text())}


def _input_chain(sound):
    # Below 20 Hz there is nothing to hear, and the Opus encoder's own DC filter would bend it differently
    # at the two ends of a loop.
    return MONO_48K + ",highpass=f=20" + (f",{sound['filter']}" if sound.get("filter") else "")


def render_bed(sound, src, out_wav):
    """The loop is S[F, L) followed by S[L, L+F) fading out mixed with S[0, F) fading in (S starts at
    'start'). Without a crossfade it is S[0, L) as it is, for sources that already loop."""
    loop = sound["bed"]
    start, length, crossfade = loop["start"], loop["length"], loop["crossfade"]
    first = round(start * SAMPLE_RATE)
    trim = f"atrim=start_sample={first}:end_sample={first + round((length + crossfade) * SAMPLE_RATE)},asetpts=PTS-STARTPTS"
    if crossfade == 0:
        graph = f"[0:a]{_input_chain(sound)},{trim}[out]"
    else:
        graph = f"""[0:a]{_input_chain(sound)},{trim},asplit=3[a][b][c];
        [a]atrim=start={crossfade}:end={length},asetpts=PTS-STARTPTS[body];
        [b]atrim=start={length}:end={length + crossfade},asetpts=PTS-STARTPTS,afade=t=out:d={crossfade}:curve=qsin[tail];
        [c]atrim=start=0:end={crossfade},asetpts=PTS-STARTPTS,afade=t=in:d={crossfade}:curve=qsin[head];
        [tail][head]amix=inputs=2:normalize=0[seam];
        [body][seam]concat=n=2:v=0:a=1[out]"""
    ffmpeg("-i", str(src), "-filter_complex", graph, "-map", "[out]", "-c:a", "pcm_f32le", str(out_wav))


def render_event_clip(sound, src, out_wav, start, length):
    fade_out = min(PAD_AFTER, length / 2)
    ffmpeg("-ss", str(start), "-t", str(length), "-i", str(src), "-af",
           f"{_input_chain(sound)},afade=t=in:d={EVENT_FADE_IN},afade=t=out:st={length - fade_out}:d={fade_out}",
           "-c:a", "pcm_f32le", str(out_wav))


def envelope_of(src, chain=MONO_48K):
    samples = round(SAMPLE_RATE * ENVELOPE_WINDOW)
    result = ffmpeg("-i", str(src), "-af",
                    f"{chain},asetnsamples=n={samples}:p=0,astats=metadata=1:reset=1,"
                    "ametadata=print:key=lavfi.astats.Overall.RMS_level:file=-",
                    "-f", "null", "-")
    return parse_rms_envelope(result.stdout)


def encode_normalized(wav, out_ogg, target, bitrate, loop=False, ceiling=PEAK_CEILING_DB):
    """Encodes [wav] with one gain to [target] loudness. A [loop] is stretched to whole Opus frames
    (aligned_loop_length) and encoded between its own last PRE_ROLL samples and its first frame, as
    the encoder would hear it while looping. The stream then skips the pre-roll and drops the frame
    after the loop: without them the loop's first and last milliseconds come out distorted, which
    clicks every time it starts over."""
    measured = parse_loudnorm(ffmpeg("-i", str(wav), "-af", f"loudnorm=I={target}:print_format=json",
                                     "-f", "null", "-").stderr)
    gain = normalization_gain(measured, target, ceiling)
    source = wav
    if loop:
        samples = decode(wav)
        samples = fit_to_length(samples, aligned_loop_length(len(samples)), wav.parent)
        source = wav.with_suffix(".primed.f32")
        source.write_bytes((samples[-PRE_ROLL:] + samples + samples[:OPUS_FRAME]).tobytes())
    ffmpeg(*(["-f", "f32le", "-ar", str(SAMPLE_RATE), "-ac", "1"] if loop else []), "-i", str(source),
           "-af", f"volume={gain:.2f}dB", "-c:a", "libopus", "-b:a", bitrate,
           "-fflags", "+bitexact", str(out_ogg))  # a fixed stream serial: rebuilding changes no bytes
    if loop:
        stream = with_extra_pre_skip(out_ogg.read_bytes(), PRE_ROLL)
        out_ogg.write_bytes(without_last_packet(stream, OPUS_LOOKAHEAD + PRE_ROLL + len(samples)))


def fit_to_length(samples, target, work):
    """[samples], a loop, resampled to exactly [target] samples (a change of a few cents of pitch at
    most). Three copies go through the resampler and the middle one is kept, so the loop's ends see
    their real neighbours instead of silence."""
    if target == len(samples):
        return samples
    raw_in, raw_out = work / "fit_in.f32", work / "fit_out.f32"
    raw_in.write_bytes((samples * 3).tobytes())
    # Read as one loop per second and written as [target] samples per second: an exact ratio.
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(len(samples)), "-ac", "1",
                    "-i", str(raw_in), "-af", f"aresample={target}", "-f", "f32le", str(raw_out)], check=True)
    stretched = array("f")
    stretched.frombytes(raw_out.read_bytes())
    return stretched[target:2 * target]


def end_padding_ms(path, pre_skip, played):
    """Samples a player without end trimming (ExoPlayer) plays after the [played] ones, in ms."""
    result = subprocess.run(["ffprobe", "-v", "error", "-select_streams", "a", "-count_packets",
                             "-show_entries", "stream=nb_read_packets", "-of", "csv=p=0", str(path)],
                            check=True, capture_output=True, text=True)
    return (int(result.stdout.strip()) * OPUS_FRAME - pre_skip - played) * 1000 / SAMPLE_RATE


def probe(path):
    """Played length in ms (counted from the decoded samples, which honours the pre-skip) and size in bytes."""
    return round(len(decode(path)) * 1000 / SAMPLE_RATE), path.stat().st_size


def decode(path):
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(path), "-ac", "1", "-ar", str(SAMPLE_RATE),
                          "-f", "f32le", "-"], check=True, capture_output=True).stdout
    samples = array("f")
    samples.frombytes(raw)
    return samples


def measure(sound, ogg):
    """The clip's metrics as the app will decode it, and the limits it must meet."""
    metrics = parse_ebur128(ffmpeg("-i", str(ogg), "-af", "ebur128=peak=true", "-f", "null", "-").stderr)
    samples = decode(ogg)
    if sound["kind"] == "BED":
        target, limits = BED_TARGET_LUFS, dict(BED_LIMITS)
        metrics.update(bed_metrics(samples, SAMPLE_RATE, sound["bed"]["crossfade"]))
        metrics["end_padding_ms"] = end_padding_ms(ogg, opus_pre_skip(ogg.read_bytes()), len(samples))
        if sound.get("rhythmic"):
            limits.update(RHYTHM_LIMITS)
            levels = window_levels(samples, SAMPLE_RATE, 0.005)
            metrics["rhythm_seam_pct"] = rhythm_seam_pct(onset_times(levels, 0.005), len(samples) / SAMPLE_RATE)
    else:
        target, limits = EVENT_TARGET_LUFS, dict(EVENT_LIMITS)
        metrics.update(event_metrics(samples, SAMPLE_RATE))
    metrics["lufs_shortfall_db"] = target - metrics["lufs"]
    limits.update(sound.get("limits") or {})
    return metrics, limits


def build_sound(sound, src, audio_dir, work):
    """Writes the sound's clips to [audio_dir]; returns their (file name, ms, bytes, metrics, failures)."""
    if sound["kind"] == "BED":
        wav = work / f"{sound['id']}.wav"
        render_bed(sound, src, wav)
        cuts = [(wav, f"{sound['id']}.ogg")]
        target, bitrate = BED_TARGET_LUFS, BED_BITRATE
    else:
        spans = [(c["start"], c["length"]) for c in sound.get("clips") or []]
        if not spans:
            detect = sound["detect"]
            spans = find_event_segments(envelope_of(src, _input_chain(sound)), ENVELOPE_WINDOW, detect["count"],
                                        detect.get("min_length", 0.3), detect.get("max_length", 4))
            if not spans:
                sys.exit(f"{sound['id']}: no events found; lower detect.min_length or list its clips")
        cuts = []
        for i, (start, length) in enumerate(spans):
            wav = work / f"{sound['id']}_{i}.wav"
            render_event_clip(sound, src, wav, start, length)
            cuts.append((wav, f"{sound['id']}_{i}.ogg"))
        target, bitrate = EVENT_TARGET_LUFS, EVENT_BITRATE

    clips = []
    for wav, name in cuts:
        out = audio_dir / name
        encode_normalized(wav, out, target, bitrate, loop=sound["kind"] == "BED",
                          ceiling=sound.get("peak_ceiling_db", PEAK_CEILING_DB))
        metrics, limits = measure(sound, out)
        failures = [f"{name}: {f}" for f in check_metrics(metrics, limits)]
        clips.append((name, *probe(out), metrics, failures))
    return clips


def worst(metric_sets):
    """Per metric, the value furthest towards failing across a sound's clips."""
    keys = {k for m in metric_sets for k in m}
    return {k: max(m[k] for m in metric_sets if k in m) for k in keys}


def metrics_text(metrics):
    return " · ".join(f"{label} {metrics[key]:.1f}" for key, label in REPORT_COLUMNS if key in metrics)


def suggest_loops(manifest, manifest_dir, cache):
    """Prints, for every bed, the best loop in its source (see best_loop) near the length in the manifest."""
    for sound in manifest["sounds"]:
        if sound["kind"] != "BED":
            continue
        loop = sound["bed"]
        levels = pool_levels(envelope_of(resolve_source(sound, manifest_dir, cache), _input_chain(sound)), 5)
        duration = len(levels) * 0.25
        length = min(loop["length"], duration - loop["crossfade"] - 0.5)
        start, length = best_loop(levels, 0.25, length, loop["crossfade"], earliest=0.25, slack=length * 0.25)
        print(f"{sound['id']}: start {loop['start']}, length {loop['length']} -> start {start:.2f}, "
              f"length {length:.2f} (source {duration:.1f} s)")


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("manifest", type=Path)
    parser.add_argument("pack_dir", type=Path, nargs="?", help="where sounds-v2.json and audio/ go")
    parser.add_argument("--report-dir", type=Path, default=Path(__file__).parent / "dist" / "v2",
                        help="where report.md and review.html go")
    parser.add_argument("--draft", action="store_true", help='accept "TODO" licenses')
    parser.add_argument("--suggest-loops", action="store_true", help="print the best loop start and length of each bed")
    parser.add_argument("--cache", type=Path, default=Path(__file__).parent / ".cache")
    args = parser.parse_args(argv)

    manifest = json.loads(args.manifest.read_text())
    errors = validate_manifest(manifest, allow_unconfirmed=args.draft)
    if errors:
        sys.exit("\n".join(errors))
    if args.suggest_loops:
        suggest_loops(manifest, args.manifest.parent, args.cache)
        return
    if args.pack_dir is None:
        parser.error("pack_dir is required")

    names_v1 = v1_names(args.cache) if any(s["source"].startswith(V1_PREFIX) for s in manifest["sounds"]) else {}
    entries, rows, review_sounds = [], [], []
    with tempfile.TemporaryDirectory() as work:
        staging = Path(work) / "audio"
        staging.mkdir()
        for sound in manifest["sounds"]:
            print(f"{sound['id']}...", flush=True)
            src = resolve_source(sound, args.manifest.parent, args.cache)
            names = {**names_v1.get(sound["source"].removeprefix(V1_PREFIX), {}), **sound.get("names", {})}
            clips = build_sound(sound, src, staging, Path(work))
            entries.append(catalog_entry(sound, names, [c[:3] for c in clips]))
            metrics = worst([c[3] for c in clips])
            rows.append({"id": sound["id"], "kind": sound["kind"], "bytes": sum(c[2] for c in clips),
                         "duration_ms": sum(c[1] for c in clips), "metrics": metrics,
                         "failures": [f for c in clips for f in c[4]]})
            review_sounds.append({
                "id": sound["id"], "name": names.get("tr") or names.get("en") or sound["id"], "kind": sound["kind"],
                "crossfade": sound["bed"]["crossfade"] if sound["kind"] == "BED" else 0,
                "clips": [base64.b64encode((staging / c[0]).read_bytes()).decode() for c in clips],
                "metrics": metrics_text(metrics),
            })

        args.report_dir.mkdir(parents=True, exist_ok=True)
        (args.report_dir / "report.md").write_text(report_markdown(rows))
        scenes = parse_preset_scenes(PRESET_SCENES_KT.read_text())
        scene_names = parse_string_resources(SCENE_NAMES_XML.read_text(), "preset_")
        (args.report_dir / "review.html").write_text(review_page(review_sounds, scenes, scene_names))
        failures = [f for r in rows for f in r["failures"]]
        if failures:
            sys.exit(f"{len(failures)} clips fail their limits; the pack was not written. "
                     f"See {args.report_dir / 'report.md'}:\n" + "\n".join(failures))

        audio_dir = args.pack_dir / "audio"
        shutil.rmtree(audio_dir, ignore_errors=True)
        args.pack_dir.mkdir(parents=True, exist_ok=True)
        shutil.copytree(staging, audio_dir)
    catalog = {"version": 2, "sounds": entries}
    (args.pack_dir / "sounds-v2.json").write_text(json.dumps(catalog, ensure_ascii=False, indent=2) + "\n")
    total = sum(r["bytes"] for r in rows)
    print(f"{len(entries)} sounds, {total / 1_000_000:.2f} MB -> {args.pack_dir}; report in {args.report_dir}")


if __name__ == "__main__":
    main()
