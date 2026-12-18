# Video

*Drafted by Claude (Fable 5.2) for Anselm Hook, 18 December 2026. Revision 1. Machine-drafted and not yet reviewed by a person.*

A camera over the bed gives a record a person can look at: when the sleeper
turned, where the head was, whether they were awake. It is the most
intrusive thing the project records, and it never leaves the phone.

## What the app does

It reads the video stream from a network camera and stores it exactly as the
camera encoded it, without decoding and re-encoding, which costs the phone
almost nothing. A dark, still bedroom compresses well: the first night's
five and a half hours at 2560 by 1440 came to under half a gigabyte.

## Practical findings

- Mount the camera firmly. On the first night it shifted, and the bed ended
  up in the left 40 percent of the picture.
- In a dark room the picture is infrared. See [body position](body-position.md)
  for what that means for automatic analysis.
- A video file being written cannot be opened until it is closed, so a crash
  loses the file in progress. The app keeps files to five minutes for that
  reason.
