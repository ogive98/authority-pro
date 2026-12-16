import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { createHash, randomUUID } from 'node:crypto';
import { mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { freemem } from 'node:os';
import { dirname, join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';
import { accessLocalEnvironment } from './local-environment.mjs';
import { COPY_DATABASE, COPY_EVIDENCE_DIRECTORY, assertEligibleDatabase, verifyLiveCopyMarker } from './copy-target.mjs';

const root = dirname(dirname(fileURLToPath(import.meta.url)));
const evidenceDirectory = join(root, 'tmp', 'identity-lifecycle');
const jar = join(root, 'backend/target/authority-pro-backend-0.0.1-SNAPSHOT.jar');
const receipt = join(root, 'backend/target/packaged-artifact.sha256');
const java = join(root, 'tmp/l02/tooling/jdk-21.0.13+9/bin/java.exe');
const provisioner = 'authority_pro_provisioner';
const activationKey = 'AUTHORITY_PRO_IDENTITY_LIFECYCLE';
const activationValue = 'execute';

// Only the disposable packaged-evidence database may receive a lifecycle change.
export const ELIGIBLE_DATABASES = Object.freeze(['authority_pro_l07_ui_test']);
export const ACTIONS = Object.freeze(['disable', 'enable']);
const loginPattern = /^[a-z0-9][a-z0-9._@-]{2,127}$/;

export function parseArguments(args, evidenceDirectory = COPY_EVIDENCE_DIRECTORY) {
  assert.ok(Array.isArray(args), 'Arguments must be an array');
  const parsed = { execute: false };
  for (let index = 0; index < args.length; index++) {
    const flag = args[index];
    if (flag === '--execute') {
      assert.equal(parsed.execute, false, '--execute is given once');
      parsed.execute = true;
    } else if (flag === '--database' || flag === '--account' || flag === '--action') {
      const key = flag.slice(2);
      assert.equal(parsed[key], undefined, `${flag} is given once`);
      assert.ok(args[index + 1] !== undefined, `${flag} requires a value`);
      parsed[key] = args[++index];
    } else {
      throw new Error(`Unexpected lifecycle argument ${String(flag).slice(0, 40)}`);
    }
  }
  assert.equal(parsed.execute, true, 'IDENTITY_LIFECYCLE_REFUSED --execute is required; no change was made');
  assertEligibleDatabase(parsed.database, ELIGIBLE_DATABASES, 'IDENTITY_LIFECYCLE_REFUSED', evidenceDirectory);
  assert.match(parsed.account ?? '', loginPattern, 'IDENTITY_LIFECYCLE_REFUSED --account must be a normalized login');
  assert.ok(ACTIONS.includes(parsed.action), 'IDENTITY_LIFECYCLE_REFUSED --action must be disable or enable');
  return parsed;
}

export function requireActivation(execute, environment = process.env) {
  if (!execute) return false;
  assert.equal(environment[activationKey], activationValue,
    `IDENTITY_LIFECYCLE_DISABLED set ${activationKey}=${activationValue} to activate; no change was made`);
  return true;
}

export function parseOutcome(text, action) {
  assert.ok(ACTIONS.includes(action), 'Only disable or enable have a packaged outcome');
  const expected = action === 'disable' ? 'ACCOUNT_DISABLED' : 'ACCOUNT_ENABLED';
  const match = new RegExp(`^${expected} sessions=(0|[1-9][0-9]*) revision=([1-9][0-9]*)$`)
    .exec(String(text).trim());
  if (!match) throw new Error('IDENTITY_LIFECYCLE_REFUSED unexpected packaged output; raw output withheld');
  return {
    status: action === 'disable' ? 'disabled' : 'active',
    sessions: Number(match[1]),
    revision: Number(match[2]),
  };
}

export function sanitizedEnvironment(environment = process.env) {
  return Object.fromEntries(Object.entries(environment).filter(([key]) =>
    !/^(AUTHORITY_PRO_|SPRING_|SERVER_|MANAGEMENT_|PG|FLYWAY_|JDBC_|HIKARI_|DATABASE_|DB_|COMPOSE_)/i.test(key)
    && !/^(JAVA_HOME|JAVA_TOOL_OPTIONS|JDK_JAVA_OPTIONS|_JAVA_OPTIONS|JAVA_OPTS|CLASSPATH|MAVEN_OPTS|MAVEN_ARGS|NODE_OPTIONS|NODE_PATH)$/i.test(key)));
}

function packaged(parsed) {
  const { passwords } = accessLocalEnvironment();
  if (parsed.database === COPY_DATABASE) {
    verifyLiveCopyMarker(COPY_DATABASE, passwords.authority_pro_operator, 'IDENTITY_LIFECYCLE_REFUSED');
  }
  const password = passwords[provisioner];
  assert.ok(typeof password === 'string' && password.length >= 32,
    'IDENTITY_LIFECYCLE_REFUSED the provisioner password is missing from the store');
  assert.ok(freemem() >= 640 * 1024 * 1024,
    'IDENTITY_LIFECYCLE_REFUSED insufficient free host memory; no change was attempted');
  const digest = createHash('sha256').update(readFileSync(jar)).digest('hex');
  assert.equal(readFileSync(receipt, 'utf8').trim(), digest,
    'IDENTITY_LIFECYCLE_REFUSED packaged artifact receipt mismatch; run the backend verification first');
  const input = Buffer.from(`${password}\n${parsed.account}\n`);
  let result;
  try {
    result = spawnSync(java, ['-Xmx256m', '-XX:MaxMetaspaceSize=128m', '-Djava.awt.headless=true',
      '-XX:-CreateCoredumpOnCrash', '-XX:ErrorFile=NUL', '-jar', jar], {
      cwd: root, windowsHide: true, timeout: 90000, maxBuffer: 64 * 1024, input,
      env: { ...sanitizedEnvironment(), AUTHORITY_PRO_MODE: `${parsed.action}-local`,
        AUTHORITY_PRO_DATABASE: parsed.database },
    });
  } finally {
    input.fill(0);
  }
  try {
    assert.ok(!result.error && result.status === 0 && result.signal === null,
      'IDENTITY_LIFECYCLE_REFUSED packaged command failed; raw output withheld');
    return { outcome: parseOutcome(result.stdout.toString('utf8'), parsed.action), digest };
  } finally {
    result.stdout.fill(0);
    result.stderr.fill(0);
  }
}

async function main(args) {
  const parsed = parseArguments(args);
  requireActivation(parsed.execute);
  const { outcome, digest } = packaged(parsed);
  const runId = randomUUID();
  mkdirSync(evidenceDirectory, { recursive: true, mode: 0o700 });
  writeFileSync(join(evidenceDirectory, `run-${runId}.json`), `${JSON.stringify({
    version: 1, runId, database: parsed.database, account: parsed.account, action: parsed.action,
    outcome, artifactSha256: digest, createdAt: new Date().toISOString(),
  }, null, 2)}\n`, { flag: 'wx', mode: 0o600 });
  console.log(`IDENTITY_LIFECYCLE_OK database=${parsed.database} account=${parsed.account} `
    + `status=${outcome.status} sessions=${outcome.sessions} revision=${outcome.revision}`);
  console.log(`IDENTITY_LIFECYCLE_EVIDENCE tmp/identity-lifecycle/run-${runId}.json`);
}

if (process.argv[1] && pathToFileURL(process.argv[1]).href === import.meta.url) {
  main(process.argv.slice(2)).catch(error => {
    console.error(error instanceof assert.AssertionError || /^IDENTITY_LIFECYCLE_/.test(error.message)
      ? error.message : 'IDENTITY_LIFECYCLE_REFUSED no change was made');
    process.exitCode = 2;
  });
}
