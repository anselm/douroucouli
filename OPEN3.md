# Open³ evidence ledger

*Drafted by Claude (Fable 5.2) for Anselm Hook, 18 December 2026. Revision 3. Machine-drafted and not yet reviewed by a person.*

[Open³](https://opencubed.org) is a working-draft standard (version 0.1,
19 June 2026, maintained by Into The Blue) that scores a project on twelve
criteria across three axes. Each criterion scores 0, 0.5 or 1, and a
criterion with no linked evidence scores 0. This page is the project's
evidence ledger. The criteria are quoted from the standard. The scores are
the project's own assessment, as the standard is self-certified.

Every score is still 0. The repository was published on 18 December 2026
and nobody has yet gone through the criteria and checked the evidence. The
table records what exists and what each criterion still needs.

## Open source

| | Criterion | Evidence | Score |
|---|---|---|---|
| OS-1 | "All source required to build and run the system is published under an OSI-approved license." | MIT, in LICENSE. | 0 |
| OS-2 | "Builds are reproducible from public sources with documented, public tooling." | The app builds with Gradle, the Android SDK and Java 17, all public; the steps are written down. Not yet checked from a clean machine. | 0 |
| OS-3 | "External contributions are accepted through a documented, public process." | CONTRIBUTING.md, in draft. | 0 |
| OS-4 | "Third-party dependencies are themselves open, or their substitution is documented." | One dependency, Google's MediaPipe (Apache 2.0), confined to one module. Its licence and its model's licence need confirming. | 0 |

## Open data

| | Criterion | Evidence | Score |
|---|---|---|---|
| OD-1 | "Data necessary to reproduce published results is released under an open data license." | No results published. Real recordings are of a person asleep and will not be released as they are. See below. | 0 |
| OD-2 | "Data is machine-readable and accompanied by a documented schema." | Nights are CSV, MP4 and M4A; the layout is documented with the app. | 0 |
| OD-3 | "Provenance, collection method, and known limitations are disclosed." | The pages under docs/measuring state method and limits for each signal. | 0 |
| OD-4 | "Personal or sensitive data is governed by a published handling policy." | DATA.md: nothing personal is committed, and the software keeps recordings on the device. | 0 |

## Open participation

| | Criterion | Evidence | Score |
|---|---|---|---|
| OP-1 | "Decisions affecting stakeholders follow a public, documented process." | GOVERNANCE.md, in draft. | 0 |
| OP-2 | "Affected parties can submit input and receive an on-the-record response." | Public issues, once the repository is public. | 0 |
| OP-3 | "Governance, funding sources, and conflicts of interest are disclosed." | To be stated in GOVERNANCE.md, including any donated computing or model usage. | 0 |
| OP-4 | "Key outputs carry a plain-language summary accessible to non-experts." | The README and the docs are written for a general reader. | 0 |

## The open-data question

The data this project produces is video, sound and physiology of a person in
bed. Publishing it as collected is not acceptable. Three routes could satisfy
the data criteria without that: synthetic nights that exercise the same file
layout; ring and posture data donated with consent, without video or sound;
and published analyses that ship the derived tables they rest on. The founder has decided that
no personal data is committed to the repository, which leaves synthetic
nights and derived tables as the routes open today.
