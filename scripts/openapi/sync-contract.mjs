#!/usr/bin/env node
/**
 * Synchronizes and verifies the downstream frontend OpenAPI contract snapshot
 * against the canonical backend OpenAPI 3.1 contract.
 *
 * Usage:
 *   node scripts/openapi/sync-contract.mjs --sync [--canonical <path>] [--snapshot <path>]
 *   node scripts/openapi/sync-contract.mjs --check [--canonical <path>] [--snapshot <path>]
 */

import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const SCRIPT_FILE = fileURLToPath(import.meta.url);
const SCRIPT_DIR = path.dirname(SCRIPT_FILE);
const REPO_ROOT = path.resolve(SCRIPT_DIR, '..', '..');

export const DEFAULT_CANONICAL_PATH = path.resolve(
  REPO_ROOT,
  'backend',
  'src',
  'main',
  'resources',
  'openapi',
  'tagsflow-api-v1.yaml',
);

export const DEFAULT_SNAPSHOT_PATH = path.resolve(
  REPO_ROOT,
  'frontend',
  'contracts',
  'tagsflow-api-v1.yaml',
);

export const SYNC_COMMAND_HINT = 'node scripts/openapi/sync-contract.mjs --sync';

const USAGE_MESSAGE =
  'Usage: node scripts/openapi/sync-contract.mjs (--sync | --check) [--canonical <path>] [--snapshot <path>]';

export const normalizeToLf = (content) => content.replace(/\r\n/g, '\n').replace(/\r/g, '\n');

const readNormalizedBuffer = (filePath) => {
  const raw = fs.readFileSync(filePath, 'utf8');
  return Buffer.from(normalizeToLf(raw), 'utf8');
};

export const syncContract = ({
  canonicalPath = DEFAULT_CANONICAL_PATH,
  snapshotPath = DEFAULT_SNAPSHOT_PATH,
} = {}) => {
  if (!fs.existsSync(canonicalPath)) {
    return {
      ok: false,
      message: `Canonical OpenAPI contract not found at "${canonicalPath}".`,
    };
  }

  const normalizedContent = normalizeToLf(fs.readFileSync(canonicalPath, 'utf8'));
  fs.mkdirSync(path.dirname(snapshotPath), { recursive: true });
  fs.writeFileSync(snapshotPath, normalizedContent, 'utf8');

  return {
    ok: true,
    message: `Synchronized OpenAPI contract snapshot -> ${snapshotPath}`,
  };
};

export const checkContract = ({
  canonicalPath = DEFAULT_CANONICAL_PATH,
  snapshotPath = DEFAULT_SNAPSHOT_PATH,
} = {}) => {
  if (!fs.existsSync(canonicalPath)) {
    return {
      ok: false,
      message: `Canonical OpenAPI contract not found at "${canonicalPath}".`,
    };
  }

  if (!fs.existsSync(snapshotPath)) {
    return {
      ok: false,
      message: `Frontend OpenAPI snapshot is missing at "${snapshotPath}". Run: ${SYNC_COMMAND_HINT}`,
    };
  }

  const canonicalBuffer = readNormalizedBuffer(canonicalPath);
  const snapshotBuffer = readNormalizedBuffer(snapshotPath);

  if (Buffer.compare(canonicalBuffer, snapshotBuffer) !== 0) {
    return {
      ok: false,
      message: `OpenAPI contract drift detected between "${canonicalPath}" and "${snapshotPath}". Run: ${SYNC_COMMAND_HINT}`,
    };
  }

  return {
    ok: true,
    message: `OpenAPI contract snapshot is synchronized (${snapshotPath}).`,
  };
};

export const parseArgs = (argv) => {
  let mode = null;
  let canonicalPath = DEFAULT_CANONICAL_PATH;
  let snapshotPath = DEFAULT_SNAPSHOT_PATH;

  for (let i = 0; i < argv.length; i += 1) {
    const arg = argv[i];
    if (arg === '--sync' || arg === '--check') {
      const nextMode = arg === '--sync' ? 'sync' : 'check';
      if (mode && mode !== nextMode) {
        return { error: `Conflicting flags: cannot combine --sync and --check.\n${USAGE_MESSAGE}` };
      }
      mode = nextMode;
    } else if (arg === '--canonical') {
      const value = argv[i + 1];
      if (!value || value.startsWith('--')) {
        return { error: `Missing value for --canonical.\n${USAGE_MESSAGE}` };
      }
      canonicalPath = path.resolve(value);
      i += 1;
    } else if (arg === '--snapshot') {
      const value = argv[i + 1];
      if (!value || value.startsWith('--')) {
        return { error: `Missing value for --snapshot.\n${USAGE_MESSAGE}` };
      }
      snapshotPath = path.resolve(value);
      i += 1;
    } else {
      return { error: `Unknown argument: "${arg}".\n${USAGE_MESSAGE}` };
    }
  }

  if (!mode) {
    return { error: `Missing required mode flag (--sync or --check).\n${USAGE_MESSAGE}` };
  }

  return { mode, canonicalPath, snapshotPath };
};

export const runCli = (argv = process.argv.slice(2)) => {
  const parsed = parseArgs(argv);
  if (parsed.error) {
    process.stderr.write(`${parsed.error}\n`);
    return 1;
  }

  const result =
    parsed.mode === 'sync'
      ? syncContract({ canonicalPath: parsed.canonicalPath, snapshotPath: parsed.snapshotPath })
      : checkContract({ canonicalPath: parsed.canonicalPath, snapshotPath: parsed.snapshotPath });

  if (!result.ok) {
    process.stderr.write(`${result.message}\n`);
    return 1;
  }

  process.stdout.write(`${result.message}\n`);
  return 0;
};

const isDirectExecution = () =>
  Boolean(process.argv[1]) && path.resolve(process.argv[1]) === SCRIPT_FILE;

if (isDirectExecution()) {
  process.exit(runCli());
}
