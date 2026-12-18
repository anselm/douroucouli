# Personal data

*Drafted by Claude (Fable 5.2) for Anselm Hook, 18 December 2026. Revision 2. Machine-drafted and not yet reviewed by a person.*

This project records people asleep. The recordings are among the most
private data a person has, and the project is built so that they stay with
that person.

## What the software does with data

- Every recording is written to the device that made it and nowhere else.
  The app has no account, no server and no analytics, and sends nothing over
  the internet.
- A camera's address and password are kept in the app's private settings and
  are never written into a recording.
- Copying a night off the device is something the owner does deliberately.

## What does not go in this repository

No recording of a real person, in any form:

- no video, frames, screenshots or thumbnails showing a person or a bedroom;
- no sound;
- no oximeter, pulse, movement or posture data from a real night, including
  your own and including data you consider harmless;
- no device serial numbers, network addresses, passwords or stream
  addresses;
- no screenshots from other apps that show a person's readings.

This applies to code, documents, tests, issues, pull requests and
discussion. Once something is pushed to a public repository it should be
treated as permanent, even if it is later removed.

## What to use instead

- **Synthetic data** for tests and examples. `node tools/synthetic-night.mjs`
  writes a made-up night in the app's own file layout.
- **Descriptions** in place of pictures: "the sleeper is under a duvet and
  only the head is visible" tells a reader what they need.
- **Summary figures you choose to state**, such as "a dozen falls in six
  hours", where a finding needs a number.

## The one exception

The tests for the ring's message format contain two messages captured from
the founder's own ring, a fraction of a second each, because decoding has to
be checked against what a real device sends. A fixture of that kind for a
new device is acceptable from its owner. Nothing longer is.

## If personal data is committed by mistake

Tell a maintainer privately and do not draw attention to it in public. The
maintainers will remove it and rewrite history where that is possible. A
password or stream address that has been pushed must be changed, since
removal cannot be relied on.

## Sharing data for research

The project does not collect data from anyone. If it ever accepts donated
data, that will need its own written policy first, covering consent,
what is and is not accepted, and where it is held.
