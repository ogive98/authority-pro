export const RECORD_FORMATS = Object.freeze({
  tuple: Object.freeze({ name: 'authority-compatibility-tuple', version: '0.1.0' }),
  migrationPlan: Object.freeze({ name: 'authority-migration-plan', version: '0.1.0' }),
});
export const MAX_RECORD_BYTES = 64 * 1024;
export const MIN_DEPRECATION_DAYS = 180;
export const TUPLE_OUTCOMES = Object.freeze([
  'compatible', 'compatible with warnings', 'requires migration', 'incompatible', 'deprecated', 'unsupported',
]);
export const EVIDENCE_REQUIRED_OUTCOMES = Object.freeze([
  'compatible', 'compatible with warnings', 'requires migration', 'deprecated',
]);
export const LIFECYCLE_STATES = Object.freeze([
  'Draft', 'Validated', 'Approved', 'Available', 'Enabled', 'Disabled', 'Deprecated', 'Retired', 'Archived',
]);
export const UI_CONTRIBUTION_KINDS = Object.freeze(['navigation']);
export const PACKAGE_OUTCOMES = Object.freeze(['PASS', 'REJECT']);

const TUPLE_FIELDS = Object.freeze([
  'tupleVersion', 'capabilityId', 'capabilityContractVersion', 'platformVersion', 'moduleVersion',
  'manifestSchemaVersion', 'catalogueDialectVersion', 'outcome', 'evidenceRefs', 'recordedAt',
]);
const TUPLE_OPTIONAL = Object.freeze(['dataSchemaVersion']);
const TUPLE_AXES = Object.freeze([
  'capabilityContractVersion', 'platformVersion', 'moduleVersion', 'manifestSchemaVersion', 'catalogueDialectVersion',
]);
const MIGRATION_PLAN_FIELDS = Object.freeze([
  'planVersion', 'capabilityId', 'fromVersion', 'toVersion', 'consumerActions', 'dataSteps',
  'verificationEvidenceRefs', 'ownerApprovalRef', 'deprecationDeclaredAt', 'windowEndsAt',
]);
const LIFECYCLE_TRANSITION_FIELDS = Object.freeze([
  'componentId', 'fromState', 'toState', 'guardRefs', 'evidenceRefs', 'ownerApprovalRef', 'plannedAt',
]);
const UI_CONTRIBUTION_FIELDS = Object.freeze(['id', 'kind', 'routeKey', 'permission']);
const PACKAGE_FIELDS = Object.freeze([
  'packageId', 'moduleVersion', 'manifestRef', 'catalogueRecordRefs', 'dependencyRefs',
  'compatibilityTupleRefs', 'uiContributionRefs', 'provenanceRef', 'validationOutcome', 'codeList', 'validatedAt',
]);

const CATALOGUE_ID = /^authority\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*$/;
const EXACT_VERSION = /^(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)$/;
const CONTRACT_ID = /^[a-z][a-z0-9]*(?:[.-][a-z0-9]+)+$/;
const PERMISSION_ID = /^[a-z][a-z0-9_]*(?:\.[a-z][a-z0-9_]*)+$/;
const REFERENCE = /^[A-Za-z0-9][A-Za-z0-9._:/@-]*$/;
const ERROR_CODE = /^[A-Z][A-Z0-9_]{2,}$/;
const DATE_YMD = /^\d{4}-\d{2}-\d{2}$/;
const DAY_MS = 24 * 60 * 60 * 1000;

const PROHIBITED_CONTENT = Object.freeze([
  ['private key', /-----BEGIN [A-Z ]*PRIVATE KEY-----/],
  ['cloud access key', /\bAKIA[0-9A-Z]{16}\b/],
  ['scm token', /\bgh[pousr]_[A-Za-z0-9]{20,}\b/],
  ['chat token', /\bxox[abprs]-[A-Za-z0-9-]{10,}\b/],
  ['api secret key', /\bsk-[A-Za-z0-9_-]{20,}\b/],
  ['jwt', /\beyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\b/],
  ['executable scheme', /\b(?:javascript|vbscript):/i],
  ['remote code reference', /https?:\/\/\S+\.(?:js|mjs|cjs|class|jar|exe|dll|ps1|sh)\b/i],
  ['inline code', /\b(?:eval|process\.exit|require)\s*\(/],
]);

const isObject = (value) => typeof value === 'object' && value !== null && !Array.isArray(value);

const parseDate = (value) => {
  if (typeof value !== 'string' || !DATE_YMD.test(value)) return null;
  const [year, month, day] = value.split('-').map(Number);
  const date = new Date(Date.UTC(year, month - 1, day));
  if (date.getUTCFullYear() !== year || date.getUTCMonth() !== month - 1 || date.getUTCDate() !== day) return null;
  return date;
};

class BaseValidator {
  constructor() {
    this.errors = [];
  }

  error(code, path, message) {
    this.errors.push({ code, path, message });
  }

  result() {
    return { ok: this.errors.length === 0, errors: this.errors };
  }

  run(record, check, kind) {
    if (record === undefined || record === null) {
      this.error('INVALID_RECORD', '', 'Record must be a JSON object');
      return this.result();
    }
    let size;
    try {
      size = Buffer.byteLength(JSON.stringify(record), 'utf8');
    } catch {
      this.error('INVALID_RECORD', '', 'Record is not JSON-serialisable');
      return this.result();
    }
    if (!isObject(record)) {
      this.error('INVALID_RECORD', '', 'Record must be a JSON object');
      return this.result();
    }
    if (size > MAX_RECORD_BYTES) {
      this.error('RECORD_OVERSIZED', '', `${kind} record is ${size} bytes; the limit is ${MAX_RECORD_BYTES} bytes`);
    }
    this.scanContent(record, '');
    this.keys(record, check.fields, '');
    this.required(record, check.required, '');
    check.body(this, record);
    return this.result();
  }

  scanContent(value, path) {
    if (typeof value === 'string') {
      for (const [name, pattern] of PROHIBITED_CONTENT) {
        if (pattern.test(value)) this.error('PROHIBITED_CONTENT', path, `Prohibited content: ${name}`);
      }
      return;
    }
    if (Array.isArray(value)) {
      value.forEach((item, index) => this.scanContent(item, `${path}[${index}]`));
      return;
    }
    if (isObject(value)) {
      for (const [key, item] of Object.entries(value)) this.scanContent(item, path ? `${path}.${key}` : key);
    }
  }

  keys(value, allowed, path) {
    for (const key of Object.keys(value)) {
      if (!allowed.includes(key)) this.error('UNKNOWN_FIELD', path ? `${path}.${key}` : key, `Unknown field: ${key}`);
    }
  }

  required(value, requiredKeys, path) {
    for (const key of requiredKeys) {
      if (!(key in value)) this.error('MISSING_FIELD', path ? `${path}.${key}` : key, `Missing required field: ${key}`);
    }
  }

  string(value, path, { pattern, code = 'INVALID_FIELD', message, max = 512, min = 1 } = {}) {
    if (typeof value !== 'string') {
      this.error(code, path, 'Expected a string');
      return false;
    }
    if (value.trim().length === 0) {
      this.error(code, path, 'Expected a non-empty string');
      return false;
    }
    if (value.length < min) {
      this.error(code, path, `Value is shorter than ${min} characters`);
      return false;
    }
    if (value.length > max) {
      this.error(code, path, `Value exceeds ${max} characters`);
      return false;
    }
    if (pattern && !pattern.test(value)) {
      this.error(code, path, message ?? 'Value does not match the required pattern');
      return false;
    }
    return true;
  }

  exactVersion(value, path) {
    return this.string(value, path, {
      max: 32,
      code: 'INVALID_VERSION',
      pattern: EXACT_VERSION,
      message: 'Version must be an exact three-part MAJOR.MINOR.PATCH value',
    });
  }

  formatVersion(value, path, expected) {
    if (!this.exactVersion(value, path)) return;
    if (value !== expected) {
      this.error('RECORD_VERSION_UNSUPPORTED', path, `Unsupported record format version ${JSON.stringify(value)}; expected ${expected}`);
    }
  }

  catalogueId(value, path) {
    if (typeof value !== 'string') {
      this.error('INVALID_IDENTIFIER', path, 'Catalogue ID must be a string');
      return false;
    }
    if (!CATALOGUE_ID.test(value)) {
      this.error('INVALID_IDENTIFIER', path, `Catalogue ID does not match the tightened pattern: ${value}`);
      return false;
    }
    const sum = value.split('.').slice(1).reduce((total, segment) => total + segment.length, 0);
    if (sum > 115) {
      this.error('INVALID_IDENTIFIER', path, `Variable segments sum to ${sum}; the limit is 115`);
      return false;
    }
    return true;
  }

  contractId(value, path) {
    return this.string(value, path, {
      min: 3,
      max: 128,
      pattern: CONTRACT_ID,
      code: 'INVALID_IDENTIFIER',
      message: 'Identifier must match the manifest contractId pattern (3-128 characters)',
    });
  }

  permissionId(value, path) {
    return this.string(value, path, {
      min: 3,
      max: 128,
      pattern: PERMISSION_ID,
      code: 'INVALID_PERMISSION',
      message: 'Permission must match the manifest permissionId pattern',
    });
  }

  reference(value, path, { code = 'INVALID_REFERENCE' } = {}) {
    return this.string(value, path, {
      max: 256,
      pattern: REFERENCE,
      code,
      message: 'Reference must be a single token without spaces, separators or inline content',
    });
  }

  enumValue(value, allowed, path) {
    if (!allowed.includes(value)) {
      this.error('INVALID_ENUM', path, `Value ${JSON.stringify(value)} is not one of: ${allowed.join(', ')}`);
      return false;
    }
    return true;
  }

  date(value, path) {
    const parsed = parseDate(value);
    if (!parsed) {
      this.error('INVALID_DATE', path, 'Date must be a valid YYYY-MM-DD calendar date');
      return null;
    }
    return parsed;
  }

  array(value, path, code = 'INVALID_FIELD') {
    if (!Array.isArray(value)) {
      this.error(code, path, 'Expected an array');
      return false;
    }
    return true;
  }

  referenceArray(value, path, { minItems = 0, emptyCode, emptyMessage, minCode = 'INVALID_REFERENCE' } = {}) {
    if (!this.array(value, path)) return false;
    if (value.length < minItems) {
      this.error(emptyCode ?? 'INVALID_FIELD', path, emptyMessage ?? `Expected at least ${minItems} item(s)`);
      return false;
    }
    value.forEach((item, index) => this.reference(item, `${path}[${index}]`, { code: minCode }));
    return true;
  }
}

const TUPLE_CHECK = {
  fields: [...TUPLE_FIELDS, ...TUPLE_OPTIONAL],
  required: TUPLE_FIELDS,
  body(v, record) {
    v.formatVersion(record.tupleVersion, 'tupleVersion', RECORD_FORMATS.tuple.version);
    if ('capabilityId' in record) v.catalogueId(record.capabilityId, 'capabilityId');
    for (const key of TUPLE_AXES) if (key in record) v.exactVersion(record[key], key);
    if ('dataSchemaVersion' in record) v.exactVersion(record.dataSchemaVersion, 'dataSchemaVersion');
    if ('outcome' in record) v.enumValue(record.outcome, TUPLE_OUTCOMES, 'outcome');
    if ('evidenceRefs' in record) {
      const refsOk = v.referenceArray(record.evidenceRefs, 'evidenceRefs');
      if (refsOk && typeof record.outcome === 'string' && EVIDENCE_REQUIRED_OUTCOMES.includes(record.outcome) && record.evidenceRefs.length === 0) {
        v.error('EVIDENCE_REQUIRED', 'evidenceRefs', `Outcome ${JSON.stringify(record.outcome)} requires at least one evidence reference`);
      }
    }
    if ('recordedAt' in record) v.date(record.recordedAt, 'recordedAt');
  },
};

export function validateTupleRecord(record) {
  return new BaseValidator().run(record, TUPLE_CHECK, 'Tuple');
}

export function validateCompatibilityTuples(records) {
  if (!Array.isArray(records)) {
    return {
      ok: false,
      errors: [{ code: 'INVALID_TUPLE_LIST', path: '', message: 'Tuple records must be an array' }],
      results: [],
    };
  }
  const errors = [];
  const results = [];
  const seen = new Map();
  records.forEach((record, index) => {
    const result = validateTupleRecord(record);
    results.push(result);
    for (const item of result.errors) errors.push({ ...item, path: item.path ? `[${index}].${item.path}` : `[${index}]` });
    if (!result.ok) return;
    const key = [record.capabilityId, ...TUPLE_AXES.map((axis) => record[axis]), record.dataSchemaVersion ?? 'none'].join('|');
    const existing = seen.get(key);
    if (!existing) {
      seen.set(key, { index, outcome: record.outcome });
      return;
    }
    if (existing.outcome !== record.outcome) {
      errors.push({
        code: 'CONTRACT_INCOMPATIBLE',
        path: `[${index}].outcome`,
        message: `Conflicting outcomes ${JSON.stringify(existing.outcome)} and ${JSON.stringify(record.outcome)} for the same tuple combination (first at [${existing.index}])`,
      });
    }
  });
  return { ok: errors.length === 0, errors, results };
}

const MAJOR_VERSION = /^([0-9]+)\.[0-9]+\.[0-9]+$/;

const MIGRATION_PLAN_CHECK = {
  fields: MIGRATION_PLAN_FIELDS,
  required: MIGRATION_PLAN_FIELDS,
  body(v, record) {
    v.formatVersion(record.planVersion, 'planVersion', RECORD_FORMATS.migrationPlan.version);
    if ('capabilityId' in record) v.catalogueId(record.capabilityId, 'capabilityId');
    const fromOk = 'fromVersion' in record ? v.exactVersion(record.fromVersion, 'fromVersion') : false;
    const toOk = 'toVersion' in record ? v.exactVersion(record.toVersion, 'toVersion') : false;
    if (fromOk && toOk) {
      const fromMajor = Number(MAJOR_VERSION.exec(record.fromVersion)[1]);
      const toMajor = Number(MAJOR_VERSION.exec(record.toVersion)[1]);
      if (toMajor <= fromMajor) {
        v.error('MAJOR_VERSION_REQUIRED', 'toVersion', `toVersion ${record.toVersion} must be a higher major version than fromVersion ${record.fromVersion}`);
      }
    }
    if ('consumerActions' in record && v.array(record.consumerActions, 'consumerActions')) {
      if (record.consumerActions.length === 0) {
        v.error('CONSUMER_ACTION_REQUIRED', 'consumerActions', 'A migration plan requires at least one declared consumer action');
      }
      record.consumerActions.forEach((item, index) => v.string(item, `consumerActions[${index}]`, { max: 512 }));
    }
    if ('dataSteps' in record) v.referenceArray(record.dataSteps, 'dataSteps');
    if ('verificationEvidenceRefs' in record) {
      v.referenceArray(record.verificationEvidenceRefs, 'verificationEvidenceRefs', {
        minItems: 1,
        emptyCode: 'EVIDENCE_REQUIRED',
        emptyMessage: 'A migration plan requires at least one verification evidence reference',
      });
    }
    if ('ownerApprovalRef' in record) v.reference(record.ownerApprovalRef, 'ownerApprovalRef');
    const declared = 'deprecationDeclaredAt' in record ? v.date(record.deprecationDeclaredAt, 'deprecationDeclaredAt') : null;
    const ends = 'windowEndsAt' in record ? v.date(record.windowEndsAt, 'windowEndsAt') : null;
    if (declared && ends) {
      const days = Math.round((ends.getTime() - declared.getTime()) / DAY_MS);
      if (days < MIN_DEPRECATION_DAYS) {
        v.error('DEPRECATION_WINDOW_TOO_SHORT', 'windowEndsAt', `The deprecation window is ${days} day(s); at least ${MIN_DEPRECATION_DAYS} days are required`);
      }
    }
  },
};

export function validateMigrationPlanRecord(record) {
  return new BaseValidator().run(record, MIGRATION_PLAN_CHECK, 'Migration plan');
}

const LIFECYCLE_TRANSITION_CHECK = {
  fields: LIFECYCLE_TRANSITION_FIELDS,
  required: LIFECYCLE_TRANSITION_FIELDS,
  body(v, record) {
    if ('componentId' in record) v.catalogueId(record.componentId, 'componentId');
    const fromOk = 'fromState' in record ? v.enumValue(record.fromState, LIFECYCLE_STATES, 'fromState') : false;
    const toOk = 'toState' in record ? v.enumValue(record.toState, LIFECYCLE_STATES, 'toState') : false;
    if (fromOk && toOk && record.fromState === record.toState) {
      v.error('INVALID_TRANSITION', 'toState', `A lifecycle transition must change state; both states are ${record.fromState}`);
    }
    if ('guardRefs' in record) {
      v.referenceArray(record.guardRefs, 'guardRefs', {
        minItems: 1,
        emptyCode: 'GUARD_REQUIRED',
        emptyMessage: 'A lifecycle transition requires at least one guard reference',
      });
    }
    if ('evidenceRefs' in record) {
      v.referenceArray(record.evidenceRefs, 'evidenceRefs', {
        minItems: 1,
        emptyCode: 'EVIDENCE_REQUIRED',
        emptyMessage: 'A lifecycle transition requires at least one evidence reference',
      });
    }
    if ('ownerApprovalRef' in record) v.reference(record.ownerApprovalRef, 'ownerApprovalRef');
    if ('plannedAt' in record) v.date(record.plannedAt, 'plannedAt');
  },
};

export function validateLifecycleTransition(record) {
  return new BaseValidator().run(record, LIFECYCLE_TRANSITION_CHECK, 'Lifecycle transition');
}

const UI_CONTRIBUTION_CHECK = {
  fields: UI_CONTRIBUTION_FIELDS,
  required: UI_CONTRIBUTION_FIELDS,
  body(v, record) {
    if ('id' in record) v.contractId(record.id, 'id');
    if ('kind' in record) v.enumValue(record.kind, UI_CONTRIBUTION_KINDS, 'kind');
    if ('routeKey' in record) v.contractId(record.routeKey, 'routeKey');
    if ('permission' in record) v.permissionId(record.permission, 'permission');
  },
};

export function validateUiContribution(record) {
  return new BaseValidator().run(record, UI_CONTRIBUTION_CHECK, 'UI contribution');
}

const PACKAGE_CHECK = {
  fields: PACKAGE_FIELDS,
  required: PACKAGE_FIELDS,
  body(v, record) {
    if ('packageId' in record) v.contractId(record.packageId, 'packageId');
    if ('moduleVersion' in record) v.exactVersion(record.moduleVersion, 'moduleVersion');
    if ('manifestRef' in record) v.reference(record.manifestRef, 'manifestRef');
    if ('catalogueRecordRefs' in record && v.array(record.catalogueRecordRefs, 'catalogueRecordRefs')) {
      record.catalogueRecordRefs.forEach((item, index) => v.catalogueId(item, `catalogueRecordRefs[${index}]`));
    }
    for (const key of ['dependencyRefs', 'compatibilityTupleRefs']) {
      if (key in record) v.referenceArray(record[key], key);
    }
    if ('uiContributionRefs' in record && v.array(record.uiContributionRefs, 'uiContributionRefs')) {
      record.uiContributionRefs.forEach((item, index) => v.contractId(item, `uiContributionRefs[${index}]`));
    }
    if ('provenanceRef' in record) {
      if (typeof record.provenanceRef !== 'string' || record.provenanceRef.trim().length === 0) {
        v.error('PROVENANCE_REQUIRED', 'provenanceRef', 'A package record requires a non-empty provenance reference');
      } else {
        v.reference(record.provenanceRef, 'provenanceRef');
      }
    }
    const outcomeOk = 'validationOutcome' in record ? v.enumValue(record.validationOutcome, PACKAGE_OUTCOMES, 'validationOutcome') : false;
    let codesLength = null;
    if ('codeList' in record && v.array(record.codeList, 'codeList')) {
      codesLength = record.codeList.length;
      record.codeList.forEach((item, index) => {
        if (typeof item !== 'string' || !ERROR_CODE.test(item)) {
          v.error('INVALID_FIELD', `codeList[${index}]`, 'Code must be an uppercase code such as PERMISSION_UNDECLARED');
        }
      });
    }
    if (outcomeOk && codesLength !== null) {
      if (record.validationOutcome === 'PASS' && codesLength > 0) {
        v.error('OUTCOME_CODE_CONFLICT', 'codeList', 'A PASS outcome must carry an empty code list');
      }
      if (record.validationOutcome === 'REJECT' && codesLength === 0) {
        v.error('CODE_REQUIRED', 'codeList', 'A REJECT outcome must carry at least one code');
      }
    }
    if ('validatedAt' in record) v.date(record.validatedAt, 'validatedAt');
  },
};

export function validatePackageRecord(record) {
  return new BaseValidator().run(record, PACKAGE_CHECK, 'Package');
}
