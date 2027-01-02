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

test('an indented differing line holds its real spaces, with the dots kept out of its text', () => {
  // Just enough of a document for buildRow: an element's text is that of the nodes in it, as in a browser.
  const element = () => ({
    nodes: [],
    dataset: {},
    setAttribute(name, value) { this[name] = value; },
    append(...nodes) { this.nodes.push(...nodes); },
    prepend(...nodes) { this.nodes.unshift(...nodes); },
    get textContent() { return this.nodes.map((node) => node.textContent).join(''); },
    set textContent(text) { this.nodes = [{textContent: text}]; },
  });
  const marks = script.match(/^const MARKS=.*$/m)[0];
  const buildRow = new Function('document', `${marks}\n${source('buildRow')}\nreturn buildRow;`)({createElement: element});

  const code = buildRow('    int x;', 1, 'chg').nodes.at(-1);
  assert.equal(code.textContent, '    int x;');
  assert.equal(code.nodes[0].dataset.dots, '\u00b7\u00b7\u00b7\u00b7');
  assert.equal(code.nodes[0]['aria-hidden'], 'true');
});
