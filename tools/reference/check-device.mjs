import ts from 'typescript';
import { readFileSync, writeFileSync } from 'node:fs';
const source = readFileSync(new URL('../../docs/reference/logic.ts', import.meta.url), 'utf8');
const js = ts.transpileModule(source, { compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.ES2022 } }).outputText;
const upstream = await import(`data:text/javascript;base64,${Buffer.from(js).toString('base64')}`);
const filename = process.argv[2];
const result = JSON.parse(readFileSync(filename, 'utf8'));
const before = result.before.game;
const after = result.after.game;
let seed = before.rngState;
const random = () => { seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0; return seed / 4294967296; };
const state = { ...before, board: [...before.board], size: 5, settings: upstream.SETTINGS[before.difficulty.toLowerCase()] };
let valid = 0;
for (let n = 0; n < result.gestures; n++) {
  if (upstream.playTurn(state, ['left', 'down', 'right', 'up'][n % 4], random)) valid++;
}
const mismatches = [];
for (const key of ['board', 'score', 'highest', 'untilStone', 'stonesBroken', 'over']) {
  if (JSON.stringify(state[key]) !== JSON.stringify(after[key])) mismatches.push(key);
}
if (seed !== after.rngState) mismatches.push('rngState');
if (before.turns + valid !== after.turns) mismatches.push('turns');
result.upstreamCheck = { pass: mismatches.length === 0, validMoves: valid, mismatches };
writeFileSync(filename, JSON.stringify(result, null, 2) + '\n');
console.log(JSON.stringify(result.upstreamCheck));
if (mismatches.length) process.exitCode = 1;
