import assert from 'node:assert/strict';
import { spawn, spawnSync } from 'node:child_process';
import { existsSync, readFileSync } from 'node:fs';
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

async function waitFor(url, { timeoutMs, fetchImpl = fetch }) {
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

function stopChild(child, graceful) {
  if (child.exitCode !== null || child.signalCode !== null) return Promise.resolve();
  return new Promise(resolvePromise => {
    const finish = () => resolvePromise();
    child.once('exit', finish);
    if (!graceful) {
      if (process.platform === 'win32') {
        spawnSync('taskkill.exe', ['/pid', String(child.pid), '/T'], { windowsHide: true, stdio: 'ignore' });
      } else {
        child.kill('SIGINT');
      }
    }
    setTimeout(() => {
      if (child.exitCode === null && child.signalCode === null) {
        if (process.platform === 'win32') {
          spawnSync('taskkill.exe', ['/pid', String(child.pid), '/T', '/F'], { windowsHide: true, stdio: 'ignore' });
        } else {
          child.kill('SIGKILL');
        }
      }
      resolvePromise();
    }, 8000);
  });
}

async function main(args) {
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
  const shutdown = async (code, reason, graceful = false) => {
    if (stopping) return;
    stopping = true;
    if (reason) process.stderr.write(`${reason}\n`);
    await Promise.all(children.map(child => stopChild(child, graceful)));
    process.exit(code);
  };

  for (const child of children) {
    child.once('exit', (code, signal) => {
      if (!stopping) shutdown(1, `CHILD_EXITED ${child.spawnfile} code=${code} signal=${signal}`);
    });
  }
  for (const signal of ['SIGINT', 'SIGTERM']) {
    process.on(signal, () => shutdown(130, 'Stopping AUTHORITY PRO local processes.', true));
  }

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
