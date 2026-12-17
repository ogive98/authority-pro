export const DIALECT = Object.freeze({ name: 'authority-catalogue-record', version: '0.1.0' });
export const MAX_RECORD_BYTES = 64 * 1024;
export const MAX_TEXT = 2000;
export const SEGMENT_BUDGET = 115;
export const UNKNOWN = 'UNKNOWN — REQUIRES VERIFICATION';

export const COMPONENT_TYPES = Object.freeze([
  'Platform Foundation', 'Platform Engine', 'Business Module', 'Submodule', 'Capability',
  'Functionality', 'Builder', 'Studio', 'Application', 'Portal', 'Connector', 'Extension',
  'Workflow', 'Agent', 'Template', 'Industry Pack', 'Country Pack', 'Data Entity', 'Event',
  'Command', 'Query', 'Policy', 'Resource',
]);
export const FAMILIES = Object.freeze(['F01', 'F02', 'F03', 'F04', 'F05', 'F06', 'F07', 'F08', 'F09', 'F10', 'F11', 'F12']);
export const STATUSES = Object.freeze(['EXISTANT', 'DOCUMENTÉ', 'À CONCEVOIR', 'FUTUR']);
export const LIFECYCLE_STATES = Object.freeze([
  'Draft', 'Validated', 'Approved', 'Available', 'Enabled', 'Disabled', 'Deprecated', 'Retired', 'Archived',
]);
export const EXTENSION_BLOCKS = Object.freeze([
  'taxonomy', 'functional', 'input', 'output', 'connectivity', 'automation', 'ai', 'security',
  'dependency', 'ui', 'lifecycle', 'commercial', 'operational',
]);
export const CAPABILITY_KINDS = Object.freeze(['read', 'mutation', 'event', 'trigger', 'condition', 'transformation', 'ai-tool']);
export const SENSITIVITY = Object.freeze(['public', 'internal', 'confidential', 'restricted']);
export const TENANT_CONTEXT = Object.freeze(['required', 'control-plane-only']);
export const AUDIT_REQUIREMENT = Object.freeze(['none', 'standard', 'elevated']);
export const TRUST_LEVEL = Object.freeze(['first-party', 'partner', 'untrusted']);
export const IDEMPOTENCY = Object.freeze(['not-applicable', 'idempotent-key', 'at-most-once', 'at-least-once']);
export const EXPOSURE_CLASS = Object.freeze(['none', 'read-only', 'suggest', 'act-with-approval', 'act-within-policy']);
export const COST_CLASS = Object.freeze(['none', 'low', 'medium', 'high']);
export const FREE_PAID = Object.freeze(['free', 'paid']);
export const RESOLUTION_POLICY = Object.freeze(['exact-only']);

const ENVELOPE_FIELDS = Object.freeze([
  'catalogueVersion', 'id', 'technicalName', 'displayName', 'description', 'publisher', 'owner',
  'domain', 'componentType', 'family', 'version', 'contractVersion', 'status', 'lifecycleState',
  'evidence', 'extensions',
]);
const ENVELOPE = new Set(ENVELOPE_FIELDS);
const EXTENSION_SET = new Set(EXTENSION_BLOCKS);
const COMPONENT_TYPE_SET = new Set(COMPONENT_TYPES);
const FAMILY_SET = new Set(FAMILIES);
const STATUS_SET = new Set(STATUSES);
const LIFECYCLE_SET = new Set(LIFECYCLE_STATES);

const CATALOGUE_ID = /^authority\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*$/;
const EXACT_VERSION = /^(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)$/;
const DOMAIN_TOKEN = /^[a-z][a-z0-9]*(?:-[a-z0-9]+)*$/;
const PERMISSION_ID = /^[a-z][a-z0-9_]*(?:\.[a-z][a-z0-9_]*)+$/;
const SYMBOLIC_ID = /^[a-z][a-z0-9]*(?:[.-][a-z0-9]+)*$/;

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

class RecordValidator {
  constructor(context = {}) {
    this.context = context;
    this.errors = [];
    this.permissionCheck = 'PASS';
    this.record = undefined;
  }

  error(code, path, message) {
    this.errors.push({ code, path, message });
  }

  result() {
    return { ok: this.errors.length === 0, errors: this.errors, checks: { permissions: this.permissionCheck } };
  }

  run(record) {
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
    if (size > MAX_RECORD_BYTES) {
      this.error('RECORD_OVERSIZED', '', `Record is ${size} bytes; the limit is ${MAX_RECORD_BYTES} bytes`);
    }
    if (!isObject(record)) {
      this.error('INVALID_RECORD', '', 'Record must be a JSON object');
      return this.result();
    }
    this.record = record;
    this.scanContent(record, '');
    this.envelope(record);
    this.extensions(record);
    this.uccRules(record);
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
      if (!allowed.includes(key)) this.error('UNKNOWN_FIELD', `${path}.${key}`, `Unknown field: ${key}`);
    }
  }

  required(value, requiredKeys, path) {
    for (const key of requiredKeys) {
      if (!(key in value)) this.error('MISSING_FIELD', `${path}.${key}`, `Missing required field: ${key}`);
    }
  }

  string(value, path, { max = MAX_TEXT, min = 1, pattern, code = 'INVALID_FIELD', message } = {}) {
    if (typeof value !== 'string') {
      this.error(code, path, 'Expected a string');
      return false;
    }
    if (value.trim().length < min) {
      this.error(code, path, 'Expected a non-empty string');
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

  boolean(value, path) {
    if (typeof value !== 'boolean') this.error('INVALID_FIELD', path, 'Expected a boolean');
  }

  enumValue(value, allowed, path, code = 'INVALID_ENUM') {
    if (!allowed.includes(value)) {
      this.error(code, path, `Value ${JSON.stringify(value)} is not one of: ${allowed.join(', ')}`);
    }
  }

  strings(value, path, minItems = 0) {
    if (!Array.isArray(value)) {
      this.error('INVALID_FIELD', path, 'Expected an array of strings');
      return;
    }
    if (value.length < minItems) this.error('INVALID_FIELD', path, `Expected at least ${minItems} item(s)`);
    value.forEach((item, index) => this.string(item, `${path}[${index}]`));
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
    const segments = value.split('.').slice(1);
    const sum = segments.reduce((total, segment) => total + segment.length, 0);
    if (sum > SEGMENT_BUDGET) {
      this.error('INVALID_IDENTIFIER', path, `Variable segments sum to ${sum}; the limit is ${SEGMENT_BUDGET}`);
      return false;
    }
    return true;
  }

  catalogueRefs(value, path) {
    if (!Array.isArray(value)) {
      this.error('INVALID_FIELD', path, 'Expected an array of catalogue IDs');
      return;
    }
    value.forEach((item, index) => this.catalogueId(item, `${path}[${index}]`));
  }

  version(value, path) {
    this.string(value, path, {
      max: 32,
      code: 'INVALID_VERSION',
      pattern: EXACT_VERSION,
      message: 'Version must be an exact three-part MAJOR.MINOR.PATCH value',
    });
  }

  envelope(record) {
    for (const key of Object.keys(record)) {
      if (!ENVELOPE.has(key)) this.error('UNKNOWN_FIELD', key, `Unknown field: ${key}`);
    }
    for (const key of ENVELOPE_FIELDS) {
      if (!(key in record)) this.error('MISSING_FIELD', key, `Missing required field: ${key}`);
    }
    if ('catalogueVersion' in record && record.catalogueVersion !== DIALECT.version) {
      this.error('DIALECT_VERSION_UNSUPPORTED', 'catalogueVersion', `Unsupported dialect version: ${JSON.stringify(record.catalogueVersion)}`);
    }
    if ('id' in record) this.catalogueId(record.id, 'id');
    if ('technicalName' in record) this.string(record.technicalName, 'technicalName', { max: 128 });
    if ('displayName' in record) this.string(record.displayName, 'displayName', { max: 128 });
    if ('description' in record) this.string(record.description, 'description', { max: 2000 });
    if ('publisher' in record) this.string(record.publisher, 'publisher');
    if ('owner' in record) this.string(record.owner, 'owner');
    if ('domain' in record) {
      this.string(record.domain, 'domain', { max: 64, pattern: DOMAIN_TOKEN, message: 'Domain must be a lowercase technical token' });
    }
    if ('componentType' in record && !COMPONENT_TYPE_SET.has(record.componentType)) {
      this.enumValue(record.componentType, COMPONENT_TYPES, 'componentType');
    }
    if ('family' in record && !FAMILY_SET.has(record.family)) this.enumValue(record.family, FAMILIES, 'family');
    if ('version' in record) this.version(record.version, 'version');
    if ('contractVersion' in record) this.version(record.contractVersion, 'contractVersion');
    if ('status' in record && !STATUS_SET.has(record.status)) this.enumValue(record.status, STATUSES, 'status');
    if ('lifecycleState' in record && !LIFECYCLE_SET.has(record.lifecycleState)) {
      this.enumValue(record.lifecycleState, LIFECYCLE_STATES, 'lifecycleState');
    }
    if ('evidence' in record) this.evidence(record.evidence, record.status);
    const ownership = this.context.ownership;
    if (isObject(ownership) && typeof record.id === 'string' && Object.hasOwn(ownership, record.id) && ownership[record.id] !== record.owner) {
      this.error('OWNERSHIP_CONFLICT', 'owner', `Owner ${JSON.stringify(record.owner)} conflicts with the read-model owner ${JSON.stringify(ownership[record.id])} of ${record.id}`);
    }
  }

  evidence(evidence, status) {
    if (!Array.isArray(evidence)) {
      this.error('INVALID_FIELD', 'evidence', 'Expected an array of evidence references');
      return;
    }
    evidence.forEach((entry, index) => {
      if (typeof entry !== 'string' || !entry.trim()) {
        this.error('INVALID_FIELD', `evidence[${index}]`, 'Evidence entries must be non-empty strings');
      }
    });
    const concrete = evidence.filter((entry) => typeof entry === 'string' && entry.trim() && entry.trim() !== UNKNOWN);
    if (status === 'EXISTANT') {
      if (concrete.length === 0) {
        this.error('EXISTANT_WITHOUT_EVIDENCE', 'evidence', 'EXISTANT requires at least one concrete evidence reference');
      }
    } else if (evidence.length === 0) {
      this.error('INVALID_FIELD', 'evidence', `Evidence must contain a reference or the literal ${UNKNOWN}`);
    }
  }

  extensions(record) {
    if (!('extensions' in record)) return;
    const extensions = record.extensions;
    if (!isObject(extensions)) {
      this.error('INVALID_FIELD', 'extensions', 'Expected an object of metadata family blocks');
      return;
    }
    for (const [key, block] of Object.entries(extensions)) {
      const path = `extensions.${key}`;
      if (!EXTENSION_SET.has(key)) {
        this.error('UNKNOWN_EXTENSION_FAMILY', path, `Unknown metadata family block: ${key}`);
        continue;
      }
      if (!isObject(block)) {
        this.error('INVALID_BLOCK', path, `Block ${key} must be an object`);
        continue;
      }
      this.block(key, block, path);
    }
  }

  block(name, block, path) {
    switch (name) {
      case 'taxonomy': return this.taxonomy(block, path);
      case 'functional': return this.functional(block, path);
      case 'input': return this.input(block, path);
      case 'output': return this.output(block, path);
      case 'connectivity': return this.connectivity(block, path);
      case 'automation': return this.automation(block, path);
      case 'ai': return this.ai(block, path);
      case 'security': return this.security(block, path);
      case 'dependency': return this.dependency(block, path);
      case 'ui': return this.ui(block, path);
      case 'lifecycle': return this.lifecycle(block, path);
      case 'commercial': return this.commercial(block, path);
      case 'operational': return this.operational(block, path);
      default: return undefined;
    }
  }

  taxonomy(block, path) {
    this.keys(block, ['category', 'subcategory', 'parent', 'tags', 'persona', 'applicationContext'], path);
    this.required(block, ['category'], path);
    if ('category' in block) this.string(block.category, `${path}.category`, { max: 128 });
    if ('subcategory' in block) this.string(block.subcategory, `${path}.subcategory`, { max: 128 });
    if ('parent' in block) this.catalogueId(block.parent, `${path}.parent`);
    if ('tags' in block) {
      if (!isObject(block.tags)) this.error('INVALID_FIELD', `${path}.tags`, 'Expected an object');
      else {
        this.keys(block.tags, ['industry', 'country', 'functional', 'technical'], `${path}.tags`);
        for (const key of ['industry', 'country', 'functional', 'technical']) {
          if (key in block.tags) this.strings(block.tags[key], `${path}.tags.${key}`);
        }
      }
    }
    if ('persona' in block) this.strings(block.persona, `${path}.persona`);
    if ('applicationContext' in block) this.strings(block.applicationContext, `${path}.applicationContext`);
  }

  functional(block, path) {
    this.keys(block, ['purpose', 'capabilityKind', 'useCases', 'preconditions', 'postconditions', 'operations', 'limitations', 'outcomes'], path);
    this.required(block, ['purpose'], path);
    if ('purpose' in block) this.string(block.purpose, `${path}.purpose`);
    if ('capabilityKind' in block) this.enumValue(block.capabilityKind, CAPABILITY_KINDS, `${path}.capabilityKind`);
    for (const key of ['useCases', 'preconditions', 'postconditions', 'operations', 'limitations', 'outcomes']) {
      if (key in block) this.strings(block[key], `${path}.${key}`);
    }
  }

  input(block, path) {
    this.keys(block, ['schemaRef', 'items'], path);
    this.required(block, ['items'], path);
    if ('schemaRef' in block) this.string(block.schemaRef, `${path}.schemaRef`);
    if ('items' in block) {
      this.itemList(block.items, `${path}.items`, ['identifier', 'type', 'required', 'sensitivity', 'schemaRef'],
        ['identifier', 'type', 'required', 'validation', 'safeDefault', 'constraints', 'sensitivity', 'schemaRef']);
    }
  }

  output(block, path) {
    this.keys(block, ['schemaRef', 'items', 'successConditions', 'errorConditions', 'errorModelRef', 'resultSemantics'], path);
    this.required(block, ['items', 'resultSemantics'], path);
    if ('schemaRef' in block) this.string(block.schemaRef, `${path}.schemaRef`);
    if ('items' in block) {
      this.itemList(block.items, `${path}.items`, ['identifier', 'type', 'sensitivity', 'schemaRef'],
        ['identifier', 'type', 'sensitivity', 'schemaRef']);
    }
    if ('successConditions' in block) this.strings(block.successConditions, `${path}.successConditions`);
    if ('errorConditions' in block) this.strings(block.errorConditions, `${path}.errorConditions`);
    if ('errorModelRef' in block) this.string(block.errorModelRef, `${path}.errorModelRef`);
    if ('resultSemantics' in block) this.string(block.resultSemantics, `${path}.resultSemantics`);
  }

  itemList(value, path, requiredKeys, allowedKeys) {
    if (!Array.isArray(value) || value.length === 0) {
      this.error('INVALID_BLOCK', path, 'Expected a non-empty array of items');
      if (!Array.isArray(value)) return;
    }
    value.forEach((item, index) => {
      const itemPath = `${path}[${index}]`;
      if (!isObject(item)) {
        this.error('INVALID_BLOCK', itemPath, 'Expected an object');
        return;
      }
      this.keys(item, allowedKeys, itemPath);
      this.required(item, requiredKeys, itemPath);
      if ('identifier' in item) this.string(item.identifier, `${itemPath}.identifier`, { max: 128 });
      if ('type' in item) this.string(item.type, `${itemPath}.type`, { max: 128 });
      if ('required' in item) this.boolean(item.required, `${itemPath}.required`);
      if ('validation' in item) this.string(item.validation, `${itemPath}.validation`, { max: 256 });
      if ('safeDefault' in item) this.string(item.safeDefault, `${itemPath}.safeDefault`);
      if ('constraints' in item) this.strings(item.constraints, `${itemPath}.constraints`);
      if ('sensitivity' in item) this.enumValue(item.sensitivity, SENSITIVITY, `${itemPath}.sensitivity`);
      if ('schemaRef' in item) this.string(item.schemaRef, `${itemPath}.schemaRef`);
    });
  }

  connectivity(block, path) {
    const fields = ['commands', 'queries', 'publishedEvents', 'consumedEvents', 'apiOperations', 'webhooks', 'protocols', 'connectors', 'triggers', 'actions', 'externalDependencies'];
    this.keys(block, fields, path);
    for (const key of fields) if (key in block) this.strings(block[key], `${path}.${key}`);
  }

  automation(block, path) {
    this.keys(block, ['commanderCompatible', 'triggerTypes', 'actionTypes', 'conditions', 'mappings', 'retry', 'idempotency', 'timeout', 'compensation', 'approval', 'executionRestrictions'], path);
    for (const key of ['commanderCompatible', 'approval']) if (key in block) this.boolean(block[key], `${path}.${key}`);
    for (const key of ['triggerTypes', 'actionTypes', 'conditions', 'mappings', 'executionRestrictions']) {
      if (key in block) this.strings(block[key], `${path}.${key}`);
    }
    for (const key of ['retry', 'timeout', 'compensation']) {
      if (key in block) this.string(block[key], `${path}.${key}`, { max: 256 });
    }
    if ('idempotency' in block) this.enumValue(block.idempotency, IDEMPOTENCY, `${path}.idempotency`);
  }

  ai(block, path) {
    this.keys(block, ['semanticDescription', 'supportedTasks', 'authorizedTools', 'context', 'schemas', 'confidence', 'humanReview', 'prohibitedOperations', 'exposureClass', 'modelConstraints', 'costClass', 'agentCompatibility'], path);
    if ('semanticDescription' in block) this.string(block.semanticDescription, `${path}.semanticDescription`);
    for (const key of ['supportedTasks', 'context', 'schemas', 'prohibitedOperations', 'modelConstraints']) {
      if (key in block) this.strings(block[key], `${path}.${key}`);
    }
    if ('authorizedTools' in block) this.catalogueRefs(block.authorizedTools, `${path}.authorizedTools`);
    if ('confidence' in block) this.string(block.confidence, `${path}.confidence`, { max: 256 });
    if ('humanReview' in block) this.boolean(block.humanReview, `${path}.humanReview`);
    if ('exposureClass' in block) this.enumValue(block.exposureClass, EXPOSURE_CLASS, `${path}.exposureClass`);
    if ('costClass' in block) this.enumValue(block.costClass, COST_CLASS, `${path}.costClass`);
    if ('agentCompatibility' in block) this.string(block.agentCompatibility, `${path}.agentCompatibility`, { max: 256 });
  }

  security(block, path) {
    this.keys(block, ['requiredPermissions', 'policyScopes', 'tenantContext', 'dataClassification', 'sensitiveHandling', 'auditRequirement', 'trustLevel', 'network', 'resourceLimits', 'approvals'], path);
    if ('requiredPermissions' in block) this.permissions(block.requiredPermissions, `${path}.requiredPermissions`);
    if ('policyScopes' in block) this.strings(block.policyScopes, `${path}.policyScopes`);
    if ('tenantContext' in block) this.enumValue(block.tenantContext, TENANT_CONTEXT, `${path}.tenantContext`);
    if ('dataClassification' in block) this.enumValue(block.dataClassification, SENSITIVITY, `${path}.dataClassification`);
    if ('sensitiveHandling' in block) this.string(block.sensitiveHandling, `${path}.sensitiveHandling`);
    if ('auditRequirement' in block) this.enumValue(block.auditRequirement, AUDIT_REQUIREMENT, `${path}.auditRequirement`);
    if ('trustLevel' in block) this.enumValue(block.trustLevel, TRUST_LEVEL, `${path}.trustLevel`);
    if ('network' in block) this.string(block.network, `${path}.network`, { max: 256 });
    if ('resourceLimits' in block) this.strings(block.resourceLimits, `${path}.resourceLimits`);
    if ('approvals' in block) this.strings(block.approvals, `${path}.approvals`);
  }

  permissions(value, path) {
    if (!Array.isArray(value)) {
      this.error('INVALID_FIELD', path, 'Expected an array of permission IDs');
      return;
    }
    if (value.length === 0) return;
    const declared = this.context.declaredPermissions;
    if (declared === undefined && this.permissionCheck !== 'FAIL') this.permissionCheck = UNKNOWN;
    const declaredSet = declared === undefined ? null : new Set(declared);
    value.forEach((permission, index) => {
      const itemPath = `${path}[${index}]`;
      if (typeof permission !== 'string' || permission.length < 3 || permission.length > 128 || !PERMISSION_ID.test(permission)) {
        this.error('INVALID_PERMISSION_ID', itemPath, `Invalid permission ID: ${String(permission)}`);
        return;
      }
      if (declaredSet && !declaredSet.has(permission)) {
        this.permissionCheck = 'FAIL';
        this.error('PERMISSION_UNDECLARED', itemPath, `Permission is not declared in the access catalogue: ${permission}`);
      }
    });
  }

  dependency(block, path) {
    this.keys(block, ['requiredCapabilities', 'optionalCapabilities', 'requiredModules', 'platformVersions', 'incompatibilities', 'constraints', 'resolutionPolicy'], path);
    if ('requiredCapabilities' in block) this.dependencyList(block.requiredCapabilities, `${path}.requiredCapabilities`, true, true);
    if ('optionalCapabilities' in block) this.dependencyList(block.optionalCapabilities, `${path}.optionalCapabilities`, true, true);
    if ('requiredModules' in block) this.dependencyList(block.requiredModules, `${path}.requiredModules`, false, false);
    if ('platformVersions' in block) this.dependencyList(block.platformVersions, `${path}.platformVersions`, false, false);
    if ('incompatibilities' in block) this.dependencyList(block.incompatibilities, `${path}.incompatibilities`, true, false);
    if ('constraints' in block) this.strings(block.constraints, `${path}.constraints`);
    if ('resolutionPolicy' in block) this.enumValue(block.resolutionPolicy, RESOLUTION_POLICY, `${path}.resolutionPolicy`);
  }

  dependencyList(value, path, capability, selfCheck) {
    if (!Array.isArray(value)) {
      this.error('INVALID_FIELD', path, 'Expected an array');
      return;
    }
    value.forEach((item, index) => {
      const itemPath = `${path}[${index}]`;
      if (!isObject(item)) {
        this.error('INVALID_FIELD', itemPath, 'Expected an object with id and version');
        return;
      }
      this.keys(item, ['id', 'version'], itemPath);
      this.required(item, ['id', 'version'], itemPath);
      if ('id' in item) {
        if (capability) {
          this.catalogueId(item.id, `${itemPath}.id`);
          if (selfCheck && typeof item.id === 'string' && item.id === this.record.id) {
            this.error('SELF_DEPENDENCY', `${itemPath}.id`, `Capability cannot depend on itself: ${item.id}`);
          }
        } else {
          this.string(item.id, `${itemPath}.id`, {
            max: 64,
            pattern: SYMBOLIC_ID,
            message: 'Expected a lowercase symbolic module or platform id',
          });
        }
      }
      if ('version' in item) this.version(item.version, `${itemPath}.version`);
    });
  }

  ui(block, path) {
    const fields = ['navigation', 'screens', 'forms', 'tables', 'components', 'menus', 'actions', 'widgets', 'localization', 'accessibility', 'responsiveBehavior', 'compatibility'];
    this.keys(block, fields, path);
    for (const key of fields) if (key in block) this.strings(block[key], `${path}.${key}`);
  }

  lifecycle(block, path) {
    this.keys(block, ['state'], path);
    this.required(block, ['state'], path);
    if ('state' in block) {
      this.enumValue(block.state, LIFECYCLE_STATES, `${path}.state`);
      if (typeof block.state === 'string' && typeof this.record.lifecycleState === 'string' && block.state !== this.record.lifecycleState) {
        this.error('LIFECYCLE_STATE_CONFLICT', `${path}.state`, `lifecycle.state ${block.state} conflicts with lifecycleState ${this.record.lifecycleState}`);
      }
    }
  }

  commercial(block, path) {
    this.keys(block, ['category', 'freePaid', 'licenseModel', 'subscriptionCompatible', 'entitlementRef', 'metering', 'quotas', 'trial', 'marketplaceState'], path);
    for (const key of ['category', 'licenseModel', 'metering', 'marketplaceState']) {
      if (key in block) this.string(block[key], `${path}.${key}`, { max: 128 });
    }
    if ('freePaid' in block) this.enumValue(block.freePaid, FREE_PAID, `${path}.freePaid`);
    if ('subscriptionCompatible' in block) this.boolean(block.subscriptionCompatible, `${path}.subscriptionCompatible`);
    for (const key of ['entitlementRef', 'trial']) {
      if (key in block) this.string(block[key], `${path}.${key}`, { max: 256 });
    }
    if ('quotas' in block) this.strings(block.quotas, `${path}.quotas`);
  }

  operational(block, path) {
    const refs = ['implementationBindingRef', 'healthRef', 'metricsRef', 'logsRef', 'tracingRef', 'executionLimits', 'recoveryRef', 'backupRef', 'availabilityTarget'];
    this.keys(block, [...refs, 'resources', 'operationalDependencies'], path);
    for (const key of refs) {
      if (key in block) this.string(block[key], `${path}.${key}`, { max: 512 });
    }
    for (const key of ['resources', 'operationalDependencies']) {
      if (key in block) this.strings(block[key], `${path}.${key}`);
    }
  }

  uccRules(record) {
    const extensions = isObject(record.extensions) ? record.extensions : {};
    const functional = isObject(extensions.functional) ? extensions.functional : undefined;
    const security = isObject(extensions.security) ? extensions.security : undefined;
    if (functional?.capabilityKind !== 'mutation') return;
    if (!Array.isArray(security?.requiredPermissions) || security.requiredPermissions.length === 0) {
      this.error('MUTATION_PERMISSION_REQUIRED', 'extensions.security.requiredPermissions', 'A mutation capability requires at least one declared permission');
    }
    if (!AUDIT_REQUIREMENT.includes(security?.auditRequirement) || security.auditRequirement === 'none') {
      this.error('MUTATION_AUDIT_REQUIRED', 'extensions.security.auditRequirement', 'A mutation capability requires an audit declaration other than none');
    }
  }
}

export function validateCatalogueRecord(record, context = {}) {
  return new RecordValidator(context).run(record);
}

export function validateCatalogue(records, context = {}) {
  if (!Array.isArray(records)) {
    return {
      ok: false,
      errors: [{ code: 'INVALID_CATALOGUE', path: '', message: 'Catalogue must be an array of records' }],
      checks: { permissions: 'PASS' },
    };
  }
  const errors = [];
  const results = [];
  const seen = new Map();
  const edges = new Map();
  records.forEach((record, index) => {
    const result = validateCatalogueRecord(record, context);
    results.push(result);
    for (const item of result.errors) {
      errors.push({ ...item, path: item.path ? `[${index}].${item.path}` : `[${index}]` });
    }
    if (!isObject(record) || typeof record.id !== 'string') return;
    const existing = seen.get(record.id);
    if (existing) {
      errors.push({ code: 'CAPABILITY_AMBIGUOUS', path: `[${index}].id`, message: `Capability ${record.id} is declared more than once (first at [${existing.index}])` });
      if (existing.owner !== record.owner) {
        errors.push({ code: 'OWNERSHIP_CONFLICT', path: `[${index}].owner`, message: `Owners ${JSON.stringify(existing.owner)} and ${JSON.stringify(record.owner)} both claim ${record.id}` });
      }
    } else {
      seen.set(record.id, { index, owner: record.owner });
    }
    const dependency = isObject(record.extensions?.dependency) ? record.extensions.dependency : {};
    const targets = [];
    for (const key of ['requiredCapabilities', 'optionalCapabilities']) {
      const list = dependency[key];
      if (!Array.isArray(list)) continue;
      for (const item of list) {
        if (isObject(item) && typeof item.id === 'string' && item.id !== record.id) targets.push(item.id);
      }
    }
    edges.set(record.id, [...(edges.get(record.id) ?? []), ...targets]);
  });
  const state = new Map();
  const reported = new Set();
  const visit = (id, stack) => {
    state.set(id, 1);
    for (const target of edges.get(id) ?? []) {
      if (!edges.has(target)) continue;
      if (state.get(target) === 1) {
        const cycle = [...stack.slice(stack.indexOf(target)), target];
        const key = cycle.join('>');
        if (!reported.has(key)) {
          reported.add(key);
          errors.push({ code: 'DEPENDENCY_CYCLE', path: `[${seen.get(id)?.index ?? 0}].extensions.dependency`, message: `Dependency cycle: ${cycle.join(' -> ')}` });
        }
      } else if (!state.get(target)) {
        visit(target, [...stack, target]);
      }
    }
    state.set(id, 2);
  };
  for (const id of edges.keys()) if (!state.get(id)) visit(id, [id]);
  const permissionStates = results.map((result) => result.checks.permissions);
  const permissions = permissionStates.includes('FAIL') ? 'FAIL' : permissionStates.includes(UNKNOWN) ? UNKNOWN : 'PASS';
  return { ok: errors.length === 0, errors, checks: { permissions }, results };
}
