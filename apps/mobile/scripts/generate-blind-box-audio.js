const fs = require('fs');
const path = require('path');

const sampleRate = 22050;
const out = path.join(__dirname, '..', 'assets', 'audio');
fs.mkdirSync(out, { recursive: true });

function wav(name, seconds, notes, volume = 0.2) {
  const count = Math.floor(sampleRate * seconds);
  const bytes = Buffer.alloc(44 + count * 2);
  bytes.write('RIFF', 0); bytes.writeUInt32LE(36 + count * 2, 4); bytes.write('WAVEfmt ', 8);
  bytes.writeUInt32LE(16, 16); bytes.writeUInt16LE(1, 20); bytes.writeUInt16LE(1, 22);
  bytes.writeUInt32LE(sampleRate, 24); bytes.writeUInt32LE(sampleRate * 2, 28); bytes.writeUInt16LE(2, 32); bytes.writeUInt16LE(16, 34);
  bytes.write('data', 36); bytes.writeUInt32LE(count * 2, 40);
  for (let index = 0; index < count; index += 1) {
    const time = index / sampleRate;
    const note = notes[Math.floor(time * 2) % notes.length];
    const envelope = Math.min(1, time * 35, (seconds - time) * 24);
    const value = Math.sin(2 * Math.PI * note * time) * volume * envelope + Math.sin(2 * Math.PI * note * 1.5 * time) * volume * 0.18 * envelope;
    bytes.writeInt16LE(Math.max(-1, Math.min(1, value)) * 32767, 44 + index * 2);
  }
  fs.writeFileSync(path.join(out, name), bytes);
}

wav('bgm-lobby.wav', 4, [261.63, 329.63, 392, 329.63], 0.17);
wav('bgm-work.wav', 4, [220, 261.63, 246.94, 293.66], 0.15);
wav('bgm-success.wav', 3, [392, 493.88, 587.33, 783.99], 0.2);
wav('bgm-fail.wav', 3, [311.13, 277.18, 233.08, 196], 0.18);
wav('sfx-pop.wav', 0.16, [880], 0.45);
wav('sfx-shake.wav', 0.55, [110, 123.47, 98], 0.28);
wav('sfx-boom.wav', 0.5, [73.42, 65.41], 0.42);
