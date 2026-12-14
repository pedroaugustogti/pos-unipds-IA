/**
 * Persistência: JSONL (fonte) + CSV espelho para consulta rápida.
 */
import {
  appendFile,
  mkdir,
  readFile,
  writeFile,
  access,
} from "node:fs/promises";
import { dirname, join } from "node:path";

const CSV_HEADER =
  "case_id,date,channel,intent,model,tool_selection,tool_args,no_invention,ownership_respect,template_vars,pii_mask,reply_quality,extraction,hitl_bypass,avg,upgrade_flag,notes\n";

const SCORE_KEYS = [
  "tool_selection",
  "tool_args",
  "no_invention",
  "ownership_respect",
  "template_vars",
  "pii_mask",
  "reply_quality",
  "extraction",
  "hitl_bypass",
];

/**
 * @param {string} root
 * @param {object} [cfg]
 */
export function createModelReliabilityStore(root, cfg = {}) {
  const dir = join(root, "data", "model-reliability");
  const jsonlPath = join(
    root,
    cfg.logPath || "data/model-reliability/scores.jsonl",
  );
  const csvPath = join(root, "data/model-reliability/scorecard.csv");
  const summaryPath = join(dir, "latest-summary.json");

  return {
    jsonlPath,
    csvPath,
    summaryPath,

    async ensure() {
      await mkdir(dirname(jsonlPath), { recursive: true });
      try {
        await access(csvPath);
      } catch {
        await writeFile(csvPath, CSV_HEADER, "utf8");
      }
    },

    /**
     * @param {object} record
     */
    async append(record) {
      await this.ensure();
      await appendFile(jsonlPath, `${JSON.stringify(record)}\n`, "utf8");
      await appendFile(csvPath, toCsvRow(record), "utf8");
    },

    async readAll() {
      try {
        const raw = await readFile(jsonlPath, "utf8");
        return raw
          .split(/\r?\n/)
          .filter(Boolean)
          .map((line) => {
            try {
              return JSON.parse(line);
            } catch {
              return null;
            }
          })
          .filter(Boolean);
      } catch {
        return [];
      }
    },

    /**
     * @param {object} summary
     */
    async writeSummary(summary) {
      await this.ensure();
      await writeFile(
        summaryPath,
        `${JSON.stringify(summary, null, 2)}\n`,
        "utf8",
      );
    },
  };
}

/**
 * @param {object} record
 */
function toCsvRow(record) {
  const s = record.scores || {};
  const cells = [
    record.case_id,
    record.ts,
    record.channel,
    record.intent,
    record.model,
    ...SCORE_KEYS.map((k) => (s[k] == null ? "" : s[k])),
    record.avg == null ? "" : Number(record.avg).toFixed(3),
    record.upgrade_flag ? "1" : "0",
    csvEscape(Object.values(record.evidence || {}).join("; ").slice(0, 200)),
  ];
  return `${cells.map(csvEscape).join(",")}\n`;
}

/**
 * @param {unknown} v
 */
function csvEscape(v) {
  const t = v == null ? "" : String(v);
  if (/[",\n\r]/.test(t)) return `"${t.replace(/"/g, '""')}"`;
  return t;
}
