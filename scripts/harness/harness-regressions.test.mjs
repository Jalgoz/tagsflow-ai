import assert from 'node:assert/strict';
import { execFileSync, spawnSync } from 'node:child_process';
import { copyFileSync, mkdirSync, mkdtempSync, realpathSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import path from 'node:path';
import { pathToFileURL } from 'node:url';
import { test } from 'node:test';
import { redactSecrets } from './check-secrets.mjs';

test('redacts an entire private key block and a truncated key', () => {
  const begin = ['-----BEGIN', 'PRIVATE KEY-----'].join(' ');
  const end = ['-----END', 'PRIVATE KEY-----'].join(' ');
  const body = 'fixture-key-body\nfixture-key-continuation';

  assert.equal(redactSecrets(`before\n${begin}\n${body}\n${end}\nafter`), 'before\n[REDACTED:Private key material]\nafter');
  assert.equal(redactSecrets(`before\n${begin}\n${body}`), 'before\n[REDACTED:Private key material]');
});

test('redacts sensitive HTTP headers while preserving other diagnostics', () => {
  const headers = [
    'Authorization: Bearer fixture-token',
    'cOoKiE: session=fixture-session;',
    '  other=fixture-cookie',
    'Set-Cookie: session=fixture-cookie; HttpOnly',
    'Content-Type: application/json',
  ].join('\r\n');

  const redacted = redactSecrets(headers);
  assert.doesNotMatch(redacted, /fixture-/);
  assert.match(redacted, /Authorization: \[REDACTED:HTTP credential\]/);
  assert.match(redacted, /Content-Type: application\/json$/);

  const structured = JSON.stringify({ Authorization: 'Bearer fixture-token', Cookie: 'session="fixture-session"', status: 401 });
  assert.deepEqual(JSON.parse(redactSecrets(structured)), {
    Authorization: '[REDACTED:HTTP credential]',
    Cookie: '[REDACTED:HTTP credential]',
    status: 401,
  });
});

test('runs all gates when a shallow checkout cannot compare its history to main', (t) => {
  const tempRoot = realpathSync(tmpdir());
  const fixture = mkdtempSync(path.join(tempRoot, 'tagsflow-harness-test-'));
  t.after(() => {
    assert.equal(path.dirname(realpathSync(fixture)), tempRoot);
    rmSync(fixture, { recursive: true, force: true });
  });

  const source = path.join(fixture, 'source');
  const checkout = path.join(fixture, 'shallow');
  mkdirSync(source);

  const git = (cwd, ...args) => execFileSync('git', args, { cwd, stdio: 'pipe' });
  const commit = (message) => {
    git(source, 'add', '.');
    git(source, '-c', 'user.name=Regression Test', '-c', 'user.email=test@example.invalid', 'commit', '--no-gpg-sign', '-qm', message);
  };

  git(source, 'init', '-q', '-b', 'main');
  const harness = path.join(source, 'scripts', 'harness');
  mkdirSync(harness, { recursive: true });
  copyFileSync(new URL('./check-gates.mjs', import.meta.url), path.join(harness, 'check-gates.mjs'));
  for (const script of ['check-secrets.mjs', 'run-trimmed.mjs', 'validate-harness.mjs']) {
    writeFileSync(path.join(harness, script), '');
  }
  commit('Baseline');

  git(source, 'switch', '-qc', 'feature');
  mkdirSync(path.join(source, 'frontend'));
  writeFileSync(path.join(source, 'frontend', 'fixture.txt'), 'Frontend change');
  commit('Feature');
  git(fixture, 'clone', '-q', '--depth=1', '--no-single-branch', '-b', 'feature', pathToFileURL(source).href, checkout);

  const result = spawnSync(process.execPath, ['scripts/harness/check-gates.mjs'], { cwd: checkout, encoding: 'utf8' });
  assert.match(result.stderr, /could not determine changed files/i);
  assert.match(result.stdout, /PASS\s+validate-harness/);
  assert.match(result.stdout, /FAIL\s+frontend-deps/);
  assert.equal(result.status, 1);
});

const runHookGuard = (toolCall) => {
  const res = spawnSync(process.execPath, ['scripts/harness/hook-guard.mjs'], {
    input: JSON.stringify({ toolCall }),
    encoding: 'utf8',
  });
  assert.equal(res.status, 0);
  return JSON.parse(res.stdout.trim());
};

const runCmdGuard = (commandLine) => runHookGuard({ name: 'run_command', args: { CommandLine: commandLine } });
const runFileGuard = (toolName, targetPath) => runHookGuard({ name: toolName, args: { Path: targetPath } });

test('hook-guard blocks hanging PowerShell 5.1 commands and allows safe alternatives', () => {
  assert.equal(runCmdGuard('Invoke-WebRequest -Uri https://example.com -Method Head').decision, 'deny');
  assert.equal(runCmdGuard('$r = Invoke-WebRequest https://example.com').decision, 'deny');
  assert.equal(runCmdGuard('(Invoke-WebRequest https://example.com).StatusCode').decision, 'deny');
  assert.equal(runCmdGuard('iwr https://example.com').decision, 'deny');
  assert.equal(runCmdGuard('wget https://example.com').decision, 'deny');
  assert.equal(runCmdGuard('Read-Host "enter value"').decision, 'deny');
  assert.equal(runCmdGuard('$x = Read-Host "enter value"').decision, 'deny');
  assert.equal(runCmdGuard('Get-Credential').decision, 'deny');
  assert.equal(runCmdGuard('Get-Process | Out-GridView').decision, 'deny');
  assert.equal(runCmdGuard('pause').decision, 'deny');

  assert.equal(runCmdGuard('Invoke-WebRequest -Uri https://example.com -UseBasicParsing -TimeoutSec 10').decision, 'allow');
  assert.equal(runCmdGuard('curl.exe -fsS --max-time 10 https://example.com').decision, 'allow');
  assert.equal(
    runCmdGuard('git commit -m "chore(harness): block Invoke-WebRequest and Read-Host"').decision,
    'allow',
  );
});

test('hook-guard blocks hyphenated .env secret variants while allowing .env.example', () => {
  assert.equal(runFileGuard('read_file', 'backend/.env-prod').decision, 'deny');
  assert.equal(runFileGuard('read_file', '.env-local').decision, 'deny');
  assert.equal(runCmdGuard('Get-Content backend/.env-prod').decision, 'deny');
  assert.equal(runFileGuard('read_file', 'backend/.env.example').decision, 'allow');
});
