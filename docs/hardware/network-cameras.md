# Network cameras

*Drafted by Claude (Fable 5.2) for Anselm Hook, 18 December 2026. Revision 1. Machine-drafted and not yet reviewed by a person.*

The app can record any camera that offers an H.264 video stream over RTSP,
the common protocol for network cameras. It has been used with one model, a
TP-Link Tapo C121.

## Setting up a Tapo camera

The stream is off until two things are done in the maker's phone app: the
option for third-party compatibility is switched on, and a camera account
(a user name and password for the stream) is created. In the project's
experience the account could not be created until a longer password was
chosen.

The stream address has the form
`rtsp://USER:PASSWORD@CAMERA-ADDRESS:554/stream1` for full resolution and
`/stream2` for a small picture.

## Keep it on your own network

The address contains a password. The app stores it in its private settings
and never writes it into a night's folder. Do not expose the camera to the
internet.
