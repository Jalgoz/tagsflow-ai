#!/usr/bin/env node
/**
 * Deterministic secret and forbidden-file scanner for TagsFlow AI.
 *
 * Scans Git-tracked and untracked non-ignored files for committed `.env` files,
 * private keys, local data dumps, and high-confidence secret token patterns.
 * Never echoes matched secret values in stdout/stderr.
 */

import { execFileSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const SCRIPT_DIR = path.dirname(fileURLToPath(import.meta.url));
const REPO_ROOT = path.resolve(SCRIPT_DIR, '..', '..');

const SELF_REL_PATH = 'scripts/harness/check-secrets.mjs';

const FORBIDDEN_FILE_PATTERNS = [
  { name: 'Committed .env file', regex: /(^|\/)\.env(\.(?!example$)[A-Za-z0-9_-]+)?$/i },
  { name: 'Private key file', regex: /\.(pem|key|p12|pfx|jks)$/i },
  { name: 'Database dump file', regex: /(^|\/).*dump.*\.sql$/i },
  { name: 'Exported local backup file', regex: /(^|\/).*tagsflow.*backup.*\.json$/i },
];

const SECRET_CONTENT_PATTERNS = [
  { name: 'Groq API key', regex: /\bgsk_[A-Za-z0-9]{20,}\b/ },
  { name: 'OpenAI API key', regex: /\bsk-(?:proj-)?[A-Za-z0-9_-]{24,}\b/ },
  { name: 'GitHub PAT', regex: /\bgh[pousr]_[A-Za-z0-9]{24,}\b/ },
  { name: 'AWS Access Key ID', regex: /\bAKIA[0-9A-Z]{16}\b/ },
  { name: 'Private key material', regex: /-----BEGIN (?:RSA |EC |OPENSSH |DSA )?PRIVATE KEY-----/ },
];

const BINARY_EXTENSIONS = new Set([
  '.png', '.jpg', '.jpeg', '.gif', '.webp', '.ico', '.svg',
  '.woff', '.woff2', '.ttf', '.eot', '.pdf', '.zip', '.jar',
]);

const collectCandidateFiles = () => {
  const trackedRaw = execFileSync('git', ['ls-files'], { cwd: REPO_ROOT, encoding: 'utf8' });
  const untrackedRaw = execFileSync('git', ['ls-files', '--others', '--exclude-standard'], { cwd: REPO_ROOT, encoding: 'utf8' });

  const files = new Set();
  for (const line of `${trackedRaw}\n${untrackedRaw}`.split(/\r?\n/)) {
    const trimmed = line.trim();
    if (trimmed) files.add(trimmed);
  }
  return [...files].sort();
};

const main = () => {
  const files = collectCandidateFiles();
  const findings = [];

  for (const relPath of files) {
    if (relPath === SELF_REL_PATH) continue;

    for (const rule of FORBIDDEN_FILE_PATTERNS) {
      if (rule.regex.test(relPath)) {
        findings.push({
          file: relPath,
          line: 0,
          rule: rule.name,
        });
      }
    }

    const ext = path.extname(relPath).toLowerCase();
    if (BINARY_EXTENSIONS.has(ext)) continue;

    const absPath = path.join(REPO_ROOT, relPath);
    if (!fs.existsSync(absPath)) continue;
    const stat = fs.statSync(absPath);
    if (!stat.isFile() || stat.size > 2 * 1024 * 1024) continue;

    const content = fs.readFileSync(absPath, 'utf8');
    const lines = content.split(/\r?\n/);

    for (let i = 0; i < lines.length; i += 1) {
      const line = lines[i];
      for (const rule of SECRET_CONTENT_PATTERNS) {
        if (rule.regex.test(line)) {
          findings.push({
            file: relPath,
            line: i + 1,
            rule: rule.name,
          });
        }
      }
    }
  }

  if (findings.length > 0) {
    console.error(`[check-secrets] FAILED: ${findings.length} potential secret/forbidden-file finding(s):`);
    for (const f of findings) {
      const loc = f.line > 0 ? `${f.file}:${f.line}` : f.file;
      console.error(`  - [${f.rule}] ${loc} (value redacted)`);
    }
    process.exit(1);
  }

  console.log(`[check-secrets] PASS: scanned ${files.length} files, 0 secrets or forbidden files found.`);
};

main();
