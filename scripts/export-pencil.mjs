// Exports the Almanaque pencil marks from Video Studio's kit into the app's assets,
// in the line format that ui/almanac/PencilShape.kt reads.
//
// Usage: node scripts/export-pencil.mjs <kit dir> <assets dir>
//   <kit dir>: video-studio/projects/calendario-sorpresas/storyboards/almanaque/_kit
//   <assets dir>: android/app/src/main/assets/pencil
//
// Each shape's options come from the motion specs (x-lapiz, ritual, sorpresa and the
// tab underline in the index). The special day's circle (circle11) is not in the kit's
// SHAPES: sorpresa exported it once, to sorpresa/assets/circle-1.1.json.
import { createRequire } from 'node:module';
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { join, resolve } from 'node:path';

const [kitDir, outDir] = process.argv.slice(2);
if (!kitDir || !outDir) {
  console.error('Usage: node scripts/export-pencil.mjs <kit dir> <assets dir>');
  process.exit(1);
}
const kit = resolve(kitDir);
const require = createRequire(join(kit, 'index.js'));
require(join(kit, 'motion.js'));
require(join(kit, 'pencil.js'));
const { pencil } = globalThis.AK;

const debtClip = { width: 4, seed: 11, clipBox: [6, 8, 88, 32] };
const shapes = {
  // x-lapiz: the X on a day of the grid (Main).
  grid_x: pencil.exportShape('x', { width: 6, seed: 4 }),
  // x-lapiz: the three X of the debt card (Cal-Deuda), one shared clip.
  debt_x1: pencil.exportShape('debtX1', debtClip),
  debt_x2: pencil.exportShape('debtX2', debtClip),
  debt_x3: pencil.exportShape('debtX3', debtClip),
  // x-lapiz: the X in an account box (Cuenta-Monto).
  box_x: pencil.exportShape('x', { width: 12, seed: 13 }),
  // ritual: today's circle in the grid.
  circle: pencil.exportShape('circle', { width: 3.6, seed: 4 }),
  // sorpresa: the special day's circle on the pad (Abrir-Aviso).
  circle11: JSON.parse(readFileSync(join(kit, '..', 'sorpresa', 'assets', 'circle-1.1.json'), 'utf8')),
  // index: the underline of the active tab.
  underline: pencil.exportShape('underline', { width: 3.2, seed: 4 }),
};

const points = (line) => line.map(([x, y]) => `${x},${y}`).join(' ');

mkdirSync(outDir, { recursive: true });
for (const [name, shape] of Object.entries(shapes)) {
  const lines = [
    `# ${shape.name ?? name}, seed ${shape.seed}, width ${shape.width}: exported by scripts/export-pencil.mjs`,
    `viewBox ${shape.viewBox}`,
    `clip ${shape.clipRect.join(' ')}`,
    `width ${shape.coreWidth} ${shape.graphiteWidth} ${shape.graphiteOpacity}`,
  ];
  for (const stroke of shape.strokes) {
    lines.push(`stroke ${stroke.length}`, `main ${points(stroke.main)}`);
    for (const edge of stroke.graphite) lines.push(`graphite ${points(edge)}`);
  }
  writeFileSync(join(outDir, `${name}.txt`), lines.join('\n') + '\n');
  console.log(name, shape.strokes.length, 'strokes');
}
