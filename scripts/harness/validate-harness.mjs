#!/usr/bin/env node
/**
 * Deterministic structural validator for the TagsFlow AI Agentic Engineering Harness.
 *
 * Verifies:
 * - Hierarchical AGENTS.md size budgets (<= 24,000 bytes per Antigravity limit)
 * - Context Map, Universal Engineering Standards, and JSON Schemas
 * - All 11 canonical agents in `.harness/agents/` and skill references
 * - `.codex/config.toml` and all 10 Codex subagent `.toml` files (including read-only enforcement and model alignment)
 * - All skills in `.agents/skills/<name>/SKILL.md` (frontmatter + relative reference links)
 * - `.agents/hooks.json` validity
 * - Absence of retired legacy directories (`.opencode/`, `.agent/workflows/`, `.codex/skills/`)
 * - Continuous learning ledgers, process rubric, agent evals, and `docs/ai-workflow.md`
 */

import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const SCRIPT_DIR = path.dirname(fileURLToPath(import.meta.url));
const REPO_ROOT = path.resolve(SCRIPT_DIR, '..', '..');

const MAX_AGENTS_MD_BYTES = 24000;

const REQUIRED_AGENTS = [
  'orchestrator',
  'codebase-investigator',
  'business-analyst',
  'architect',
  'qa-planner',
  'implementation',
  'code-reviewer',
  'qa-tester',
  'security-reviewer',
  'process-evaluator',
  'learning-agent',
];

const REQUIRED_CODEX_SUBAGENTS = REQUIRED_AGENTS.filter((a) => a !== 'orchestrator');

const STRICT_READONLY_CODEX_AGENTS = new Set([
  'codebase-investigator',
  'qa-planner',
  'code-reviewer',
  'security-reviewer',
  'process-evaluator',
]);

const REQUIRED_HARNESS_SKILLS = [
  'dev-workflow',
  'context-loading',
  'business-analysis',
  'architecture-design',
  'qa-planning',
  'spec-validation',
  'tdd-implementation',
  'code-and-arch-review',
  'qa-verification',
  'security-review',
  'workflow-evaluation',
  'capture-learnings',
];

const VALID_HOOK_EVENTS = new Set([
  'SessionStart',
  'PreToolUse',
  'PostToolUse',
  'PreInvocation',
  'PostInvocation',
  'Stop',
]);

const errors = [];

const fail = (msg) => errors.push(msg);

const readUtf8 = (relPath) => fs.readFileSync(path.join(REPO_ROOT, relPath), 'utf8');
const exists = (relPath) => fs.existsSync(path.join(REPO_ROOT, relPath));

const extractFrontmatter = (content) => {
  const match = content.match(/^---\r?\n([\s\S]*?)\r?\n---/);
  return match ? match[1] : null;
};

const checkAgentsMd = () => {
  for (const relPath of ['AGENTS.md', 'frontend/AGENTS.md', 'backend/AGENTS.md']) {
    if (!exists(relPath)) {
      fail(`Missing permanent rule file: ${relPath}`);
      continue;
    }
    const size = fs.statSync(path.join(REPO_ROOT, relPath)).size;
    if (size > MAX_AGENTS_MD_BYTES) {
      fail(`${relPath} exceeds 24KB Antigravity per-file cap (${size} bytes)`);
    }
  }
};

const checkRetiredDirs = () => {
  for (const relPath of ['.opencode', '.agent/workflows', '.codex/skills']) {
    if (exists(relPath)) {
      fail(`Retired legacy directory must not exist: ${relPath}`);
    }
  }
};

const REQUIRED_KNOWLEDGE_FILES = [
  '.harness/README.md',
  '.harness/knowledge/README.md',
  '.harness/knowledge/architecture/overview.md',
  '.harness/knowledge/architecture/frontend.md',
  '.harness/knowledge/architecture/backend.md',
  '.harness/knowledge/business/overview.md',
  '.harness/knowledge/business/frontend-product.md',
  '.harness/knowledge/business/cloud-domain.md',
];

const checkCoreHarnessDocsAndSchemas = () => {
  for (const relPath of ['.harness/context-map.md', '.harness/engineering-standards.md', ...REQUIRED_KNOWLEDGE_FILES]) {
    if (!exists(relPath)) fail(`Missing core harness doc: ${relPath}`);
  }

  for (const schema of ['run-state', 'run-metrics', 'review-report']) {
    const relPath = `.harness/schemas/${schema}.schema.json`;
    if (!exists(relPath)) {
      fail(`Missing schema: ${relPath}`);
      continue;
    }
    try {
      JSON.parse(readUtf8(relPath));
    } catch (err) {
      fail(`Invalid JSON in ${relPath}: ${err.message}`);
    }
  }
};

const checkSkills = () => {
  const skillsRoot = path.join(REPO_ROOT, '.agents', 'skills');
  if (!fs.existsSync(skillsRoot)) {
    fail('Missing .agents/skills directory');
    return new Set();
  }

  const discovered = new Set();
  const dirs = fs.readdirSync(skillsRoot, { withFileTypes: true }).filter((d) => d.isDirectory());

  for (const dir of dirs) {
    const skillName = dir.name;
    const relSkillPath = `.agents/skills/${skillName}/SKILL.md`;
    if (!exists(relSkillPath)) {
      fail(`Skill directory missing SKILL.md: ${relSkillPath}`);
      continue;
    }
    discovered.add(skillName);

    const content = readUtf8(relSkillPath);
    const fm = extractFrontmatter(content);
    if (!fm) {
      fail(`Missing YAML frontmatter in ${relSkillPath}`);
      continue;
    }
    const nameMatch = fm.match(/^name:\s*["']?([a-z0-9-]+)["']?\s*$/m);
    if (!nameMatch) {
      fail(`Missing 'name' in frontmatter of ${relSkillPath}`);
    } else if (nameMatch[1] !== skillName) {
      fail(`Skill frontmatter name '${nameMatch[1]}' does not match folder '${skillName}' in ${relSkillPath}`);
    }
    if (!/^description:\s*.+/m.test(fm)) {
      fail(`Missing 'description' in frontmatter of ${relSkillPath}`);
    }

    // Validate relative markdown links inside SKILL.md (e.g., ./references/foo.md)
    const linkMatches = content.matchAll(/\]\((\.[^)]+)\)/g);
    for (const match of linkMatches) {
      const target = match[1].split('#')[0];
      const resolved = path.resolve(path.join(REPO_ROOT, '.agents', 'skills', skillName), target);
      if (!fs.existsSync(resolved)) {
        fail(`Broken relative link '${target}' in ${relSkillPath}`);
      }
    }
  }

  for (const required of REQUIRED_HARNESS_SKILLS) {
    if (!discovered.has(required)) {
      fail(`Missing required harness skill: .agents/skills/${required}/SKILL.md`);
    }
  }

  return discovered;
};

const checkCanonicalAgents = (discoveredSkills) => {
  for (const agent of REQUIRED_AGENTS) {
    const relPath = `.harness/agents/${agent}.md`;
    if (!exists(relPath)) {
      fail(`Missing canonical agent contract: ${relPath}`);
      continue;
    }
    const content = readUtf8(relPath);
    const fm = extractFrontmatter(content);
    if (!fm) {
      fail(`Missing YAML frontmatter in ${relPath}`);
      continue;
    }

    for (const field of ['name:', 'role:', 'mode:', 'model_tier:', 'skills:']) {
      if (!fm.includes(field)) {
        fail(`Missing '${field}' in frontmatter of ${relPath}`);
      }
    }

    // Verify all declared skills exist in .agents/skills/
    const skillsBlock = fm.match(/skills:\r?\n((?:\s+-\s+[a-z0-9-]+\r?\n?)+)/);
    if (skillsBlock) {
      for (const line of skillsBlock[1].split(/\r?\n/)) {
        const m = line.match(/^\s+-\s+([a-z0-9-]+)\s*$/);
        if (m && !discoveredSkills.has(m[1])) {
          fail(`Agent ${relPath} references missing skill '${m[1]}'`);
        }
      }
    }
  }
};

const checkCodexConfigAndSubagents = () => {
  if (!exists('.codex/config.toml')) {
    fail('Missing .codex/config.toml');
  } else {
    const cfg = readUtf8('.codex/config.toml');
    const cfgModel = cfg.match(/^model\s*=\s*"([^"]+)"/m)?.[1];
    const cfgEffort = cfg.match(/^model_reasoning_effort\s*=\s*"(low|medium|high|xhigh|max)"/m)?.[1];
    if (!cfgModel) fail('.codex/config.toml missing model');
    if (!cfgEffort) fail('.codex/config.toml missing valid model_reasoning_effort');

    if (exists('.harness/agents/orchestrator.md')) {
      const fm = extractFrontmatter(readUtf8('.harness/agents/orchestrator.md')) || '';
      const orcModel = fm.match(/codex_model:\s*([a-zA-Z0-9._-]+)/)?.[1];
      const orcEffort = fm.match(/codex_reasoning_effort:\s*([a-zA-Z0-9._-]+)/)?.[1];
      if (orcModel && cfgModel && orcModel !== cfgModel) {
        fail(`.codex/config.toml model '${cfgModel}' disagrees with .harness/agents/orchestrator.md codex_model '${orcModel}'`);
      }
      if (orcEffort && cfgEffort && orcEffort !== cfgEffort) {
        fail(`.codex/config.toml model_reasoning_effort '${cfgEffort}' disagrees with .harness/agents/orchestrator.md codex_reasoning_effort '${orcEffort}'`);
      }
    }
  }

  for (const agent of REQUIRED_CODEX_SUBAGENTS) {
    const relPath = `.codex/agents/${agent}.toml`;
    if (!exists(relPath)) {
      fail(`Missing Codex subagent adapter: ${relPath}`);
      continue;
    }
    const toml = readUtf8(relPath);
    for (const key of ['name', 'description', 'model', 'model_reasoning_effort', 'sandbox_mode', 'developer_instructions']) {
      if (!new RegExp(`^${key}\\s*=`, 'm').test(toml)) {
        fail(`${relPath} missing required TOML field '${key}'`);
      }
    }

    if (STRICT_READONLY_CODEX_AGENTS.has(agent)) {
      if (!/^sandbox_mode\s*=\s*"read-only"/m.test(toml)) {
        fail(`${relPath} MUST enforce sandbox_mode = "read-only"`);
      }
    }

    // Cross-check model and reasoning effort against canonical .harness/agents/<agent>.md
    const canonicalPath = `.harness/agents/${agent}.md`;
    if (exists(canonicalPath)) {
      const fm = extractFrontmatter(readUtf8(canonicalPath)) || '';
      const canonicalModel = fm.match(/codex_model:\s*([a-zA-Z0-9._-]+)/)?.[1];
      const canonicalEffort = fm.match(/codex_reasoning_effort:\s*([a-zA-Z0-9._-]+)/)?.[1];
      const tomlModel = toml.match(/^model\s*=\s*"([^"]+)"/m)?.[1];
      const tomlEffort = toml.match(/^model_reasoning_effort\s*=\s*"([^"]+)"/m)?.[1];
      if (canonicalModel && tomlModel && canonicalModel !== tomlModel) {
        fail(`${relPath} model '${tomlModel}' disagrees with ${canonicalPath} codex_model '${canonicalModel}'`);
      }
      if (canonicalEffort && tomlEffort && canonicalEffort !== tomlEffort) {
        fail(`${relPath} model_reasoning_effort '${tomlEffort}' disagrees with ${canonicalPath} codex_reasoning_effort '${canonicalEffort}'`);
      }
    }
  }
};

const checkHooksJson = () => {
  const relPath = '.agents/hooks.json';
  if (!exists(relPath)) {
    fail(`Missing Antigravity hooks config: ${relPath}`);
    return;
  }
  try {
    const parsed = JSON.parse(readUtf8(relPath));
    if (typeof parsed !== 'object' || parsed === null || Array.isArray(parsed)) {
      fail('.agents/hooks.json must be a JSON object');
      return;
    }
    for (const [hookName, cfg] of Object.entries(parsed)) {
      for (const key of Object.keys(cfg)) {
        if (key === 'enabled') continue;
        if (!VALID_HOOK_EVENTS.has(key)) {
          fail(`.agents/hooks.json hook '${hookName}' has invalid event '${key}'`);
        }
      }
    }
  } catch (err) {
    fail(`Invalid JSON in ${relPath}: ${err.message}`);
  }
};

const checkPhase5Artifacts = () => {
  for (const ledger of ['frontend.md', 'backend.md', 'security.md', 'testing.md', 'orchestration.md', 'proposals/README.md']) {
    if (!exists(`.harness/learnings/${ledger}`)) {
      fail(`Missing learning artifact: .harness/learnings/${ledger}`);
    }
  }

  for (const evalFile of ['process-rubric.md', 'agent-evals/README.md']) {
    if (!exists(`.harness/evals/${evalFile}`)) {
      fail(`Missing eval artifact: .harness/evals/${evalFile}`);
    }
  }

  const evalsDir = path.join(REPO_ROOT, '.harness', 'evals', 'agent-evals');
  if (fs.existsSync(evalsDir)) {
    const evalCases = fs.readdirSync(evalsDir).filter((f) => /^eval-\d+.*\.md$/.test(f));
    if (evalCases.length === 0) {
      fail('No reproducible agent eval cases (eval-*.md) found in .harness/evals/agent-evals/');
    }
  }

  if (!exists('docs/ai-workflow.md')) {
    fail('Missing harness documentation: docs/ai-workflow.md');
  }
};

const main = () => {
  checkAgentsMd();
  checkRetiredDirs();
  checkCoreHarnessDocsAndSchemas();
  const discoveredSkills = checkSkills();
  checkCanonicalAgents(discoveredSkills);
  checkCodexConfigAndSubagents();
  checkHooksJson();
  checkPhase5Artifacts();

  if (errors.length > 0) {
    console.error(`[validate-harness] FAILED with ${errors.length} error(s):`);
    for (const e of errors) {
      console.error(`  - ${e}`);
    }
    process.exit(1);
  }

  console.log(
    `[validate-harness] PASS: ${REQUIRED_AGENTS.length} agents, ${REQUIRED_CODEX_SUBAGENTS.length} Codex TOMLs, ${discoveredSkills.size} skills, schemas, and hooks verified.`
  );
};

main();
