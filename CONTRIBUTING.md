# Contributing

*Drafted by Claude (Fable 5.2) for Anselm Hook, 18 December 2026. Revision 2. Machine-drafted and not yet reviewed by a person.*

Two kinds of contribution are welcome, and neither needs permission first.

**Documents.** The pages under docs/ are short markdown files. Correct an
error, add a source, or write a page on something missing. A claim about
health or physiology needs a citation a reader can follow. A page may say
that something is unknown.

**Code.** The Android app is a set of small modules, each with one job and a
narrow interface: the ring's message format, the Bluetooth connection, the
night's files, sound, the camera stream, pose, analysis. A new ring or camera
belongs in a new module behind the same interface. Modules without Android
in them have tests that run on any machine, and a change to one should come
with a test.

## Ground rules

- No recording of a real person goes into the repository, in any form,
  yours included. Read [DATA.md](DATA.md) before your first contribution;
  it lists what that covers and what to use instead.
- The project describes measurements. Wording that diagnoses, scores a
  disorder or promises a health outcome will be sent back.
- Say what you checked and what you did not.

## Process

Open an issue to discuss anything large. Send changes as pull requests.
Every request gets a reply on the record, including the ones declined.

Code and documents are under the [MIT licence](LICENSE). By contributing you
agree that your contribution is released under it.

For how the code is meant to grow, see [ARCHITECTURE.md](ARCHITECTURE.md).
