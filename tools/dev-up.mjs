import assert from 'node:assert/strict';
import { spawn, spawnSync } from 'node:child_process';
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { createServer } from 'node:net';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { jdkProblems, resolveJdk } from './jdk.mjs';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const host = '127.0.0.1';
const backendPort = 8080;
const frontendPort = 4200;
const backendJar = join(root, 'backend', 'target', 'authority-pro-backend-0.0.1-SNAPSHOT.jar');
const angularCli = join(root, 'frontend', 'node_modules', '@angular', 'cli', 'bin', 'ng.js');
const statePath = join(root, 'tmp', 'l03', 'environment.json');
const evidenceDir = join(root, 'tmp', 'dev-up-live');
const pinnedImage = 'postgres@sha256:cf78e76683b9ca8c5733cbbdce6c9262b45b6767934dd0a95e671f9a0fc20685';
const forbiddenEnvironment = /^(SPRING_|SERVER_|MANAGEMENT_|PG|FLYWAY_|JDBC_|HIKARI_|DATABASE_|DB_|AUTHORITY_PRO_)/;
const forbiddenOptions = ['JAVA_TOOL_OPTIONS', 'JDK_JAVA_OPTIONS', '_JAVA_OPTIONS'];

export const BACKEND_URL = `http://${host}:${backendPort}`;
export const FRONTEND_URL = `http://${host}:${frontendPort}`;

export function parseArguments(args) {
  assert.ok(Array.isArray(args) && args.length === 0,
    'The tool runs only as: npm run dev:up (no arguments)');
}

export function sanitizedEnvironment(base, jdkHome) {
  const environment = {};
  for (const [key, value] of Object.entries(base)) {
    if (forbiddenEnvironment.test(key) || forbiddenOptions.includes(key)) continue;
    environment[key] = value;
  }
  environment.JAVA_HOME = jdkHome;
  environment.AUTHORITY_PRO_MODE = 'skeleton-local';
  return environment;
}

export function portIsFree(port, address = host) {
  return new Promise(resolvePromise => {
    const server = createServer();
    server.once('error', () => resolvePromise(false));
    server.listen({ host: address, port, exclusive: true }, () => server.close(() => resolvePromise(true)));
  });
}

export function readEnvironmentState(file = statePath, repositoryRoot = root) {
  assert.ok(existsSync(file), 'ENVIRONMENT_NOT_PREPARED run npm run environment:prepare');
  const state = JSON.parse(readFileSync(file, 'utf8'));
  assert.equal(state.phase, 'verified', 'ENVIRONMENT_NOT_VERIFIED run npm run environment:verify');
  assert.equal(state.root, repositoryRoot, 'ENVIRONMENT_OTHER_CHECKOUT');
  assert.equal(state.image, pinnedImage, 'ENVIRONMENT_IMAGE_DRIFT');
  assert.match(String(state.id), /^[0-9a-f-]{36}$/, 'ENVIRONMENT_STATE_INVALID');
  return state;
}

export async function preflight({
  env = process.env, inspect = jdkProblems, stateFile = statePath, repositoryRoot = root,
  jar = backendJar, cli = angularCli, checkPort = portIsFree, readState = readEnvironmentState,
  resolveJdkFn = resolveJdk,
} = {}) {
  const jdk = resolveJdkFn({ env, inspect });
  if (!jdk) throw new Error('JDK_MISSING run npm run jdk:ensure');
  if (!existsSync(jar)) throw new Error('BACKEND_JAR_MISSING run npm run check:backend once');
  if (!existsSync(cli)) throw new Error('FRONTEND_DEPS_MISSING run npm --prefix frontend ci --ignore-scripts');
  if (!(await checkPort(backendPort))) {
    throw new Error(`BACKEND_PORT_BUSY ${host}:${backendPort} is owned by another process; nothing was stopped`);
  }
  if (!(await checkPort(frontendPort))) {
    throw new Error(`FRONTEND_PORT_BUSY ${host}:${frontendPort} is owned by another process; nothing was stopped`);
  }
  const state = readState(stateFile, repositoryRoot);
  return { jdk, state };
}

function prefix(label, stream, target) {
  let pending = '';
  stream.setEncoding('utf8');
  stream.on('data', chunk => {
    const lines = (pending + chunk).split(/\r?\n/);
    pending = lines.pop();
    for (const line of lines) target.write(`[${label}] ${line}\n`);
  });
  stream.on('end', () => {
    if (pending) target.write(`[${label}] ${pending}\n`);
  });
}

function launch(label, command, args, options) {
  const child = spawn(command, args, { ...options, windowsHide: true, stdio: ['ignore', 'pipe', 'pipe'] });
  prefix(label, child.stdout, process.stdout);
  prefix(label, child.stderr, process.stderr);
  return child;
}

export async function waitFor(url, { timeoutMs, fetchImpl = fetch }) {
  const deadline = Date.now() + timeoutMs;
  let last = 'no response';
  while (Date.now() < deadline) {
    try {
      const response = await fetchImpl(url, { signal: AbortSignal.timeout(1500) });
      if (response.ok) return;
      last = `HTTP ${response.status}`;
    } catch (error) {
      last = error.name === 'TimeoutError' ? 'timeout' : error.message;
    }
    await new Promise(resolvePromise => setTimeout(resolvePromise, 500));
  }
  throw new Error(`READINESS_TIMEOUT ${url} (${last})`);
}

const STOP_WAIT_MS = 8000;
const STOP_FORCE_WAIT_MS = 2000;

function defaultTerminate(child, force, platform) {
  if (platform === 'win32') {
    // taskkill /T without /F asks the tree to close; /F is the last resort.
    const result = spawnSync('taskkill.exe', ['/pid', String(child.pid), '/T', ...(force ? ['/F'] : [])],
      { windowsHide: true, stdio: 'ignore' });
    return result.status === 0;
  }
  return child.kill(force ? 'SIGKILL' : 'SIGINT');
}

export function stopChild(child, {
  platform = process.platform,
  waitMs = STOP_WAIT_MS,
  forceWaitMs = STOP_FORCE_WAIT_MS,
  terminate = defaultTerminate,
} = {}) {
  if (!child || child.pid === undefined) return Promise.resolve({ status: 'not-started' });
  if (child.exitCode !== null || child.signalCode !== null) return Promise.resolve({ status: 'already-exited' });
  return new Promise(resolvePromise => {
    let status = 'stopped';
    let settled = false;
    let forceTimer;
    let giveUpTimer;
    const finish = () => {
      if (settled) return;
      settled = true;
      clearTimeout(forceTimer);
      clearTimeout(giveUpTimer);
      child.removeListener('exit', finish);
      resolvePromise({ status });
    };
    child.once('exit', finish);
    let accepted = true;
    try {
      accepted = terminate(child, false, platform) !== false;
    } catch {
      accepted = false;
    }
    const escalate = () => {
      if (settled) return;
      status = 'forced';
      try {
        terminate(child, true, platform);
      } catch {
        // Fall through to the survival report.
      }
      giveUpTimer = setTimeout(() => {
        if (settled) return;
        status = 'forced-unconfirmed';
        finish();
      }, forceWaitMs);
    };
    forceTimer = setTimeout(escalate, accepted ? waitMs : 0);
  });
}

export function stopReport({ startedAt, stoppedAt = Date.now(), code, reason, children = [], results = [] }) {
  return {
    version: 1,
    startedAt: new Date(startedAt).toISOString(),
    stoppedAt: new Date(stoppedAt).toISOString(),
    exitCode: code,
    reason: reason ?? null,
    children: results.map((result, index) => ({
      label: index === 0 ? 'backend' : index === 1 ? 'frontend' : `child-${index}`,
      spawnfile: children[index]?.spawnfile ?? null,
      status: result.status,
    })),
  };
}

export function writeStopReport(directory, report) {
  mkdirSync(directory, { recursive: true });
  const file = join(directory, `stop-${report.stoppedAt.replace(/[:.]/g, '-')}.json`);
  writeFileSync(file, `${JSON.stringify(report, null, 2)}\n`);
  return file;
}

export function installShutdownHandlers({
  children, shutdown, stopping = () => false, processEmitter = process,
}) {
  const removals = [];
  for (const child of children) {
    const onError = error => {
      if (!stopping()) shutdown(1, `CHILD_SPAWN_FAILED ${child.spawnfile} ${error.code ?? error.message}`);
    };
    const onExit = (code, signal) => {
      if (!stopping()) shutdown(1, `CHILD_EXITED ${child.spawnfile} code=${code} signal=${signal}`);
    };
    child.once('error', onError);
    child.once('exit', onExit);
    removals.push(() => child.removeListener('error', onError), () => child.removeListener('exit', onExit));
  }
  for (const signal of ['SIGINT', 'SIGTERM']) {
    const onSignal = () => shutdown(signal === 'SIGTERM' ? 143 : 130, 'Stopping AUTHORITY PRO local processes.');
    processEmitter.on(signal, onSignal);
    removals.push(() => processEmitter.removeListener(signal, onSignal));
  }
  return () => {
    for (const remove of removals) remove();
  };
}

async function main(args) {
  const startedAt = Date.now();
  parseArguments(args);
  const { jdk, state } = await preflight();
  process.stdout.write(`Preflight OK: JDK ${jdk.home} (${jdk.source}), environment ${state.id}\n`);

  const environment = spawnSync(process.execPath, [join(root, 'tools', 'local-environment.mjs'), 'start'],
    { cwd: root, stdio: 'inherit', windowsHide: true });
  if (environment.status !== 0) throw new Error('ENVIRONMENT_START_FAILED see the message above');

  const childEnvironment = sanitizedEnvironment(process.env, jdk.home);
  const children = [
    launch('backend', join(jdk.home, 'bin', 'java.exe'), [
      '-Xmx256m', '-XX:MaxMetaspaceSize=128m', '-Djava.awt.headless=true', '-jar', backendJar,
    ], { cwd: root, env: childEnvironment }),
    launch('frontend', process.execPath, [
      angularCli, 'serve', '--host', host, '--port', String(frontendPort),
    ], { cwd: join(root, 'frontend'), env: sanitizedEnvironment(process.env, jdk.home) }),
  ];

  let stopping = false;
  const shutdown = async (code, reason) => {
    if (stopping) return;
    stopping = true;
    if (reason) process.stderr.write(`${reason}\n`);
    const results = await Promise.all(children.map(child => stopChild(child)));
    if (results.some(result => result.status === 'forced-unconfirmed')) {
      process.stderr.write('CHILD_STOP_INCOMPLETE a child process tree may still be running\n');
    }
    try {
      writeStopReport(evidenceDir, stopReport({ startedAt, code, reason, children, results }));
    } catch (error) {
      process.stderr.write(`STOP_REPORT_FAILED ${error.message}\n`);
    }
    process.exit(code);
  };

  installShutdownHandlers({ children, shutdown, stopping: () => stopping });

  try {
    await waitFor(`${BACKEND_URL}/actuator/health/liveness`, { timeoutMs: 90000 });
    await waitFor(`${FRONTEND_URL}/`, { timeoutMs: 180000 });
  } catch (error) {
    await shutdown(1, error.message);
    return;
  }
  process.stdout.write(`Backend  ${BACKEND_URL} (liveness)\n`);
  process.stdout.write(`Frontend ${FRONTEND_URL}\n`);
  process.stdout.write(`PostgreSQL ${host}:5434 (dedicated, verified)\n`);
  process.stdout.write('Press Ctrl+C to stop both processes.\n');
}

if (process.argv[1] && pathToFileURL(resolve(process.argv[1])).href === import.meta.url) {
  main(process.argv.slice(2)).catch(error => {
    process.stderr.write(`DEV_UP_REFUSED ${String(error.message).slice(0, 300)}\n`);
    process.exitCode = 2;
  });
}
