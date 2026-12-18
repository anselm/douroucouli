# Douroucouli

*Drafted by Claude (Fable 5.2) for Anselm Hook, 18 December 2026. Revision 5. Machine-drafted and not yet reviewed by a person.*

*A douroucouli (doo-roo-KOO-lee) is an owl monkey, the only monkey that is
active at night.*

![A synthetic night](site/synthetic-night.svg)

*A made-up night from the project's generator. No real recording appears in
this repository.*

Site and pitch deck: <https://douroucouli.exe.xyz>

An open project for measuring your own sleep at home, over many ordinary
nights, with equipment that costs little: a finger oximeter ring, a phone,
and optionally a camera. It has two parts. One is an Android app that records
a night and lets you review it. The other is a set of plain documents on what
can be measured during sleep, how well, and what the measurements can and
cannot tell you.

## Why

A sleep clinic can measure a great deal, but for one or two nights, often in
an unfamiliar bed. Consumer trackers run every night but report a score and
keep the underlying signal to themselves. Between the two there is room for
something a person can run for weeks, that keeps every raw reading in files
they own, and that is open about how each number is produced.

The project began with one question from one person: does the position I
sleep in change how often my blood oxygen falls? Sleep medicine has long
known that position matters for many people with obstructive sleep apnoea.
What an individual usually lacks is their own answer, from their own bed,
with enough nights behind it to trust.

## What it does today

The app records a night on an Android phone:

- blood oxygen, pulse and movement once a second from a Wellue O2Ring S,
  read directly over Bluetooth;
- sound from the phone's microphone;
- video from a network camera, stored as the camera encoded it.

Everything is stamped by one clock and written as plain files (CSV, MP4,
M4A) in a folder per night. A review screen shows the oxygen trace, marks
each fall, plays the video and sound from any moment, takes posture labels
entered by hand, and counts falls per hour in each posture.

## What it does not do

It does not diagnose anything. It counts falls in blood oxygen. It does not
measure airflow, so it cannot tell an apnoea from any other cause of a fall,
and it does not replace a sleep study. See
[what this can claim](docs/method/what-this-can-claim.md).

It has been run by one person, on one phone, with one ring and one camera,
for one full night. Automatic posture from video does not work for a sleeper
under bedding in a dark room; [body position](docs/measuring/body-position.md)
explains why and what the alternatives are.

## Layout

- `android/` the app, in small modules. See [android/README.md](android/README.md).
- `docs/` the documents.
- `tools/` a synthetic night generator, the pose model fetcher, and two
  scripts used to work out the ring's messages from a Bluetooth log.
- `site/` the public site and pitch deck, plain HTML.
- `devlog/` dated notes on decisions.

## The documents

[docs/](docs/README.md) is meant to grow into a shared reference on
night-time monitoring in general, not sleep apnoea alone. Each page is a
short markdown file that anyone can correct or extend.

## Openness

The project aims to meet the [Open³](https://opencubed.org) standard: open
source, open data and open participation. [OPEN3.md](OPEN3.md) lists each of
its twelve criteria with the evidence so far and what is still missing.

## Taking part

See [CONTRIBUTING.md](CONTRIBUTING.md), [ARCHITECTURE.md](ARCHITECTURE.md)
and [GOVERNANCE.md](GOVERNANCE.md). No recording of a real person belongs in
this repository: see [DATA.md](DATA.md).

## Licence

[MIT](LICENSE).
