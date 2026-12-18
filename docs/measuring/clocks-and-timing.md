# Clocks and timing

*Drafted by Claude (Fable 5.2) for Anselm Hook, 18 December 2026. Revision 1. Machine-drafted and not yet reviewed by a person.*

Lining up oxygen, sound and video means knowing when each reading was taken.
Three different delays are involved, and they differ in size by a factor of
a hundred.

**Clock disagreement.** Each device has its own clock. Recording everything
on one phone removes most of this: the phone stamps each ring reading and
each sound file as it arrives. A phone that sets its time from the network
is accurate to well under a second. One test phone in this project had
automatic time switched off and was 27 hours out, so it is worth checking.

**Delivery delay.** A camera sends its pictures a little after it takes
them, and at the start of a connection it may send a burst of older
pictures. Stamping pictures by arrival time put them about two seconds late
in early tests. Many cameras also report, alongside the video, what their
own clock read at a given point in the stream (the RTCP sender report). The
app saves those reports, which allows every picture to be placed on the
camera's clock.

**Physiological delay.** The finger reports a change in breathing tens of
seconds late. See [blood oxygen](blood-oxygen.md). This is by far the
largest of the three and no clock removes it.
