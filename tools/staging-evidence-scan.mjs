import assert from 'node:assert/strict';
import {
  closeSync,
  fstatSync,
  lstatSync,
  openSync,
  readdirSync,
  readSync,
} from 'node:fs';
import { isAbsolute, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const MAX_SECRET_BYTES = 4096;
const CHUNK_BYTES = 64 * 1024;

function refuse(code) {
  throw new Error(code);
}

export function parseArguments(args) {
  assert.ok(Array.isArray(args), 'STAGING_SCAN_ARGUMENTS_INVALID');
  let secretFile;
  const targets = [];
  for (let index = 0; index < args.length; index++) {
    const token = args[index];
    if (token === '--secret-file') {
      assert.equal(secretFile, undefined, 'STAGING_SCAN_ARGUMENTS_INVALID');
      assert.ok(index + 1 < args.length, 'STAGING_SCAN_ARGUMENTS_INVALID');
      secretFile = args[++index];
    } else if (token === '--target') {
      assert.ok(index + 1 < args.length, 'STAGING_SCAN_ARGUMENTS_INVALID');
      targets.push(args[++index]);
    } else {
      refuse('STAGING_SCAN_ARGUMENTS_INVALID');
    }
  }
  assert.ok(secretFile !== undefined && targets.length > 0, 'STAGING_SCAN_ARGUMENTS_INVALID');
  return { secretFile, targets };
}

export function readSecretFile(file) {
  if (typeof file !== 'string' || file.trim() === '' || !isAbsolute(file)) {
    refuse('STAGING_SCAN_SECRET_FILE_INVALID');
  }
  let stats;
  try {
    stats = lstatSync(file);
  } catch {
    refuse('STAGING_SCAN_SECRET_FILE_INVALID');
  }
  if (stats.isSymbolicLink() || !stats.isFile() || stats.size <= 0 || stats.size > MAX_SECRET_BYTES) {
    refuse('STAGING_SCAN_SECRET_FILE_INVALID');
  }
  let descriptor;
  let buffer;
  try {
    descriptor = openSync(file, 'r');
    const opened = fstatSync(descriptor);
    if (!opened.isFile() || opened.size <= 0 || opened.size > MAX_SECRET_BYTES) {
      refuse('STAGING_SCAN_SECRET_FILE_INVALID');
    }
    buffer = Buffer.alloc(stats.size);
    let length = 0;
    while (length < buffer.length) {
      const read = readSync(descriptor, buffer, length, buffer.length - length, length);
      if (read <= 0) break;
      length += read;
    }
    buffer = buffer.subarray(0, length);
  } catch (error) {
    if (error && error.message === 'STAGING_SCAN_SECRET_FILE_INVALID') throw error;
    refuse('STAGING_SCAN_SECRET_FILE_INVALID');
  } finally {
    if (descriptor !== undefined) closeSync(descriptor);
  }
  let length = buffer.length;
  if (length === 0) refuse('STAGING_SCAN_SECRET_FILE_INVALID');
  if (buffer[length - 1] === 0x0a) {
    length--;
    if (length > 0 && buffer[length - 1] === 0x0d) length--;
  }
  if (length === 0) refuse('STAGING_SCAN_SECRET_FILE_INVALID');
  for (let index = 0; index < length; index++) {
    if (buffer[index] === 0x00 || buffer[index] === 0x0d || buffer[index] === 0x0a) {
      refuse('STAGING_SCAN_SECRET_FILE_INVALID');
    }
  }
  const secret = buffer.subarray(0, length);
  try {
    new TextDecoder('utf-8', { fatal: true }).decode(secret);
  } catch {
    refuse('STAGING_SCAN_SECRET_FILE_INVALID');
  }
  return Buffer.from(secret);
}

function fileContains(file, secret) {
  let descriptor;
  try {
    descriptor = openSync(file, 'r');
    const stats = fstatSync(descriptor);
    if (!stats.isFile()) refuse('STAGING_SCAN_FAILED');
    if (stats.size < secret.length) return false;
    const buffer = Buffer.alloc(CHUNK_BYTES + secret.length - 1);
    let carry = 0;
    let position = 0;
    while (position < stats.size) {
      const read = readSync(descriptor, buffer, carry, CHUNK_BYTES, position);
      if (read <= 0) break;
      const available = carry + read;
      if (buffer.subarray(0, available).indexOf(secret) !== -1) return true;
      const keep = Math.min(secret.length - 1, available);
      buffer.copy(buffer, 0, available - keep, available);
      carry = keep;
      position += read;
    }
    return false;
  } catch (error) {
    if (error && error.message === 'STAGING_SCAN_FAILED') throw error;
    refuse('STAGING_SCAN_FAILED');
  } finally {
    if (descriptor !== undefined) closeSync(descriptor);
  }
}

function scanFile(file, secret, counters) {
  counters.scanned++;
  if (fileContains(file, secret)) counters.findings++;
}

function scanDirectory(directory, secret, counters) {
  let entries;
  try {
    entries = readdirSync(directory, { withFileTypes: true });
  } catch {
    refuse('STAGING_SCAN_FAILED');
  }
  for (const entry of entries) {
    const child = join(directory, entry.name);
    let stats;
    try {
      stats = lstatSync(child);
    } catch {
      refuse('STAGING_SCAN_FAILED');
    }
    if (stats.isSymbolicLink()) {
      counters.skipped++;
    } else if (stats.isDirectory()) {
      scanDirectory(child, secret, counters);
    } else if (stats.isFile()) {
      scanFile(child, secret, counters);
    } else {
      counters.skipped++;
    }
  }
}

export function scanTargets(targets, secret) {
  assert.ok(Array.isArray(targets) && targets.length > 0, 'STAGING_SCAN_ARGUMENTS_INVALID');
  assert.ok(Buffer.isBuffer(secret) && secret.length > 0, 'STAGING_SCAN_SECRET_FILE_INVALID');
  const counters = { scanned: 0, skipped: 0, findings: 0 };
  for (const target of targets) {
    if (typeof target !== 'string' || target.trim() === '') refuse('STAGING_SCAN_TARGET_INVALID');
    let stats;
    try {
      stats = lstatSync(target);
    } catch {
      refuse('STAGING_SCAN_TARGET_INVALID');
    }
    if (stats.isSymbolicLink()) {
      refuse('STAGING_SCAN_TARGET_INVALID');
    } else if (stats.isDirectory()) {
      scanDirectory(target, secret, counters);
    } else if (stats.isFile()) {
      scanFile(target, secret, counters);
    } else {
      refuse('STAGING_SCAN_TARGET_INVALID');
    }
  }
  return {
    result: counters.findings > 0 ? 'FOUND' : 'NOT_FOUND',
    scanned: counters.scanned,
    skipped: counters.skipped,
  };
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  try {
    const { secretFile, targets } = parseArguments(process.argv.slice(2));
    const secret = readSecretFile(secretFile);
    const scan = scanTargets(targets, secret);
    console.log(
      `STAGING_SECRET_SCAN RESULT=${scan.result} scanned_files=${scan.scanned} skipped_files=${scan.skipped}`);
    process.exitCode = scan.result === 'FOUND' ? 1 : 0;
  } catch (error) {
    const code = error && typeof error.message === 'string' && /^STAGING_SCAN_[A-Z_]+$/.test(error.message)
      ? error.message
      : 'STAGING_SCAN_FAILED';
    console.error(`STAGING_SECRET_SCAN_REFUSED ${code}`);
    process.exitCode = 2;
  }
}
