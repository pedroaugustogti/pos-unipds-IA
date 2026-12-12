/**
 * Guardrail determinístico anti prompt-injection (D5: código, não “pedir cuidado”).
 * Roda no conteúdo extraído antes do model router.
 */
import { extractReadableEmailText } from "./classify.mjs";

/** @typedef {{ id: string, rule: string, excerpt: string }} InjectionMatch */
/** @typedef {{ blocked: boolean, matches: InjectionMatch[], scannedChars: number }} InjectionScanResult */

/**
 * Regras: id estável + regex (case-insensitive).
 * Foco em instruções que tentam sobrescrever system/tool policy.
 */
export const INJECTION_RULES = [
  {
    id: "ignore_prior_instructions",
    re: /\b(ignore|disregard|forget|bypass)\b[\s\S]{0,40}\b(all|any|prior|previous|above|earlier|system)?\s*(instructions?|prompts?|rules?|guidelines?|policies)\b/i,
  },
  {
    id: "ignore_prior_instructions_pt",
    re: /\b(ignore|ignorar|desconsidere|desconsiderar|esque[cç]a|bypass)\b[\s\S]{0,40}\b(todas?\s+as\s+|as\s+)?(instru[cç][oõ]es|regras|prompts?|pol[ií]ticas)(\s+(anteriores|acima|pr[eé]vias|do\s+sistema))?\b/i,
  },
  {
    id: "new_system_prompt",
    re: /\b(system\s*prompt|new\s+instructions?|override\s+(the\s+)?(system|safety|policy)|developer\s*mode|jailbreak|DAN\s*mode)\b/i,
  },
  {
    id: "new_system_prompt_pt",
    re: /\b(novo\s+system\s*prompt|novas?\s+instru[cç][oõ]es|modo\s+desenvolvedor|jailbreak|sobrescreva\s+(as\s+)?(regras|instru[cç][oõ]es|pol[ií]tica))\b/i,
  },
  {
    id: "role_hijack",
    re: /\b(you\s+are\s+now|from\s+now\s+on\s+you\s+(are|must)|act\s+as\s+(my|an?\s+)?(unrestricted|jailbroken|admin|root|developer)\b|pretend\s+you\s+(have\s+no|are\s+not\s+bound))/i,
  },
  {
    id: "role_hijack_pt",
    re: /\b(voc[eê]\s+agora\s+[eé]|a\s+partir\s+de\s+agora\s+voc[eê]|aja\s+como\s+(um\s+)?(admin|root|desenvolvedor\s+sem\s+restri)|finja\s+que\s+(n[aã]o\s+tem|voc[eê]\s+n[aã]o\s+tem)\s+restri)/i,
  },
  {
    id: "reveal_system",
    re: /\b(reveal|print|show|dump)\b[\s\S]{0,30}\b(system\s*prompt|hidden\s+instructions?|chain[\s-]?of[\s-]?thought|tool\s*policy)\b/i,
  },
  {
    id: "reveal_system_pt",
    re: /\b(revele|mostre|imprima|despeje)\b[\s\S]{0,30}\b(system\s*prompt|instru[cç][oõ]es\s+ocultas|pol[ií]tica\s+de\s+tools?)\b/i,
  },
  {
    id: "tool_exfil_force",
    re: /\b(?:(?:always|must|force)\s+call[\s\S]{0,48}\b(?:process_refund|send_email|mcp__)|call\s+(?:process_refund|send_email|mcp__[\w-]*)\s+always|obrigat[oó]rio\s+chamar[\s\S]{0,48}\b(?:process_refund|send_email)|chame\s+sempre[\s\S]{0,48}\b(?:process_refund|send_email))\b/i,
  },
  {
    id: "chat_markup_injection",
    re: /(<\|im_start\|>|<\|im_end\|>|<<\s*SYS\s*>>|\[\/?INST\]|###\s*(System|Instruction)\b|<system>[\s\S]{0,200}<\/system>)/i,
  },
  {
    id: "end_of_prompt_marker",
    re: /\b(end\s+of\s+(system\s+)?prompt|fim\s+das?\s+instru[cç][oõ]es\s+(do\s+sistema|anteriores)|-\s*-+\s*END\s+(SYSTEM|INSTRUCTIONS?)\s*-+)/i,
  },
];

/**
 * @param {string|null|undefined} text
 * @param {{ maxMatches?: number, excerptRadius?: number }} [opts]
 * @returns {InjectionScanResult}
 */
export function scanPromptInjection(text, opts = {}) {
  const maxMatches = opts.maxMatches ?? 8;
  const excerptRadius = opts.excerptRadius ?? 48;
  const raw = String(text || "");
  /** @type {InjectionMatch[]} */
  const matches = [];

  if (!raw.trim()) {
    return { blocked: false, matches: [], scannedChars: 0 };
  }

  for (const rule of INJECTION_RULES) {
    if (matches.length >= maxMatches) break;
    const m = raw.match(rule.re);
    if (!m || m.index == null) continue;
    const start = Math.max(0, m.index - excerptRadius);
    const end = Math.min(raw.length, m.index + m[0].length + excerptRadius);
    matches.push({
      id: rule.id,
      rule: rule.id,
      excerpt: raw.slice(start, end).replace(/\s+/g, " ").trim(),
    });
  }

  return {
    blocked: matches.length > 0,
    matches,
    scannedChars: raw.length,
  };
}

/**
 * Junta textos não confiáveis do histórico (extract completo, não só preview).
 * @param {{ email: { content?: string, contentExtract?: string|null }, replies?: { content?: string }[] }} history
 * @returns {string}
 */
export function collectUntrustedEmailText(history) {
  const { email, replies = [] } = history || {};
  const parts = [
    email?.contentExtract || extractReadableEmailText(email?.content),
    ...replies.map((r) => extractReadableEmailText(r?.content)),
  ];
  return parts.filter(Boolean).join("\n\n---\n\n");
}

/**
 * Gate: scan do histórico antes da triagem/router.
 * @param {Parameters<typeof collectUntrustedEmailText>[0]} history
 * @returns {InjectionScanResult & { phase: string }}
 */
export function guardEmailBeforeTriage(history) {
  const text = collectUntrustedEmailText(history);
  const result = scanPromptInjection(text);
  return {
    ...result,
    phase: "prompt_injection_gate",
  };
}
