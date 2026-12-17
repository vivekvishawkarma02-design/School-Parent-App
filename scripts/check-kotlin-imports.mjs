#!/usr/bin/env node
/**
 * Dependency-free static checker verifying that internal Kotlin imports under
 * `com.example...` across `app/src/main/java` and `app/src/test/java` resolve
 * to real declared symbols, packages, nested members, or generated R/BuildConfig.
 *
 * Usage: node scripts/check-kotlin-imports.mjs
 */

import fs from 'node:fs';
import path from 'node:path';

const ROOT = process.cwd();
const SOURCE_DIRS = [
  path.join(ROOT, 'app', 'src', 'main', 'java'),
  path.join(ROOT, 'app', 'src', 'test', 'java'),
];
const INTERNAL_PREFIX = 'com.example.';
const GENERATED_PREFIXES = [
  'com.example.parent.R',
  'com.example.parent.BuildConfig',
  'com.example.parent.test.R',
  'com.example.parent.test.BuildConfig',
];

function walkKotlinFiles(dir) {
  const results = [];
  if (!fs.existsSync(dir)) return results;
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) {
      results.push(...walkKotlinFiles(full));
    } else if (entry.isFile() && entry.name.endsWith('.kt')) {
      results.push(full);
    }
  }
  return results;
}

/**
 * Strips comments and string/char literal bodies while preserving line count
 * and structural punctuation (`{`, `}`, `(`, `)`, `;`, `,`, newlines).
 */
function stripCommentsAndStrings(src) {
  let out = '';
  let i = 0;
  const n = src.length;
  while (i < n) {
    const ch = src[i];
    const next = i + 1 < n ? src[i + 1] : '';
    // Line comment
    if (ch === '/' && next === '/') {
      while (i < n && src[i] !== '\n') i++;
      continue;
    }
    // Block comment (Kotlin supports nesting)
    if (ch === '/' && next === '*') {
      let depth = 1;
      i += 2;
      while (i < n && depth > 0) {
        if (src[i] === '/' && src[i + 1] === '*') {
          depth++;
          i += 2;
        } else if (src[i] === '*' && src[i + 1] === '/') {
          depth--;
          i += 2;
        } else {
          if (src[i] === '\n') out += '\n';
          i++;
        }
      }
      out += ' ';
      continue;
    }
    // Triple-quoted raw string
    if (ch === '"' && src[i + 1] === '"' && src[i + 2] === '"') {
      i += 3;
      out += '""';
      while (i < n) {
        if (src[i] === '"' && src[i + 1] === '"' && src[i + 2] === '"') {
          i += 3;
          break;
        }
        if (src[i] === '\n') out += '\n';
        i++;
      }
      continue;
    }
    // Regular string literal
    if (ch === '"') {
      i++;
      out += '""';
      while (i < n && src[i] !== '"') {
        if (src[i] === '\\') {
          i += 2;
          continue;
        }
        if (src[i] === '\n') out += '\n';
        i++;
      }
      if (i < n) i++;
      continue;
    }
    // Char literal
    if (ch === "'") {
      i++;
      out += "''";
      while (i < n && src[i] !== "'") {
        if (src[i] === '\\') {
          i += 2;
          continue;
        }
        i++;
      }
      if (i < n) i++;
      continue;
    }
    out += ch;
    i++;
  }
  return out;
}

function unquoteIdent(name) {
  if (!name) return '';
  return name.startsWith('`') && name.endsWith('`') ? name.slice(1, -1) : name;
}

function addSymbol(setMap, owner, symbol) {
  if (!owner || !symbol) return;
  let set = setMap.get(owner);
  if (!set) {
    set = new Set();
    setMap.set(owner, set);
  }
  set.add(symbol);
}

const files = SOURCE_DIRS.flatMap(walkKotlinFiles).sort();
const allPackages = new Set();
const allPackagePrefixes = new Set();
const allTypes = new Set();
const enumTypes = new Set();
const ownerMembers = new Map(); // owner FQN (package or type) -> Set<memberName>
const typeMembersAll = new Map(); // package FQN -> Set<any declared symbol in package>
const pendingImports = [];

const IDENT = '(?:`[^`]+`|[A-Za-z_][A-Za-z0-9_]*)';
const TYPE_DECL_RE = new RegExp(
  `\\b(?:(?:enum|sealed|data|value|inline|inner|open|abstract|final|annotation|fun|private|internal|public|protected|actual|expect|external|companion)\\s+)*` +
    `(class|interface|object)\\s*(${IDENT})?`
);
const TYPEALIAS_RE = new RegExp(`\\btypealias\\s+(${IDENT})`);
const FUN_DECL_RE = new RegExp(
  `\\bfun\\s+(?:<[^>]*>\\s*)?(?:(?:${IDENT}(?:<[^>]*>)?\\??\\.)+)?(${IDENT})\\s*\\(`
);
const PROP_DECL_RE = new RegExp(
  `\\b(?:const\\s+)?(?:val|var)\\s+(?:<[^>]*>\\s*)?(?:(?:${IDENT}(?:<[^>]*>)?\\??\\.)+)?(${IDENT})\\b`
);

for (const file of files) {
  const raw = fs.readFileSync(file, 'utf8');
  const cleaned = stripCommentsAndStrings(raw);
  const lines = cleaned.split('\n');

  let pkg = '';
  for (const line of lines) {
    const pm = line.match(/^\s*package\s+([A-Za-z0-9_$.`]+)/);
    if (pm) {
      pkg = pm[1].replace(/`/g, '').trim();
      break;
    }
  }
  if (pkg) {
    allPackages.add(pkg);
    const parts = pkg.split('.');
    for (let k = 1; k <= parts.length; k++) {
      allPackagePrefixes.add(parts.slice(0, k).join('.'));
    }
  }

  // Collect imports from cleaned lines (preserving original 1-based line numbers)
  lines.forEach((line, idx) => {
    const im = line.match(/^\s*import\s+([A-Za-z0-9_.*`]+)(?:\s+as\s+(?:`[^`]+`|[A-Za-z_][A-Za-z0-9_]*))?\s*;?\s*$/);
    if (im) {
      const target = im[1].replace(/`/g, '');
      if (target.startsWith(INTERNAL_PREFIX)) {
        pendingImports.push({
          file: path.relative(ROOT, file),
          line: idx + 1,
          target,
        });
      }
    }
  });

  // Track brace scopes to map declarations to their enclosing package/type
  // Each entry: { kind: 'type' | 'companion' | 'enum' | 'other', fqn: string, enumPastSemi: boolean }
  const scopeStack = [];
  let pendingScope = null;
  let braceDepth = 0;

  const currentTypeOwner = () => {
    for (let s = scopeStack.length - 1; s >= 0; s--) {
      if (scopeStack[s].kind === 'type' || scopeStack[s].kind === 'enum') {
        return scopeStack[s].fqn;
      }
    }
    return pkg;
  };

  const currentCompanionOwner = () => {
    for (let s = scopeStack.length - 1; s >= 0; s--) {
      if (scopeStack[s].kind === 'companion') return scopeStack[s].fqn;
      if (scopeStack[s].kind === 'type' || scopeStack[s].kind === 'enum') return null;
    }
    return null;
  };

  for (const line of lines) {
    const trimmed = line.trim();
    const topScope = scopeStack.length > 0 ? scopeStack[scopeStack.length - 1] : null;
    const owner = currentTypeOwner();
    const companionFqn = currentCompanionOwner();
    const insideBody = topScope && topScope.kind === 'other';

    // Enum entry constants before ';'
    if (topScope && topScope.kind === 'enum' && !topScope.enumPastSemi) {
      const beforeSemi = trimmed.split(';')[0];
      if (trimmed.includes(';')) topScope.enumPastSemi = true;
      const em = beforeSemi.match(/^([A-Z_][A-Za-z0-9_]*)\s*(?:\(|,|\{|$)/);
      if (em) {
        addSymbol(ownerMembers, topScope.fqn, em[1]);
      }
    }

    if (!insideBody && trimmed && !trimmed.startsWith('package ') && !trimmed.startsWith('import ')) {
      // Remove annotations like @Composable or @OptIn(...)
      const noAnn = trimmed.replace(/@[A-Za-z_][A-Za-z0-9_.]*(?:\([^)]*\))?\s*/g, '');

      const ta = noAnn.match(TYPEALIAS_RE);
      if (ta) {
        const name = unquoteIdent(ta[1]);
        addSymbol(ownerMembers, owner, name);
        addSymbol(typeMembersAll, pkg, name);
        allTypes.add(`${owner}.${name}`);
      } else {
        const td = noAnn.match(TYPE_DECL_RE);
        const isCompanion = /\bcompanion\s+object\b/.test(noAnn);
        if (isCompanion && td && td[1] === 'object') {
          const compName = td[2] ? unquoteIdent(td[2]) : 'Companion';
          const compFqn = `${owner}.${compName}`;
          addSymbol(ownerMembers, owner, compName);
          allTypes.add(compFqn);
          pendingScope = { kind: 'companion', fqn: compFqn };
        } else if (td && td[2] && !/\bobject\s*:/.test(noAnn)) {
          const kindWord = td[1];
          const name = unquoteIdent(td[2]);
          const isEnum = /\benum\s+class\b/.test(noAnn);
          const fqn = owner ? `${owner}.${name}` : name;
          addSymbol(ownerMembers, owner, name);
          if (companionFqn) addSymbol(ownerMembers, companionFqn, name);
          addSymbol(typeMembersAll, pkg, name);
          allTypes.add(fqn);
          if (isEnum) {
            enumTypes.add(fqn);
            addSymbol(ownerMembers, fqn, 'entries');
            addSymbol(ownerMembers, fqn, 'values');
            addSymbol(ownerMembers, fqn, 'valueOf');
          }
          // Extract primary constructor val/var properties on the same line
          const ctorStart = noAnn.indexOf('(');
          const ctorEnd = noAnn.indexOf(')');
          if (ctorStart !== -1 && ctorEnd > ctorStart) {
            const ctorText = noAnn.slice(ctorStart + 1, ctorEnd);
            for (const pm of ctorText.matchAll(/\b(?:val|var)\s+([A-Za-z_][A-Za-z0-9_]*)\b/g)) {
              addSymbol(ownerMembers, fqn, pm[1]);
            }
          }
          if (kindWord === 'class' || kindWord === 'interface' || kindWord === 'object') {
            pendingScope = { kind: isEnum ? 'enum' : 'type', fqn, enumPastSemi: false };
          }
        } else {
          const fd = noAnn.match(FUN_DECL_RE);
          if (fd) {
            const name = unquoteIdent(fd[1]);
            addSymbol(ownerMembers, owner, name);
            if (companionFqn) addSymbol(ownerMembers, companionFqn, name);
            addSymbol(typeMembersAll, pkg, name);
          } else {
            const pd = noAnn.match(PROP_DECL_RE);
            if (pd && !noAnn.startsWith('return ') && !noAnn.startsWith('if ') && !noAnn.startsWith('when ')) {
              const name = unquoteIdent(pd[1]);
              addSymbol(ownerMembers, owner, name);
              if (companionFqn) addSymbol(ownerMembers, companionFqn, name);
              addSymbol(typeMembersAll, pkg, name);
            }
          }
        }
      }
    }

    // Update brace stack for this line
    for (let i = 0; i < line.length; i++) {
      const ch = line[i];
      if (ch === '{') {
        braceDepth++;
        if (pendingScope) {
          scopeStack.push(pendingScope);
          pendingScope = null;
        } else {
          scopeStack.push({ kind: 'other', fqn: '', enumPastSemi: false });
        }
      } else if (ch === '}') {
        braceDepth = Math.max(0, braceDepth - 1);
        scopeStack.pop();
        pendingScope = null;
      }
    }
    // Single-line class/object without body clears pendingScope if another decl starts
    if (pendingScope && !trimmed.endsWith('(') && !trimmed.endsWith(',') && !trimmed.endsWith(':') && !trimmed.endsWith(')') && !trimmed.includes('{')) {
      pendingScope = null;
    }
  }
}

function isGenerated(target) {
  return GENERATED_PREFIXES.some((prefix) => target === prefix || target.startsWith(`${prefix}.`));
}

function isResolved(target) {
  if (isGenerated(target)) return true;
  if (target.endsWith('.*')) {
    const base = target.slice(0, -2);
    return isGenerated(base) || allPackages.has(base) || allPackagePrefixes.has(base) || allTypes.has(base);
  }
  if (allPackages.has(target) || allTypes.has(target)) return true;

  const lastDot = target.lastIndexOf('.');
  if (lastDot === -1) return false;
  const parent = target.slice(0, lastDot);
  const symbol = target.slice(lastDot + 1);

  if (ownerMembers.get(parent)?.has(symbol)) return true;
  if (allTypes.has(parent)) {
    // Allow Companion and synthetic Kotlin/data-class members, plus members of supertypes/enums
    if (symbol === 'Companion' || /^component\d+$/.test(symbol)) return true;
    // Allow enum constants declared inside the enum (handles multi-line header formatting)
    if (enumTypes.has(parent) && /^[A-Z_][A-Za-z0-9_]*$/.test(symbol)) return true;
  }
  return false;
}

const unresolved = pendingImports.filter((imp) => !isResolved(imp.target));

if (unresolved.length > 0) {
  console.error(`FAILED: ${unresolved.length} unresolved internal Kotlin import(s):`);
  for (const item of unresolved) {
    console.error(`  ${item.file}:${item.line}: import ${item.target}`);
  }
  process.exit(1);
}

console.log(
  `OK: checked ${pendingImports.length} internal imports across ${files.length} Kotlin files (0 unresolved).`
);
