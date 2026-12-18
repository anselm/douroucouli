# douroucouli

Project-specific orientation for an AI agent working in this repository.

## What this is

Douroucouli is a public, open project for measuring your own sleep at home:
an Android app that records a night (finger oximeter ring, microphone,
network camera) and reviews it, plus documents on what such measurements can
and cannot show. Sleep apnoea is the first area of focus. The site and pitch
deck are at https://douroucouli.exe.xyz.

## Where things are

- Repo: `anselm/douroucouli` (public).
- `android/` the app; `docs/` the documents; `tools/` small scripts;
  `site/` the site, plain HTML with no build; `deploy/` scripts for the site.
- Devlog: `devlog/` (dated entries; read the tail first).
- Deploy: `deploy/deploy.sh` copies `site/` to the exe.dev VM `douroucouli`.
  A push does not deploy.

## Rules that matter here

- This repository is public. No recording of a real person goes in, in any
  form: read `DATA.md`. Use `node tools/synthetic-night.mjs` for data.
- The project describes measurements. No wording that claims snore
  detection, apnoea scoring or diagnosis unless the code does it and the
  founder has decided to say so.
- Every document carries who drafted it, the date and a revision number, and
  says whether a person has reviewed it.
- Claims about health or physiology need a citation that was actually read.
- The private working repository the app came from is not public. Do not
  copy anything from it without checking it against `DATA.md`.
