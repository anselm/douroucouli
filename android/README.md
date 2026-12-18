# The Android app

Written by Claude (Fable 5.2, Claude Code) on 2026-12-17 for Anselm Hook;
revised for this repository on 2026-12-18. Revision 8. Machine-drafted.

The code still carries the project's working name, Sleep Lab, in its package
names (`org.hook.sleeplab`).

It records a night on the phone by itself: the Wellue O2Ring S once a second
(oxygen, pulse, perfusion and the pulse waveform), the phone's microphone,
and the Tapo camera's video, into a folder of plain files. It keeps going with the screen off. A night can
be reviewed on the phone: the oxygen trace with its falls marked, and the
video and sound of any moment. Nothing is sent anywhere yet.

## Modules

| Module | Kind | Job |
|---|---|---|
| `ring-protocol` | Pure Kotlin | The ring's wire format: frames, checksum, decoding a live reading. Tested against frames from a real capture. |
| `ring-ble` | Android library | Finds the ring, holds the Bluetooth connection, reconnects after a drop, reports readings. |
| `store` | Pure Kotlin | The only module that writes night folders. Tested. |
| `audio` | Android library | Records the microphone into a chain of files with no gaps. |
| `rtsp` | Pure Kotlin | Reads H.264 video from an RTSP camera, and the camera's clock reports. Has a live test: `RTSP_URL=rtsp://… ./gradlew :rtsp:test`. |
| `camera` | Android library | One shared connection to the camera (`CameraFeed`) feeding any number of sinks: `SegmentWriter` saves MP4 files as the camera encoded them, `SurfaceDecoder` shows the picture live. |
| `pose` | Android library | Finds body landmarks in a picture with MediaPipe's pose model, on the phone. Nothing outside this module sees MediaPipe's types. |
| `analysis` | Pure Kotlin | Finds falls in oxygen in a night's readings, and counts them by posture. Tested. |
| `app` | Android app | The recording service; the home screen (live ring, graph, status of each stream, start and finish); the review screen. |

The one third-party library is Google's MediaPipe (`tasks-vision`), in the
`pose` module. Its model file is not in git: run `node tools/fetch-models.mjs` in the
repository root once and the build copies it in.

Planned: export of a night, a pose track saved through the night, the phone's own camera.

## A night's folder

On the phone at `/sdcard/Android/data/org.hook.sleeplab/files/nights/<id>/`,
where the id is the start time in UTC. All times inside are milliseconds
since 1970 UTC, from the phone's clock.

| File | Contents |
|---|---|
| `run.json` | Title, device, start, end, counts, status |
| `ring.csv` | One row per reading: time, ring seconds, SpO₂, pulse, perfusion, battery, state, finger, undecoded bytes |
| `wave.csv` | The pulse waveform for each reading, as hex |
| `labels.csv` | Posture entered by hand in the review: time, body. Each holds until the next |
| `events.csv` | Started, ring found, connected, disconnected, finished |
| `media.csv` | When each sound or video file began arriving, by the phone's clock |
| `cam-00000.mp4` … | Camera video, about five minutes a file |
| `camera.csv` | Each video file's first RTP time |
| `camera-clock.csv` | The camera's own clock against RTP time, every ten seconds. Camera time of a picture = `camera_ms + (picture RTP - rtp) / 90` |
| `mic-00000.m4a` … | Microphone, AAC, 16 kHz mono, about ten minutes a file |

Copy a night to a computer with `adb pull` and that path.

## Build and install

Needs Java 17 and the Android SDK (platform 35). The example assumes the
SDK is in `~/Android/Sdk`.

```
echo "sdk.dir=$HOME/Android/Sdk" > local.properties    # once
./gradlew :ring-protocol:test                           # protocol tests, no phone needed
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -s SleepLab                                  # one line per reading
```

## Things to know

- The ring is connected whenever the home screen is open, recording or not,
  so ViHealth cannot reach it until Sleep Lab is closed.
- A "fall" is a drop of 3 points or more below the highest value of the two
  minutes before, lasting five seconds or more. It describes the trace and
  is not a clinical score. The review's Fall buttons jump to 75 seconds
  before the low point, because the finger reports late.

- The ring talks to one phone at a time. Bluetooth must be off on any other
  phone that knows the ring, and ViHealth must be closed on this one.
- The ring advertises as `S8-AW` plus four digits, not as "O2Ring".
- The first time it looks for a ring the screen must be on. After that it
  remembers the ring's name and can find it with the screen off.
- Android will not let the microphone start from the background, so if the
  system restarts the service mid-night it carries on with the ring alone.
- The camera's address is set with the Camera button. It holds the camera's
  password and is kept in the app's private settings, never in a night folder.
- A video file is unreadable until it is closed, so a crash loses up to the
  last five minutes of video. Ring and sound files survive a crash.
- The app never sets the ring's clock. ViHealth does, from the phone's clock.
- Oxygen and pulse are checked against ViHealth. Perfusion, battery, the
  finger flag and the waveform are inferred; see
  [the ring's page](../docs/hardware/wellue-o2ring-s.md).
