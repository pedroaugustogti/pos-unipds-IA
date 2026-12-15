/**
 * Configura EverShop lab para vendas no Brasil.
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
console.log('OK login', [...jar.keys()].join(','));

const settings = await req('/api/settings', {
  method: 'POST',
  jar,
  body: {
    storeName: 'EverShop Lab BR',
    storeDescription: 'Loja lab — vendas Brasil',
    storeCountry: 'BR',
    storeCurrency: 'BRL',
    storeLanguage: 'pt',
    adminLanguage: 'pt',
    storeTimeZone: 'America/Sao_Paulo',
    storePhoneNumber: '+55 11 4000-0000',
    addressSellToCountries: ['BR'],
    addressOrganization: 'hidden',
    addressLine2: 'hidden',
    addressTelephone: 'required',
    codPaymentStatus: 1,
    codDisplayName: 'Pagamento na entrega (COD)'
  }
});
if (!settings.res.ok || settings.json?.error) {
  console.error('Settings failed', settings.res.status, settings.json);
  process.exit(1);
}
console.log('OK settings BR/BRL/pt/COD');

const zone = await req('/api/shippingZones', {
  method: 'POST',
  jar,
  body: { name: 'Brasil', countries: ['BR'] }
});
if (!zone.res.ok || zone.json?.error) {
  console.error('Zone failed', zone.res.status, zone.json);
  process.exit(1);
}
const zoneUuid = zone.json?.data?.uuid;
if (!zoneUuid) {
  console.error('Zone UUID missing', zone.json);
  process.exit(1);
}
console.log('OK zone Brasil', zoneUuid);

const methodFlat = await req('/api/shippingProviders/core/methods', {
  method: 'POST',
  jar,
  body: { name: 'Frete padrão (PAC)', is_enabled: true, sort_order: 0 }
});
if (!methodFlat.res.ok || methodFlat.json?.error) {
  console.error('Method flat failed', methodFlat.res.status, methodFlat.json);
  process.exit(1);
}
const flatUuid = methodFlat.json?.data?.uuid;
console.log('OK method flat', flatUuid);

const rateFlat = await req('/api/shippingProviders/core/rates', {
  method: 'POST',
  jar,
  body: {
    method_id: flatUuid,
    zone_id: zoneUuid,
    is_enabled: true,
    cost: 19.9,
    condition_type: null
  }
});
if (!rateFlat.res.ok || rateFlat.json?.error) {
  console.error('Rate flat failed', rateFlat.res.status, rateFlat.json);
  process.exit(1);
}
console.log('OK rate R$ 19,90');

const methodFree = await req('/api/shippingProviders/core/methods', {
  method: 'POST',
  jar,
  body: {
    name: 'Frete grátis (pedidos ≥ R$ 200)',
    is_enabled: true,
    sort_order: 1
  }
});
if (!methodFree.res.ok || methodFree.json?.error) {
  console.error('Method free failed', methodFree.res.status, methodFree.json);
  process.exit(1);
}
const freeUuid = methodFree.json?.data?.uuid;

const rateFree = await req('/api/shippingProviders/core/rates', {
  method: 'POST',
  jar,
  body: {
    method_id: freeUuid,
    zone_id: zoneUuid,
    is_enabled: true,
    cost: 0,
    condition_type: 'price',
    min: 200,
    max: null
  }
});
if (!rateFree.res.ok || rateFree.json?.error) {
  console.error('Rate free failed', rateFree.res.status, rateFree.json);
  process.exit(1);
}
console.log('OK frete grátis ≥ 200');
console.log('Done');
