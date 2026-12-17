// Test-only inert fixture data, extracted from docs/17-LEVEL-B-CONTRACTS/05-INERT-FIXTURES.md §3–§4.
// Never loaded or referenced by any runtime path.

export const F01 = {
  catalogueVersion: '0.1.0',
  id: 'authority.f01.platform.runtime.lifecycle-read',
  technicalName: 'lifecycleRead',
  displayName: 'Lifecycle read',
  description: 'Illustrative read-only declaration of a lifecycle state query; inert example, no implementation.',
  publisher: 'AUTHORITY Architecture',
  owner: 'Runtime',
  domain: 'runtime',
  componentType: 'Capability',
  family: 'F01',
  version: '0.1.0',
  contractVersion: '0.1.0',
  status: 'DOCUMENTÉ',
  lifecycleState: 'Draft',
  evidence: ['UNKNOWN — REQUIRES VERIFICATION'],
  extensions: {
    functional: {
      purpose: 'Read the metadata lifecycle state of a declared component.',
      capabilityKind: 'read',
    },
  },
};

export const F02 = {
  catalogueVersion: '0.1.0',
  id: 'authority.business.sales.orders.confirm',
  technicalName: 'salesOrdersConfirm',
  displayName: 'Confirm sales order',
  description: 'Illustrative declaration of a sales order confirmation capability; inert example, no implementation.',
  publisher: 'AUTHORITY Sales',
  owner: 'Sales',
  domain: 'sales',
  componentType: 'Capability',
  family: 'F02',
  version: '1.0.0',
  contractVersion: '1.0.0',
  status: 'DOCUMENTÉ',
  lifecycleState: 'Draft',
  evidence: ['UNKNOWN — REQUIRES VERIFICATION'],
  extensions: {
    functional: {
      purpose: 'Confirm a sales order by its identifier.',
      capabilityKind: 'mutation',
      preconditions: ['Order exists in the current tenant.'],
      postconditions: ['Order status becomes confirmed.'],
    },
    input: {
      schemaRef: 'contract:sales.orders.confirm.input@1.0.0',
      items: [
        {
          identifier: 'orderId',
          type: 'string',
          required: true,
          sensitivity: 'confidential',
          schemaRef: 'contract:sales.orders.confirm.input.orderId@1.0.0',
        },
      ],
    },
    output: {
      schemaRef: 'contract:sales.orders.confirm.output@1.0.0',
      items: [
        {
          identifier: 'orderId',
          type: 'string',
          sensitivity: 'internal',
          schemaRef: 'contract:sales.orders.confirm.output.orderId@1.0.0',
        },
      ],
      successConditions: ['Order status is confirmed.'],
      errorConditions: ['ORDER_NOT_FOUND', 'ORDER_ALREADY_CONFIRMED'],
      errorModelRef: 'platform.http.rfc9457',
      resultSemantics: 'Returns the confirmed order identifier.',
    },
    security: {
      requiredPermissions: ['sales.order.confirm'],
      tenantContext: 'required',
      dataClassification: 'confidential',
      auditRequirement: 'standard',
    },
    automation: {
      idempotency: 'idempotent-key',
      timeout: '5s',
      retry: 'none',
    },
    dependency: {
      resolutionPolicy: 'exact-only',
    },
    operational: {
      implementationBindingRef: 'provider:sales-orders#confirm',
      healthRef: 'provider:sales-orders.health',
      metricsRef: 'provider:sales-orders.metrics',
      logsRef: 'provider:sales-orders.logs',
      tracingRef: 'provider:sales-orders.tracing',
      executionLimits: 'single order per call',
    },
  },
};

export const F03 = {
  catalogueVersion: '0.1.0',
  id: 'authority.f02.sales.billing.invoice-read',
  technicalName: 'invoiceRead',
  displayName: 'Invoice read',
  description: 'Invalid example: unknown family block.',
  publisher: 'AUTHORITY Sales',
  owner: 'Sales',
  domain: 'sales',
  componentType: 'Capability',
  family: 'F02',
  version: '0.1.0',
  contractVersion: '0.1.0',
  status: 'DOCUMENTÉ',
  lifecycleState: 'Draft',
  evidence: ['UNKNOWN — REQUIRES VERIFICATION'],
  extensions: {
    billing: { metered: true },
  },
};

export const F04 = {
  catalogueVersion: '0.1.0',
  id: 'authority.f02.sales.orders.list',
  technicalName: 'salesOrdersList',
  displayName: 'List sales orders',
  description: 'Invalid example: unknown root field.',
  publisher: 'AUTHORITY Sales',
  owner: 'Sales',
  domain: 'sales',
  componentType: 'Capability',
  family: 'F02',
  version: '0.1.0',
  contractVersion: '0.1.0',
  status: 'DOCUMENTÉ',
  lifecycleState: 'Draft',
  evidence: ['UNKNOWN — REQUIRES VERIFICATION'],
  customProperties: { loader: 'inline' },
  extensions: {},
};

export const F05 = {
  capabilities: {
    provides: [
      {
        contractId: 'sales.orders.on-confirmed',
        contractVersion: '1.0.0',
        contractType: 'trigger',
      },
    ],
  },
};

export const F06 = {
  catalogueVersion: '0.1.0',
  id: 'authority.f02.sales.orders.archive',
  technicalName: 'salesOrdersArchive',
  displayName: 'Archive sales order',
  description: 'Invalid example: undeclared required permission.',
  publisher: 'AUTHORITY Sales',
  owner: 'Sales',
  domain: 'sales',
  componentType: 'Capability',
  family: 'F02',
  version: '0.1.0',
  contractVersion: '0.1.0',
  status: 'DOCUMENTÉ',
  lifecycleState: 'Draft',
  evidence: ['UNKNOWN — REQUIRES VERIFICATION'],
  extensions: {
    security: {
      requiredPermissions: ['sales.order.archive'],
      tenantContext: 'required',
    },
  },
};

export const F07 = {
  catalogueVersion: '0.1.0',
  id: 'authority.f02.sales.orders.delete',
  technicalName: 'salesOrdersDelete',
  displayName: 'Delete sales order',
  description: 'Invalid example: EXISTANT without evidence.',
  publisher: 'AUTHORITY Sales',
  owner: 'Sales',
  domain: 'sales',
  componentType: 'Capability',
  family: 'F02',
  version: '0.1.0',
  contractVersion: '0.1.0',
  status: 'EXISTANT',
  lifecycleState: 'Draft',
  evidence: [],
  extensions: {},
};

export const F08 = {
  catalogueVersion: '0.1.0',
  id: 'authority.f02.sales.orders.run',
  technicalName: 'salesOrdersRun',
  displayName: 'Run sales order hook',
  description: 'Invalid example: executable payload field.',
  publisher: 'AUTHORITY Sales',
  owner: 'Sales',
  domain: 'sales',
  componentType: 'Capability',
  family: 'F02',
  version: '0.1.0',
  contractVersion: '0.1.0',
  status: 'DOCUMENTÉ',
  lifecycleState: 'Draft',
  evidence: ['UNKNOWN — REQUIRES VERIFICATION'],
  extensions: {
    functional: {
      purpose: 'Invalid example.',
      script: 'process.exit(1)',
    },
  },
};

export const FIXTURES = Object.freeze({ 'F-01': F01, 'F-02': F02, 'F-03': F03, 'F-04': F04, 'F-05': F05, 'F-06': F06, 'F-07': F07, 'F-08': F08 });
