/**
 * Hide company + address line 2 in EverShop address settings.
 */
const BASE = process.env.EVERSHOP_URL || 'http://127.0.0.1:3001';
const EMAIL = process.env.ADMIN_EMAIL || 'admin@evershop.local';
const PASSWORD = process.env.ADMIN_PASSWORD;
if (!PASSWORD) {
  throw new Error('ADMIN_PASSWORD obrigatório no store/.env');
}

function collectCookies(res, jar) {
  const raw = res.headers.getSetCookie?.() || [];
  const list = raw.length
    ? raw
    : String(res.headers.get('set-cookie') || '')
        .split(/,(?=\s*[^;=]+=)/)
        .filter(Boolean);
  for (const c of list) {
    const [pair] = String(c).split(';');
    const eq = pair.indexOf('=');
    if (eq > 0) jar.set(pair.slice(0, eq).trim(), pair.slice(eq + 1).trim());
  }
  return jar;
}

function cookieHeader(jar) {
  return [...jar.entries()].map(([k, v]) => `${k}=${v}`).join('; ');
}

async function req(path, { method = 'GET', body, jar } = {}) {
  const res = await fetch(`${BASE}${path}`, {
    method,
    headers: {
      Accept: 'application/json',
      'Content-Type': 'application/json',
      ...(jar?.size ? { Cookie: cookieHeader(jar) } : {})
    },
    body: body !== undefined ? JSON.stringify(body) : undefined
  });
  if (jar) collectCookies(res, jar);
  const text = await res.text();
  let json;
  try {
    json = text ? JSON.parse(text) : {};
  } catch {
    json = { raw: text.slice(0, 200) };
  }
  return { res, json };
}

const jar = new Map();
const login = await req('/admin/user/login', {
  method: 'POST',
  body: { email: EMAIL, password: PASSWORD },
  jar
});
if (!login.res.ok || login.json?.error) {
  console.error('Login failed', login.res.status, login.json);
  process.exit(1);
}

const settings = await req('/api/settings', {
  method: 'POST',
  jar,
  body: {
    addressOrganization: 'hidden',
    addressLine2: 'hidden',
    addressTelephone: 'required'
  }
});
if (!settings.res.ok || settings.json?.error) {
  console.error('Settings failed', settings.res.status, settings.json);
  process.exit(1);
}
console.log('OK address form settings (no company, single address line)');
