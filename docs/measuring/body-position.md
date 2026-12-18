# Body position

*Drafted by Claude (Fable 5.2) for Anselm Hook, 18 December 2026. Revision 1. Machine-drafted and not yet reviewed by a person.*

Whether a sleeper is on their back, front, left or right side is the thing
this project most wants to know and the hardest for it to measure.

## Why a camera struggles

Pose-estimation software finds a person's joints in a picture, and in a lit
room it locates a person lying on a bed well: in the project's test it found
head, shoulders, hips and knees several times a second on a mid-range phone.

A real night is different in three ways. The room is dark, so the camera
switches to infrared and the picture loses colour and contrast. The sleeper
is under bedding, so the body is not in the picture at all. The project's
first night had both, and in most frames only the head and an arm could be
seen. No pose software can report the position of a body it cannot see.

Asking the sleeper to keep a light on was tried and abandoned because it
disturbed sleep.

## What can work

- **Labelling by hand.** A person scrubbing through the night's video can
  usually tell the position from the head and the shape under the covers,
  and positions change only a handful of times a night. The app supports
  this.
- **A tilt sensor on the torso.** A small accelerometer on the chest reports
  which way the body faces, through any bedding and in any light. Sleep
  laboratories record body position this way. *(Citation needed.)* The
  project has not yet tried it.
- **The head alone.** The head is usually visible. Head and neck position
  may matter in its own right for breathing, and a camera is the only one of
  these methods that sees it.

## Open questions

Whether a model trained on infrared pictures of covered sleepers could
recover position. Whether the pulse waveform or ring movement carries any
usable signal about turning over.
