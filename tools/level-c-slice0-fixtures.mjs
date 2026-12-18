export const T01 = Object.freeze({
  tupleVersion: '0.1.0',
  capabilityId: 'authority.f02.sales.orders.confirm',
  capabilityContractVersion: '1.0.0',
  platformVersion: '1.0.0',
  moduleVersion: '1.0.0',
  manifestSchemaVersion: '0.1.0',
  catalogueDialectVersion: '0.1.0',
  outcome: 'compatible',
  evidenceRefs: ['release-evidence/2026-12-18/sales-confirm-tuple.json'],
  recordedAt: '2026-12-18',
});

export const T02 = Object.freeze({
  ...T01,
  capabilityContractVersion: '1.1.0',
  moduleVersion: '1.2.0',
  dataSchemaVersion: '2.0.0',
  outcome: 'deprecated',
});

export const T03 = Object.freeze({
  ...T01,
  capabilityContractVersion: '2.0.0',
  platformVersion: '2.0.0',
  outcome: 'incompatible',
  evidenceRefs: [],
});

export const T04 = Object.freeze({
  ...T01,
  outcome: 'compatible',
  evidenceRefs: [],
});

export const T05 = Object.freeze({ ...T01, platformVersion: '^1.0.0' });
export const T06 = Object.freeze({ ...T01, outcome: 'verified' });
export const T07 = Object.freeze({ ...T01, notes: 'Free-form notes are not part of the format.' });
export const T08 = Object.freeze({ ...T01, tupleVersion: '0.2.0' });
export const T09 = Object.freeze({ ...T01, capabilityId: 'sales.orders.confirm' });

export const TC1 = Object.freeze({
  tupleVersion: '0.1.0',
  capabilityId: 'authority.f02.sales.orders.read',
  capabilityContractVersion: '1.0.0',
  platformVersion: '1.0.0',
  moduleVersion: '1.0.0',
  manifestSchemaVersion: '0.1.0',
  catalogueDialectVersion: '0.1.0',
  outcome: 'compatible',
  evidenceRefs: ['release-evidence/2026-12-18/sales-read-tuple.json'],
  recordedAt: '2026-12-18',
});

export const TC2 = Object.freeze({
  ...TC1,
  outcome: 'incompatible',
  evidenceRefs: [],
});

export const M01 = Object.freeze({
  planVersion: '0.1.0',
  capabilityId: 'authority.f02.sales.orders.confirm',
  fromVersion: '1.2.0',
  toVersion: '2.0.0',
  consumerActions: ['Pin the consumer descriptor to capability contract version 2.0.0 and re-run its validation.'],
  dataSteps: ['flyway:V11__orders_confirm_columns.sql'],
  verificationEvidenceRefs: ['release-evidence/2026-12-18/migration-plan-verification.json'],
  ownerApprovalRef: 'closure-decision-brief-6.1-item-12',
  deprecationDeclaredAt: '2026-12-17',
  windowEndsAt: '2027-06-15',
});

export const M02 = Object.freeze({ ...M01, windowEndsAt: '2027-01-10' });
export const M03 = Object.freeze({ ...M01, toVersion: '1.3.0' });
export const M04 = Object.freeze({ ...M01, dataSteps: ['DELETE FROM sales_orders'] });
export const M05 = Object.freeze({ ...M01, verificationEvidenceRefs: [] });
export const M06 = Object.freeze({ ...M01, consumerActions: [] });
export const M07 = Object.freeze({ ...M01, deprecationDeclaredAt: '17/12/2026' });

export const L01 = Object.freeze({
  componentId: 'authority.f02.sales.orders.confirm',
  fromState: 'Draft',
  toState: 'Validated',
  guardRefs: ['validation:catalogue-record-validator/2026-12-18'],
  evidenceRefs: ['release-evidence/2026-12-18/sales-confirm-tuple.json'],
  ownerApprovalRef: 'closure-decision-brief-6.1-item-12',
  plannedAt: '2026-12-18',
});

export const L02 = Object.freeze({ ...L01, toState: 'Activated' });
export const L03 = Object.freeze({ ...L01, guardRefs: [] });
export const L04 = Object.freeze({ ...L01, toState: 'Draft' });
export const L05 = Object.freeze({ ...L01, evidenceRefs: [] });

export const U01 = Object.freeze({
  id: 'sales.orders.navigation',
  kind: 'navigation',
  routeKey: 'sales.orders.list',
  permission: 'sales.order.read',
});

export const U02 = Object.freeze({ ...U01, kind: 'panel' });
export const U03 = Object.freeze({ ...U01, url: 'https://example.com/orders' });
export const U04 = Object.freeze({ ...U01, permission: 'sales' });
export const U05 = Object.freeze({ ...U01, routeKey: 'javascript:alert(1)' });
export const U06 = Object.freeze({ ...U01, id: 'Sales.Orders.Nav' });

export const P01 = Object.freeze({
  packageId: 'sales.orders.package',
  moduleVersion: '1.2.0',
  manifestRef: 'modules/sales-orders/manifest.json',
  catalogueRecordRefs: ['authority.f02.sales.orders.confirm'],
  dependencyRefs: ['platform.runtime.catalogue@1.0.0'],
  compatibilityTupleRefs: ['release-evidence/2026-12-18/sales-confirm-tuple.json'],
  uiContributionRefs: ['sales.orders.navigation'],
  provenanceRef: 'release-evidence/2026-12-18/provenance-build-42.json',
  validationOutcome: 'PASS',
  codeList: [],
  validatedAt: '2026-12-18',
});

export const P02 = Object.freeze({ ...P01, validationOutcome: 'REJECT', codeList: ['PERMISSION_UNDECLARED'] });
export const P03 = Object.freeze({ ...P01, validationOutcome: 'PASS', codeList: ['PERMISSION_UNDECLARED'] });
export const P04 = Object.freeze({ ...P01, validationOutcome: 'REJECT', codeList: [] });
export const P05 = Object.freeze({ ...P01, provenanceRef: '' });
export const P06 = Object.freeze({ ...P01, moduleVersion: '1.0' });
export const P07 = Object.freeze({ ...P01, uiContributionRefs: ['Sales.Orders.Navigation'] });
export const P08 = Object.freeze({ ...P01, manifestRef: 'https://example.com/module.js' });

export const SLICE0_FIXTURES = Object.freeze([
  Object.freeze({ name: 'T-01', kind: 'tuple', record: T01, ok: true }),
  Object.freeze({ name: 'T-02', kind: 'tuple', record: T02, ok: true }),
  Object.freeze({ name: 'T-03', kind: 'tuple', record: T03, ok: true }),
  Object.freeze({ name: 'T-04', kind: 'tuple', record: T04, ok: false, code: 'EVIDENCE_REQUIRED', path: 'evidenceRefs' }),
  Object.freeze({ name: 'T-05', kind: 'tuple', record: T05, ok: false, code: 'INVALID_VERSION', path: 'platformVersion' }),
  Object.freeze({ name: 'T-06', kind: 'tuple', record: T06, ok: false, code: 'INVALID_ENUM', path: 'outcome' }),
  Object.freeze({ name: 'T-07', kind: 'tuple', record: T07, ok: false, code: 'UNKNOWN_FIELD', path: 'notes' }),
  Object.freeze({ name: 'T-08', kind: 'tuple', record: T08, ok: false, code: 'RECORD_VERSION_UNSUPPORTED', path: 'tupleVersion' }),
  Object.freeze({ name: 'T-09', kind: 'tuple', record: T09, ok: false, code: 'INVALID_IDENTIFIER', path: 'capabilityId' }),
  Object.freeze({ name: 'M-01', kind: 'migrationPlan', record: M01, ok: true }),
  Object.freeze({ name: 'M-02', kind: 'migrationPlan', record: M02, ok: false, code: 'DEPRECATION_WINDOW_TOO_SHORT', path: 'windowEndsAt' }),
  Object.freeze({ name: 'M-03', kind: 'migrationPlan', record: M03, ok: false, code: 'MAJOR_VERSION_REQUIRED', path: 'toVersion' }),
  Object.freeze({ name: 'M-04', kind: 'migrationPlan', record: M04, ok: false, code: 'INVALID_REFERENCE', path: 'dataSteps[0]' }),
  Object.freeze({ name: 'M-05', kind: 'migrationPlan', record: M05, ok: false, code: 'EVIDENCE_REQUIRED', path: 'verificationEvidenceRefs' }),
  Object.freeze({ name: 'M-06', kind: 'migrationPlan', record: M06, ok: false, code: 'CONSUMER_ACTION_REQUIRED', path: 'consumerActions' }),
  Object.freeze({ name: 'M-07', kind: 'migrationPlan', record: M07, ok: false, code: 'INVALID_DATE', path: 'deprecationDeclaredAt' }),
  Object.freeze({ name: 'L-01', kind: 'lifecycleTransition', record: L01, ok: true }),
  Object.freeze({ name: 'L-02', kind: 'lifecycleTransition', record: L02, ok: false, code: 'INVALID_ENUM', path: 'toState' }),
  Object.freeze({ name: 'L-03', kind: 'lifecycleTransition', record: L03, ok: false, code: 'GUARD_REQUIRED', path: 'guardRefs' }),
  Object.freeze({ name: 'L-04', kind: 'lifecycleTransition', record: L04, ok: false, code: 'INVALID_TRANSITION', path: 'toState' }),
  Object.freeze({ name: 'L-05', kind: 'lifecycleTransition', record: L05, ok: false, code: 'EVIDENCE_REQUIRED', path: 'evidenceRefs' }),
  Object.freeze({ name: 'U-01', kind: 'uiContribution', record: U01, ok: true }),
  Object.freeze({ name: 'U-02', kind: 'uiContribution', record: U02, ok: false, code: 'INVALID_ENUM', path: 'kind' }),
  Object.freeze({ name: 'U-03', kind: 'uiContribution', record: U03, ok: false, code: 'UNKNOWN_FIELD', path: 'url' }),
  Object.freeze({ name: 'U-04', kind: 'uiContribution', record: U04, ok: false, code: 'INVALID_PERMISSION', path: 'permission' }),
  Object.freeze({ name: 'U-05', kind: 'uiContribution', record: U05, ok: false, code: 'INVALID_IDENTIFIER', path: 'routeKey' }),
  Object.freeze({ name: 'U-06', kind: 'uiContribution', record: U06, ok: false, code: 'INVALID_IDENTIFIER', path: 'id' }),
  Object.freeze({ name: 'P-01', kind: 'package', record: P01, ok: true }),
  Object.freeze({ name: 'P-02', kind: 'package', record: P02, ok: true }),
  Object.freeze({ name: 'P-03', kind: 'package', record: P03, ok: false, code: 'OUTCOME_CODE_CONFLICT', path: 'codeList' }),
  Object.freeze({ name: 'P-04', kind: 'package', record: P04, ok: false, code: 'CODE_REQUIRED', path: 'codeList' }),
  Object.freeze({ name: 'P-05', kind: 'package', record: P05, ok: false, code: 'PROVENANCE_REQUIRED', path: 'provenanceRef' }),
  Object.freeze({ name: 'P-06', kind: 'package', record: P06, ok: false, code: 'INVALID_VERSION', path: 'moduleVersion' }),
  Object.freeze({ name: 'P-07', kind: 'package', record: P07, ok: false, code: 'INVALID_IDENTIFIER', path: 'uiContributionRefs[0]' }),
  Object.freeze({ name: 'P-08', kind: 'package', record: P08, ok: false, code: 'PROHIBITED_CONTENT', path: 'manifestRef' }),
]);
