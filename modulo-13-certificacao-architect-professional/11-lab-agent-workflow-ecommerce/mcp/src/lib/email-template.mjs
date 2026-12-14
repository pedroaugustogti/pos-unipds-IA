/**
 * Render de templates HTML em templates/email/html/*.html
 * {{key}} escapa HTML; {{{key}}} injeta HTML cru.
 */
import { readFile } from "node:fs/promises";
import { join, dirname } from "node:path";
import { fileURLToPath } from "node:url";

const labRoot = join(dirname(fileURLToPath(import.meta.url)), "../../..");

/** @type {Record<string, string>|null} */
let subjectsCache = null;

const TEMPLATES = new Set([
  "purchase-confirmation",
  "shipment-shipped",
  "shipment-delivered",
  "shipment-canceled",
  "payment-identified",
  "payment-refunded",
  "support-refund",
  "support-delivery",
  "support-payment",
]);

/**
 * @param {unknown} value
 */
function escapeHtml(value) {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

/**
 * @param {string} source
 * @param {Record<string, unknown>} vars
 * @param {{ strict?: boolean }} [opts]
 */
function applyPlaceholders(source, vars, opts = {}) {
  const data = vars && typeof vars === "object" ? vars : {};
  let out = String(source || "");

  // {{{raw}}} primeiro
  out = out.replace(/\{\{\{\s*([a-zA-Z0-9_.-]+)\s*\}\}\}/g, (_, key) => {
    if (!(key in data)) {
      if (opts.strict) throw new Error(`placeholder ausente: {{{${key}}}}`);
      return "";
    }
    return String(data[key] ?? "");
  });

  out = out.replace(/\{\{\s*([a-zA-Z0-9_.-]+)\s*\}\}/g, (_, key) => {
    if (!(key in data)) {
      if (opts.strict) throw new Error(`placeholder ausente: {{${key}}}`);
      return "";
    }
    return escapeHtml(data[key]);
  });

  return out;
}

/**
 * @param {string} name template id (ex. support-delivery)
 * @param {Record<string, unknown>} vars
 * @param {{ strict?: boolean, root?: string }} [opts]
 */
export async function renderEmailTemplate(name, vars, opts = {}) {
  const id = String(name || "").trim();
  if (!TEMPLATES.has(id)) {
    throw new Error(
      `template inválido: ${id}. Use: ${[...TEMPLATES].join(", ")}`,
    );
  }

  const root = opts.root || labRoot;
  const htmlPath = join(root, "templates", "email", "html", `${id}.html`);
  const htmlRaw = await readFile(htmlPath, "utf8");
  const html = applyPlaceholders(htmlRaw, vars, opts);

  if (!subjectsCache) {
    subjectsCache = JSON.parse(
      await readFile(join(root, "templates", "email", "subjects.json"), "utf8"),
    );
  }
  const subjectTpl = subjectsCache[id] || "";
  const subject = applyPlaceholders(subjectTpl, vars, opts);

  return { id, subject, html, htmlPath };
}

export function listEmailTemplates() {
  return [...TEMPLATES];
}
