#!/usr/bin/env node
// Writes a made-up night in the app's file layout, for tests, examples and pictures.
// No real recording is involved: every value comes from a seeded random number generator.
//
//   node tools/synthetic-night.mjs <folder> [--hours 6] [--seed 1] [--svg chart.svg]
//
// The model is deliberately simple: the sleeper turns every so often, each posture has its
// own oxygen level and its own rate of falls, and the ring reports movement at each turn.
// It is not physiology and nothing should be concluded from its output.
import fs from 'node:fs'
import path from 'node:path'

const args = process.argv.slice(2)
const flag = (name, fallback) => { const i = args.indexOf('--' + name); return i < 0 ? fallback : args[i + 1] }
const out = args[0] && !args[0].startsWith('--') ? args[0] : null
const hours = Number(flag('hours', 6)), seed = Number(flag('seed', 1)), svg = flag('svg', null)
if (!out && !svg) { console.error('usage: synthetic-night.mjs <folder> [--hours 6] [--seed 1] [--svg chart.svg]'); process.exit(1) }

// mulberry32: small, seeded, good enough for pictures.
let state = seed >>> 0
const random = () => { state = (state + 0x6D2B79F5) >>> 0; let t = state; t = Math.imul(t ^ (t >>> 15), t | 1); t ^= t + Math.imul(t ^ (t >>> 7), t | 61); return ((t ^ (t >>> 14)) >>> 0) / 4294967296 }
const between = (a, b) => a + random() * (b - a)

const POSTURES = { back: { level: 95.2, fallsPerHour: 9 }, left: { level: 96.8, fallsPerHour: 1.5 }, right: { level: 96.4, fallsPerHour: 2.5 }, front: { level: 97, fallsPerHour: 1 } }
const start = Date.UTC(2030, 0, 1, 23, 30, 0)            // an obviously made-up date
const seconds = Math.round(hours * 3600)

// Posture spells, each 15 to 80 minutes.
const labels = []
for (let t = 0, last = null; t < seconds;) {
  let body; do { body = Object.keys(POSTURES)[Math.floor(random() * 4)] } while (body === last)
  labels.push({ t, body }); last = body; t += Math.round(between(15, 80) * 60)
}
const postureAt = t => labels.findLast(l => l.t <= t).body

const spo2 = new Float64Array(seconds), pulse = new Float64Array(seconds), motion = new Uint8Array(seconds)
let drift = 0
for (let t = 0; t < seconds; t++) {
  drift = drift * 0.999 + between(-0.02, 0.02)
  spo2[t] = POSTURES[postureAt(t)].level + drift
  pulse[t] = 58 + 14 * Math.exp(-t / 2400) + 2 * Math.sin(t / 700) + between(-1, 1)
}
// Falls: a drop over 15 to 30 seconds, then a faster recovery, with a small rise in pulse after.
let falls = 0
for (let t = 300; t < seconds - 120; t++) {
  if (random() > POSTURES[postureAt(t)].fallsPerHour / 3600) continue
  const depth = between(3, 6.5), down = Math.round(between(15, 30)), up = Math.round(between(8, 15))
  for (let i = 0; i < down + up; i++) {
    const k = i < down ? i / down : 1 - (i - down) / up
    spo2[t + i] -= depth * k; pulse[t + i + 10] += 6 * k
  }
  falls++; t += 90
}
// A turn shows as a few seconds of movement.
for (const l of labels.slice(1)) for (let i = 0; i < Math.round(between(3, 12)); i++) motion[l.t - 4 + i] = Math.round(between(2, 40))

const round = v => Math.max(70, Math.min(100, Math.round(v)))

if (out) {
  fs.mkdirSync(out, { recursive: true })
  const id = 'synthetic-' + seed
  const rows = ['time_ms,ring_seconds,spo2,pulse,perfusion,battery,state,finger,extra']
  for (let t = 0; t < seconds; t++) rows.push([start + t * 1000, t, round(spo2[t]), Math.round(pulse[t]), '1.5', 0, 2, 1, motion[t].toString(16).padStart(2, '0') + '00'.repeat(12)].join(','))
  fs.writeFileSync(path.join(out, 'ring.csv'), rows.join('\n') + '\n')
  fs.writeFileSync(path.join(out, 'labels.csv'), 'time_ms,body\n' + labels.map(l => `${start + l.t * 1000},${l.body}\n`).join(''))
  fs.writeFileSync(path.join(out, 'events.csv'), `time_ms,event\n${start},synthetic night started\n${start + seconds * 1000},finished\n`)
  fs.writeFileSync(path.join(out, 'media.csv'), 'time_ms,file\n')
  fs.writeFileSync(path.join(out, 'run.json'), JSON.stringify({ id, title: 'Synthetic night', device: 'synthetic-night.mjs seed ' + seed, start, end: start + seconds * 1000, readings: seconds, drops: 0, status: 'Ready' }, null, 2) + '\n')
  console.log(`${out}: ${hours} hours, ${labels.length} posture spells, ${falls} falls written (synthetic)`)
}

if (svg) {
  // A chart for documents: oxygen as a line, posture as a strip. Follows the reader's light or dark setting.
  const W = 960, H = 360, top = 22, bottom = 262, lo = 86, hi = 100
  const x = t => (t / seconds * W).toFixed(1), y = v => (bottom - (v - lo) / (hi - lo) * (bottom - top)).toFixed(1)
  let line = ''
  for (let t = 0; t < seconds; t += 5) { let m = 100; for (let i = t; i < Math.min(t + 5, seconds); i++) m = Math.min(m, round(spo2[i])); line += (t ? 'L' : 'M') + x(t) + ' ' + y(m) }
  const colour = { back: 'p1', left: 'p2', right: 'p3', front: 'p4' }
  const strip = labels.map((l, i) => { const end = labels[i + 1]?.t ?? seconds; return `<rect class="${colour[l.body]}" x="${x(l.t)}" y="282" width="${(x(end) - x(l.t)).toFixed(1)}" height="16"/>` + (end - l.t > seconds / 14 ? `<text x="${((+x(l.t) + +x(end)) / 2).toFixed(1)}" y="326" text-anchor="middle">${l.body}</text>` : '') }).join('')
  const ticks = labels.slice(1).map(l => `<rect class="mv" x="${x(l.t)}" y="${top - 14}" width="3" height="12"/>`).join('')
  const grid = [90, 95, 100].map(v => `<line x1="0" x2="${W}" y1="${y(v)}" y2="${y(v)}"/><text x="4" y="${+y(v) + 20}">${v}%</text>`).join('')
  fs.writeFileSync(svg, `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${W} ${H}" role="img" aria-label="Synthetic night: blood oxygen over ${hours} hours with posture underneath">
<style>
text{font:19px ui-monospace,Menlo,Consolas,monospace;fill:#6b7080}line{stroke:#d9d4c8;stroke-width:1}path{fill:none;stroke:#1c2030;stroke-width:2}
.p1{fill:#b5562f}.p2{fill:#3f6fa8}.p3{fill:#4f8a5b}.p4{fill:#a8862a}.mv{fill:#7a5fb0}
@media (prefers-color-scheme:dark){text{fill:#8a90a3}line{stroke:#262d40}path{stroke:#e6e3da}.p1{fill:#d9744a}.p2{fill:#6f9fd8}.p3{fill:#74b583}.p4{fill:#d9b44a}.mv{fill:#a98ee0}}
</style>${grid}${ticks}<path d="${line}"/>${strip}</svg>\n`)
  console.log(`${svg}: chart written (synthetic)`)
}
