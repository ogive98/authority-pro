import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import test from 'node:test';

const root = fileURLToPath(new URL('../', import.meta.url));
const rulesText = readFileSync(`${root}deploy/observability/prometheus-rules.yml`, 'utf8');
const scrapeText = readFileSync(`${root}deploy/observability/prometheus-scrape.example.yml`, 'utf8');
const runbook = 'docs/15-FOUNDATION-9.5/phase-3/01-OBSERVABILITY-GATE.md';
const alerts = rulesText.split(/^\s*-\s+alert:\s*/m).slice(1).map((block) => ({
  name: block.split('\n')[0].trim(),
  body: block,
}));
const families = /^(?:up|authority_[a-z0-9_]+|http_server_[a-z0-9_]+|jvm_[a-z0-9_]+|process_[a-z0-9_]+|tomcat_[a-z0-9_]+|hikaricp_[a-z0-9_]+)$/;

test('the rules file declares the expected alert set', () => {
  assert.deepEqual(alerts.map(({ name }) => name).sort(), [
    'AuthorityProGcOverhead',
    'AuthorityProHeapSaturated',
    'AuthorityProInstanceDown',
    'AuthorityProLatencyP95High',
    'AuthorityProPoolPending',
    'AuthorityProRuntimeBlockedStreams',
    'AuthorityProRuntimeConsumerLagHigh',
    'AuthorityProRuntimeDispatcherSaturation',
    'AuthorityProRuntimeIdempotencyConflicts',
    'AuthorityProRuntimeInboxDuplicates',
    'AuthorityProRuntimeLeaseReclaims',
    'AuthorityProRuntimeParkedDeliveries',
    'AuthorityProRuntimePendingAgeHigh',
    'AuthorityProRuntimeSchedulerMisfires',
    'AuthorityProRuntimeStaleCompletions',
    'AuthorityProRuntimeWorkflowFailures',
    'AuthorityProRuntimeWorkflowResumes',
    'AuthorityProServerErrorRate',
  ]);
});

test('every alert carries an expression, a duration, a severity and the runbook', () => {
  for (const { name, body } of alerts) {
    assert.match(body, /^\s+expr:\s+\S.+$/m, `${name} expr`);
    assert.match(body, /^\s+for:\s+\d+[smhd]$/m, `${name} for`);
    assert.match(body, /^\s+severity:\s+(?:critical|warning)$/m, `${name} severity`);
    assert.ok(body.includes(`runbook: ${runbook}`), `${name} runbook`);
  }
});

test('every expression uses a bounded metric family prefix', () => {
  const keywords = new Set(['sum', 'rate', 'increase', 'max', 'clamp_min', 'histogram_quantile', 'by', 'le',
    'job', 'status', 'state', 'area', 'or', 'and', 'on', 'ignoring', 'without', 'group_left',
    'group_right', 'offset', 'bool']);
  const referenced = new Set();
  for (const { body } of alerts) {
    const expression = body.match(/^\s+expr:\s+(.+)$/m)?.[1] ?? '';
    assert.ok(expression, 'expression present');
    const stripped = expression.replace(/"[^"]*"/g, '').replace(/\b\d+(?:\.\d+)?[smhd]?\b/g, '');
    for (const match of stripped.matchAll(/(?<![A-Za-z0-9_])[A-Za-z_][A-Za-z0-9_]*(?![A-Za-z0-9_])/g)) {
      if (!keywords.has(match[0])) referenced.add(match[0]);
    }
  }
  assert.ok(referenced.size >= 3, [...referenced].join(','));
  for (const name of referenced) assert.match(name, families, name);
});

test('the request counter feeds the error-rate alert and up feeds the down alert', () => {
  assert.ok(alerts.some(({ body }) => body.includes('authority_http_requests_total') && body.includes('status="5xx"')));
  assert.ok(alerts.some(({ body }) => body.includes('up{job="authority-pro"} == 0')));
});

test('the scrape template targets the loopback metrics path and loads the rules', () => {
  assert.match(scrapeText, /^\s+-\s+job_name: authority-pro$/m);
  assert.match(scrapeText, /^\s+metrics_path: \/actuator\/prometheus$/m);
  assert.match(scrapeText, /^\s+-\s+targets: \["127\.0\.0\.1:8080"\]$/m);
  assert.match(scrapeText, /^\s+-\s+prometheus-rules\.yml$/m);
});

test('the linked runbook exists', () => {
  assert.ok(existsSync(`${root}${runbook}`), runbook);
});
