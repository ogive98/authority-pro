import assert from 'node:assert/strict';
import { readFileSync, readdirSync, statSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { test } from 'node:test';
import * as slice0Validator from './level-c-records-validator.mjs';
import {
  EVIDENCE_REQUIRED_OUTCOMES, LIFECYCLE_STATES, MAX_RECORD_BYTES, MIN_DEPRECATION_DAYS, PACKAGE_OUTCOMES,
  RECORD_FORMATS, TUPLE_OUTCOMES, UI_CONTRIBUTION_KINDS,
  validateCompatibilityTuples, validateLifecycleTransition, validateMigrationPlanRecord, validatePackageRecord,
  validateTupleRecord, validateUiContribution,
} from './level-c-records-validator.mjs';
import { LIFECYCLE_STATES as DIALECT_LIFECYCLE_STATES } from './catalogue-record-validator.mjs';
import * as slice0Fixtures from './level-c-slice0-fixtures.mjs';
import {
  L01, M01, P01, SLICE0_FIXTURES, T01, TC1, TC2, U01,
} from './level-c-slice0-fixtures.mjs';
import { manifestErrors, readJson, root } from './validate-docs.mjs';

const clone = (value) => structuredClone(value);
const hasError = (result, code, path) => result.errors.some((error) => error.code === code && (path === undefined || error.path === path));
const deepFreeze = (value) => {
  if (value && typeof value === 'object') {
    Object.freeze(value);
    for (const item of Object.values(value)) deepFreeze(item);
  }
  return value;
};

const VALIDATORS = Object.freeze({
  tuple: validateTupleRecord,
  migrationPlan: validateMigrationPlanRecord,
  lifecycleTransition: validateLifecycleTransition,
  uiContribution: validateUiContribution,
  package: validatePackageRecord,
});

const VALID_RECORDS = Object.freeze({
  tuple: T01,
  migrationPlan: M01,
  lifecycleTransition: L01,
  uiContribution: U01,
  package: P01,
});

const OVERSIZE_TARGET = Object.freeze({
  tuple: (record) => ({ ...record, evidenceRefs: Array.from({ length: 40 }, (_, index) => `${'x'.repeat(1900)}${index}`) }),
  migrationPlan: (record) => ({ ...record, dataSteps: Array.from({ length: 40 }, (_, index) => `${'x'.repeat(1900)}${index}`) }),
  lifecycleTransition: (record) => ({ ...record, guardRefs: Array.from({ length: 40 }, (_, index) => `${'x'.repeat(1900)}${index}`) }),
  uiContribution: (record) => ({ ...record, id: `a.${'x'.repeat(70 * 1024)}` }),
  package: (record) => ({ ...record, dependencyRefs: Array.from({ length: 40 }, (_, index) => `${'x'.repeat(1900)}${index}`) }),
});

const PROHIBITED_TARGET = Object.freeze({
  tuple: (record, value) => ({ ...record, evidenceRefs: [value] }),
  migrationPlan: (record, value) => ({ ...record, ownerApprovalRef: value }),
  lifecycleTransition: (record, value) => ({ ...record, guardRefs: [value] }),
  uiContribution: (record, value) => ({ ...record, permission: value }),
  package: (record, value) => ({ ...record, provenanceRef: value }),
});

function collectFiles(directory) {
  const files = [];
  for (const entry of readdirSync(directory)) {
    const full = join(directory, entry);
    if (statSync(full).isDirectory()) files.push(...collectFiles(full));
    else files.push(full);
  }
  return files;
}

test('slice 0 — every inert fixture produces its expected outcome', () => {
  assert.ok(SLICE0_FIXTURES.length >= 35);
  for (const fixture of SLICE0_FIXTURES) {
    const result = VALIDATORS[fixture.kind](clone(fixture.record));
    assert.equal(result.ok, fixture.ok, `${fixture.name} ok`);
    if (!fixture.ok) {
      assert.ok(hasError(result, fixture.code, fixture.path), `${fixture.name} expected ${fixture.code} at ${fixture.path}; got ${JSON.stringify(result.errors)}`);
    }
    assert.deepEqual(Object.keys(result).sort(), ['errors', 'ok']);
  }
  assert.deepEqual(Object.keys(VALIDATORS).sort(), ['lifecycleTransition', 'migrationPlan', 'package', 'tuple', 'uiContribution']);
});

test('slice 0 — tuple evidence is required for positive outcomes and never defaulted', () => {
  assert.deepEqual([...EVIDENCE_REQUIRED_OUTCOMES].sort(), ['compatible', 'compatible with warnings', 'deprecated', 'requires migration']);
  for (const outcome of EVIDENCE_REQUIRED_OUTCOMES) {
    const result = validateTupleRecord({ ...clone(T01), outcome, evidenceRefs: [] });
    assert.equal(result.ok, false, outcome);
    assert.ok(hasError(result, 'EVIDENCE_REQUIRED', 'evidenceRefs'), outcome);
  }
  for (const outcome of ['incompatible', 'unsupported']) {
    const result = validateTupleRecord({ ...clone(T01), outcome, evidenceRefs: [] });
    assert.equal(result.ok, true, outcome);
  }
  const noDefault = clone(T01);
  delete noDefault.outcome;
  const missing = validateTupleRecord(noDefault);
  assert.equal(missing.ok, false);
  assert.ok(hasError(missing, 'MISSING_FIELD', 'outcome'));
  const badDate = validateTupleRecord({ ...clone(T01), recordedAt: '2026-02-30' });
  assert.equal(badDate.ok, false);
  assert.ok(hasError(badDate, 'INVALID_DATE', 'recordedAt'));
});

test('slice 0 — conflicting compatibility tuples fail closed with CONTRACT_INCOMPATIBLE', () => {
  const conflict = validateCompatibilityTuples([clone(TC1), clone(TC2)]);
  assert.equal(conflict.ok, false);
  assert.ok(hasError(conflict, 'CONTRACT_INCOMPATIBLE', '[1].outcome'));
  const identicalDuplicate = validateCompatibilityTuples([clone(TC1), clone(TC1)]);
  assert.equal(identicalDuplicate.ok, true);
  const distinctAxes = validateCompatibilityTuples([clone(TC1), clone(T01)]);
  assert.equal(distinctAxes.ok, true);
  const differentDataSchema = validateCompatibilityTuples([clone(TC1), { ...clone(TC1), dataSchemaVersion: '2.0.0' }]);
  assert.equal(differentDataSchema.ok, true);
  const invalidList = validateCompatibilityTuples('not-an-array');
  assert.equal(invalidList.ok, false);
  assert.ok(hasError(invalidList, 'INVALID_TUPLE_LIST', ''));
  const mixed = validateCompatibilityTuples([{ ...clone(TC1), platformVersion: 'latest' }, clone(TC1)]);
  assert.equal(mixed.ok, false);
  assert.ok(hasError(mixed, 'INVALID_VERSION', '[0].platformVersion'));
});

test('slice 0 — deprecation window floor is 180 days and dates must be real', () => {
  assert.equal(MIN_DEPRECATION_DAYS, 180);
  assert.equal(validateMigrationPlanRecord(clone(M01)).ok, true);
  assert.equal(validateMigrationPlanRecord({ ...clone(M01), windowEndsAt: '2027-06-14' }).ok, false);
  assert.ok(hasError(validateMigrationPlanRecord({ ...clone(M01), windowEndsAt: '2027-06-14' }), 'DEPRECATION_WINDOW_TOO_SHORT', 'windowEndsAt'));
  const boundary = { ...clone(M01), deprecationDeclaredAt: '2027-01-01', windowEndsAt: '2027-06-30' };
  assert.equal(validateMigrationPlanRecord(boundary).ok, true);
  const oneDayShort = { ...clone(M01), deprecationDeclaredAt: '2027-01-01', windowEndsAt: '2027-06-29' };
  assert.equal(validateMigrationPlanRecord(oneDayShort).ok, false);
  const impossible = { ...clone(M01), windowEndsAt: '2027-02-30' };
  assert.ok(hasError(validateMigrationPlanRecord(impossible), 'INVALID_DATE', 'windowEndsAt'));
  const reversed = { ...clone(M01), windowEndsAt: '2026-12-01' };
  assert.ok(hasError(validateMigrationPlanRecord(reversed), 'DEPRECATION_WINDOW_TOO_SHORT', 'windowEndsAt'));
});

test('slice 0 — migration plans require a higher major and reference-only data steps', () => {
  const equalVersions = { ...clone(M01), toVersion: clone(M01).fromVersion };
  assert.ok(hasError(validateMigrationPlanRecord(equalVersions), 'MAJOR_VERSION_REQUIRED', 'toVersion'));
  const lowerMajor = { ...clone(M01), toVersion: '0.9.0' };
  assert.ok(hasError(validateMigrationPlanRecord(lowerMajor), 'MAJOR_VERSION_REQUIRED', 'toVersion'));
  const sql = { ...clone(M01), dataSteps: ['DELETE FROM sales_orders'] };
  assert.ok(hasError(validateMigrationPlanRecord(sql), 'INVALID_REFERENCE', 'dataSteps[0]'));
  const inline = { ...clone(M01), dataSteps: ['V11__add.sql; drop table x'] };
  assert.ok(hasError(validateMigrationPlanRecord(inline), 'INVALID_REFERENCE', 'dataSteps[0]'));
  const noDataSteps = { ...clone(M01), dataSteps: [] };
  assert.equal(validateMigrationPlanRecord(noDataSteps).ok, true);
  const noConsumerAction = { ...clone(M01), consumerActions: [] };
  assert.ok(hasError(validateMigrationPlanRecord(noConsumerAction), 'CONSUMER_ACTION_REQUIRED', 'consumerActions'));
});

test('slice 0 — lifecycle transitions are metadata-only over the nine closed states', () => {
  assert.deepEqual(LIFECYCLE_STATES, DIALECT_LIFECYCLE_STATES);
  assert.equal(LIFECYCLE_STATES.length, 9);
  assert.equal(validateLifecycleTransition(clone(L01)).ok, true);
  for (const fromState of LIFECYCLE_STATES) {
    const toState = LIFECYCLE_STATES.find((state) => state !== fromState);
    assert.equal(validateLifecycleTransition({ ...clone(L01), fromState, toState }).ok, true, `${fromState} -> ${toState}`);
  }
  const unknownFrom = validateLifecycleTransition({ ...clone(L01), fromState: 'Installed' });
  assert.ok(hasError(unknownFrom, 'INVALID_ENUM', 'fromState'));
});

test('slice 0 — UI contributions mirror the frozen manifest uiContribution entry', () => {
  const schema = JSON.parse(readFileSync(resolve(root, 'docs/14-TEMPLATES/MODULE-MANIFEST.schema.json'), 'utf8'));
  const definition = schema.$defs.uiContribution;
  assert.deepEqual(definition.required, ['id', 'kind', 'routeKey', 'permission']);
  assert.equal(definition.properties.kind.const, 'navigation');
  assert.deepEqual([...UI_CONTRIBUTION_KINDS], ['navigation']);
  assert.equal(definition.properties.id.$ref, '#/$defs/contractId');
  assert.equal(definition.properties.routeKey.$ref, '#/$defs/contractId');
  assert.equal(definition.properties.permission.$ref, '#/$defs/permissionId');
  assert.equal(schema.$defs.contractId.pattern, '^[a-z][a-z0-9]*(?:[.-][a-z0-9]+)+$');
  assert.equal(schema.$defs.contractId.minLength, 3);
  assert.equal(schema.$defs.contractId.maxLength, 128);
  assert.equal(schema.$defs.permissionId.pattern, '^[a-z][a-z0-9_]*(?:\\.[a-z][a-z0-9_]*)+$');
  assert.deepEqual(validateUiContribution(clone(U01)).errors, []);
  const template = readJson('MODULE-MANIFEST-TEMPLATE.json');
  const accepted = clone(template);
  accepted.permissions = [...(template.permissions ?? []), { id: 'sales.order.read', scope: 'company' }];
  accepted.ui = { contributions: [clone(U01)] };
  assert.deepEqual(manifestErrors(accepted), []);
  const refused = clone(accepted);
  refused.ui = { contributions: [{ ...clone(U01), kind: 'panel' }] };
  assert.ok(manifestErrors(refused).length > 0);
  const undeclaredPermission = clone(template);
  undeclaredPermission.ui = { contributions: [clone(U01)] };
  assert.ok(manifestErrors(undeclaredPermission).length > 0);
  const unknownField = validateUiContribution({ ...clone(U01), label: 'Orders' });
  assert.ok(hasError(unknownField, 'UNKNOWN_FIELD', 'label'));
  const shortId = validateUiContribution({ ...clone(U01), id: 'ab' });
  assert.ok(hasError(shortId, 'INVALID_IDENTIFIER', 'id'));
  const scriptScheme = validateUiContribution({ ...clone(U01), routeKey: 'javascript:alert(1)' });
  assert.ok(hasError(scriptScheme, 'INVALID_IDENTIFIER', 'routeKey'));
  assert.ok(hasError(scriptScheme, 'PROHIBITED_CONTENT', 'routeKey'));
});

test('slice 0 — package records keep provenance, outcome and code list consistent', () => {
  assert.deepEqual([...PACKAGE_OUTCOMES], ['PASS', 'REJECT']);
  assert.equal(validatePackageRecord(clone(P01)).ok, true);
  const rejectedWithCode = { ...clone(P01), validationOutcome: 'REJECT', codeList: ['PERMISSION_UNDECLARED'] };
  assert.equal(validatePackageRecord(rejectedWithCode).ok, true);
  const passWithCode = validatePackageRecord({ ...clone(P01), codeList: ['PERMISSION_UNDECLARED'] });
  assert.ok(hasError(passWithCode, 'OUTCOME_CODE_CONFLICT', 'codeList'));
  const rejectNoCode = validatePackageRecord({ ...clone(P01), validationOutcome: 'REJECT', codeList: [] });
  assert.ok(hasError(rejectNoCode, 'CODE_REQUIRED', 'codeList'));
  const blankProvenance = validatePackageRecord({ ...clone(P01), provenanceRef: '   ' });
  assert.ok(hasError(blankProvenance, 'PROVENANCE_REQUIRED', 'provenanceRef'));
  const badCode = validatePackageRecord({ ...clone(P01), validationOutcome: 'REJECT', codeList: ['permission undeclared'] });
  assert.ok(hasError(badCode, 'INVALID_FIELD', 'codeList[0]'));
  const noProvenance = clone(P01);
  delete noProvenance.provenanceRef;
  assert.ok(hasError(validatePackageRecord(noProvenance), 'MISSING_FIELD', 'provenanceRef'));
});

test('slice 0 — every validator rejects non-objects, unknown root fields and oversized records', () => {
  for (const [kind, validate] of Object.entries(VALIDATORS)) {
    for (const bad of [null, undefined, 'text', 42, []]) {
      const result = validate(bad);
      assert.equal(result.ok, false, `${kind} ${String(bad)}`);
      assert.ok(hasError(result, 'INVALID_RECORD', ''), `${kind} ${String(bad)}`);
    }
    const unknown = validate({ ...clone(VALID_RECORDS[kind]), customField: 'x' });
    assert.equal(unknown.ok, false, kind);
    assert.ok(hasError(unknown, 'UNKNOWN_FIELD', 'customField'), kind);
    const oversized = validate(OVERSIZE_TARGET[kind](clone(VALID_RECORDS[kind])));
    assert.equal(oversized.ok, false, kind);
    assert.ok(Buffer.byteLength(JSON.stringify(OVERSIZE_TARGET[kind](clone(VALID_RECORDS[kind]))), 'utf8') > MAX_RECORD_BYTES);
    assert.ok(hasError(oversized, 'RECORD_OVERSIZED', ''), kind);
  }
});

test('slice 0 — prohibited content is rejected in every record kind', () => {
  const secret = `ghp_${'a'.repeat(32)}`;
  for (const [kind, validate] of Object.entries(VALIDATORS)) {
    const result = validate(PROHIBITED_TARGET[kind](clone(VALID_RECORDS[kind]), secret));
    assert.equal(result.ok, false, kind);
    assert.ok(result.errors.some((error) => error.code === 'PROHIBITED_CONTENT'), kind);
  }
  const scriptInAction = { ...clone(M01), consumerActions: ['Run javascript:alert(1) to migrate.'] };
  assert.ok(hasError(validateMigrationPlanRecord(scriptInAction), 'PROHIBITED_CONTENT', 'consumerActions[0]'));
  const remoteInSteps = { ...clone(M01), dataSteps: ['https://example.com/migrate.js'] };
  assert.ok(hasError(validateMigrationPlanRecord(remoteInSteps), 'PROHIBITED_CONTENT', 'dataSteps[0]'));
});

test('slice 0 — validators never mutate input and are deterministic', () => {
  for (const [kind, validate] of Object.entries(VALIDATORS)) {
    const frozen = deepFreeze(clone(VALID_RECORDS[kind]));
    const before = JSON.stringify(frozen);
    const first = validate(frozen);
    const second = validate(frozen);
    assert.deepEqual(first, second, kind);
    assert.equal(JSON.stringify(frozen), before, kind);
    assert.equal(first.ok, true, kind);
  }
  const frozenConflict = deepFreeze([clone(TC1), clone(TC2)]);
  const first = validateCompatibilityTuples(frozenConflict);
  const second = validateCompatibilityTuples(frozenConflict);
  assert.deepEqual(first, second);
});

test('slice 0 — tooling stays test-only, inert and outside application code', () => {
  const source = readFileSync(resolve(root, 'tools/level-c-records-validator.mjs'), 'utf8');
  assert.equal(/^\s*import\s/m.test(source), false);
  for (const token of ['eval(', 'new Function', 'require(', 'import(']) assert.equal(source.includes(token), false, `unexpected token ${token}`);
  const exported = Object.keys(slice0Validator);
  for (const name of ['validateTupleRecord', 'validateCompatibilityTuples', 'validateMigrationPlanRecord', 'validateLifecycleTransition', 'validateUiContribution', 'validatePackageRecord']) {
    assert.ok(exported.includes(name), name);
  }
  for (const name of exported) {
    assert.equal(/load|activate|install|execute|register|write|parse/i.test(name), false, `unexpected export ${name}`);
  }
  const fixtureNames = Object.keys(slice0Fixtures);
  for (const name of fixtureNames) {
    assert.notEqual(typeof slice0Fixtures[name], 'function', `fixture module must stay data-only: ${name}`);
  }
  const forbidden = ['level-c-records-validator', 'level-c-slice0-fixtures', 'level-c-fixtures'];
  for (const directory of ['backend/src/main', 'frontend/src']) {
    for (const file of collectFiles(resolve(root, directory))) {
      if (!/\.(?:java|kt|ts|html|json|xml|properties|yml|yaml|sql)$/i.test(file)) continue;
      const content = readFileSync(file, 'utf8');
      for (const token of forbidden) assert.equal(content.includes(token), false, `${file} must not reference ${token}`);
    }
  }
});

test('slice 0 — record format constants are fixed', () => {
  assert.deepEqual(RECORD_FORMATS.tuple, { name: 'authority-compatibility-tuple', version: '0.1.0' });
  assert.deepEqual(RECORD_FORMATS.migrationPlan, { name: 'authority-migration-plan', version: '0.1.0' });
  assert.deepEqual([...TUPLE_OUTCOMES], ['compatible', 'compatible with warnings', 'requires migration', 'incompatible', 'deprecated', 'unsupported']);
  assert.equal(MAX_RECORD_BYTES, 64 * 1024);
  assert.equal(TUPLE_OUTCOMES.length, 6);
  const schema = JSON.parse(readFileSync(resolve(root, 'docs/14-TEMPLATES/MODULE-MANIFEST.schema.json'), 'utf8'));
  assert.equal(schema.$defs.uiContribution.properties.kind.const, 'navigation');
});
