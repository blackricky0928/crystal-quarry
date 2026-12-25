// Transpile the unmodified upstream logic, then generate cross-language golden cases.
import ts from 'typescript';
import { readFileSync, writeFileSync, mkdirSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
const root = new URL('../../', import.meta.url);
const source = readFileSync(new URL('docs/reference/logic.ts', root), 'utf8');
const js = ts.transpileModule(source, { compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.ES2022 } }).outputText;
const upstream = await import(`data:text/javascript;base64,${Buffer.from(js).toString('base64')}`);
let seed = 982451653;
const random = () => { seed = (Math.imul(seed, 1664525) + 1013904223) >>> 0; return seed / 4294967296; };
const rows = [];
for (let n = 0; n < 300; n++) {
  const size = n % 2 ? 5 : 4;
  const board = Array.from({ length: size * size }, () => Math.floor(random() * 9) - 2);
  for (const direction of ['left', 'right', 'up', 'down']) {
    const result = upstream.slide(board, size, direction);
    rows.push([size, direction, board, result.board, result.gained, result.moved ? 1 : 0,
      result.fused, result.cracked, result.broken].join('|'));
  }
}
const destination = new URL('app/src/test/resources/', root);
mkdirSync(destination, { recursive: true });
writeFileSync(new URL('upstream-slides.tsv', destination), rows.join('\n') + '\n');
console.log(`Generated ${rows.length} upstream slide fixtures.`);
const turns = [];
for (let n = 0; n < 400; n++) {
  const difficulty = ['easy', 'normal', 'hard'][n % 3];
  const board = Array.from({ length: 25 }, () => Math.floor(random() * 8) - 2);
  const until = 1 + n % upstream.SETTINGS[difficulty].every;
  const direction = ['left', 'right', 'up', 'down'][n % 4];
  const state = { size: 5, settings: upstream.SETTINGS[difficulty], board: [...board],
    score: 123, highest: Math.max(1, ...board), untilStone: until, stonesBroken: 2, over: false };
  const result = upstream.playTurn(state, direction, () => .28);
  turns.push([difficulty, direction, until, board, result ? state.board : 'null',
    state.score, state.highest, state.untilStone, state.stonesBroken, state.over ? 1 : 0,
    result?.spawned ?? -1, result?.stone ?? -1].join('|'));
}
writeFileSync(new URL('upstream-turns.tsv', destination), turns.join('\n') + '\n');
console.log(`Generated ${turns.length} upstream full-turn fixtures.`);
