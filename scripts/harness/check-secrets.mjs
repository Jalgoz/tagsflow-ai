#!/usr/bin/env node
/**
 * Deterministic secret and forbidden-file scanner for TagsFlow AI.
 *
 * Scans Git-tracked and untracked non-ignored files (using NUL-delimited `-z`
 * output so non-ASCII filenames are never skipped) for committed `.env` files,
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
const MAX_SCAN_BYTES = 2 * 1024 * 1024;

export const FORBIDDEN_FILE_PATTERNS = [
  { name: 'Committed .env file', regex: /(^|\/)\.env(?:[.-][^/]*)?$/i, allowedBasename: '.env.example' },
  { name: 'Private key file', regex: /\.(pem|key|p12|pfx|jks)$/i },
  { name: 'Database dump file', regex: /(^|\/).*dump.*\.sql$/i },
  { name: 'Exported local backup file', regex: /(^|\/).*tagsflow.*backup.*\.json$/i },
];

const PRIVATE_KEY_BEGIN = /-----BEGIN ((?:RSA |EC |OPENSSH |DSA |ENCRYPTED )?PRIVATE KEY)-----/g;
const PRIVATE_KEY_BLOCK = new RegExp(`${PRIVATE_KEY_BEGIN.source}[\\s\\S]*?(?:-----END \\1-----|$)`, 'g');
const RAW_HTTP_CREDENTIAL = /(?<![\w-])((?:authorization|proxy-authorization|cookie|set-cookie)[ \t]*:[ \t]*)[^\r\n]*(?:\r?\n[ \t]+[^\r\n]*)*/gi;
const QUOTED_HTTP_CREDENTIAL = /(?<header>(?<keyQuote>["'])(?:authorization|proxy-authorization|cookie|set-cookie)\k<keyQuote>[ \t]*:[ \t]*)(?<valueQuote>["'])(?:\\[^\r\n]|(?!\k<valueQuote>)[^\\\r\n])*(?:\k<valueQuote>|(?=\r?$))/gim;

export const SECRET_CONTENT_PATTERNS = [
  { name: 'Groq API key', regex: /\bgsk_[A-Za-z0-9]{20,}\b/g },
  { name: 'OpenAI API key', regex: /\bsk-(?:proj-)?[A-Za-z0-9_-]{24,}\b/g },
  { name: 'GitHub PAT', regex: /\b(?:gh[pousr]_[A-Za-z0-9]{24,}|github_pat_[A-Za-z0-9_]{24,})\b/g },
  { name: 'AWS Access Key ID', regex: /\bAKIA[0-9A-Z]{16}\b/g },
  { name: 'Private key material', regex: PRIVATE_KEY_BEGIN },
];

export const redactSecrets = (text) => {
  if (typeof text !== 'string' || !text) return text;
  // Redact complete values before matching individual token patterns or key markers.
  let output = text
    .replace(PRIVATE_KEY_BLOCK, '[REDACTED:Private key material]')
    .replace(QUOTED_HTTP_CREDENTIAL, '$<header>$<valueQuote>[REDACTED:HTTP credential]$<valueQuote>')
    .replace(RAW_HTTP_CREDENTIAL, '$1[REDACTED:HTTP credential]');
  for (const rule of SECRET_CONTENT_PATTERNS) {
    output = output.replace(rule.regex, `[REDACTED:${rule.name}]`);
  }
  return output;
};

const BINARY_EXTENSIONS = new Set([
  '.png', '.jpg', '.jpeg', '.gif', '.webp', '.ico', '.svg',
  '.woff', '.woff2', '.ttf', '.eot', '.pdf', '.zip', '.jar',
]);

const collectCandidateFiles = () => {
  const trackedRaw = execFileSync('git', ['ls-files', '-z'], { cwd: REPO_ROOT, encoding: 'utf8' });
  const untrackedRaw = execFileSync('git', ['ls-files', '--others', '--exclude-standard', '-z'], { cwd: REPO_ROOT, encoding: 'utf8' });

  const files = new Set();
  for (const entry of `${trackedRaw}\0${untrackedRaw}`.split('\0')) {
    if (entry) files.add(entry);
  }
  return [...files].sort();
};

const main = () => {
  const files = collectCandidateFiles();
  const findings = [];
  const skippedLarge = [];

  for (const relPath of files) {
    if (relPath === SELF_REL_PATH) continue;

    const basename = path.posix.basename(relPath);
    for (const rule of FORBIDDEN_FILE_PATTERNS) {
      if (basename !== rule.allowedBasename && rule.regex.test(relPath)) {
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
    if (!stat.isFile()) continue;
    if (stat.size > MAX_SCAN_BYTES) {
      skippedLarge.push(`${relPath} (${stat.size} bytes)`);
      continue;
    }

    const content = fs.readFileSync(absPath, 'utf8');
    const lines = content.split(/\r?\n/);

    for (let i = 0; i < lines.length; i += 1) {
      const line = lines[i];
      for (const rule of SECRET_CONTENT_PATTERNS) {
        rule.regex.lastIndex = 0;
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

  for (const skipped of skippedLarge) {
    console.warn(`[check-secrets] WARN: skipped large non-binary file (>2MB): ${skipped}`);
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

const isDirectExecution = process.argv[1] && path.resolve(process.argv[1]) === path.resolve(fileURLToPath(import.meta.url));
if (isDirectExecution) {
  main();
}
