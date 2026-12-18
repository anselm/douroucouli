# Architecture

*Drafted by Claude (Fable 5.2) for Anselm Hook, 18 December 2026. Revision 1. Machine-drafted and not yet reviewed by a person.*

*A proposal. The app has the module boundaries described here but not yet
the plug-in interfaces or the profiles. This page says where it should go so
that the next changes head the same way.*

The app has to serve two kinds of use. Someone who wants to know how they
slept should be able to install it, choose their equipment and press one
button. Someone studying a question should be able to add a sensor, swap an
algorithm, change its settings and compare results. The design keeps these
apart by making the first a saved configuration of the second.

## Four kinds of part

**Sources** produce streams during the night. A ring that reports oxygen and
pulse is a source; so are a microphone, a camera, and a tilt sensor on the
chest. A file imported after the night, such as a CPAP machine's card, is a
source too. Each source declares the streams it provides and how to start
and stop it. Adding support for a new device means writing one source.

**Streams** are what a night is made of. Each is one of two shapes: a table
of timestamped values (oxygen, pulse, movement, posture) or a sequence of
media files with their start times (sound, video). Every stream has a name,
a unit and a documented layout, and is stored as a plain file. Nothing else
in the app knows which device a stream came from.

**Analysers** read streams and write new ones. A fall detector reads oxygen
and writes a table of falls. A posture estimator reads video, or a tilt
sensor, and writes a posture stream. A snoring detector would read sound.
Because an analyser's output is itself a stream, analysers can build on one
another, and two analysers that answer the same question can be run side by
side and compared. Each records its name, version and settings beside its
output, so any result can be traced to what produced it.

**Views** show streams: a trace, a table, a video player. A view asks for
streams by name and does not care what produced them.

## Profiles

A profile is a small file that names the sources to use, the analysers to
run and their settings, and the views to show. The app ships with a few,
such as "ring only" and "ring, microphone and camera". Choosing a profile is
the whole of setting up for an ordinary user.

A researcher edits a profile or writes a new one. Profiles are plain text
and can be shared, which makes an analysis repeatable by someone else on
their own nights.

## Two faces of the same app

- **Tonight** is the ordinary face: the chosen profile, a live view of what
  is being captured, Start and Finish, and a summary of each night in plain
  words.
- **Bench** is the research face: every stream in a night, every analyser
  and its settings, the ability to run an analyser again with different
  settings, and comparisons across nights with their uncertainty.

Bench is where new things appear first. Something moves into Tonight when it
has been checked and can be explained in a sentence.

## Rules that keep it extensible

- One module per source and per family of analysers, each depending only on
  the stream definitions.
- Parts that involve no Android code are written without it, so they can be
  tested on any machine and reused elsewhere, including in a desktop tool.
- One module writes night folders. Everything else goes through it.
- An analyser never changes its inputs. Running a different one later is
  always possible because the raw streams are kept.
- Anything shown to an ordinary user states what it measures, not what it
  might mean medically.

## What exists today

The ring's message format, the ring's Bluetooth connection, the night
store, sound capture, the camera stream reader, the video writer, pose
estimation and fall analysis are separate modules. The recording service
and the screens still name these modules directly. The next step is to put
the source and analyser interfaces between them, move the current behaviour
into a default profile, and split the screens into Tonight and Bench.
