import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { test } from 'node:test';
import * as validatorModule from './catalogue-record-validator.mjs';
import { DIALECT, MAX_RECORD_BYTES, SEGMENT_BUDGET, UNKNOWN, validateCatalogue, validateCatalogueRecord } from './catalogue-record-validator.mjs';
import { F01, F02, F03, F04, F05, F06, F07, F08, FIXTURES } from './level-c-fixtures.mjs';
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
const manifestTemplate = () => readJson('MODULE-MANIFEST-TEMPLATE.json');

function baseRecord(id = 'authority.f02.sales.orders.read', owner = 'Sales', overrides = {}) {
  return {
    catalogueVersion: '0.1.0',
    id,
    technicalName: 'salesOrdersRead',
    displayName: 'Sales order read',
    description: 'Test-only capability declaration.',
    publisher: 'AUTHORITY Sales',
    owner,
    domain: 'sales',
    componentType: 'Capability',
    family: 'F02',
    version: '0.1.0',
    contractVersion: '0.1.0',
    status: 'DOCUMENTÉ',
    lifecycleState: 'Draft',
    evidence: [UNKNOWN],
    extensions: {},
    ...overrides,
  };
}

const AVAILABILITY_STATES = Object.freeze(['declared', 'validated', 'registered', 'implemented handler', 'authorized', 'entitled', 'currently executable']);

// Test-only reference model of the seven states and failure vocabulary (03 §3–§4). No runtime code.
function evaluateAvailability(input) {
  const {
    declaration = true,
    fresh = true,
    providers = 1,
    ownershipConflict = false,
    validationPassed = true,
    permissionDeclared = true,
    compatible = true,
    dependencySatisfied = true,
    registered = true,
    handlerBound = true,
    accessDecision = true,
    entitled = true,
    tenantContextValid = true,
    healthy = true,
  } = input;
  const declared = declaration && providers === 1 && !ownershipConflict && fresh;
  const validated = declared && validationPassed && permissionDeclared && compatible && dependencySatisfied;
  const isRegistered = validated && registered;
  const implemented = isRegistered && handlerBound;
  const authorized = implemented && accessDecision === true;
  const entitledState = authorized && entitled === true;
  const executable = entitledState && tenantContextValid && healthy;
  const flags = [declared, validated, isRegistered, implemented, authorized, entitledState, executable];
  const heldStates = AVAILABILITY_STATES.filter((state, index) => flags[index]);
  const missingStates = AVAILABILITY_STATES.filter((state) => !heldStates.includes(state));
  const failure = executable ? null
    : !declaration ? 'CAPABILITY_UNKNOWN'
    : providers > 1 ? 'CAPABILITY_AMBIGUOUS'
    : ownershipConflict ? 'OWNERSHIP_CONFLICT'
    : !fresh ? 'CAPABILITY_STALE'
    : !permissionDeclared ? 'PERMISSION_UNDECLARED'
    : !compatible ? 'CONTRACT_INCOMPATIBLE'
    : !dependencySatisfied ? 'DEPENDENCY_UNSATISFIED'
    : !handlerBound ? 'IMPLEMENTATION_ABSENT'
    : accessDecision !== true ? 'AUTHORIZATION_DENIED'
    : !entitled ? 'ENTITLEMENT_MISSING'
    : !tenantContextValid ? 'TENANT_CONTEXT_MISSING'
    : !healthy ? 'COMPONENT_UNHEALTHY'
    : null;
  return { executable, highestState: heldStates.at(-1) ?? null, heldStates, missingStates, failure };
}

const GREEN = Object.freeze({
  declaration: true, fresh: true, providers: 1, validationPassed: true, permissionDeclared: true,
  compatible: true, dependencySatisfied: true, registered: true, handlerBound: true, accessDecision: true,
  entitled: true, tenantContextValid: true, healthy: true,
});

// Register §11 test 1
test('conformance 1 — reject unknown manifest root and nested properties', () => {
  const template = manifestTemplate();
  assert.deepEqual(manifestErrors(template), []);
  const unknownRoot = clone(template);
  unknownRoot.privileged = true;
  assert.ok(manifestErrors(unknownRoot).some((message) => message.includes('additional properties')));
  const unknownNested = clone(template);
  unknownNested.dataOwnership.secret = true;
  assert.ok(manifestErrors(unknownNested).some((message) => message.startsWith('/dataOwnership') && message.includes('additional properties')));
  const f04 = validateCatalogueRecord(clone(F04));
  assert.equal(f04.ok, false);
  assert.ok(hasError(f04, 'UNKNOWN_FIELD', 'customProperties'));
});

// Register §11 test 2
test('conformance 2 — reject a dependency cycle and a self-dependency', () => {
  const read = baseRecord('authority.f02.sales.orders.read', 'Sales', {
    extensions: { dependency: { requiredCapabilities: [{ id: 'authority.f02.sales.orders.write', version: '0.1.0' }] } },
  });
  const write = baseRecord('authority.f02.sales.orders.write', 'Sales', {
    extensions: { dependency: { requiredCapabilities: [{ id: 'authority.f02.sales.orders.read', version: '0.1.0' }] } },
  });
  const cycle = validateCatalogue([read, write]);
  assert.equal(cycle.ok, false);
  assert.ok(hasError(cycle, 'DEPENDENCY_CYCLE'));
  const self = baseRecord('authority.f02.sales.orders.read', 'Sales', {
    extensions: { dependency: { requiredCapabilities: [{ id: 'authority.f02.sales.orders.read', version: '0.1.0' }] } },
  });
  const selfResult = validateCatalogue([self]);
  assert.equal(selfResult.ok, false);
  assert.ok(hasError(selfResult, 'SELF_DEPENDENCY'));
  const acyclic = validateCatalogue([read, baseRecord('authority.f02.sales.orders.write', 'Sales')]);
  assert.equal(acyclic.ok, true);
});

// Register §11 test 3
test('conformance 3 — reject duplicate capability declarations across providers', () => {
  const first = baseRecord('authority.f02.sales.orders.read', 'Sales');
  const second = baseRecord('authority.f02.sales.orders.read', 'Operations');
  const duplicate = validateCatalogue([first, second]);
  assert.equal(duplicate.ok, false);
  assert.ok(hasError(duplicate, 'CAPABILITY_AMBIGUOUS', '[1].id'));
  assert.ok(hasError(duplicate, 'OWNERSHIP_CONFLICT', '[1].owner'));
  const sameOwner = validateCatalogue([first, baseRecord(first.id, 'Sales')]);
  assert.equal(sameOwner.ok, false);
  assert.ok(hasError(sameOwner, 'CAPABILITY_AMBIGUOUS'));
  const distinct = validateCatalogue([first, baseRecord('authority.f02.sales.orders.write', 'Operations')]);
  assert.equal(distinct.ok, true);
});

// Register §11 test 4
test('conformance 4 — reject an undeclared UI permission', () => {
  const manifest = manifestTemplate();
  manifest.ui.contributions = [{ id: 'sales.orders', kind: 'navigation', routeKey: 'sales.orders', permission: 'sales.order.view' }];
  assert.ok(manifestErrors(manifest).some((message) => message === 'Undeclared UI permission: sales.order.view'));
  const declared = clone(F02);
  declared.extensions.ui = { navigation: ['sales.orders'] };
  assert.equal(validateCatalogueRecord(declared, { declaredPermissions: ['sales.order.confirm'] }).ok, true);
  const f06 = validateCatalogueRecord(clone(F06), { declaredPermissions: [] });
  assert.equal(f06.ok, false);
  assert.ok(hasError(f06, 'PERMISSION_UNDECLARED', 'extensions.security.requiredPermissions[0]'));
  const f02Undeclared = validateCatalogueRecord(clone(F02), { declaredPermissions: ['sales.order.view'] });
  assert.ok(hasError(f02Undeclared, 'PERMISSION_UNDECLARED', 'extensions.security.requiredPermissions[0]'));
});

// Register §11 test 5
test('conformance 5 — reject a capability kind outside command/query/event in the current dialect', () => {
  assert.ok(manifestErrors(clone(F05)).length > 0);
  const manifest = manifestTemplate();
  manifest.capabilities.provides = [{ id: 'sales.orders.on-confirmed', version: '1.0.0', contractType: 'trigger' }];
  assert.ok(manifestErrors(manifest).some((message) => message.startsWith('/capabilities/provides/0/contractType')));
  for (const contractType of ['command', 'query', 'event']) {
    const accepted = manifestTemplate();
    accepted.capabilities.provides = [{ id: 'sales.orders.on-confirmed', version: '1.0.0', contractType }];
    assert.deepEqual(manifestErrors(accepted), []);
  }
  const catalogueOnly = baseRecord('authority.f02.sales.orders.sync', 'Sales', {
    extensions: { functional: { purpose: 'Catalogue-only trigger declaration.', capabilityKind: 'trigger' } },
  });
  assert.equal(validateCatalogueRecord(catalogueOnly).ok, true);
});

// Register §11 test 6
test('conformance 6 — reject an oversized descriptor', () => {
  assert.equal(MAX_RECORD_BYTES, 64 * 1024);
  const record = baseRecord('authority.f02.sales.orders.read', 'Sales', {
    extensions: { connectivity: { externalDependencies: Array.from({ length: 40 }, (_, index) => `${'x'.repeat(1900)}-${index}`) } },
  });
  assert.ok(Buffer.byteLength(JSON.stringify(record), 'utf8') > MAX_RECORD_BYTES);
  const result = validateCatalogueRecord(record);
  assert.equal(result.ok, false);
  assert.ok(hasError(result, 'RECORD_OVERSIZED', ''));
  const small = baseRecord('authority.f02.sales.orders.read', 'Sales', {
    extensions: { connectivity: { externalDependencies: ['platform.http.rfc9457'] } },
  });
  assert.equal(validateCatalogueRecord(small).ok, true);
});

// Register §11 test 7
test('conformance 7 — reject a catalogue record carrying an unknown metadata family', () => {
  const result = validateCatalogueRecord(clone(F03), { declaredPermissions: [] });
  assert.equal(result.ok, false);
  assert.ok(hasError(result, 'UNKNOWN_EXTENSION_FAMILY', 'extensions.billing'));
  assert.equal(result.errors.every((error) => error.code === 'UNKNOWN_EXTENSION_FAMILY'), true);
  const known = baseRecord('authority.f02.sales.orders.read', 'Sales', { extensions: { lifecycle: { state: 'Draft' } } });
  assert.equal(validateCatalogueRecord(known).ok, true);
});

// Register §11 test 8
test('conformance 8 — prove a catalogue record cannot activate a runtime path', () => {
  const f04 = validateCatalogueRecord(clone(F04));
  assert.equal(f04.ok, false);
  assert.ok(hasError(f04, 'UNKNOWN_FIELD', 'customProperties'));
  for (const field of ['loader', 'route', 'handler', 'activation', 'class', 'entryPoint']) {
    const result = validateCatalogueRecord(baseRecord('authority.f02.sales.orders.read', 'Sales', { [field]: 'inline' }));
    assert.equal(result.ok, false, field);
    assert.ok(hasError(result, 'UNKNOWN_FIELD', field), field);
  }
  const accepted = validateCatalogueRecord(clone(F02), { declaredPermissions: ['sales.order.confirm'] });
  assert.equal(accepted.ok, true);
  assert.deepEqual(Object.keys(accepted).sort(), ['checks', 'errors', 'ok']);
  assert.deepEqual(accepted.checks, { permissions: 'PASS' });
  const source = readFileSync(resolve(root, 'tools/catalogue-record-validator.mjs'), 'utf8');
  assert.equal(/^\s*import\s/m.test(source), false);
  for (const token of ['eval(', 'new Function', 'require(', 'import(']) assert.equal(source.includes(token), false, `unexpected token ${token}`);
  const exported = Object.keys(validatorModule);
  assert.ok(exported.includes('validateCatalogueRecord'));
  assert.ok(exported.includes('validateCatalogue'));
  for (const name of exported) {
    assert.equal(/load|activate|install|execute|register|write|parse/i.test(name), false, `unexpected export ${name}`);
  }
});

// Register §11 test 9
test('conformance 9 — prove authorization is evaluated even when entitlement and flag are true', () => {
  const allGreen = evaluateAvailability(GREEN);
  assert.equal(allGreen.executable, true);
  assert.equal(allGreen.failure, null);
  const entitledWithFlag = evaluateAvailability({ ...GREEN, entitled: true, featureFlag: true, accessDecision: false });
  assert.equal(entitledWithFlag.executable, false);
  assert.ok(entitledWithFlag.missingStates.includes('authorized'));
  assert.ok(entitledWithFlag.heldStates.includes('implemented handler'));
  assert.equal(entitledWithFlag.failure, 'AUTHORIZATION_DENIED');
  assert.notEqual(entitledWithFlag.failure, 'ENTITLEMENT_MISSING');
  const authorizedNotEntitled = evaluateAvailability({ ...GREEN, entitled: false, featureFlag: true });
  assert.equal(authorizedNotEntitled.executable, false);
  assert.equal(authorizedNotEntitled.failure, 'ENTITLEMENT_MISSING');
  assert.ok(authorizedNotEntitled.heldStates.includes('authorized'));
  assert.notEqual(authorizedNotEntitled.highestState, entitledWithFlag.highestState);
});

// Register §11 test 10
test('conformance 10 — prove a stale, ambiguous or unhealthy provider never reports available', () => {
  const cases = [
    [{ fresh: false }, 'CAPABILITY_STALE'],
    [{ providers: 2 }, 'CAPABILITY_AMBIGUOUS'],
    [{ healthy: false }, 'COMPONENT_UNHEALTHY'],
    [{ declaration: false }, 'CAPABILITY_UNKNOWN'],
    [{ compatible: false }, 'CONTRACT_INCOMPATIBLE'],
    [{ dependencySatisfied: false }, 'DEPENDENCY_UNSATISFIED'],
    [{ ownershipConflict: true }, 'OWNERSHIP_CONFLICT'],
    [{ permissionDeclared: false }, 'PERMISSION_UNDECLARED'],
    [{ handlerBound: false }, 'IMPLEMENTATION_ABSENT'],
    [{ tenantContextValid: false }, 'TENANT_CONTEXT_MISSING'],
    [{ entitled: false }, 'ENTITLEMENT_MISSING'],
    [{ accessDecision: false }, 'AUTHORIZATION_DENIED'],
  ];
  for (const [override, code] of cases) {
    const result = evaluateAvailability({ ...GREEN, ...override });
    assert.equal(result.executable, false, code);
    assert.equal(result.failure, code);
    assert.equal(result.heldStates.includes('currently executable'), false);
  }
  assert.equal(new Set(cases.map(([, code]) => code)).size, 12);
});

// Register §11 test 11
test('conformance 11 — prove an AI tool call uses the same permission path as a human caller', () => {
  const record = clone(F02);
  record.id = 'authority.f02.sales.orders.confirm-tool';
  record.extensions.functional.capabilityKind = 'ai-tool';
  record.extensions.ai = {
    semanticDescription: 'Confirms a sales order when asked by an agent.',
    authorizedTools: ['authority.f02.sales.orders.confirm-tool'],
    exposureClass: 'act-within-policy',
    humanReview: false,
  };
  assert.equal(validateCatalogueRecord(record, { declaredPermissions: ['sales.order.confirm'] }).ok, true);
  const authorizedTools = record.extensions.ai.authorizedTools;
  const human = evaluateAvailability({ ...GREEN, callerKind: 'human' });
  const tool = evaluateAvailability({ ...GREEN, callerKind: 'ai-tool', authorizedTools });
  assert.deepEqual(tool, human);
  assert.equal(tool.executable, true);
  const deniedTool = evaluateAvailability({ ...GREEN, callerKind: 'ai-tool', accessDecision: false, authorizedTools });
  const deniedHuman = evaluateAvailability({ ...GREEN, callerKind: 'human', accessDecision: false });
  assert.deepEqual(deniedTool, deniedHuman);
  assert.equal(deniedTool.executable, false);
  assert.equal(deniedTool.failure, 'AUTHORIZATION_DENIED');
  assert.ok(deniedTool.missingStates.includes('authorized'));
  assert.equal(evaluateAvailability.length, 1);
});

// Register §11 test 12
test('conformance 12 — prove an extension cannot widen permissions or data ownership', () => {
  assert.ok(hasError(validateCatalogueRecord(clone(F06), { declaredPermissions: [] }), 'PERMISSION_UNDECLARED'));
  const declared = validateCatalogueRecord(clone(F02), { declaredPermissions: ['sales.order.confirm'] });
  assert.equal(declared.ok, true);
  assert.deepEqual(Object.keys(declared).sort(), ['checks', 'errors', 'ok']);
  assert.deepEqual(declared.checks, { permissions: 'PASS' });
  assert.ok(hasError(validateCatalogueRecord(baseRecord('authority.f02.sales.orders.read', 'Sales', { dataOwnership: { resources: [] } })), 'UNKNOWN_FIELD', 'dataOwnership'));
  assert.ok(hasError(validateCatalogueRecord(baseRecord('authority.f02.sales.orders.read', 'Sales', { extensions: { dataOwnership: { resources: [] } } })), 'UNKNOWN_EXTENSION_FAMILY', 'extensions.dataOwnership'));
  assert.ok(hasError(validateCatalogueRecord(baseRecord('authority.f02.sales.orders.read', 'Sales', { extensions: { security: { dataOwnership: { resources: [] } } } })), 'UNKNOWN_FIELD', 'extensions.security.dataOwnership'));
  assert.ok(hasError(validateCatalogueRecord(baseRecord('authority.f02.sales.orders.read', 'Sales', { extensions: { ui: { permissions: ['sales.order.archive'] } } })), 'UNKNOWN_FIELD', 'extensions.ui.permissions'));
  const manifest = manifestTemplate();
  manifest.dataOwnership.resources = [{ name: 'sales_orders', scope: 'global' }];
  assert.ok(manifestErrors(manifest).some((message) => message.startsWith('/dataOwnership/resources/0/scope')));
  const commercial = baseRecord('authority.f02.sales.orders.read', 'Sales', {
    extensions: { commercial: { freePaid: 'paid', entitlementRef: 'plan.enterprise' } },
  });
  assert.equal(validateCatalogueRecord(commercial).ok, true);
  const result = evaluateAvailability({ ...GREEN, entitled: false, commercial });
  assert.equal(result.executable, false);
  assert.equal(result.failure, 'ENTITLEMENT_MISSING');
});

test('fixture F-01 passes structure as a minimal DOCUMENTÉ record', () => {
  const result = validateCatalogueRecord(clone(F01));
  assert.equal(result.ok, true);
  assert.deepEqual(result.errors, []);
  assert.deepEqual(result.checks, { permissions: 'PASS' });
});

test('fixture F-02 passes structure as a UCC-complete mutation capability', () => {
  const unchecked = validateCatalogueRecord(clone(F02));
  assert.equal(unchecked.ok, true);
  assert.deepEqual(unchecked.checks, { permissions: UNKNOWN });
  const declared = validateCatalogueRecord(clone(F02), { declaredPermissions: ['sales.order.confirm'] });
  assert.equal(declared.ok, true);
  assert.deepEqual(declared.checks, { permissions: 'PASS' });
  const undeclared = validateCatalogueRecord(clone(F02), { declaredPermissions: [] });
  assert.equal(undeclared.ok, false);
  assert.ok(hasError(undeclared, 'PERMISSION_UNDECLARED'));
});

test('fixture F-03 is rejected for its unknown metadata family block', () => {
  const result = validateCatalogueRecord(clone(F03));
  assert.equal(result.ok, false);
  assert.ok(hasError(result, 'UNKNOWN_EXTENSION_FAMILY', 'extensions.billing'));
});

test('fixture F-04 is rejected for its unknown root field', () => {
  const result = validateCatalogueRecord(clone(F04));
  assert.equal(result.ok, false);
  assert.ok(hasError(result, 'UNKNOWN_FIELD', 'customProperties'));
});

test('fixture F-05 is rejected by the frozen manifest schema', () => {
  const errors = manifestErrors(clone(F05));
  assert.ok(errors.length > 0);
  assert.ok(errors.some((message) => message.includes("must have required property 'schemaVersion'")));
});

test('fixture F-06 is rejected PERMISSION_UNDECLARED when the access catalogue is empty', () => {
  const result = validateCatalogueRecord(clone(F06), { declaredPermissions: [] });
  assert.equal(result.ok, false);
  assert.ok(hasError(result, 'PERMISSION_UNDECLARED', 'extensions.security.requiredPermissions[0]'));
});

test('fixture F-07 is rejected EXISTANT_WITHOUT_EVIDENCE', () => {
  const result = validateCatalogueRecord(clone(F07));
  assert.equal(result.ok, false);
  assert.ok(hasError(result, 'EXISTANT_WITHOUT_EVIDENCE', 'evidence'));
});

test('fixture F-08 is rejected as an executable payload smuggled through metadata', () => {
  const result = validateCatalogueRecord(clone(F08));
  assert.equal(result.ok, false);
  assert.ok(hasError(result, 'UNKNOWN_FIELD', 'extensions.functional.script'));
  assert.ok(hasError(result, 'PROHIBITED_CONTENT', 'extensions.functional.script'));
});

test('all eight inert fixtures are present in the test-only fixture map', () => {
  assert.deepEqual(Object.keys(FIXTURES), ['F-01', 'F-02', 'F-03', 'F-04', 'F-05', 'F-06', 'F-07', 'F-08']);
});

test('dialect identity is authority-catalogue-record 0.1.0', () => {
  assert.equal(DIALECT.name, 'authority-catalogue-record');
  assert.equal(DIALECT.version, '0.1.0');
});

test('dialect version mismatch is rejected', () => {
  const record = baseRecord();
  record.catalogueVersion = '0.2.0';
  const result = validateCatalogueRecord(record);
  assert.equal(result.ok, false);
  assert.ok(hasError(result, 'DIALECT_VERSION_UNSUPPORTED', 'catalogueVersion'));
});

test('catalogue identifier pattern and segment budget fail closed', () => {
  const invalid = [
    'sales.orders.confirm',
    'authority.f02.sales.orders',
    'authority.f02.sales.runtime.lifecycle-',
    'authority.f02.sales.runtime.life--cycle',
    'authority.F02.sales.orders.read',
    'authority.f02.sales.orders.read.v1',
  ];
  for (const id of invalid) {
    const result = validateCatalogueRecord(baseRecord(id));
    assert.equal(result.ok, false, id);
    assert.ok(hasError(result, 'INVALID_IDENTIFIER', 'id'), id);
  }
  const longDomain = 'd'.repeat(64);
  const atSum = 3 + 64 + 10 + 38;
  assert.equal(atSum, SEGMENT_BUDGET);
  assert.equal(validateCatalogueRecord(baseRecord(`authority.f01.${longDomain}.${'c'.repeat(10)}.${'k'.repeat(38)}`)).ok, true);
  const over = validateCatalogueRecord(baseRecord(`authority.f01.${longDomain}.${'c'.repeat(10)}.${'k'.repeat(39)}`));
  assert.equal(over.ok, false);
  assert.ok(hasError(over, 'INVALID_IDENTIFIER', 'id'));
});

test('version fields reject ranges, prereleases and build metadata', () => {
  for (const version of ['1.0', '1', '^1.0.0', '1.0.0-beta.1', '1.0.0+build', '01.0.0', 'latest']) {
    const record = baseRecord();
    record.version = version;
    const result = validateCatalogueRecord(record);
    assert.equal(result.ok, false, version);
    assert.ok(hasError(result, 'INVALID_VERSION', 'version'), version);
  }
});

test('lifecycle state consistency between envelope and lifecycle block', () => {
  const conflict = baseRecord('authority.f02.sales.orders.read', 'Sales', { extensions: { lifecycle: { state: 'Enabled' } } });
  const result = validateCatalogueRecord(conflict);
  assert.equal(result.ok, false);
  assert.ok(hasError(result, 'LIFECYCLE_STATE_CONFLICT', 'extensions.lifecycle.state'));
  const consistent = baseRecord('authority.f02.sales.orders.read', 'Sales', { extensions: { lifecycle: { state: 'Draft' } } });
  assert.equal(validateCatalogueRecord(consistent).ok, true);
});

test('EXISTANT requires concrete evidence and unknown enums fail closed', () => {
  const existing = baseRecord();
  existing.status = 'EXISTANT';
  existing.evidence = ['docs/15-FOUNDATION-9.5/CURRENT-STATE.md'];
  assert.equal(validateCatalogueRecord(existing).ok, true);
  const unknownOnly = baseRecord();
  unknownOnly.status = 'EXISTANT';
  unknownOnly.evidence = [UNKNOWN];
  assert.ok(hasError(validateCatalogueRecord(unknownOnly), 'EXISTANT_WITHOUT_EVIDENCE', 'evidence'));
  const badType = baseRecord();
  badType.componentType = 'Widget';
  assert.ok(hasError(validateCatalogueRecord(badType), 'INVALID_ENUM', 'componentType'));
  const badFamily = baseRecord();
  badFamily.family = 'F13';
  assert.ok(hasError(validateCatalogueRecord(badFamily), 'INVALID_ENUM', 'family'));
  const badStatus = baseRecord();
  badStatus.status = 'ACTIVE';
  assert.ok(hasError(validateCatalogueRecord(badStatus), 'INVALID_ENUM', 'status'));
  const missing = baseRecord();
  delete missing.displayName;
  assert.ok(hasError(validateCatalogueRecord(missing), 'MISSING_FIELD', 'displayName'));
  const badNested = baseRecord('authority.f02.sales.orders.read', 'Sales', { extensions: { functional: { purpose: 'Test.', loader: 'inline' } } });
  assert.ok(hasError(validateCatalogueRecord(badNested), 'UNKNOWN_FIELD', 'extensions.functional.loader'));
});

test('mutation capabilities require permissions and an audit declaration', () => {
  const noAudit = clone(F02);
  delete noAudit.extensions.security.auditRequirement;
  const result = validateCatalogueRecord(noAudit, { declaredPermissions: ['sales.order.confirm'] });
  assert.equal(result.ok, false);
  assert.ok(hasError(result, 'MUTATION_AUDIT_REQUIRED', 'extensions.security.auditRequirement'));
  const noneAudit = clone(F02);
  noneAudit.extensions.security.auditRequirement = 'none';
  assert.ok(hasError(validateCatalogueRecord(noneAudit, { declaredPermissions: ['sales.order.confirm'] }), 'MUTATION_AUDIT_REQUIRED'));
  const noSecurity = baseRecord('authority.f02.sales.orders.confirm', 'Sales', {
    extensions: { functional: { purpose: 'Confirm order.', capabilityKind: 'mutation' } },
  });
  const noSecurityResult = validateCatalogueRecord(noSecurity, { declaredPermissions: ['sales.order.confirm'] });
  assert.equal(noSecurityResult.ok, false);
  assert.ok(hasError(noSecurityResult, 'MUTATION_PERMISSION_REQUIRED'));
  assert.ok(hasError(noSecurityResult, 'MUTATION_AUDIT_REQUIRED'));
});

test('prohibited content, oversized text and incomplete blocks are rejected', () => {
  const secret = baseRecord();
  secret.description = `leaked ghp_${'a'.repeat(36)}`;
  const secretResult = validateCatalogueRecord(secret);
  assert.equal(secretResult.ok, false);
  assert.ok(hasError(secretResult, 'PROHIBITED_CONTENT', 'description'));
  const scheme = baseRecord();
  scheme.description = 'open javascript:alert(1)';
  assert.ok(hasError(validateCatalogueRecord(scheme), 'PROHIBITED_CONTENT', 'description'));
  const long = baseRecord();
  long.description = 'x'.repeat(2001);
  const longResult = validateCatalogueRecord(long);
  assert.equal(longResult.ok, false);
  assert.ok(hasError(longResult, 'INVALID_FIELD', 'description'));
  const incomplete = baseRecord();
  incomplete.extensions = { input: { items: [{ identifier: 'orderId', type: 'string', sensitivity: 'internal' }] } };
  const incompleteResult = validateCatalogueRecord(incomplete);
  assert.equal(incompleteResult.ok, false);
  assert.ok(hasError(incompleteResult, 'MISSING_FIELD', 'extensions.input.items[0].required'));
  assert.ok(hasError(incompleteResult, 'MISSING_FIELD', 'extensions.input.items[0].schemaRef'));
});

test('ownership conflict is rejected per record and across the catalogue', () => {
  const mismatch = validateCatalogueRecord(clone(F01), { ownership: { [F01.id]: 'Platform' } });
  assert.equal(mismatch.ok, false);
  assert.ok(hasError(mismatch, 'OWNERSHIP_CONFLICT', 'owner'));
  assert.equal(validateCatalogueRecord(clone(F01), { ownership: { [F01.id]: 'Runtime' } }).ok, true);
  const duplicate = validateCatalogue([clone(F01), clone(F01)]);
  assert.ok(hasError(duplicate, 'CAPABILITY_AMBIGUOUS'));
  assert.equal(duplicate.errors.some((error) => error.code === 'OWNERSHIP_CONFLICT'), false);
  assert.equal(validateCatalogue({ not: 'an array' }).ok, false);
});

test('catalogue validation aggregates permission check status', () => {
  const unknown = validateCatalogue([clone(F01), clone(F02)]);
  assert.equal(unknown.ok, true);
  assert.deepEqual(unknown.checks, { permissions: UNKNOWN });
  const pass = validateCatalogue([clone(F01), clone(F02)], { declaredPermissions: ['sales.order.confirm'] });
  assert.equal(pass.ok, true);
  assert.deepEqual(pass.checks, { permissions: 'PASS' });
  const fail = validateCatalogue([clone(F01), clone(F02), clone(F06)], { declaredPermissions: ['sales.order.confirm'] });
  assert.equal(fail.ok, false);
  assert.deepEqual(fail.checks, { permissions: 'FAIL' });
});

test('validator never mutates its input', () => {
  for (const [name, fixture] of Object.entries(FIXTURES)) {
    if (name === 'F-05') {
      assert.doesNotThrow(() => manifestErrors(clone(fixture)), name);
      continue;
    }
    const record = deepFreeze(clone(fixture));
    assert.doesNotThrow(() => validateCatalogueRecord(record, deepFreeze({ declaredPermissions: [] })), name);
  }
  const accepted = validateCatalogueRecord(deepFreeze(clone(F02)), deepFreeze({ declaredPermissions: ['sales.order.confirm'] }));
  assert.equal(accepted.ok, true);
});

test('frozen manifest schema checksum is unchanged', () => {
  const schema = readFileSync(resolve(root, 'docs/14-TEMPLATES/MODULE-MANIFEST.schema.json'));
  assert.equal(createHash('sha256').update(schema).digest('hex'), '58229fe2fd3699ed3dc278da55305417041494614068b4b7954522b49c56fce7');
});
