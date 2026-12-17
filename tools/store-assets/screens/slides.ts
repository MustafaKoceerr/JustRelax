// What each Play screenshot says and shows, in store order. Every picture is a real capture from
// ../captures (see ../README.md), and every claim is something the app does.

/** A part of a capture, in the capture's pixels, shown enlarged over the device. */
export interface Callout {
  readonly src: string;
  readonly x: number;
  readonly y: number;
  readonly width: number;
  readonly height: number;
  /** Width on the slide, in slide pixels. */
  readonly shownWidth: number;
  /** Where its top-left corner sits on the slide. */
  readonly left: number;
  readonly top: number;
}

export interface Slide {
  readonly name: string;
  readonly title: string;
  readonly body: string;
  readonly capture: string;
  /** Phone only: the device hangs from the top and the words sit below it. */
  readonly hanging?: boolean;
  readonly callout?: Callout;
}

const phone = (file: string): string => `phone/${file}`;
const tablet = (file: string): string => `tablet/${file}`;

interface Story {
  readonly name: string;
  readonly title: string;
  readonly body: string;
}

const stories: ReadonlyArray<Story> = [
  {
    name: '1_scenes',
    title: 'Tap a scene. Relax.',
    body: 'Rain on a tent, a ship at night, a snowed-in cabin. Ready when you are.',
  },
  {
    name: '2_sleep',
    title: 'The scene falls asleep with you',
    body: 'Set the timer. Thunder grows rare, then the rain slowly fades out.',
  },
  {
    name: '3_now_and_then',
    title: 'Thunder, only now and then',
    body: 'Steady sounds keep going. Choose how often the rest drift in.',
  },
  {
    name: '4_focus',
    title: 'A quiet place to study',
    body: 'A café, a library, a night train. Company without the distraction.',
  },
  {
    name: '5_sounds',
    title: 'Or start from one sound',
    body: 'Tap to play, slide to set its volume. Every one plays offline.',
  },
  {
    name: '6_ai',
    title: 'Describe a moment. Hear it.',
    body: 'Write a place or a feeling and AI builds a scene from your sounds.',
  },
  {
    name: '7_your_sounds',
    title: 'Bring your own sounds',
    body: 'Import a file or a Freesound find, trim it and loop it.',
  },
  {
    name: '8_saved',
    title: 'Keep the scenes you love',
    body: 'Save them under your own names. No ads, no subscription.',
  },
];

// Phone slides are 1080×1920; phone captures are 1080×2400.
export const phoneSlides: ReadonlyArray<Slide> = [
  { ...stories[0], capture: phone('home.png') },
  {
    ...stories[1],
    capture: phone('sleep.png'),
    hanging: true,
    // The running timer.
    callout: { src: phone('sleep.png'), x: 42, y: 1544, width: 996, height: 572, shownWidth: 880, left: 100, top: 790 },
  },
  {
    ...stories[2],
    capture: phone('how-often.png'),
    hanging: true,
    // The How often menu under Thunder.
    callout: { src: phone('how-often.png'), x: 223, y: 1453, width: 291, height: 418, shownWidth: 400, left: 620, top: 660 },
  },
  { ...stories[3], capture: phone('focus.png') },
  { ...stories[4], capture: phone('sounds.png') },
  {
    ...stories[5],
    capture: phone('ai.png'),
    // The prompt field with the sentence in it, and the notice under it.
    callout: { src: phone('ai.png'), x: 42, y: 1640, width: 996, height: 285, shownWidth: 960, left: 60, top: 1632 },
  },
  {
    ...stories[6],
    capture: phone('editor.png'),
    // The waveform with its trim handles.
    callout: { src: phone('editor.png'), x: 0, y: 610, width: 1080, height: 420, shownWidth: 960, left: 60, top: 1040 },
  },
  { ...stories[7], capture: phone('saved.png') },
];

// Tablet slides are 2560×1440; tablet captures are 2560×1600.
export const tabletSlides: ReadonlyArray<Slide> = [
  { ...stories[0], capture: tablet('home.png') },
  {
    ...stories[1],
    capture: tablet('sleep.png'),
    callout: { src: tablet('sleep.png'), x: 1848, y: 908, width: 664, height: 436, shownWidth: 760, left: 1720, top: 850 },
  },
  {
    ...stories[2],
    capture: tablet('how-often.png'),
    callout: { src: tablet('how-often.png'), x: 1986, y: 797, width: 221, height: 316, shownWidth: 340, left: 2130, top: 740 },
  },
  { ...stories[3], capture: tablet('focus.png') },
  { ...stories[4], capture: tablet('sounds.png') },
  { ...stories[5], capture: tablet('ai.png') },
  {
    ...stories[6],
    capture: tablet('editor.png'),
    callout: { src: tablet('editor.png'), x: 560, y: 410, width: 1440, height: 330, shownWidth: 1200, left: 1180, top: 1040 },
  },
  { ...stories[7], capture: tablet('saved.png') },
];
