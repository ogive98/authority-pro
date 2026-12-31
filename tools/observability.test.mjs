import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import test from 'node:test';

const root = fileURLToPath(new URL('../', import.meta.url));
const rulesText = readFileSync(`${root}deploy/observability/prometheus-rules.yml`, 'utf8').replaceAll('\r\n', '\n');
const scrapeText = readFileSync(`${root}deploy/observability/prometheus-scrape.example.yml`, 'utf8').replaceAll('\r\n', '\n');
const alertmanagerText = readFileSync(`${root}deploy/observability/alertmanager.example.yml`, 'utf8').replaceAll('\r\n', '\n');
const fixtureText = readFileSync(`${root}deploy/observability/prometheus-rules.test.yml`, 'utf8').replaceAll('\r\n', '\n');
const runbook = 'docs/15-FOUNDATION-9.5/phase-3/01-OBSERVABILITY-GATE.md';
const bootstrapAlertNames = [
  'AuthorityProBootstrapClockSkew',
  'AuthorityProBootstrapCommandFailures',
  'AuthorityProBootstrapCommandRevocationPurge',
  'AuthorityProBootstrapKeyHistoryUnavailable',
  'AuthorityProBootstrapOfflineWindowLow',
  'AuthorityProBootstrapRefreshFailures',
  'AuthorityProBootstrapRefreshRevocationPurge',
  'AuthorityProBootstrapTelemetryFailures',
  'AuthorityProBootstrapTelemetryRevocationPurge',
];
const fixtureChecks = fixtureText.split(/^\s*-\s+eval_time:\s*/m).slice(1).map((block) => ({
  alertname: block.match(/^\s*alertname:\s+(\w+)/m)?.[1],
  empty: /^\s*exp_alerts:\s*\[\]\s*$/m.test(block),
}));
const alerts = rulesText.split(/^\s*-\s+alert:\s*/m).slice(1).map((block) => ({
  name: block.split('\n')[0].trim(),
  body: block,
}));
const families = /^(?:up|authority_[a-z0-9_]+|http_server_[a-z0-9_]+|jvm_[a-z0-9_]+|process_[a-z0-9_]+|tomcat_[a-z0-9_]+|hikaricp_[a-z0-9_]+)$/;

test('the rules file declares the expected alert set', () => {
  assert.deepEqual(alerts.map(({ name }) => name).sort(), [
    'AuthorityProBootstrapClockSkew',
    'AuthorityProBootstrapCommandFailures',
    'AuthorityProBootstrapCommandRevocationPurge',
    'AuthorityProBootstrapKeyHistoryUnavailable',
    'AuthorityProBootstrapOfflineWindowLow',
    'AuthorityProBootstrapRefreshFailures',
    'AuthorityProBootstrapRefreshRevocationPurge',
    'AuthorityProBootstrapTelemetryFailures',
    'AuthorityProBootstrapTelemetryRevocationPurge',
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
    'group_right', 'offset', 'bool', 'reason', 'result']);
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
  assert.match(scrapeText, /^alerting:$/m);
  assert.match(scrapeText, /^\s+-\s+targets: \["127\.0\.0\.1:9093"\]$/m);
});

test('bootstrap rules cover the W2 and W5 local alert conditions', () => {
  const byName = new Map(alerts.map(({ name, body }) => [name, body]));
  const expected = new Map([
    ['AuthorityProBootstrapRefreshRevocationPurge',
      'sum(increase(authority_bootstrap_purges_total[15m])) > 0'],
    ['AuthorityProBootstrapRefreshFailures',
      'sum(increase(authority_bootstrap_refresh_failures_total[15m])) >= 3'],
    ['AuthorityProBootstrapClockSkew',
      'sum(increase(authority_bootstrap_refresh_failures_total{reason="CC.SIGNATURE_TIMESTAMP_SKEW"}[15m])) > 0'],
    ['AuthorityProBootstrapKeyHistoryUnavailable',
      'sum(increase(authority_bootstrap_key_history_total{result="failure"}[15m])) > 0'],
    ['AuthorityProBootstrapOfflineWindowLow',
      'authority_bootstrap_offline_remaining_seconds < 7200 and authority_bootstrap_last_success_epoch_seconds >= 0'],
    ['AuthorityProBootstrapCommandRevocationPurge',
      'sum(increase(authority_bootstrap_commands_purges_total[15m])) > 0'],
    ['AuthorityProBootstrapCommandFailures',
      'sum(increase(authority_bootstrap_commands_failures_total[15m])) >= 3'],
    ['AuthorityProBootstrapTelemetryRevocationPurge',
      'sum(increase(authority_bootstrap_telemetry_purges_total[15m])) > 0'],
    ['AuthorityProBootstrapTelemetryFailures',
      'sum(increase(authority_bootstrap_telemetry_failures_total[15m])) >= 3'],
  ]);
  for (const [name, expression] of expected) {
    assert.ok(byName.has(name), name);
    assert.ok(byName.get(name).includes(`expr: ${expression}`), `${name} expression`);
  }
  for (const name of [
    'AuthorityProBootstrapRefreshRevocationPurge',
    'AuthorityProBootstrapCommandRevocationPurge',
    'AuthorityProBootstrapTelemetryRevocationPurge',
  ]) {
    assert.match(byName.get(name), /^\s+severity: critical$/m, `${name} critical`);
  }
});

test('the Alertmanager template routes rules to loopback webhooks only', () => {
  assert.match(alertmanagerText, /^route:$/m);
  assert.match(alertmanagerText, /^\s+receiver: local-operator-warning$/m);
  assert.match(alertmanagerText, /^\s+-\s+severity="critical"$/m);
  assert.match(alertmanagerText, /^\s+receiver: local-operator-critical$/m);
  assert.match(alertmanagerText, /^\s+group_by: \["alertname", "severity"\]$/m);
  for (const [name, path] of [['local-operator-critical', 'critical'], ['local-operator-warning', 'warning']]) {
    assert.ok(alertmanagerText.includes(`- name: ${name}`), name);
    assert.ok(
      alertmanagerText.includes(`url: http://127.0.0.1:9099/authority-pro/alerts/${path}`),
      `${name} url`,
    );
  }
  const urls = [...alertmanagerText.matchAll(/^\s+-\s+url:\s+(\S+)$/gm)].map((match) => match[1]);
  assert.equal(urls.length, 2);
  for (const url of urls) {
    assert.match(url, /^http:\/\/127\.0\.0\.1:9099\/authority-pro\/alerts\/(?:critical|warning)$/);
  }
  assert.match(alertmanagerText, /^\s+send_resolved: true$/m);
  assert.doesNotMatch(alertmanagerText, /https?:\/\/(?!127\.0\.0\.1:9099)/);
});

test('the promtool rules fixture exercises every bootstrap alert positively and negatively', () => {
  assert.match(fixtureText, /^rule_files:\n\s+-\s+prometheus-rules\.yml$/m);
  assert.match(fixtureText, /^evaluation_interval:\s+1m$/m);
  for (const name of bootstrapAlertNames) {
    const checks = fixtureChecks.filter((check) => check.alertname === name);
    assert.ok(checks.some((check) => !check.empty), `${name} positive`);
    assert.ok(checks.some((check) => check.empty), `${name} negative, pending or below threshold`);
  }
  for (const check of fixtureChecks) assert.ok(check.alertname, 'alertname parsed');
});

test('the promtool rules fixture series and runbooks stay within the committed contract', () => {
  const ruleFamilies = new Set([...rulesText.matchAll(/authority_bootstrap_[a-z0-9_]+/g)].map((match) => match[0]));
  const series = [...fixtureText.matchAll(/^\s+-\s+series:\s+'([a-z_][a-z0-9_]*)\{/gm)].map((match) => match[1]);
  assert.ok(series.length >= 12, String(series.length));
  for (const name of series) {
    assert.match(name, /^authority_bootstrap_[a-z0-9_]+$/, name);
    assert.ok(ruleFamilies.has(name), `${name} referenced by the rules`);
  }
  const runbooks = [...fixtureText.matchAll(/^\s+runbook:\s+(\S+)$/gm)].map((match) => match[1]);
  const positives = fixtureChecks.filter((check) => !check.empty).length;
  assert.ok(positives >= 11, String(positives));
  assert.equal(runbooks.length, positives);
  for (const value of runbooks) assert.equal(value, runbook);
});

test('the linked runbook exists', () => {
  assert.ok(existsSync(`${root}${runbook}`), runbook);
});
