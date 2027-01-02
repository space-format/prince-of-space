import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import test from 'node:test';

const script = readFileSync(new URL('generate-compare.py', import.meta.url), 'utf8');
// The diff functions live in the page's inline script, so lift them out by name.
const source = (name) => script.match(new RegExp(`^function ${name}\\(.*?^}`, 'ms'))[0];
const {diff, pair} = new Function(`${source('diff')}\n${source('pair')}\nreturn {diff, pair};`)();

const classes = (left, right) => pair(left, right, diff(left, right)).map((row) => row.cls);

test('a blank line on one side is marked by the side it is on', () => {
  assert.deepEqual(classes([''], []), ['del']);
  assert.deepEqual(classes([], ['']), ['ins']);
});
