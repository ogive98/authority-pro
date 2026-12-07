import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { test } from 'node:test';
import {
  POLICY, archiveProblems, downloadHostAllowed, ensureJdk, jdkProblems, parseRelease,
  resolveJdk, validatePolicy,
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
