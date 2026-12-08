import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { EventEmitter } from 'node:events';
import { existsSync, mkdirSync, mkdtempSync, readdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { PassThrough, Readable } from 'node:stream';
import { test } from 'node:test';
import {
  POLICY, archiveProblems, downloadArchive, downloadHostAllowed, ensureJdk, extractArchive, jdkProblems,
  parseRelease, purgeStalePartials, resolveJdk, tarExecutable, validatePolicy,
} from './jdk.mjs';

function temporaryDirectory() {
  const directory = mkdtempSync(join(tmpdir(), 'authority-jdk-'));
  return { directory, dispose: () => rmSync(directory, { recursive: true, force: true }) };
}

const versionOutput = 'openjdk version "21.0.13" 2026-10-20\nEclipse Adoptium Temurin-21.0.13+9';

function fakeJdk(directory, { implementor = POLICY.implementor, runtime = POLICY.runtimeVersion,
  arch = POLICY.arch } = {}) {
  mkdirSync(join(directory, 'bin'), { recursive: true });
  writeFileSync(join(directory, 'release'), `IMPLEMENTOR="${implementor}"\n`
    + `JAVA_RUNTIME_VERSION="${runtime}"\nOS_ARCH="${arch}"\n`);
  writeFileSync(join(directory, 'bin', 'java.exe'), '');
  return directory;
}

const inspection = { platform: 'win32', processArch: 'x64', javaVersion: () => versionOutput };

test('the release file identifies the approved Temurin build', () => {
  const release = parseRelease('IMPLEMENTOR="Eclipse Adoptium"\nJAVA_RUNTIME_VERSION="21.0.13+9-LTS"\nOS_ARCH="x86_64"\n');
  assert.deepEqual(release, {
    implementor: 'Eclipse Adoptium', runtimeVersion: '21.0.13+9-LTS', arch: 'x86_64',
  });
  assert.equal(parseRelease('IMPLEMENTOR="Other"').implementor, 'Other');
});

test('a compatible JDK is accepted and each drift is named', () => {
  const temporary = temporaryDirectory();
  try {
    const home = fakeJdk(join(temporary.directory, 'jdk'));
    assert.deepEqual(jdkProblems(home, inspection), []);
    assert.ok(jdkProblems(fakeJdk(join(temporary.directory, 'vendor'), { implementor: 'Other' }), inspection)
      .includes('JDK_IMPLEMENTOR'));
    assert.ok(jdkProblems(fakeJdk(join(temporary.directory, 'version'), { runtime: '21.0.12+8-LTS' }), inspection)
      .includes('JDK_VERSION'));
    assert.ok(jdkProblems(fakeJdk(join(temporary.directory, 'arch'), { arch: 'aarch64' }), inspection)
      .includes('JDK_ARCH'));
    assert.ok(jdkProblems(home, { ...inspection, processArch: 'arm64' }).includes('JDK_HOST_ARCH'));
    assert.ok(jdkProblems(home, { ...inspection, javaVersion: () => '' }).includes('JDK_EXECUTION'));
    assert.deepEqual(jdkProblems(join(temporary.directory, 'absent'), inspection).at(-1), 'JDK_MISSING');
  } finally {
    temporary.dispose();
  }
});

test('resolution prefers the project JDK then a compatible JAVA_HOME', () => {
  const temporary = temporaryDirectory();
  try {
    const project = fakeJdk(join(temporary.directory, 'project'));
    const external = fakeJdk(join(temporary.directory, 'external'));
    const broken = fakeJdk(join(temporary.directory, 'broken'), { implementor: 'Other' });
    assert.deepEqual(resolveJdk({ projectHome: project, env: { JAVA_HOME: broken }, inspect: () => [] }),
      { home: project, source: 'project' });
    assert.deepEqual(resolveJdk({ projectHome: join(temporary.directory, 'absent'), env: { JAVA_HOME: external },
      inspect: () => [] }), { home: external, source: 'JAVA_HOME' });
    assert.equal(resolveJdk({ projectHome: broken, env: {}, inspect: () => ['JDK_IMPLEMENTOR'] }), null);
  } finally {
    temporary.dispose();
  }
});

test('the download policy pins https, the archive hash and its size', () => {
  assert.deepEqual(validatePolicy(), POLICY);
  assert.throws(() => validatePolicy({ ...POLICY, sha256: 'x' }), /JDK_POLICY_SHA256/);
  assert.throws(() => validatePolicy({ ...POLICY, url: 'http://github.com/a.zip' }), /JDK_POLICY_URL/);
  assert.throws(() => validatePolicy({ ...POLICY, url: 'https://example.com/a.zip' }), /JDK_POLICY_URL/);
  assert.throws(() => validatePolicy({ ...POLICY, directory: 'jdk-latest' }), /JDK_POLICY_DIRECTORY/);
  assert.equal(downloadHostAllowed('https://github.com/adoptium/x.zip'), true);
  assert.equal(downloadHostAllowed('https://objects.githubusercontent.com/x.zip'), true);
  assert.equal(downloadHostAllowed('https://github.com.evil.example/x.zip'), false);
  assert.equal(downloadHostAllowed('http://github.com/x.zip'), false);
});

test('an archive with the wrong size or hash is refused', () => {
  const temporary = temporaryDirectory();
  try {
    const file = join(temporary.directory, 'jdk.zip');
    writeFileSync(file, 'wrong');
    assert.ok(archiveProblems(file).includes('JDK_ARCHIVE_BYTES'));
    const bytes = Buffer.from('approved');
    const policy = { ...POLICY, bytes: bytes.length, sha256: createHash('sha256').update(bytes).digest('hex') };
    writeFileSync(file, bytes);
    assert.deepEqual(archiveProblems(file, policy), []);
    assert.deepEqual(archiveProblems(join(temporary.directory, 'absent')), ['JDK_ARCHIVE_MISSING']);
  } finally {
    temporary.dispose();
  }
});

test('a failed download is propagated and never installs', async () => {
  const temporary = temporaryDirectory();
  try {
    let downloaded = false;
    await assert.rejects(ensureJdk({
      projectHome: join(temporary.directory, 'jdk'),
      archive: join(temporary.directory, 'absent.zip'),
      env: {},
      platform: 'win32',
      inspect: () => ['JDK_MISSING'],
      resolveJdkFn: () => null,
      download: async () => { downloaded = true; throw new Error('JDK_DOWNLOAD_FAILED'); },
    }), /JDK_DOWNLOAD_FAILED/);
    assert.equal(downloaded, true);
  } finally {
    temporary.dispose();
  }
});

test('an install is refused before overwriting an existing directory', async () => {
  const temporary = temporaryDirectory();
  try {
    const projectHome = join(temporary.directory, 'jdk');
    mkdirSync(projectHome);
    await assert.rejects(ensureJdk({
      projectHome, archive: join(temporary.directory, 'absent.zip'), env: {},
      resolveJdkFn: () => null, inspect: () => [],
    }), /JDK_INCOMPLETE_INSTALLATION/);
  } finally {
    temporary.dispose();
  }
});

const releaseUrl = 'https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13%2B9/x.zip';

function policyFor(body) {
  return { ...POLICY, bytes: body.length, sha256: createHash('sha256').update(body).digest('hex') };
}

function fakeRequest() {
  const request = new EventEmitter();
  request.destroy = () => {};
  return request;
}

function responseFor(statusCode, body, headers = {}) {
  const chunks = body === undefined ? [] : (Array.isArray(body) ? body : [body]);
  const response = Readable.from(chunks);
  response.statusCode = statusCode;
  response.headers = headers;
  return response;
}

function getOnce(respond) {
  return (url, options, callback) => {
    const request = fakeRequest();
    setImmediate(() => respond(url, callback, request));
    return request;
  };
}

function partialFragments(directory, prefix = 'jdk.zip.partial') {
  return readdirSync(directory).filter(name => name.startsWith(prefix));
}

test('a verified download is adopted atomically and leaves no partial file', async () => {
  const temporary = temporaryDirectory();
  const body = Buffer.from('approved archive bytes');
  const policy = policyFor(body);
  const destination = join(temporary.directory, 'jdk.zip');
  try {
    const get = getOnce((url, callback) => callback(responseFor(200, [body.subarray(0, 5), body.subarray(5)])));
    const result = await downloadArchive(releaseUrl, destination, { policy, get });
    assert.deepEqual(result, { bytes: body.length, sha256: policy.sha256 });
    assert.deepEqual(readFileSync(destination), body);
    assert.deepEqual(partialFragments(temporary.directory), []);
    assert.deepEqual(archiveProblems(destination, policy), []);
  } finally {
    temporary.dispose();
  }
});

test('an interrupted download is refused and a retry can still succeed', async () => {
  const temporary = temporaryDirectory();
  const body = Buffer.from('approved archive bytes');
  const policy = policyFor(body);
  const destination = join(temporary.directory, 'jdk.zip');
  try {
    const interrupted = new PassThrough();
    interrupted.statusCode = 200;
    interrupted.headers = {};
    const interruptedGet = (url, options, callback) => {
      const request = fakeRequest();
      setImmediate(() => {
        callback(interrupted);
        interrupted.write(body.subarray(0, 4));
        setImmediate(() => interrupted.destroy(new Error('socket hang up')));
      });
      return request;
    };
    await assert.rejects(downloadArchive(releaseUrl, destination, { policy, get: interruptedGet }));
    assert.equal(existsSync(destination), false);
    const get = getOnce((url, callback) => callback(responseFor(200, body)));
    const result = await downloadArchive(releaseUrl, destination, { policy, get });
    assert.equal(result.sha256, policy.sha256);
    assert.deepEqual(readFileSync(destination), body);
    assert.deepEqual(partialFragments(temporary.directory), []);
  } finally {
    temporary.dispose();
  }
});

test('an oversized body is cut before the destination is touched', async () => {
  const temporary = temporaryDirectory();
  const policy = { ...POLICY, bytes: 3, sha256: createHash('sha256').update(Buffer.from('abc')).digest('hex') };
  const destination = join(temporary.directory, 'jdk.zip');
  try {
    const get = getOnce((url, callback) => callback(responseFor(200, Buffer.from('too long'))));
    await assert.rejects(downloadArchive(releaseUrl, destination, { policy, get }), /JDK_DOWNLOAD_BYTES/);
    assert.equal(existsSync(destination), false);
  } finally {
    temporary.dispose();
  }
});

test('a short body is refused instead of being adopted', async () => {
  const temporary = temporaryDirectory();
  const body = Buffer.from('short');
  const policy = { ...policyFor(body), bytes: body.length + 1 };
  const destination = join(temporary.directory, 'jdk.zip');
  try {
    const get = getOnce((url, callback) => callback(responseFor(200, body)));
    await assert.rejects(downloadArchive(releaseUrl, destination, { policy, get }), /JDK_DOWNLOAD_BYTES/);
    assert.equal(existsSync(destination), false);
  } finally {
    temporary.dispose();
  }
});

test('a body with the right size but the wrong hash is refused', async () => {
  const temporary = temporaryDirectory();
  const body = Buffer.from('tampered');
  const policy = { ...policyFor(body), sha256: 'f'.repeat(64) };
  const destination = join(temporary.directory, 'jdk.zip');
  try {
    const get = getOnce((url, callback) => callback(responseFor(200, body)));
    await assert.rejects(downloadArchive(releaseUrl, destination, { policy, get }), /JDK_DOWNLOAD_SHA256/);
    assert.equal(existsSync(destination), false);
  } finally {
    temporary.dispose();
  }
});

test('a stalled download times out without touching the destination', async () => {
  const temporary = temporaryDirectory();
  const temporaryPolicy = policyFor(Buffer.from('approved archive bytes'));
  const destination = join(temporary.directory, 'jdk.zip');
  try {
    const get = () => fakeRequest();
    await assert.rejects(downloadArchive(releaseUrl, destination,
      { policy: temporaryPolicy, get, timeoutMs: 25 }), /JDK_DOWNLOAD_TIMEOUT/);
    assert.equal(existsSync(destination), false);
    assert.deepEqual(partialFragments(temporary.directory), []);
  } finally {
    temporary.dispose();
  }
});

test('a non-200 response is refused', async () => {
  const temporary = temporaryDirectory();
  const destination = join(temporary.directory, 'jdk.zip');
  try {
    const get = getOnce((url, callback) => callback(responseFor(404, Buffer.from('nope'))));
    await assert.rejects(downloadArchive(releaseUrl, destination,
      { policy: policyFor(Buffer.from('approved')), get }), /JDK_DOWNLOAD_HTTP/);
    assert.equal(existsSync(destination), false);
  } finally {
    temporary.dispose();
  }
});

test('a redirect to an unapproved host is refused', async () => {
  const temporary = temporaryDirectory();
  const destination = join(temporary.directory, 'jdk.zip');
  try {
    const get = getOnce((url, callback) => callback(
      responseFor(302, undefined, { location: 'https://example.com/x.zip' })));
    await assert.rejects(downloadArchive(releaseUrl, destination,
      { policy: policyFor(Buffer.from('approved')), get }), /JDK_REDIRECT_REFUSED/);
    assert.equal(existsSync(destination), false);
  } finally {
    temporary.dispose();
  }
});

test('an approved redirect chain still downloads', async () => {
  const temporary = temporaryDirectory();
  const body = Buffer.from('approved archive bytes');
  const policy = policyFor(body);
  const destination = join(temporary.directory, 'jdk.zip');
  try {
    const get = (url, options, callback) => {
      const request = fakeRequest();
      setImmediate(() => callback(url.includes('objects.githubusercontent.com')
        ? responseFor(200, body)
        : responseFor(302, undefined, { location: 'https://objects.githubusercontent.com/x.zip' })));
      return request;
    };
    const result = await downloadArchive(releaseUrl, destination, { policy, get });
    assert.equal(result.sha256, policy.sha256);
    assert.deepEqual(readFileSync(destination), body);
  } finally {
    temporary.dispose();
  }
});

test('archive extraction refuses a non-Windows host', () => {
  assert.throws(() => extractArchive('a.zip', 'dest', { platform: 'linux' }), /JDK_PLATFORM/);
});

test('extraction uses the Windows bsdtar rather than a PATH tar', () => {
  assert.equal(tarExecutable('linux'), null);
  assert.equal(tarExecutable('win32', () => false), 'tar.exe');
  assert.match(tarExecutable('win32', () => true), /System32[\\/]tar\.exe$/);
});

function fakeExtract(destination) {
  const extracted = join(destination, 'jdk-21.0.13+9');
  mkdirSync(join(extracted, 'bin'), { recursive: true });
  writeFileSync(join(extracted, 'bin', 'java.exe'), '');
  return extracted;
}

test('a verified archive is extracted, inspected and installed', async () => {
  const temporary = temporaryDirectory();
  const body = Buffer.from('archive');
  const policy = policyFor(body);
  const archive = join(temporary.directory, 'jdk.zip');
  const projectHome = join(temporary.directory, 'jdk-21.0.13+9');
  writeFileSync(archive, body);
  let downloaded = false;
  try {
    const result = await ensureJdk({
      installRoot: temporary.directory, projectHome, archive, env: {}, policy,
      resolveJdkFn: () => null,
      download: async () => { downloaded = true; },
      extract: (source, destination) => fakeExtract(destination),
      inspect: () => [],
    });
    assert.deepEqual(result, { home: projectHome, source: 'installed', installed: true });
    assert.ok(existsSync(join(projectHome, 'bin', 'java.exe')));
    assert.equal(downloaded, false);
  } finally {
    temporary.dispose();
  }
});

test('an extracted tree that fails inspection is removed and never installed', async () => {
  const temporary = temporaryDirectory();
  const body = Buffer.from('archive');
  const archive = join(temporary.directory, 'jdk.zip');
  const projectHome = join(temporary.directory, 'jdk-21.0.13+9');
  writeFileSync(archive, body);
  try {
    await assert.rejects(ensureJdk({
      installRoot: temporary.directory, projectHome, archive, env: {}, policy: policyFor(body),
      resolveJdkFn: () => null, download: async () => {},
      extract: (source, destination) => fakeExtract(destination),
      inspect: () => ['JDK_IMPLEMENTOR'],
    }), /JDK_EXTRACTED_REFUSED JDK_IMPLEMENTOR/);
    assert.equal(existsSync(projectHome), false);
    assert.deepEqual(readdirSync(temporary.directory).filter(name => name.startsWith('.extract-')), []);
  } finally {
    temporary.dispose();
  }
});

test('an existing compatible installation is reused without the archive', async () => {
  const temporary = temporaryDirectory();
  try {
    const existing = { home: 'C:\\elsewhere\\jdk', source: 'JAVA_HOME' };
    const result = await ensureJdk({
      projectHome: join(temporary.directory, 'jdk'),
      archive: join(temporary.directory, 'absent.zip'),
      env: {}, resolveJdkFn: () => existing, inspect: () => [],
    });
    assert.deepEqual(result, { ...existing, installed: false });
  } finally {
    temporary.dispose();
  }
});

test('a corrupt archive already on disk is refused before extraction', async () => {
  const temporary = temporaryDirectory();
  const archive = join(temporary.directory, 'jdk.zip');
  writeFileSync(archive, 'short');
  let downloaded = false;
  try {
    await assert.rejects(ensureJdk({
      installRoot: temporary.directory,
      projectHome: join(temporary.directory, 'jdk-21.0.13+9'),
      archive, env: {}, policy: POLICY,
      resolveJdkFn: () => null,
      download: async () => { downloaded = true; },
      extract: () => { throw new Error('must not extract'); },
      inspect: () => [],
    }), /JDK_ARCHIVE_REFUSED JDK_ARCHIVE_BYTES/);
    assert.equal(downloaded, false);
  } finally {
    temporary.dispose();
  }
});

test('stale download fragments are purged and the current one kept', () => {
  const temporary = temporaryDirectory();
  try {
    const archive = join(temporary.directory, 'jdk.zip');
    writeFileSync(join(temporary.directory, 'jdk.zip.partial-99999'), 'stale');
    writeFileSync(join(temporary.directory, 'jdk.zip.partial-4242'), 'mine');
    writeFileSync(join(temporary.directory, 'unrelated.txt'), 'keep');
    assert.deepEqual(purgeStalePartials(archive, { pid: 4242 }), ['jdk.zip.partial-99999']);
    assert.equal(existsSync(join(temporary.directory, 'jdk.zip.partial-4242')), true);
    assert.equal(existsSync(join(temporary.directory, 'unrelated.txt')), true);
  } finally {
    temporary.dispose();
  }
});

test('a download that keeps trickling still hits the overall deadline', async () => {
  const temporary = temporaryDirectory();
  const destination = join(temporary.directory, 'jdk.zip');
  const policy = { ...POLICY, bytes: 10_000_000, sha256: 'f'.repeat(64) };
  try {
    const get = (url, options, callback) => {
      const request = fakeRequest();
      const response = new PassThrough();
      response.statusCode = 200;
      response.headers = {};
      setImmediate(() => {
        callback(response);
        const drip = setInterval(() => response.write('x'), 5);
        response.on('close', () => clearInterval(drip));
      });
      return request;
    };
    await assert.rejects(downloadArchive(releaseUrl, destination,
      { policy, get, timeoutMs: 5000, totalTimeoutMs: 40 }), /JDK_DOWNLOAD_TIMEOUT/);
    assert.equal(existsSync(destination), false);
  } finally {
    temporary.dispose();
  }
});
