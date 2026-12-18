#!/usr/bin/env node
// Download the pose model the Android app's pose module needs into models/.
// Models are large binaries and stay out of git; run `node tools/fetch-models.mjs` once per machine.
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const dir = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', 'models')
const MODELS = {
  'pose_landmarker_full.task':
    'https://storage.googleapis.com/mediapipe-models/pose_landmarker/pose_landmarker_full/float16/latest/pose_landmarker_full.task',
}

fs.mkdirSync(dir, { recursive: true })
for (const [name, url] of Object.entries(MODELS)) {
  const file = path.join(dir, name)
  if (fs.existsSync(file)) { console.log('have', name); continue }
  const res = await fetch(url)
  if (!res.ok) throw new Error(`${name}: HTTP ${res.status}`)
  fs.writeFileSync(file, Buffer.from(await res.arrayBuffer()))
  console.log('fetched', name, fs.statSync(file).size, 'bytes')
}
