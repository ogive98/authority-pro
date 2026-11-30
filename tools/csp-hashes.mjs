import { createHash } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { pathToFileURL } from 'node:url';

const INLINE_SCRIPT = /<script(?![^>]*\bsrc=)[^>]*>([\s\S]*?)<\/script>/gi;

export function inlineScriptHashes(html) {
  const hashes = [];
  for (const match of html.matchAll(INLINE_SCRIPT)) {
    hashes.push(`sha256-${createHash('sha256').update(match[1], 'utf8').digest('base64')}`);
  }
  return [...new Set(hashes)];
}

export function documentCsp(html) {
  const script = ["'self'", ...inlineScriptHashes(html).map((hash) => `'${hash}'`)].join(' ');
  return [
    "default-src 'self'",
    `script-src ${script}`,
    "style-src 'self' 'unsafe-inline'",
    "img-src 'self' data:",
    "font-src 'self'",
    "connect-src 'self'",
    "base-uri 'self'",
    "form-action 'self'",
    "frame-ancestors 'none'",
    "object-src 'none'",
  ].join('; ');
}

const invokedDirectly = process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href;

if (invokedDirectly) {
  const file = process.argv[2] ?? 'frontend/dist/frontend/browser/index.html';
  let html;
  try {
    html = readFileSync(file, 'utf8');
  } catch {
    console.error(`Cannot read ${file}; build the frontend first.`);
    process.exitCode = 1;
  }
  if (html) {
    const hashes = inlineScriptHashes(html);
    console.log(`inline scripts: ${hashes.length}`);
    console.log(documentCsp(html));
  }
}
