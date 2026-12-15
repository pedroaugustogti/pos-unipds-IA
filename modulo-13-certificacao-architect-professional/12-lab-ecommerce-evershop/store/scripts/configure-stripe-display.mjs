/**
 * Nome de exibição + modo capture no admin (chaves vêm do .env / system.stripe).
 */
const BASE = process.env.EVERSHOP_URL || 'http://127.0.0.1:3001';
const EMAIL = process.env.ADMIN_EMAIL || 'admin@evershop.local';
const PASSWORD = process.env.ADMIN_PASSWORD;
if (!PASSWORD) throw new Error('ADMIN_PASSWORD obrigatório');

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
    stripePaymentStatus: 1,
    stripeDisplayName: process.env.STRIPE_DISPLAY_NAME || 'Cartão, Pix e Boleto',
    stripePaymentMode: process.env.STRIPE_PAYMENT_MODE || 'capture'
  }
});
if (!settings.res.ok || settings.json?.error) {
  console.error('Settings failed', settings.res.status, settings.json);
  process.exit(1);
}
console.log('OK Stripe display/mode/enable (keys: .env STRIPE_*)');
