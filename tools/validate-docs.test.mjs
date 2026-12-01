import test from 'node:test';
import assert from 'node:assert/strict';
import { resolve } from 'node:path';
import { root, readJson, manifestErrors, markdownAnchors, linkErrors, counterErrors, backendCountErrors, toolingCountErrors, ciAnchorErrors } from './validate-docs.mjs';

const valid = () => readJson('MODULE-MANIFEST-TEMPLATE.json');

test('valid foundation manifest is accepted', () => assert.deepEqual(manifestErrors(valid()), []));
test('invalid fixture fails for missing id and malformed version', () => {
  const errors = manifestErrors(readJson('MODULE-MANIFEST-INVALID.json'));
  assert.equal(errors.length, 2);
  assert.ok(errors.some((error) => error.includes("required property 'id'")));
  assert.ok(errors.some((error) => error.startsWith('/version:')));
});

const mutations = [
  ['missing required id', (m) => { delete m.id; }],
  ['unknown root property', (m) => { m.privileged = true; }],
  ['unsupported execution', (m) => { m.execution = 'remote-script'; }],
  ['unsupported module kind', (m) => { m.kind = 'business-module'; }],
  ['untrusted publisher declaration', (m) => { m.trust = 'third-party'; }],
  ['malformed version', (m) => { m.version = 'latest'; }],
  ['oversized id', (m) => { m.id = 'a'.repeat(65); }],
  ['duplicate dependency ids', (m) => { m.dependencies = [{ id: 'other', version: '1.0.0' }, { id: 'other', version: '2.0.0' }]; }],
  ['self dependency', (m) => { m.dependencies = [{ id: m.id, version: m.version }]; }],
  ['undeclared UI permission', (m) => { m.ui.contributions = [{ id: 'runtime.test', kind: 'navigation', routeKey: 'runtime.test', permission: 'runtime.unknown' }]; }],
  ['unknown nested property', (m) => { m.dataOwnership.secret = true; }],
  ['too many dependencies', (m) => { m.dependencies = Array.from({ length: 33 }, (_, n) => ({ id: `other-${n}`, version: '1.0.0' })); }],
];
for (const [name, mutate] of mutations) {
  test(`rejects ${name}`, () => {
    const manifest = valid();
    mutate(manifest);
    assert.ok(manifestErrors(manifest).length > 0);
  });
}

test('heading anchors support punctuation, unicode and duplicate headings', () => {
  assert.deepEqual([...markdownAnchors('# Hello, World!\n## Été\n## Hello, World!')], ['hello-world', 'été', 'hello-world-1']);
});
test('headings inside code fences are not anchors', () => {
  assert.deepEqual([...markdownAnchors('```text\n# Example\n```\n# Real')], ['real']);
});
test('broken relative links are rejected without visiting external URLs', () => {
  assert.equal(linkErrors(resolve(root, 'README.md'), '[missing](missing-document.md)').length, 1);
  assert.deepEqual(linkErrors(resolve(root, 'README.md'), '[external](https://json-schema.org/)'), []);
});
test('valid local links and anchors pass', () => {
  assert.deepEqual(linkErrors(resolve(root, 'README.md'), '[docs](docs/README.md)\n[title](README.md#authority-pro)'), []);
});
test('matching documentation counters pass', () => {
  assert.deepEqual(counterErrors('0 errors: 7 documents, 9 links, 2 diagrams', { documents: 7, links: 9, diagrams: 2 }), []);
});
test('stale documentation counters are rejected with actual totals', () => {
  const errors = counterErrors('0 errors: 6 documents, 9 links, 2 diagrams', { documents: 7, links: 9, diagrams: 2 });
  assert.equal(errors.length, 1);
  assert.ok(errors[0].includes('actual 7 documents, 9 links, 2 diagrams'));
});
test('documents without counters are rejected', () => {
  assert.deepEqual(counterErrors('No counters here', { documents: 7, links: 9, diagrams: 2 }), ['Missing documentation counters']);
});
test('agreeing backend test counts pass across files', () => {
  assert.deepEqual(backendCountErrors([
    ['README.md', '182 unit/architecture/contract tests and 7 packaged integration tests'],
    ['CURRENT-STATE.md', '182 unit/architecture/contract tests plus 7 packaged\n  integration tests'],
  ]), []);
});
test('diverging backend test counts are rejected with both claims', () => {
  const errors = backendCountErrors([
    ['README.md', '182 unit/architecture/contract tests and 7 packaged integration tests'],
    ['CURRENT-STATE.md', '181 unit/architecture/contract tests plus 7 packaged integration tests'],
  ]);
  assert.equal(errors.length, 1);
  assert.ok(errors[0].includes('README.md 182 unit/7 packaged'));
  assert.ok(errors[0].includes('CURRENT-STATE.md 181 unit/7 packaged'));
});
test('inconsistent counts inside one document are rejected', () => {
  const errors = backendCountErrors([
    ['README.md', '182 unit/architecture/contract tests and 7 packaged integration tests, again 182 unit/architecture/contract tests and 8 packaged integration tests'],
    ['CURRENT-STATE.md', '182 unit/architecture/contract tests plus 7 packaged integration tests'],
  ]);
  assert.ok(errors.some((error) => error.includes('inconsistent packaged integration counts')));
});
test('missing backend test counts are rejected', () => {
  const errors = backendCountErrors([
    ['README.md', 'No backend claims'],
    ['CURRENT-STATE.md', '182 unit/architecture/contract tests plus 7 packaged integration tests'],
  ]);
  assert.ok(errors.some((error) => error.includes('README.md: missing backend unit test count')));
  assert.ok(errors.some((error) => error.includes('README.md: missing packaged integration count')));
});
test('agreeing tooling test counts pass across files', () => {
  assert.deepEqual(toolingCountErrors([
    ['CURRENT-STATE.md', '0 errors: 79 documents, 987 links, 12 diagrams, plus 102 tool tests.'],
    ['IMPLEMENTATION-EVIDENCE-MATRIX.md', '`validate-docs`, 102/102 tool tests, 0 errors\n| Documentation tooling | 102 passing | `npm test` |'],
  ]), []);
});
test('diverging tooling test counts are rejected with both claims', () => {
  const errors = toolingCountErrors([
    ['CURRENT-STATE.md', 'plus 102 tool tests'],
    ['IMPLEMENTATION-EVIDENCE-MATRIX.md', '`validate-docs`, 95/95 tool tests'],
  ]);
  assert.equal(errors.length, 1);
  assert.ok(errors[0].includes('CURRENT-STATE.md 102'));
  assert.ok(errors[0].includes('IMPLEMENTATION-EVIDENCE-MATRIX.md 95/95'));
});
test('inconsistent tooling counts inside one document are rejected', () => {
  const errors = toolingCountErrors([
    ['CURRENT-STATE.md', 'plus 102 tool tests and again 95 tool tests'],
    ['IMPLEMENTATION-EVIDENCE-MATRIX.md', '102/102 tool tests'],
  ]);
  assert.ok(errors.some((error) => error.includes('inconsistent tooling test counts')));
});
test('missing tooling test count is rejected', () => {
  const errors = toolingCountErrors([
    ['CURRENT-STATE.md', 'No tooling claims'],
    ['IMPLEMENTATION-EVIDENCE-MATRIX.md', '102/102 tool tests'],
  ]);
  assert.ok(errors.some((error) => error.includes('CURRENT-STATE.md: missing tooling test count')));
});
test('agreeing CI anchors pass against the declared qualified snapshot', () => {
  assert.deepEqual(ciAnchorErrors([
    ['CURRENT-STATE.md', 'the snapshot is qualified at `58dac9b`\n- All five jobs are green at `58dac9b`\n| x | all green at `58dac9b` |'],
    ['IMPLEMENTATION-EVIDENCE-MATRIX.md', '| CI | all five green remotely | run 46584192039 at `58dac9b` |'],
  ]), []);
});
test('diverging CI anchors are rejected with both revisions', () => {
  const errors = ciAnchorErrors([
    ['CURRENT-STATE.md', 'the snapshot is qualified at `58dac9b`\n- All five jobs are green at `a25c42a`'],
    ['IMPLEMENTATION-EVIDENCE-MATRIX.md', '| CI | all five green remotely | `58dac9b` |'],
  ]);
  assert.equal(errors.length, 1);
  assert.ok(errors[0].includes('CI anchor a25c42a disagrees with qualified status revision 58dac9b'));
});
test('missing qualified status revision is rejected', () => {
  const errors = ciAnchorErrors([
    ['CURRENT-STATE.md', 'All five jobs are green at `58dac9b`'],
  ]);
  assert.ok(errors.some((error) => error.includes('missing qualified status revision')));
});
