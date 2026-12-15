import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { describe, it } from 'node:test';
import { fileURLToPath } from 'node:url';

import {
  DEFAULT_CANONICAL_PATH,
  DEFAULT_SNAPSHOT_PATH,
  SYNC_COMMAND_HINT,
  checkContract,
  normalizeToLf,
  syncContract,
} from './sync-contract.mjs';

const SCRIPT_DIR = path.dirname(fileURLToPath(import.meta.url));
const SCRIPT_PATH = path.join(SCRIPT_DIR, 'sync-contract.mjs');

const withTempDir = (fn) => {
  const tempDir = fs.mkdtempSync(path.join(os.tmpdir(), 'tagsflow-openapi-sync-'));
  try {
    return fn(tempDir);
  } finally {
    fs.rmSync(tempDir, { recursive: true, force: true });
  }
};

const runCli = (args) =>
  spawnSync(process.execPath, [SCRIPT_PATH, ...args], {
    encoding: 'utf8',
  });

describe('OpenAPI contract sync & drift check (Slice 5)', () => {
  it('S5-01: --sync creates an LF-normalized byte-equal snapshot in nested target directory', () => {
    withTempDir((tempDir) => {
      const canonicalPath = path.join(tempDir, 'backend', 'tagsflow-api-v1.yaml');
      const snapshotPath = path.join(tempDir, 'frontend', 'contracts', 'tagsflow-api-v1.yaml');
      const crlfYaml = 'openapi: 3.1.0\r\ninfo:\r\n  title: TagsFlow AI Cloud API\r\n  version: 1.0.0\r\npaths: {}\r\n';

      fs.mkdirSync(path.dirname(canonicalPath), { recursive: true });
      fs.writeFileSync(canonicalPath, crlfYaml, 'utf8');

      const result = runCli(['--sync', '--canonical', canonicalPath, '--snapshot', snapshotPath]);

      assert.equal(result.status, 0, `Expected exit 0, got ${result.status}: ${result.stderr}`);
      assert.equal(fs.existsSync(snapshotPath), true);

      const snapshotRaw = fs.readFileSync(snapshotPath, 'utf8');
      assert.equal(snapshotRaw.includes('\r'), false, 'Snapshot must use LF line endings only');
      assert.equal(
        Buffer.compare(
          Buffer.from(normalizeToLf(crlfYaml), 'utf8'),
          Buffer.from(snapshotRaw, 'utf8'),
        ),
        0,
      );
    });
  });

  it('S5-02: --check exits 0 when canonical and snapshot are synchronized (LF-normalized)', () => {
    withTempDir((tempDir) => {
      const canonicalPath = path.join(tempDir, 'canonical.yaml');
      const snapshotPath = path.join(tempDir, 'snapshot.yaml');
      const canonicalContent = 'openapi: 3.1.0\r\npaths: {}\r\n';

      fs.writeFileSync(canonicalPath, canonicalContent, 'utf8');
      syncContract({ canonicalPath, snapshotPath });

      const fnResult = checkContract({ canonicalPath, snapshotPath });
      assert.equal(fnResult.ok, true);

      const cliResult = runCli(['--check', '--canonical', canonicalPath, '--snapshot', snapshotPath]);
      assert.equal(cliResult.status, 0, `Expected exit 0, got ${cliResult.status}: ${cliResult.stderr}`);
    });
  });

  it('S5-03a: --check exits non-zero with actionable sync hint when snapshot content drifts', () => {
    withTempDir((tempDir) => {
      const canonicalPath = path.join(tempDir, 'canonical.yaml');
      const snapshotPath = path.join(tempDir, 'snapshot.yaml');

      fs.writeFileSync(canonicalPath, 'openapi: 3.1.0\ninfo:\n  version: 1.0.0\npaths: {}\n', 'utf8');
      fs.writeFileSync(snapshotPath, 'openapi: 3.1.0\ninfo:\n  version: 0.9.0\npaths: {}\n', 'utf8');

      const fnResult = checkContract({ canonicalPath, snapshotPath });
      assert.equal(fnResult.ok, false);
      assert.match(fnResult.message, new RegExp(SYNC_COMMAND_HINT.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')));

      const cliResult = runCli(['--check', '--canonical', canonicalPath, '--snapshot', snapshotPath]);
      assert.notEqual(cliResult.status, 0);
      assert.match(cliResult.stderr, /node scripts\/openapi\/sync-contract\.mjs --sync/);
    });
  });

  it('S5-03b: --check exits non-zero with actionable sync hint when snapshot is missing', () => {
    withTempDir((tempDir) => {
      const canonicalPath = path.join(tempDir, 'canonical.yaml');
      const snapshotPath = path.join(tempDir, 'missing', 'tagsflow-api-v1.yaml');

      fs.writeFileSync(canonicalPath, 'openapi: 3.1.0\npaths: {}\n', 'utf8');

      const fnResult = checkContract({ canonicalPath, snapshotPath });
      assert.equal(fnResult.ok, false);
      assert.match(fnResult.message, /missing/i);
      assert.match(fnResult.message, /node scripts\/openapi\/sync-contract\.mjs --sync/);

      const cliResult = runCli(['--check', '--canonical', canonicalPath, '--snapshot', snapshotPath]);
      assert.notEqual(cliResult.status, 0);
      assert.match(cliResult.stderr, /node scripts\/openapi\/sync-contract\.mjs --sync/);
    });
  });

  it('S5-03c: fails cleanly when canonical file is missing or CLI flags are invalid', () => {
    withTempDir((tempDir) => {
      const missingCanonical = path.join(tempDir, 'does-not-exist.yaml');
      const snapshotPath = path.join(tempDir, 'snapshot.yaml');

      const missingRes = runCli(['--check', '--canonical', missingCanonical, '--snapshot', snapshotPath]);
      assert.notEqual(missingRes.status, 0);

      const noArgsRes = runCli([]);
      assert.notEqual(noArgsRes.status, 0);

      const conflictArgsRes = runCli(['--sync', '--check']);
      assert.notEqual(conflictArgsRes.status, 0);
    });
  });

  it('S5-02 (repo default): repository canonical contract and frontend snapshot are in sync', () => {
    assert.equal(fs.existsSync(DEFAULT_CANONICAL_PATH), true);
    assert.equal(fs.existsSync(DEFAULT_SNAPSHOT_PATH), true);

    const cliResult = runCli(['--check']);
    assert.equal(cliResult.status, 0, `Expected repo snapshot to be in sync: ${cliResult.stderr}`);
  });
});
