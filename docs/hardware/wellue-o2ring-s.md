# Wellue O2Ring S

*Drafted by Claude (Fable 5.2) for Anselm Hook, 18 December 2026. Revision 3. Machine-drafted and not yet reviewed by a person.*

A ring oximeter that records blood oxygen, pulse and movement once a second
and keeps the night in its own memory. The maker's phone app downloads that
record afterwards and shows a live view.

This project is not affiliated with Wellue or Viatom, and the names are
used only to identify the device. The page contains none of the maker's
software. The ring's live readings are sent unencrypted, and what follows
was learned by watching one owner's ring exchange messages with the maker's
app, in order to read that owner's own data.

This page describes how the project's app reads the ring directly over
Bluetooth, worked out by observing one ring with one firmware version
talking to the maker's app. Treat every detail as provisional.

## Connection

The ring advertises under a name beginning `S8-AW` followed by four digits.
It accepts one connection at a time. No pairing or opening exchange was
needed in the project's tests.

- Service `e8fb0001-a14b-98f9-831b-4e2941d01248`
- Write characteristic `e8fb0002-…`, notify characteristic `e8fb0003-…`

## Messages

Both directions use one frame: `a5`, command, the command's bitwise
complement, direction (0 for a request, 1 for a reply), a sequence number, a
two-byte payload length (low byte first), the payload, and a CRC-8 with
polynomial 0x07 over everything before it. A long reply continues across
several notifications without repeating the header.

Command `04` asks for a live reading. The reply's payload:

| Bytes | Meaning | Confidence |
|---|---|---|
| 0 to 3 | Seconds into the current measurement | Good |
| 6 | SpO₂ percent, 255 when there is none | Checked against the maker's app |
| 7 | Perfusion index times ten | Plausible, with unexplained spikes |
| 8 to 9 | Pulse, 65535 when there is none | Checked against the maker's app |
| 11 | Movement | Rises with movement; scale unknown |
| 24 onward | Pulse waveform, about 125 samples a second | Inferred |
| the rest | Unknown | |

The project never sends the command that sets the ring's clock.

## Two things worth knowing

The ring kept its own full record of a night while the project's app was
connected and asking for a reading every second, and the maker's app
downloaded that record afterwards. Its averages for oxygen and pulse agreed with the
project's recording.

A phone that already knows the ring will reconnect to it whenever its
Bluetooth is on, and the ring then stops advertising to anything else.
