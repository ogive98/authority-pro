import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { createWriteStream, existsSync, lstatSync, mkdirSync, readFileSync, readdirSync, renameSync, rmSync } from 'node:fs';
import { get as httpGet } from 'node:https';
import { basename, dirname, join, resolve } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const root = dirname(dirname(fileURLToPath(import.meta.url)));

export const INSTALL_ROOT = join(root, 'tmp', 'l02', 'tooling');
export const POLICY = Object.freeze({
  version: '21.0.13+9',
  runtimeVersion: '21.0.13+9-LTS',
  implementor: 'Eclipse Adoptium',
  os: 'windows',
  arch: 'x86_64',
  directory: 'jdk-21.0.13+9',
  fileName: 'OpenJDK21U-jdk_x64_windows_hotspot_21.0.13_9.zip',
  bytes: 205421281,
  sha256: 'a4dbaa05fca4bd89d84584e58c459bd732efebb1722af80ab13c6516832004f9',
  url: 'https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13%2B9/'
    + 'OpenJDK21U-jdk_x64_windows_hotspot_21.0.13_9.zip',
});

export function parseRelease(text) {
  const field = name => {
    const match = new RegExp(`^${name}="(.*)"$`, 'm').exec(text);
    return match ? match[1] : undefined;
  };
  return {
    implementor: field('IMPLEMENTOR'),
    runtimeVersion: field('JAVA_RUNTIME_VERSION'),
    arch: field('OS_ARCH'),
  };
}

export function downloadHostAllowed(value) {
  let parsed;
  try {
    parsed = new URL(value);
  } catch {
    return false;
  }
  if (parsed.protocol !== 'https:') return false;
  return parsed.hostname === 'github.com' || parsed.hostname.endsWith('.githubusercontent.com');
}

export function validatePolicy(policy = POLICY) {
  assert.ok(policy && typeof policy === 'object', 'JDK_POLICY_INVALID');
  assert.match(String(policy.sha256), /^[0-9a-f]{64}$/, 'JDK_POLICY_SHA256');
  assert.ok(Number.isInteger(policy.bytes) && policy.bytes > 0, 'JDK_POLICY_BYTES');
  assert.ok(downloadHostAllowed(policy.url), 'JDK_POLICY_URL');
  assert.ok(policy.directory === `jdk-${policy.version}`, 'JDK_POLICY_DIRECTORY');
  return policy;
}

function defaultJavaVersion(home) {
  const result = spawnSync(join(home, 'bin', 'java.exe'), ['-version'], {
    encoding: 'utf8', windowsHide: true, timeout: 30000,
  });
  return result.status === 0 ? `${result.stdout}${result.stderr}` : '';
}

export function jdkProblems(home, { platform = process.platform, processArch = process.arch,
  javaVersion = defaultJavaVersion } = {}) {
  const problems = [];
  if (platform !== 'win32') problems.push('JDK_PLATFORM');
  if (!home || !existsSync(home)) return [...problems, 'JDK_MISSING'];
  const releasePath = join(home, 'release');
  const javaPath = join(home, 'bin', 'java.exe');
  if (!existsSync(releasePath) || !existsSync(javaPath)) return [...problems, 'JDK_INCOMPLETE'];
  const release = parseRelease(readFileSync(releasePath, 'utf8'));
  if (release.implementor !== POLICY.implementor) problems.push('JDK_IMPLEMENTOR');
  if (!String(release.runtimeVersion).startsWith(POLICY.version)) problems.push('JDK_VERSION');
  if (release.arch !== POLICY.arch) problems.push('JDK_ARCH');
  if (processArch !== 'x64') problems.push('JDK_HOST_ARCH');
  const version = javaVersion(home);
  if (!/version "21\.0\.13/.test(version) || !/Temurin|Eclipse Adoptium/.test(version)) {
    problems.push('JDK_EXECUTION');
  }
  return problems;
}

export function resolveJdk({ projectHome = join(INSTALL_ROOT, POLICY.directory), env = process.env,
  inspect = jdkProblems } = {}) {
  const candidates = [
    { home: projectHome, source: 'project' },
    ...(env.JAVA_HOME ? [{ home: env.JAVA_HOME, source: 'JAVA_HOME' }] : []),
  ];
  for (const candidate of candidates) {
    if (existsSync(candidate.home) && inspect(candidate.home).length === 0) return candidate;
  }
  return null;
}

function hashFile(path) {
  return createHash('sha256').update(readFileSync(path)).digest('hex');
}

export function archiveProblems(path, policy = POLICY) {
  if (!existsSync(path)) return ['JDK_ARCHIVE_MISSING'];
  const stat = lstatSync(path);
  if (!stat.isFile() || stat.isSymbolicLink()) return ['JDK_ARCHIVE_NOT_A_FILE'];
  if (stat.size !== policy.bytes) return ['JDK_ARCHIVE_BYTES'];
  if (hashFile(path) !== policy.sha256) return ['JDK_ARCHIVE_SHA256'];
  return [];
}

const DOWNLOAD_IDLE_TIMEOUT_MS = 30000;
const DOWNLOAD_TOTAL_TIMEOUT_MS = 15 * 60 * 1000;

export function purgeStalePartials(archive, { pid = process.pid } = {}) {
  const directory = dirname(archive);
  const prefix = `${basename(archive)}.partial-`;
  if (!existsSync(directory)) return [];
  const removed = [];
  for (const entry of readdirSync(directory)) {
    if (!entry.startsWith(prefix) || entry === `${prefix}${pid}`) continue;
    try {
      rmSync(join(directory, entry), { force: true });
      removed.push(entry);
    } catch {
      // A live writer from another process keeps its fragment; the next run retries.
    }
  }
  return removed;
}

export function downloadArchive(url, destination, {
  policy = POLICY, get = httpGet, timeoutMs = DOWNLOAD_IDLE_TIMEOUT_MS,
  totalTimeoutMs = DOWNLOAD_TOTAL_TIMEOUT_MS,
} = {}) {
  assert.ok(downloadHostAllowed(url), 'JDK_POLICY_URL');
  const partial = `${destination}.partial-${process.pid}`;
  return new Promise((resolvePromise, rejectPromise) => {
    const hash = createHash('sha256');
    let settled = false;
    let finished = false;
    let bytes = 0;
    let output;
    let activeRequest;
    let activeResponse;
    let timer;
    let totalTimer;

    const clearTimers = () => {
      if (timer) clearTimeout(timer);
      if (totalTimer) clearTimeout(totalTimer);
      timer = undefined;
      totalTimer = undefined;
    };
    const discardPartial = () => {
      if (output && !output.destroyed) output.destroy();
      try {
        rmSync(partial, { force: true });
      } catch {
        // Windows may still hold the handle; the next attempt truncates it.
      }
    };
    const fail = error => {
      if (settled) return;
      settled = true;
      clearTimers();
      discardPartial();
      activeResponse?.destroy?.();
      activeRequest?.destroy?.();
      rejectPromise(error instanceof Error ? error : new Error(String(error)));
    };
    const succeed = value => {
      if (settled) return;
      settled = true;
      clearTimers();
      resolvePromise(value);
    };
    const arm = () => {
      if (settled) return;
      if (timer) clearTimeout(timer);
      timer = setTimeout(() => fail(new Error('JDK_DOWNLOAD_TIMEOUT')), timeoutMs);
    };

    const request = (current, redirects) => {
      if (settled) return;
      if (!downloadHostAllowed(current)) return fail(new Error('JDK_REDIRECT_REFUSED'));
      arm();
      let handle;
      try {
        handle = get(current, { headers: { 'user-agent': 'authority-pro-jdk-ensure' } }, response => {
          if (settled) {
            response.resume?.();
            return;
          }
          activeResponse = response;
          arm();
          const status = response.statusCode;
          if (status >= 300 && status < 400 && response.headers?.location) {
            response.resume?.();
            if (redirects <= 0) return fail(new Error('JDK_REDIRECT_LIMIT'));
            activeResponse = undefined;
            return request(new URL(response.headers.location, current).href, redirects - 1);
          }
          if (status !== 200) {
            response.resume?.();
            return fail(new Error('JDK_DOWNLOAD_HTTP'));
          }
          output = createWriteStream(partial, { flags: 'w' });
          output.on('error', fail);
          output.on('finish', () => {
            finished = true;
          });
          output.on('close', () => {
            if (settled || !finished) return;
            if (bytes !== policy.bytes) return fail(new Error('JDK_DOWNLOAD_BYTES'));
            const digest = hash.digest('hex');
            if (digest !== policy.sha256) return fail(new Error('JDK_DOWNLOAD_SHA256'));
            try {
              renameSync(partial, destination);
            } catch (error) {
              return fail(new Error(`JDK_DOWNLOAD_RENAME ${error.code ?? 'UNKNOWN'}`));
            }
            succeed({ bytes, sha256: digest });
          });
          response.on('data', chunk => {
            if (settled) return;
            bytes += chunk.length;
            hash.update(chunk);
            if (bytes > policy.bytes) return fail(new Error('JDK_DOWNLOAD_BYTES'));
            arm();
          });
          response.on('error', fail);
          response.on('aborted', () => fail(new Error('JDK_DOWNLOAD_INTERRUPTED')));
          response.pipe(output);
        });
      } catch (error) {
        return fail(error);
      }
      activeRequest = handle;
      handle?.on?.('error', fail);
      handle?.setTimeout?.(timeoutMs, () => fail(new Error('JDK_DOWNLOAD_TIMEOUT')));
    };
    totalTimer = setTimeout(() => fail(new Error('JDK_DOWNLOAD_TIMEOUT')), totalTimeoutMs);
    request(url, 5);
  });
}

export function tarExecutable(platform = process.platform, exists = existsSync) {
  if (platform !== 'win32') return null;
  const system = join(process.env.SystemRoot ?? 'C:\\Windows', 'System32', 'tar.exe');
  return exists(system) ? system : 'tar.exe';
}

export function extractArchive(archive, destination, { platform = process.platform } = {}) {
  assert.ok(platform === 'win32', 'JDK_PLATFORM');
  const result = spawnSync(tarExecutable(platform), ['-xf', archive, '-C', destination], {
    encoding: 'utf8', windowsHide: true, timeout: 300000,
  });
  if (result.status !== 0) {
    const detail = String(result.stderr ?? '').trim().split(/\r?\n/).at(-1).slice(0, 200);
    throw new Error(`JDK_EXTRACTION_FAILED ${result.error?.code ?? result.status} ${detail}`.trim());
  }
  const entries = readdirSync(destination, { withFileTypes: true });
  assert.equal(entries.length, 1, 'JDK_ARCHIVE_LAYOUT');
  assert.ok(entries[0].isDirectory(), 'JDK_ARCHIVE_LAYOUT');
  return join(destination, entries[0].name);
}

export async function ensureJdk({ installRoot = INSTALL_ROOT, projectHome = join(installRoot, POLICY.directory),
  archive = join(installRoot, POLICY.fileName),
  env = process.env, policy = POLICY, inspect = jdkProblems, download = downloadArchive,
  extract = extractArchive, resolveJdkFn = resolveJdk, platform = process.platform } = {}) {
  validatePolicy(policy);
  const existing = resolveJdkFn({ projectHome, env, inspect });
  if (existing) return { ...existing, installed: false };
  if (existsSync(projectHome)) throw new Error('JDK_INCOMPLETE_INSTALLATION');
  const reasons = archiveProblems(archive, policy);
  if (reasons.length > 0 && reasons.some(reason => reason !== 'JDK_ARCHIVE_MISSING')) {
    throw new Error(`JDK_ARCHIVE_REFUSED ${reasons.join(',')}`);
  }
  if (reasons.includes('JDK_ARCHIVE_MISSING')) {
    if (platform !== 'win32') throw new Error('JDK_PLATFORM');
    mkdirSync(installRoot, { recursive: true });
    purgeStalePartials(archive);
    await download(policy.url, archive, { policy });
    const refused = archiveProblems(archive, policy);
    if (refused.length > 0) throw new Error(`JDK_ARCHIVE_REFUSED ${refused.join(',')}`);
  }
  const scratch = join(installRoot, `.extract-${process.pid}-${Date.now()}`);
  mkdirSync(scratch);
  try {
    const extracted = extract(archive, scratch, { platform });
    const problems = inspect(extracted);
    if (problems.length > 0) throw new Error(`JDK_EXTRACTED_REFUSED ${problems.join(',')}`);
    if (existsSync(projectHome)) throw new Error('JDK_INSTALLATION_COLLISION');
    renameSync(extracted, projectHome);
  } finally {
    if (existsSync(scratch)) rmSync(scratch, { recursive: true, force: true });
  }
  return { home: projectHome, source: 'installed', installed: true };
}

export async function main(args) {
  assert.ok(args.length === 1 && args[0] === 'ensure', 'The JDK tool runs only as: npm run jdk:ensure');
  const resolved = await ensureJdk();
  const token = resolved.installed ? 'JDK_INSTALLED' : 'JDK_READY';
  process.stdout.write(`${token} home=${resolved.home} source=${resolved.source} version=${POLICY.version}\n`);
}

if (process.argv[1] && pathToFileURL(resolve(process.argv[1])).href === import.meta.url) {
  main(process.argv.slice(2)).catch(error => {
    process.stderr.write(`JDK_REFUSED ${String(error.message).slice(0, 200)}\n`);
    process.exitCode = 2;
  });
}
