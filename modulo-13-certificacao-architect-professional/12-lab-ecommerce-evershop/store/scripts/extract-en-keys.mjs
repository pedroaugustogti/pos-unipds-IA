import fs from 'fs';
import path from 'path';

function parseCsv(content) {
  const rows = [];
  let row = [];
  let field = '';
  let i = 0;
  let inQ = false;
  const push = () => {
    row.push(field);
    field = '';
  };
  const end = () => {
    push();
    if (row.some((c) => c.length)) rows.push(row);
    row = [];
  };
  while (i < content.length) {
    const c = content[i];
    if (inQ) {
      if (c === '"') {
        if (content[i + 1] === '"') {
          field += '"';
          i += 2;
          continue;
        }
        inQ = false;
        i++;
        continue;
      }
      field += c;
      i++;
      continue;
    }
    if (c === '"') {
      inQ = true;
      i++;
      continue;
    }
    if (c === ',') {
      push();
      i++;
      continue;
    }
    if (c === '\r') {
      i++;
      continue;
    }
    if (c === '\n') {
      end();
      i++;
      continue;
    }
    field += c;
    i++;
  }
  if (field.length || row.length) end();
  return rows;
}

function csvEscape(s) {
  if (/[",\n\r]/.test(s)) return `"${s.replace(/"/g, '""')}"`;
  return s;
}

const dir = path.resolve('translations');
const files = fs.readdirSync(dir).filter((x) => x.startsWith('_fr_'));
const perFile = {};
const keys = new Set();
for (const f of files) {
  const rows = parseCsv(fs.readFileSync(path.join(dir, f), 'utf8'));
  const name = f.replace(/^_fr_/, '');
  perFile[name] = rows.map((r) => r[0]).filter(Boolean);
  for (const k of perFile[name]) keys.add(k);
}
fs.writeFileSync(
  path.join(dir, '_en_by_file.json'),
  JSON.stringify(perFile, null, 2)
);
fs.writeFileSync(
  path.join(dir, '_en_keys.json'),
  JSON.stringify([...keys].sort(), null, 2)
);
console.log('files', files.length, 'keys', keys.size);
