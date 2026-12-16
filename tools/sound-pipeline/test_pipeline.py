"""Tests for the pure parts of the sound pipeline: python3 -m unittest discover -s tools/sound-pipeline"""
import unittest

import math
import random

from pipeline import (
    bed_metrics, catalog_entry, check_metrics, event_metrics, find_event_segments, normalization_gain,
    aligned_loop_length, ogg_crc, ogg_pages, onset_times, opus_pre_skip, parse_ebur128, parse_loudnorm, parse_preset_scenes, parse_rms_envelope, parse_string_resources,
    percentile, pool_levels, report_markdown, review_page, rhythm_seam_pct, best_loop, validate_manifest,
    window_levels, with_extra_pre_skip, without_last_packet,
)

WINDOW = 0.05  # seconds per envelope value


def envelope(*parts):
    """[(seconds, dB), ...] -> one dB value per WINDOW."""
    values = []
    for seconds, db in parts:
        values += [db] * round(seconds / WINDOW)
    return values


class FindEventSegmentsTest(unittest.TestCase):

    def test_loud_moments_over_a_quiet_floor_become_padded_segments(self):
        env = envelope((2, -60), (1, -20), (3, -60), (0.5, -25), (2, -60))

        segments = find_event_segments(env, WINDOW, count=5, min_length=0.3, max_length=4)

        self.assertEqual(2, len(segments))
        (s1, l1), (s2, l2) = segments
        self.assertAlmostEqual(2 - 0.15, s1, places=2)
        self.assertAlmostEqual(1 + 0.15 + 0.4, l1, places=2)
        self.assertAlmostEqual(6 - 0.15, s2, places=2)

    def test_the_loudest_segments_are_kept_in_time_order(self):
        env = envelope((1, -60), (0.5, -30), (1, -60), (0.5, -10), (1, -60), (0.5, -20), (1, -60))

        segments = find_event_segments(env, WINDOW, count=2, min_length=0.3, max_length=4)

        self.assertEqual([2.35, 3.85], [round(start, 2) for start, _ in segments])

    def test_short_gaps_are_bridged_and_long_calls_are_cut(self):
        env = envelope((1, -60), (1, -20), (0.2, -60), (1, -20), (1, -60), (6, -20), (1, -60))

        segments = find_event_segments(env, WINDOW, count=5, min_length=0.3, max_length=3)

        self.assertEqual(2, len(segments))
        self.assertGreater(segments[0][1], 2.2)
        self.assertAlmostEqual(3, segments[1][1], places=2)

    def test_a_rumble_between_its_peaks_stays_in_the_segment_and_a_rumble_without_peaks_is_ignored(self):
        env = envelope((2, -60), (0.3, -55), (0.2, -45), (0.6, -54), (0.2, -46), (0.5, -55),
                       (2, -60), (1, -55), (2, -60))

        segments = find_event_segments(env, WINDOW, count=5, min_length=0.5, max_length=4)

        self.assertEqual(1, len(segments))
        self.assertAlmostEqual(2 - 0.15, segments[0][0], places=2)
        self.assertAlmostEqual(1.8 + 0.15 + 0.4, segments[0][1], places=2)

    def test_clicks_shorter_than_the_minimum_are_ignored(self):
        env = envelope((1, -60), (0.1, -10), (1, -60))

        self.assertEqual([], find_event_segments(env, WINDOW, count=3, min_length=0.3, max_length=3))


def bed(**overrides):
    sound = {
        "id": "rain_light", "source": "v1:rain_light", "category": "RAIN", "kind": "BED",
        "license": "CC0", "bed": {"start": 10, "length": 30, "crossfade": 2},
    }
    sound.update(overrides)
    return sound


class ValidateManifestTest(unittest.TestCase):

    def test_a_complete_manifest_is_valid(self):
        self.assertEqual([], validate_manifest({"sounds": [bed()]}))

    def test_an_unconfirmed_license_blocks_a_release_build_but_not_a_draft(self):
        manifest = {"sounds": [bed(license="TODO")]}

        self.assertTrue(validate_manifest(manifest))
        self.assertEqual([], validate_manifest(manifest, allow_unconfirmed=True))

    def test_cc_by_needs_an_attribution(self):
        errors = validate_manifest({"sounds": [bed(license="CC_BY_4_0")]})

        self.assertTrue(any("attribution" in e for e in errors))

    def test_ids_must_be_safe_file_names_and_unique(self):
        errors = validate_manifest({"sounds": [bed(id="../x"), bed(), bed()]})

        self.assertTrue(any("../x" in e for e in errors))
        self.assertTrue(any("duplicate" in e for e in errors))

    def test_an_event_needs_clips_or_detection_and_a_bed_needs_a_loop(self):
        errors = validate_manifest({"sounds": [
            bed(bed=None),
            bed(id="owl", kind="EVENT", bed=None),
        ]})

        self.assertEqual(2, len(errors))

    def test_unknown_categories_kinds_and_frequencies_are_reported(self):
        errors = validate_manifest({"sounds": [bed(category="SPACE", kind="LOOP", default_frequency="SOMETIMES")]})

        self.assertEqual(3, len(errors))

    def test_a_sound_not_from_v1_needs_an_english_name(self):
        errors = validate_manifest({"sounds": [bed(source="raw/rain.wav")]})
        named = validate_manifest({"sounds": [bed(source="raw/rain.wav", names={"en": "Rain"})]})

        self.assertTrue(any("names.en" in e for e in errors))
        self.assertEqual([], named)

    def test_an_unknown_icon_is_reported(self):
        errors = validate_manifest({"sounds": [bed(icon="UMBRELLA")]})

        self.assertEqual(1, len(errors))

    def test_a_loop_without_a_crossfade_is_valid_but_a_negative_one_is_not(self):
        self.assertEqual([], validate_manifest({"sounds": [bed(bed={"start": 0, "length": 5, "crossfade": 0})]}))
        self.assertEqual(1, len(validate_manifest({"sounds": [bed(bed={"start": 0, "length": 5, "crossfade": -1})]})))

    def test_a_peak_ceiling_must_be_below_zero(self):
        self.assertEqual([], validate_manifest({"sounds": [bed(peak_ceiling_db=-4)]}))
        self.assertEqual(1, len(validate_manifest({"sounds": [bed(peak_ceiling_db=1)]})))

    def test_only_known_limits_can_be_overridden(self):
        self.assertEqual([], validate_manifest({"sounds": [bed(limits={"burst_db": 16})]}))
        errors = validate_manifest({"sounds": [bed(limits={"loudness": 1})]})

        self.assertTrue(any("loudness" in e for e in errors))


class ParseFfmpegOutputTest(unittest.TestCase):

    def test_loudnorm_measurements_become_second_pass_parameters(self):
        stderr = """size=N/A time=00:00:30.00 bitrate=N/A speed= 250x
[Parsed_loudnorm_0 @ 0x600001b04000]
{
	"input_i" : "-27.61",
	"input_tp" : "-4.47",
	"input_lra" : "18.06",
	"input_thresh" : "-39.20",
	"output_i" : "-23.58",
	"output_tp" : "-2.00",
	"output_lra" : "9.70",
	"output_thresh" : "-34.80",
	"normalization_type" : "dynamic",
	"target_offset" : "0.58"
}
"""

        self.assertEqual({
            "measured_I": -27.61, "measured_TP": -4.47, "measured_LRA": 18.06,
            "measured_thresh": -39.20, "offset": 0.58,
        }, parse_loudnorm(stderr))

    def test_the_rms_envelope_is_read_in_order_and_silence_becomes_a_floor(self):
        text = """frame:0    pts:0       pts_time:0
lavfi.astats.Overall.RMS_level=-42.5
frame:1    pts:2400    pts_time:0.05
lavfi.astats.Overall.RMS_level=-inf
frame:2    pts:4800    pts_time:0.1
lavfi.astats.Overall.RMS_level=-18.25
"""

        self.assertEqual([-42.5, -120.0, -18.25], parse_rms_envelope(text))


class NormalizationGainTest(unittest.TestCase):

    def test_the_gain_reaches_the_target_loudness(self):
        self.assertAlmostEqual(3.5, normalization_gain({"measured_I": -27.5, "measured_TP": -9.0}, target=-24))

    def test_the_gain_never_pushes_the_true_peak_over_the_ceiling(self):
        self.assertAlmostEqual(2.0, normalization_gain({"measured_I": -30.0, "measured_TP": -3.0}, target=-24))


class CatalogEntryTest(unittest.TestCase):

    def test_an_entry_has_the_fields_the_app_reads(self):
        sound = bed(icon="RAIN", tags=["rain"], is_initial=True,
                    attribution={"title": "Rain", "author": "me", "url": "https://x"})

        entry = catalog_entry(sound, {"en": "Light Rain"}, [("rain_light.ogg", 30000, 240000)])

        self.assertEqual({
            "id": "rain_light",
            "names": {"en": "Light Rain"},
            "category": "RAIN",
            "kind": "BED",
            "license": "CC0",
            "clips": [{"url": "audio/rain_light.ogg", "duration_ms": 30000, "size_bytes": 240000}],
            "icon": "RAIN",
            "tags": ["rain"],
            "attribution": {"title": "Rain", "author": "me", "url": "https://x"},
            "is_initial": True,
        }, entry)

    def test_optional_fields_are_left_out_and_events_keep_their_frequency(self):
        entry = catalog_entry(
            bed(id="owl", kind="EVENT", default_frequency="RARE", bed=None),
            {"en": "Owl"},
            [("owl_0.ogg", 2000, 9000)],
        )

        self.assertEqual("RARE", entry["default_frequency"])
        self.assertNotIn("icon", entry)
        self.assertNotIn("attribution", entry)


RATE = 1000  # samples per second in the synthetic signals below


def noise(seconds, amplitude=0.1, seed=1):
    rng = random.Random(seed)
    return [rng.uniform(-amplitude, amplitude) for _ in range(round(seconds * RATE))]


class LevelsTest(unittest.TestCase):

    def test_percentile_is_the_nearest_rank(self):
        self.assertEqual(1, percentile([5, 1, 3], 0))
        self.assertEqual(3, percentile([5, 1, 3], 0.5))
        self.assertEqual(5, percentile([5, 1, 3], 1))

    def test_window_levels_are_rms_in_db_and_silence_is_a_floor(self):
        samples = [0.5, -0.5] * 50 + [0.0] * 100

        levels = window_levels(samples, rate=100, window=1)

        self.assertAlmostEqual(20 * math.log10(0.5), levels[0], places=3)
        self.assertEqual(-120.0, levels[1])

    def test_pooled_levels_average_power_not_decibels(self):
        self.assertAlmostEqual(10 * math.log10((1 + 0.01) / 2), pool_levels([0, -20], 2)[0], places=3)


class BestLoopTest(unittest.TestCase):

    def test_the_stretch_without_a_burst_or_a_gap_is_chosen(self):
        levels = [-30] * 10 + [-10] * 2 + [-30] * 30 + [-60] * 4 + [-30] * 10

        start, length = best_loop(levels, window=1, length=18, crossfade=2)

        self.assertEqual(18, length)
        self.assertGreaterEqual(start, 12)
        self.assertLessEqual(start + 20, 42)

    def test_the_loop_ends_where_its_level_matches_the_level_after_the_crossfade(self):
        # The sound gets louder: a loop from 0 can only end, within the slack, where it is still quiet.
        levels = [-30] * 14 + [-20] * 12

        start, length = best_loop(levels, window=1, length=20, crossfade=2, slack=8)

        self.assertEqual(0, start)
        self.assertLessEqual(length, 14)

    def test_the_search_stays_inside_the_given_bounds(self):
        levels = [-30] * 60

        self.assertEqual((5, 20), best_loop(levels, window=1, length=20, crossfade=0, earliest=5))
        self.assertEqual((0, 58), best_loop(levels, window=1, length=58, crossfade=2))


class BedMetricsTest(unittest.TestCase):

    def test_a_steady_noise_loop_has_a_clean_seam(self):
        metrics = bed_metrics(noise(20), RATE, crossfade=2)

        self.assertLess(metrics["seam_level_db"], 1)
        self.assertLess(metrics["seam_jump"], 1.5)
        self.assertLess(metrics["seam_step_db"], 1)
        self.assertLess(metrics["burst_db"], 3)
        self.assertLess(metrics["dropout_db"], 3)

    def test_a_loop_that_ends_louder_than_it_starts_is_caught(self):
        samples = noise(10) + noise(10, amplitude=0.5, seed=2)

        metrics = bed_metrics(samples, RATE, crossfade=2)

        self.assertGreater(metrics["seam_level_db"], 10)
        self.assertGreater(metrics["seam_step_db"], 10)

    def test_the_seam_level_compares_both_sides_of_the_crossfade(self):
        # Before the crossfade (its last 2 s) the loop is loud; after it, at the start, quiet.
        samples = noise(10) + noise(8, amplitude=0.5, seed=2) + noise(2, seed=3)

        self.assertGreater(bed_metrics(samples, RATE, crossfade=2)["seam_level_db"], 10)
        self.assertLess(bed_metrics(samples, RATE, crossfade=0)["seam_level_db"], 1)

    def test_a_click_at_the_seam_is_caught(self):
        samples = [0.01 * math.sin(i / 20) for i in range(20 * RATE)]
        samples[-1] = 0.9

        self.assertGreater(bed_metrics(samples, RATE, crossfade=0)["seam_jump"], 10)

    def test_a_burst_and_a_gap_inside_the_loop_are_caught(self):
        samples = noise(8) + noise(0.8, amplitude=1, seed=3) + noise(8, seed=4) + [0.0] * 2000 + noise(8, seed=5)

        metrics = bed_metrics(samples, RATE, crossfade=2)

        self.assertGreater(metrics["burst_db"], 12)
        self.assertGreater(metrics["dropout_db"], 40)


class EventMetricsTest(unittest.TestCase):

    def test_a_clip_that_starts_late_and_has_a_loud_floor_is_measured(self):
        samples = noise(1, amplitude=0.05) + noise(1, amplitude=0.5, seed=2) + noise(1, amplitude=0.05, seed=3)

        metrics = event_metrics(samples, RATE)

        self.assertAlmostEqual(1.0, metrics["lead_silence_s"], places=1)
        self.assertAlmostEqual(-20, metrics["floor_below_peak_db"], delta=2)


class RhythmTest(unittest.TestCase):

    def test_onsets_are_found_where_the_level_jumps(self):
        levels = ([-60] * 9 + [-20]) * 4

        self.assertEqual([0.9, 1.9, 2.9, 3.9], [round(t, 2) for t in onset_times(levels, window=0.1)])

    def test_a_rise_spread_over_a_few_windows_is_one_onset(self):
        levels = ([-60] * 20 + [-50, -40, -30, -20] + [-60] * 16) * 3

        self.assertEqual([0.21, 0.61, 1.01], [round(t, 2) for t in onset_times(levels, window=0.01)])

    def test_the_interval_across_the_seam_is_compared_with_the_others(self):
        self.assertAlmostEqual(0, rhythm_seam_pct([0.5, 1.5, 2.5, 3.5], length=4), places=3)
        self.assertAlmostEqual(50, rhythm_seam_pct([0.5, 1.5, 2.5, 3.5], length=3.5), places=3)


def ogg_page(*packets, granule=0, flags=0):
    """An Ogg page holding [packets] (each under 255 bytes) with a valid checksum."""
    header = bytearray(b"OggS" + bytes([0, flags]) + granule.to_bytes(8, "little") + (1).to_bytes(4, "little")
                       + (0).to_bytes(4, "little") + (0).to_bytes(4, "little")
                       + bytes([len(packets)]) + bytes(len(p) for p in packets))
    page = header + b"".join(packets)
    page[22:26] = ogg_crc(bytes(page)).to_bytes(4, "little")
    return bytes(page)


def crc_is_valid(page):
    page = bytearray(page)
    crc = int.from_bytes(page[22:26], "little")
    page[22:26] = bytes(4)
    return crc == ogg_crc(bytes(page))


OPUS_HEAD = b"OpusHead" + bytes([1, 1]) + (312).to_bytes(2, "little") + (48000).to_bytes(4, "little") + bytes(3)


class OggOpusTest(unittest.TestCase):

    def test_a_primed_loop_is_stretched_to_fill_whole_opus_frames(self):
        # 3840 pre-roll + 312 encoder delay + the loop must be a multiple of 960 samples.
        for n in (271059, 480408, 1920000, 960 * 50):
            m = aligned_loop_length(n)
            self.assertEqual(0, (m + 3840 + 312) % 960, n)
            self.assertLessEqual(abs(m - n), 480, n)

    def test_the_checksum_is_the_ogg_crc(self):
        self.assertEqual(0x89A1897F, ogg_crc(b"123456789"))

    def test_the_last_packet_is_dropped_and_the_stream_ends_at_the_given_granule(self):
        stream = ogg_page(OPUS_HEAD, flags=2) + ogg_page(b"a" * 10, b"b" * 200, granule=1920) \
            + ogg_page(b"c" * 10, b"d" * 20, b"e" * 5, granule=4800, flags=4)

        pages = ogg_pages(without_last_packet(stream, granule=3840))

        last = pages[-1]
        self.assertEqual(3, len(pages))
        self.assertEqual(3840, int.from_bytes(last[6:14], "little"))
        self.assertEqual(4, last[5] & 4)
        self.assertEqual(bytes([2, 10, 20]), last[26:29])
        self.assertTrue(last.endswith(b"c" * 10 + b"d" * 20))
        self.assertTrue(crc_is_valid(last))
        self.assertEqual(stream[:len(pages[0]) + len(pages[1])], b"".join(pages[:2]))

    def test_a_last_page_holding_only_the_dropped_packet_goes_and_the_page_before_ends_the_stream(self):
        stream = ogg_page(OPUS_HEAD, flags=2) + ogg_page(b"a" * 10, b"b" * 20, granule=1920) \
            + ogg_page(b"c" * 10, granule=2880, flags=4)

        pages = ogg_pages(without_last_packet(stream, granule=1900))

        self.assertEqual(2, len(pages))
        self.assertEqual(1900, int.from_bytes(pages[-1][6:14], "little"))
        self.assertEqual(4, pages[-1][5] & 4)
        self.assertTrue(crc_is_valid(pages[-1]))

    def test_extra_pre_skip_is_written_into_the_opus_head_with_a_valid_checksum(self):
        stream = ogg_page(OPUS_HEAD) + ogg_page(b"OpusTags....", granule=0)

        patched = with_extra_pre_skip(stream, 3840)

        self.assertEqual(312 + 3840, opus_pre_skip(patched))
        first = patched[:len(ogg_page(OPUS_HEAD))]
        self.assertTrue(crc_is_valid(first))
        self.assertEqual(stream[len(first):], patched[len(first):])


class CheckMetricsTest(unittest.TestCase):

    def test_every_limit_is_a_maximum_and_missing_metrics_are_skipped(self):
        failures = check_metrics({"burst_db": 14.0, "seam_level_db": 1.0}, {"burst_db": 12, "seam_level_db": 3, "seam_jump": 2})

        self.assertEqual(["burst_db 14.0 > 12"], failures)


class ParseEbur128Test(unittest.TestCase):

    def test_the_summary_loudness_and_true_peak_are_read(self):
        stderr = """[Parsed_ebur128_0 @ 0x1] t: 2.9 TARGET:-23 LUFS M: -24.1 S:-120.7 I: -24.1 LUFS
[Parsed_ebur128_0 @ 0x1] Summary:

  Integrated loudness:
    I:         -24.3 LUFS
    Threshold: -34.4 LUFS

  True peak:
    Peak:       -6.8 dBFS
"""

        self.assertEqual({"lufs": -24.3, "true_peak_db": -6.8}, parse_ebur128(stderr))


PRESETS_KT = '''
object PresetScenes {
    val all: List<PresetScene> = listOf(
        // Sleep
        preset(
            "tent_rain", SceneMood.SLEEP,
            bed("rain_tent", 0.7f), bed("nature_crickets", 0.3f), event("rain_thunder", 0.4f, EventFrequency.RARE),
        ),
        preset(
            "rainy_cafe", SceneMood.FOCUS,
            bed("city_cafe", 0.7f), event("asmr_page_turn", 0.3f),
        ),
    )
}
'''


class ParseSourcesTest(unittest.TestCase):

    def test_preset_scenes_are_read_from_the_kotlin_source(self):
        scenes = parse_preset_scenes(PRESETS_KT)

        self.assertEqual(["tent_rain", "rainy_cafe"], [s["id"] for s in scenes])
        self.assertEqual("SLEEP", scenes[0]["mood"])
        self.assertEqual(
            {"sound": "rain_thunder", "kind": "EVENT", "volume": 0.4, "frequency": "RARE"}, scenes[0]["layers"][2])
        self.assertEqual("NORMAL", scenes[1]["layers"][1]["frequency"])
        self.assertEqual({"sound": "city_cafe", "kind": "BED", "volume": 0.7}, scenes[1]["layers"][0])

    def test_string_resources_with_a_prefix_are_read_and_unescaped(self):
        xml = '''<resources>
    <string name="preset_tent_rain">Çadırda yağmur</string>
    <string name="preset_night_drive">Gece \\'yolculuk\\' &amp; yağmur</string>
    <string name="other">x</string>
</resources>'''

        self.assertEqual({"tent_rain": "Çadırda yağmur", "night_drive": "Gece 'yolculuk' & yağmur"},
                         parse_string_resources(xml, "preset_"))


class ReportTest(unittest.TestCase):

    def test_the_report_lists_every_sound_and_marks_failures(self):
        rows = [
            {"id": "rain_light", "kind": "BED", "bytes": 300000, "duration_ms": 40000,
             "metrics": {"lufs": -24.0, "burst_db": 3.2}, "failures": []},
            {"id": "owl", "kind": "EVENT", "bytes": 20000, "duration_ms": 3000,
             "metrics": {"lufs": -21.0}, "failures": ["owl_0: lead_silence_s 0.9 > 0.4"]},
        ]

        page = report_markdown(rows)

        self.assertIn("| rain_light | BED |", page)
        self.assertIn("2 sounds", page)
        self.assertIn("owl_0: lead_silence_s 0.9 > 0.4", page)


class ReviewPageTest(unittest.TestCase):

    def page(self):
        sounds = [
            {"id": "rain_tent", "name": "Çadırda <yağmur>", "kind": "BED", "crossfade": 3,
             "clips": ["AAAA"], "metrics": "LUFS -24"},
            {"id": "rain_thunder", "name": "Gök gürültüsü", "kind": "EVENT", "crossfade": 0,
             "clips": ["BBBB", "CCCC"], "metrics": ""},
        ]
        scenes = parse_preset_scenes(PRESETS_KT)
        return review_page(sounds, scenes, {"tent_rain": "Çadırda yağmur"})

    def test_sounds_and_scenes_are_embedded_as_data_the_script_reads(self):
        page = self.page()

        self.assertIn('"rain_tent"', page)
        self.assertIn('"BBBB"', page)
        self.assertIn('"tent_rain"', page)
        self.assertIn("Çadırda yağmur", page)
        self.assertIn('"RARE": [40000, 120000]', page)

    def test_embedded_text_cannot_close_the_script(self):
        sounds = [{"id": "x", "name": "</script><b>", "kind": "BED", "crossfade": 0, "clips": [], "metrics": ""}]

        page = review_page(sounds, [], {})

        self.assertNotIn("</script><b>", page)
        self.assertEqual(1, page.count("</script>"))

    def test_the_page_has_no_external_resources(self):
        page = self.page()

        self.assertNotIn("http://", page)
        self.assertNotIn("https://", page)
        self.assertIn("Notları kopyala", page)


if __name__ == "__main__":
    unittest.main()
