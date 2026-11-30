import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import test from 'node:test';

import { documentCsp, inlineScriptHashes } from './csp-hashes.mjs';

test('hashes the inline script body with sha256', () => {
  const body = 'document.documentElement.dataset.ready="1"';
  const html = `<html><body><script>${body}</script></body></html>`;
  const expected = `sha256-${createHash('sha256').update(body, 'utf8').digest('base64')}`;
  assert.deepEqual(inlineScriptHashes(html), [expected]);
});

test('ignores external scripts and deduplicates identical inline scripts', () => {
  const html = [
    '<script src="main-123.js" type="module"></script>',
    '<script>const a = 1;</script>',
    '<script>const a = 1;</script>',
    '<script>const b = 2;</script>',
  ].join('');
  assert.equal(inlineScriptHashes(html).length, 2);
});

test('emits a document policy with a strict script source and inline styles', () => {
  const csp = documentCsp('<script>const a = 1;</script>');
  assert.match(csp, /^default-src 'self'; /);
  assert.match(csp, /script-src 'self' 'sha256-[A-Za-z0-9+/=]+'/);
  assert.match(csp, /style-src 'self' 'unsafe-inline'/);
  assert.match(csp, /frame-ancestors 'none'/);
  assert.match(csp, /object-src 'none'/);
  assert.doesNotMatch(csp, /script-src [^;]*unsafe-inline/);
});

test('an external-only document keeps script-src self', () => {
  const csp = documentCsp('<script src="main.js" type="module"></script>');
  assert.match(csp, /script-src 'self';/);
  assert.doesNotMatch(csp, /script-src [^;]*sha256-/);
});
