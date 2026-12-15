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

const makeFixture = (t) => {
  const tempRoot = realpathSync(tmpdir());
  const fixture = mkdtempSync(path.join(tempRoot, 'tagsflow harness test-'));
  t.after(() => {
    assert.equal(path.dirname(realpathSync(fixture)), tempRoot);
    rmSync(fixture, { recursive: true, force: true });
  });
  return fixture;
};

const git = (cwd, ...args) => execFileSync('git', args, { cwd, stdio: 'pipe' });

test('flags tracked .env variants by basename and accepts exact examples', (t) => {
  const fixture = makeFixture(t);
  git(fixture, 'init', '-q', '-b', 'main');
  const harness = path.join(fixture, 'scripts', 'harness');
  mkdirSync(harness, { recursive: true });
  mkdirSync(path.join(fixture, 'nested'));
  copyFileSync(new URL('./check-secrets.mjs', import.meta.url), path.join(harness, 'check-secrets.mjs'));
  copyFileSync(new URL('../../.gitignore', import.meta.url), path.join(fixture, '.gitignore'));

  const placeholder = 'FIXTURE_VALUE=fictional-content';
  const forbidden = [
    '.env',
    'nested/.env-local',
    'nested/.env-',
    'nested/.env.production',
    'nested/.env.example.local',
    'nested/.env-feature flags',
  ];
  const allowed = ['.env.example', 'nested/.env.example', 'nested/config.env-prod'];
  for (const file of [...forbidden, ...allowed]) {
    writeFileSync(path.join(fixture, file), placeholder);
  }
  git(fixture, 'add', '--', ...allowed);

  const scan = () => spawnSync(process.execPath, ['scripts/harness/check-secrets.mjs'], {
    cwd: fixture,
    encoding: 'utf8',
  });

  const beforeTracking = scan();
  assert.equal(beforeTracking.status, 0, beforeTracking.stderr);

  git(fixture, 'add', '--force', '--', ...forbidden);
  const result = scan();
  assert.equal(result.status, 1, result.stdout);
  for (const file of forbidden) {
    assert.ok(result.stderr.includes(`[Committed .env file] ${file} (value redacted)`), result.stderr);
  }
  for (const file of allowed) {
    assert.ok(!result.stderr.includes(`] ${file} (value redacted)`), result.stderr);
  }
  assert.ok(!`${result.stdout}${result.stderr}`.includes(placeholder));
});

test('runs the native Maven wrapper from a backend cwd with spaces and reports its exit status', (t) => {
  const fixture = makeFixture(t);
  git(fixture, 'init', '-q', '-b', 'main');
  const harness = path.join(fixture, 'scripts', 'harness');
  const backend = path.join(fixture, 'backend');
  mkdirSync(harness, { recursive: true });
  mkdirSync(backend);
  writeFileSync(path.join(backend, 'pom.xml'), '<project />');

  for (const script of ['check-gates.mjs', 'check-secrets.mjs', 'run-trimmed.mjs']) {
    const name = script === 'run-trimmed.mjs' ? 'real-run-trimmed.mjs' : script;
    copyFileSync(new URL(`./${script}`, import.meta.url), path.join(harness, name));
  }
  writeFileSync(path.join(harness, 'validate-harness.mjs'), '');
  writeFileSync(
    path.join(harness, 'run-trimmed.mjs'),
    "if (process.argv.includes('backend-verify')) await import('./real-run-trimmed.mjs');\n",
  );

  writeFileSync(path.join(backend, 'mvnw.cmd'), [
    '@echo off',
    'if not "%~1"=="--batch-mode" exit /b 91',
    'if not "%~2"=="verify" exit /b 92',
    'if not "%~3"=="" exit /b 93',
    'echo wrapper=cmd cwd=%CD%',
    'if exist fail-verify exit /b 23',
    'exit /b 0',
  ].join('\r\n'));
  writeFileSync(path.join(backend, 'mvnw'), [
    '#!/usr/bin/env bash',
    '[[ "$#" -eq 2 && "$1" == --batch-mode && "$2" == verify ]] || exit 91',
    'printf "wrapper=bash cwd=%s\\n" "$PWD"',
    'if [[ -e fail-verify ]]; then exit 23; fi',
  ].join('\n'));

  const runGates = () => spawnSync(process.execPath, ['scripts/harness/check-gates.mjs'], {
    cwd: fixture,
    encoding: 'utf8',
  });
  git(fixture, '-c', 'user.name=Regression Test', '-c', 'user.email=test@example.invalid', 'commit', '--allow-empty', '--no-gpg-sign', '-qm', 'Baseline');

  const launcher = process.platform === 'win32' ? 'cmd' : 'bash';
  const passed = runGates();
  assert.ok(passed.stdout.includes(`wrapper=${launcher} cwd=${backend}`), passed.stdout);
  assert.match(passed.stdout, /label=backend-verify exit=0\b/);
  assert.match(passed.stdout, /PASS\s+backend-verify/);
  assert.equal(passed.status, 0, passed.stderr);

  writeFileSync(path.join(backend, 'fail-verify'), '');
  const failed = runGates();
  assert.ok(failed.stdout.includes(`wrapper=${launcher} cwd=${backend}`), failed.stdout);
  assert.match(failed.stdout, /label=backend-verify exit=23\b/);
  assert.match(failed.stdout, /FAIL\s+backend-verify/);
  assert.equal(failed.status, 1);
});

test('runs all gates when a shallow checkout cannot compare its history to main', (t) => {
  const fixture = makeFixture(t);
  const source = path.join(fixture, 'source');
  const checkout = path.join(fixture, 'shallow');
  mkdirSync(source);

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

const runCmdGuard = (commandLine, cwd) => runHookGuard({ name: 'run_command', args: { CommandLine: commandLine, Cwd: cwd } });
const runFileGuard = (toolName, targetPath) => runHookGuard({ name: toolName, args: { Path: targetPath } });

test('hook-guard blocks hanging PowerShell 5.1 commands and allows safe alternatives', (t) => {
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
  const fixture = makeFixture(t);
  git(fixture, 'init', '-q', '-b', 'feature');
  const commitCommand = 'git commit -m "chore(harness): block Invoke-WebRequest and Read-Host"';
  assert.equal(runCmdGuard(commitCommand, fixture).decision, 'allow');

  git(fixture, 'symbolic-ref', 'HEAD', 'refs/heads/main');
  const protectedResult = runCmdGuard(commitCommand, fixture);
  assert.equal(protectedResult.decision, 'deny');
  assert.match(protectedResult.reason, /protected branch 'main'/);
});

test('hook-guard blocks hyphenated .env secret variants while allowing .env.example', () => {
  assert.equal(runFileGuard('read_file', 'backend/.env-prod').decision, 'deny');
  assert.equal(runFileGuard('read_file', '.env-local').decision, 'deny');
  assert.equal(runCmdGuard('Get-Content backend/.env-prod').decision, 'deny');
  assert.equal(runFileGuard('read_file', 'backend/.env.example').decision, 'allow');
});
