import assert from 'node:assert/strict';
import { EventEmitter } from 'node:events';
import { mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { createServer } from 'node:net';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { test } from 'node:test';
import {
  installShutdownHandlers, parseArguments, portIsFree, preflight, readEnvironmentState, sanitizedEnvironment,
  stopChild, stopReport, waitFor, writeStopReport,
} from './dev-up.mjs';

function temporaryDirectory() {
  const directory = mkdtempSync(join(tmpdir(), 'authority-dev-up-'));
  return { directory, dispose: () => rmSync(directory, { recursive: true, force: true }) };
}

const pinnedImage = 'postgres@sha256:cf78e76683b9ca8c5733cbbdce6c9262b45b6767934dd0a95e671f9a0fc20685';

function stateFor(root, overrides = {}) {
  return {
    version: 1,
    id: 'f7706f0d-91d2-4b75-832b-9c03f967c564',
    root,
    image: pinnedImage,
    phase: 'verified',
    ...overrides,
  };
}

function fixture() {
  const temporary = temporaryDirectory();
  const jdk = join(temporary.directory, 'jdk');
  mkdirSync(jdk);
  const jar = join(temporary.directory, 'backend.jar');
  const cli = join(temporary.directory, 'ng.js');
  writeFileSync(jar, '');
  writeFileSync(cli, '');
  return { ...temporary, jdk, jar, cli };
}

test('dev:up accepts no arguments', () => {
  assert.deepEqual(parseArguments([]), undefined);
  assert.throws(() => parseArguments(['--background']), /no arguments/);
});

test('the backend child environment drops overrides and trusted-local shortcuts', () => {
  const environment = sanitizedEnvironment({
    PATH: 'C:\\Windows',
    TEMP: 'C:\\Temp',
    JAVA_HOME: 'C:\\old-jdk',
    AUTHORITY_PRO_MODE: 'data-local',
    AUTHORITY_PRO_TRUST_LOCAL: '1',
    AUTHORITY_PRO_ENVIRONMENT_ID: 'f7706f0d',
    SPRING_PROFILES_ACTIVE: 'private',
    PGPASSWORD: 'private',
    DB_NAME: 'private',
    JAVA_TOOL_OPTIONS: '-Xrunjdwp',
    COMPOSE_PROJECT_NAME: 'other',
  }, 'C:\\jdk');
  assert.deepEqual(environment, {
    PATH: 'C:\\Windows',
    TEMP: 'C:\\Temp',
    COMPOSE_PROJECT_NAME: 'other',
    JAVA_HOME: 'C:\\jdk',
    AUTHORITY_PRO_MODE: 'skeleton-local',
  });
  assert.equal(environment.AUTHORITY_PRO_TRUST_LOCAL, undefined);
});

test('the environment state must be the verified environment of this checkout', () => {
  const temporary = temporaryDirectory();
  try {
    const file = join(temporary.directory, 'environment.json');
    writeFileSync(file, JSON.stringify(stateFor(temporary.directory)));
    assert.equal(readEnvironmentState(file, temporary.directory).phase, 'verified');
    writeFileSync(file, JSON.stringify(stateFor(temporary.directory, { phase: 'preparing' })));
    assert.throws(() => readEnvironmentState(file, temporary.directory), /ENVIRONMENT_NOT_VERIFIED/);
    writeFileSync(file, JSON.stringify(stateFor('C:\\other')));
    assert.throws(() => readEnvironmentState(file, temporary.directory), /ENVIRONMENT_OTHER_CHECKOUT/);
    writeFileSync(file, JSON.stringify(stateFor(temporary.directory, { image: 'postgres:latest' })));
    assert.throws(() => readEnvironmentState(file, temporary.directory), /ENVIRONMENT_IMAGE_DRIFT/);
    assert.throws(() => readEnvironmentState(join(temporary.directory, 'absent.json'), temporary.directory),
      /ENVIRONMENT_NOT_PREPARED/);
  } finally {
    temporary.dispose();
  }
});

test('port detection reports a listener and releases it', async () => {
  const server = createServer();
  await new Promise(resolvePromise => server.listen({ host: '127.0.0.1', port: 0, exclusive: true }, resolvePromise));
  const { port } = server.address();
  try {
    assert.equal(await portIsFree(port), false);
  } finally {
    await new Promise(resolvePromise => server.close(resolvePromise));
  }
  assert.equal(await portIsFree(port), true);
});

test('preflight names each missing prerequisite in order', async () => {
  const f = fixture();
  const base = { env: {}, inspect: () => [], jar: f.jar, cli: f.cli,
    resolveJdkFn: () => ({ home: f.jdk, source: 'JAVA_HOME' }),
    checkPort: async () => true, readState: () => ({}) };
  try {
    await assert.rejects(preflight({ ...base, resolveJdkFn: () => null }),
      /JDK_MISSING run npm run jdk:ensure/);
    await assert.rejects(preflight({ ...base, jar: join(f.directory, 'absent.jar') }),
      /BACKEND_JAR_MISSING run npm run check:backend/);
    await assert.rejects(preflight({ ...base, cli: join(f.directory, 'absent.js') }),
      /FRONTEND_DEPS_MISSING run npm --prefix frontend ci/);
    await assert.rejects(preflight({ ...base, checkPort: async port => port !== 8080 }),
      /BACKEND_PORT_BUSY 127\.0\.0\.1:8080/);
    await assert.rejects(preflight({ ...base, checkPort: async port => port !== 4200 }),
      /FRONTEND_PORT_BUSY 127\.0\.0\.1:4200/);
    await assert.rejects(preflight({ ...base, readState: () => { throw new Error('ENVIRONMENT_NOT_PREPARED'); } }),
      /ENVIRONMENT_NOT_PREPARED/);
    const ready = await preflight(base);
    assert.equal(ready.jdk.home, f.jdk);
    assert.equal(ready.jdk.source, 'JAVA_HOME');
  } finally {
    f.dispose();
  }
});

class FakeChild extends EventEmitter {
  constructor(pid = 4242) {
    super();
    this.pid = pid;
    this.exitCode = null;
    this.signalCode = null;
    this.spawnfile = 'fake-child';
  }

  exit() {
    this.exitCode = 0;
    this.emit('exit', 0, null);
  }
}

test('stopChild ignores a child that already exited', async () => {
  const child = new FakeChild();
  child.exitCode = 0;
  const calls = [];
  const result = await stopChild(child, { terminate: (target, force) => calls.push(force) });
  assert.deepEqual(result, { status: 'already-exited' });
  assert.deepEqual(calls, []);
});

test('stopChild reports a child that never started', async () => {
  const child = { pid: undefined, exitCode: null, signalCode: null };
  const result = await stopChild(child, { terminate: () => { throw new Error('must not run'); } });
  assert.deepEqual(result, { status: 'not-started' });
});

test('stopChild sends the graceful intent first and stops without force', async () => {
  const child = new FakeChild();
  const calls = [];
  const result = await stopChild(child, {
    waitMs: 1000,
    terminate: (target, force) => {
      calls.push(force);
      if (!force) setImmediate(() => target.exit());
    },
  });
  assert.deepEqual(result, { status: 'stopped' });
  assert.deepEqual(calls, [false]);
});

test('stopChild forces only after the graceful wait and confirms the exit', async () => {
  const child = new FakeChild();
  const calls = [];
  const result = await stopChild(child, {
    waitMs: 10,
    forceWaitMs: 1000,
    terminate: (target, force) => {
      calls.push(force);
      if (force) setImmediate(() => target.exit());
    },
  });
  assert.deepEqual(result, { status: 'forced' });
  assert.deepEqual(calls, [false, true]);
});

test('stopChild reports a tree that survives the forced attempt', async () => {
  const child = new FakeChild();
  const calls = [];
  const result = await stopChild(child, {
    waitMs: 10,
    forceWaitMs: 20,
    terminate: (target, force) => calls.push(force),
  });
  assert.deepEqual(result, { status: 'forced-unconfirmed' });
  assert.deepEqual(calls, [false, true]);
});

test('a refused graceful request escalates without waiting the full grace', { timeout: 3000 }, async () => {
  const child = new FakeChild();
  const calls = [];
  const started = Date.now();
  const result = await stopChild(child, {
    waitMs: 60000,
    forceWaitMs: 20,
    terminate: (target, force) => {
      calls.push(force);
      if (force) setImmediate(() => target.exit());
      return force;
    },
  });
  assert.deepEqual(result, { status: 'forced' });
  assert.deepEqual(calls, [false, true]);
  assert.ok(Date.now() - started < 2000);
});

test('a failing termination intent still escalates and reports survival', async () => {
  const child = new FakeChild();
  const result = await stopChild(child, {
    waitMs: 5,
    forceWaitMs: 5,
    terminate: () => { throw new Error('access denied'); },
  });
  assert.deepEqual(result, { status: 'forced-unconfirmed' });
});

test('waitFor resolves on the first ready response', async () => {
  let calls = 0;
  await waitFor('http://127.0.0.1:1/x', {
    timeoutMs: 2000,
    fetchImpl: async () => { calls += 1; return { ok: true, status: 200 }; },
  });
  assert.equal(calls, 1);
});

test('waitFor retries until the endpoint answers', async () => {
  let calls = 0;
  await waitFor('http://127.0.0.1:1/x', {
    timeoutMs: 5000,
    fetchImpl: async () => {
      calls += 1;
      return { ok: calls > 1, status: calls > 1 ? 200 : 503 };
    },
  });
  assert.equal(calls, 2);
});

test('waitFor reports the last observed status when it gives up', async () => {
  await assert.rejects(waitFor('http://127.0.0.1:1/x', {
    timeoutMs: 10,
    fetchImpl: async () => ({ ok: false, status: 503 }),
  }), /READINESS_TIMEOUT http:\/\/127\.0\.0\.1:1\/x \(HTTP 503\)/);
});

test('waitFor names an aborted attempt as a timeout', async () => {
  const failure = Object.assign(new Error('The operation was aborted'), { name: 'TimeoutError' });
  await assert.rejects(waitFor('http://127.0.0.1:1/x', {
    timeoutMs: 10,
    fetchImpl: async () => { throw failure; },
  }), /\(timeout\)/);
});

test('a spawn failure shuts the session down once with its code', () => {
  const calls = [];
  const child = new FakeChild();
  let stopping = false;
  installShutdownHandlers({
    children: [child],
    shutdown: (code, reason) => { calls.push([code, reason]); stopping = true; },
    stopping: () => stopping,
    processEmitter: new EventEmitter(),
  });
  child.emit('error', Object.assign(new Error('nope'), { code: 'ENOENT' }));
  child.emit('exit', 1, null);
  assert.deepEqual(calls.map(([code]) => code), [1]);
  assert.match(calls[0][1], /CHILD_SPAWN_FAILED fake-child ENOENT/);
});

test('a premature exit is reported with its code and signal', () => {
  const calls = [];
  const child = new FakeChild();
  installShutdownHandlers({
    children: [child],
    shutdown: (code, reason) => calls.push([code, reason]),
    processEmitter: new EventEmitter(),
  });
  child.emit('exit', 3, null);
  assert.deepEqual(calls, [[1, 'CHILD_EXITED fake-child code=3 signal=null']]);
});

test('Ctrl+C and SIGTERM map to exit codes 130 and 143', () => {
  const calls = [];
  const emitter = new EventEmitter();
  installShutdownHandlers({
    children: [],
    shutdown: (code, reason) => calls.push([code, reason]),
    processEmitter: emitter,
  });
  emitter.emit('SIGINT');
  emitter.emit('SIGTERM');
  assert.deepEqual(calls.map(([code]) => code), [130, 143]);
  assert.match(calls[0][1], /Stopping AUTHORITY PRO local processes\./);
});

test('disposing supervision removes every child and signal listener', () => {
  const calls = [];
  const emitter = new EventEmitter();
  const child = new FakeChild();
  const dispose = installShutdownHandlers({
    children: [child],
    shutdown: (code, reason) => calls.push(reason),
    processEmitter: emitter,
  });
  dispose();
  child.emit('exit', 1, null);
  emitter.emit('SIGINT');
  assert.deepEqual(calls, []);
});

test('a stop report names each child and keeps the reason', () => {
  const report = stopReport({
    startedAt: Date.parse('2026-12-08T10:00:00.000Z'),
    stoppedAt: Date.parse('2026-12-08T10:00:05.000Z'),
    code: 130,
    reason: 'Stopping AUTHORITY PRO local processes.',
    children: [{ spawnfile: 'java.exe' }, { spawnfile: 'node.exe' }],
    results: [{ status: 'stopped' }, { status: 'forced' }],
  });
  assert.deepEqual(report, {
    version: 1,
    startedAt: '2026-12-08T10:00:00.000Z',
    stoppedAt: '2026-12-08T10:00:05.000Z',
    exitCode: 130,
    reason: 'Stopping AUTHORITY PRO local processes.',
    children: [
      { label: 'backend', spawnfile: 'java.exe', status: 'stopped' },
      { label: 'frontend', spawnfile: 'node.exe', status: 'forced' },
    ],
  });
});

test('a stop report is written as JSON under the evidence directory', () => {
  const temporary = temporaryDirectory();
  try {
    const directory = join(temporary.directory, 'dev-up-live');
    const file = writeStopReport(directory, stopReport({
      startedAt: 1, stoppedAt: 2, code: 0, reason: null, children: [], results: [],
    }));
    assert.ok(file.startsWith(directory));
    const stored = JSON.parse(readFileSync(file, 'utf8'));
    assert.equal(stored.exitCode, 0);
    assert.equal(stored.reason, null);
    assert.deepEqual(stored.children, []);
  } finally {
    temporary.dispose();
  }
});
