/**
 * Email Worker: acceptTo → KV (raw .eml) + forwardTo.
 * Vars from wrangler.jsonc (synced with config/inbox-poll.json).
 */
function toBase64(buf) {
  const bytes = new Uint8Array(buf);
  let bin = "";
  for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
  return btoa(bin);
}

function slugify(subject, maxLen) {
  const n = maxLen || 48;
  return (
    (subject || "email")
      .toLowerCase()
      .normalize("NFD")
      .replace(/[\u0300-\u036f]/g, "")
      .replace(/[^a-z0-9]+/g, "-")
      .replace(/^-+|-+$/g, "")
      .slice(0, n) || "email"
  );
}

function kvPrefixes(env) {
  return {
    pending: env.KV_PENDING_KEY || "pending",
    meta: env.KV_META_PREFIX || "meta:",
    raw: env.KV_RAW_PREFIX || "raw:",
  };
}

export default {
  async email(message, env) {
    const acceptTo = (env.ACCEPT_TO || "").toLowerCase();
    const to = String(message.to || "").toLowerCase();
    if (!acceptTo || !to.includes(acceptTo)) {
      message.setReject(`Only ${env.ACCEPT_TO || "configured mailbox"}`);
      return;
    }

    const keys = kvPrefixes(env);
    const slugMax = Number(env.SLUG_MAX_LENGTH || 48);
    const raw = await new Response(message.raw).arrayBuffer();
    const subject = message.headers.get("subject") || "(no subject)";
    const messageId = (message.headers.get("message-id") || `${Date.now()}@inbound`)
      .replace(/[<>\s]/g, "");
    const id = `${Date.now()}-${messageId.slice(0, 24)}`;

    const meta = {
      id,
      messageId,
      from: message.from,
      to: message.to,
      subject,
      slug: slugify(subject, slugMax),
      receivedAt: new Date().toISOString(),
      rawSize: message.rawSize,
      synced: false,
    };

    await env.INBOX.put(`${keys.meta}${id}`, JSON.stringify(meta));
    await env.INBOX.put(`${keys.raw}${id}`, toBase64(raw));

    const pending = JSON.parse((await env.INBOX.get(keys.pending)) || "[]");
    if (!pending.includes(id)) {
      pending.push(id);
      await env.INBOX.put(keys.pending, JSON.stringify(pending));
    }

    if (env.FORWARD_TO) {
      await message.forward(env.FORWARD_TO);
    }
  },

  async fetch(request, env) {
    const url = new URL(request.url);
    const service = env.WORKER_NAME || "lab-suporte-inbox";
    const keys = kvPrefixes(env);

    if (url.pathname === "/health") {
      return Response.json({
        ok: true,
        service,
        acceptTo: env.ACCEPT_TO || null,
      });
    }
    if (url.pathname === "/pending") {
      const pending = JSON.parse((await env.INBOX.get(keys.pending)) || "[]");
      const items = [];
      for (const id of pending) {
        const meta = await env.INBOX.get(`${keys.meta}${id}`, "json");
        if (meta) items.push(meta);
      }
      return Response.json({ pending: items });
    }
    return new Response(service, { status: 200 });
  },
};
