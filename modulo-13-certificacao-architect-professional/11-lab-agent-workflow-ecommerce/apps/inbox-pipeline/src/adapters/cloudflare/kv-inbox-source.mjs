import { readFile } from "node:fs/promises";
import { join } from "node:path";
import { homedir } from "node:os";

async function resolveToken(auth) {
  const envName = auth?.envTokenVar || "CLOUDFLARE_API_TOKEN";
  if (process.env[envName]) return process.env[envName];
  const rel = auth?.mcpRemoteTokenCache;
  if (!rel) throw new Error(`Set ${envName}`);
  const tokFile = join(homedir(), rel);
  try {
    const j = JSON.parse(await readFile(tokFile, "utf8"));
    return j.access_token;
  } catch {
    throw new Error(`Set ${envName} or refresh mcp-remote cache at ~/${rel}`);
  }
}

async function cfGet(apiBase, path, token) {
  const res = await fetch(`${apiBase}${path}`, {
    headers: { Authorization: `Bearer ${token}` },
  });
  if (!res.ok) {
    const body = await res.text();
    throw new Error(`CF ${res.status} ${path}: ${body.slice(0, 300)}`);
  }
  return res.text();
}

/**
 * @param {{ cloudflare: object, kvKeys: object, auth: object }} inboxPoll
 */
export function createKvInboxSource(inboxPoll) {
  const cf = inboxPoll.cloudflare;
  const kvKeys = inboxPoll.kvKeys || {};
  const pendingKey = kvKeys.pending || "pending";
  const metaPrefix = kvKeys.metaPrefix || "meta:";
  const rawPrefix = kvKeys.rawPrefix || "raw:";

  return {
    async listPending() {
      const token = await resolveToken(inboxPoll.auth);
      let pending = [];
      try {
        const raw = await cfGet(
          cf.apiBaseUrl,
          `/accounts/${cf.accountId}/storage/kv/namespaces/${cf.kvNamespaceId}/values/${encodeURIComponent(pendingKey)}`,
          token,
        );
        pending = JSON.parse(raw || "[]");
      } catch (e) {
        const msg = String(e.message);
        if (
          msg.includes("404") ||
          msg.includes("10009") ||
          msg.includes("10007")
        ) {
          return [];
        }
        throw e;
      }
      if (!Array.isArray(pending)) pending = [];

      const out = [];
      for (const kvId of pending) {
        const metaRaw = await cfGet(
          cf.apiBaseUrl,
          `/accounts/${cf.accountId}/storage/kv/namespaces/${cf.kvNamespaceId}/values/${encodeURIComponent(metaPrefix + kvId)}`,
          token,
        );
        const meta = JSON.parse(metaRaw);
        const b64 = await cfGet(
          cf.apiBaseUrl,
          `/accounts/${cf.accountId}/storage/kv/namespaces/${cf.kvNamespaceId}/values/${encodeURIComponent(rawPrefix + kvId)}`,
          token,
        );
        out.push({
          kvId,
          from: meta.from,
          to: meta.to,
          subject: meta.subject,
          slug: meta.slug,
          raw: Buffer.from(b64, "base64"),
        });
      }
      return out;
    },
  };
}
