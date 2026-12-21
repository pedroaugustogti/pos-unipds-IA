#!/usr/bin/env node
/**
 * Compra EverShop (lab 12) como customer logado.
 * Uso: node mcp/test/e2e/place-order.mjs
 */
import { readFile } from "node:fs/promises";
import { join, dirname } from "node:path";
import { fileURLToPath } from "node:url";

const labRoot = join(dirname(fileURLToPath(import.meta.url)), "../../..");
const base = process.env.EVERSHOP_BASE_URL || "http://localhost:3001";
const password =
  process.argv[2] || process.env.EVERSHOP_CUSTOMER_PASSWORD;
if (!password) {
  throw new Error(
    "EVERSHOP_CUSTOMER_PASSWORD no .env (lab 11) ou argv[2] obrigatório",
  );
}

const smoke = JSON.parse(
  await readFile(join(labRoot, "config", "test", "smoke.json"), "utf8"),
);
const email = smoke?.email;
if (!email) throw new Error("config/test/smoke.json: email obrigatório");

const jar = new Map();

function storeCookies(res) {
  const raw = res.headers.getSetCookie?.() || [];
  for (const c of raw) {
    const [pair] = c.split(";");
    const i = pair.indexOf("=");
    if (i > 0) jar.set(pair.slice(0, i), pair.slice(i + 1));
  }
}

function cookieHeader() {
  return [...jar.entries()].map(([k, v]) => `${k}=${v}`).join("; ");
}

async function req(path, { method = "GET", body } = {}) {
  const res = await fetch(`${base}${path}`, {
    method,
    headers: {
      Accept: "application/json",
      "Content-Type": "application/json",
      Cookie: cookieHeader(),
    },
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });
  storeCookies(res);
  const text = await res.text();
  let json = null;
  try {
    json = text ? JSON.parse(text) : null;
  } catch {
    json = { raw: text.slice(0, 400) };
  }
  return { res, json };
}

function asUuid(id) {
  const s = String(id || "").replace(/-/g, "");
  if (/^[0-9a-f]{32}$/i.test(s)) {
    return `${s.slice(0, 8)}-${s.slice(8, 12)}-${s.slice(12, 16)}-${s.slice(16, 20)}-${s.slice(20)}`;
  }
  return String(id || "");
}

function pickCartId(json) {
  const raw =
    json?.data?.cartId ||
    json?.data?.cart_id ||
    json?.data?.uuid ||
    json?.data?.cart?.uuid ||
    json?.cartId ||
    json?.uuid;
  return raw ? asUuid(raw) : null;
}

console.error(`[place-order] base=${base} email=${email}`);

const login = await req("/customer/login", {
  method: "POST",
  body: { email, password },
});
console.error(`[login] ${login.res.status}`, JSON.stringify(login.json)?.slice(0, 200));
if (!login.res.ok || login.json?.error) {
  throw new Error(`login failed: ${JSON.stringify(login.json)}`);
}

const sku = process.env.EVERSHOP_SKU || "BOWL-003-YEL";
const cart = await req("/api/carts", {
  method: "POST",
  body: {
    customer_email: email,
    customer_full_name: "Pedro Augusto de Oliveira",
    items: [{ sku, qty: 1 }],
  },
});
console.error(`[cart] ${cart.res.status}`, JSON.stringify(cart.json)?.slice(0, 500));
if (!cart.res.ok || cart.json?.error) throw new Error("create cart failed");
const cartId = pickCartId(cart.json);
if (!cartId) throw new Error("cart uuid missing");

const address = {
  customerAddressUuid: "679ff882-e896-429d-bb53-0f97b0ecfd87",
};
let addr = await req(`/api/carts/${cartId}/addresses`, {
  method: "POST",
  body: { address, type: "shipping" },
});
console.error(`[shipAddr] ${addr.res.status}`, JSON.stringify(addr.json)?.slice(0, 400));
if (!addr.res.ok) {
  addr = await req(`/api/carts/${cartId}/addresses`, {
    method: "POST",
    body: {
      type: "shipping",
      address: {
        recipient: "Pedro Augusto de Oliveira",
        given_name: "Pedro Augusto",
        family_name: "de Oliveira",
        address_line_1: "Av. Paulista, 1000",
        address_line_2: "Apto 101",
        locality: "São Paulo",
        administrative_area: "BR-SP",
        postal_code: "01310-100",
        country: "BR",
        telephone: "+55 11 99999-0000",
      },
    },
  });
  console.error(`[shipAddr2] ${addr.res.status}`, JSON.stringify(addr.json)?.slice(0, 400));
}

const bill = await req(`/api/carts/${cartId}/addresses`, {
  method: "POST",
  body: {
    type: "billing",
    address: {
      recipient: "Pedro Augusto de Oliveira",
      given_name: "Pedro Augusto",
      family_name: "de Oliveira",
      address_line_1: "Av. Paulista, 1000",
      locality: "São Paulo",
      administrative_area: "BR-SP",
      postal_code: "01310-100",
      country: "BR",
      telephone: "+55 11 99999-0000",
    },
  },
});
console.error(`[billAddr] ${bill.res.status}`, JSON.stringify(bill.json)?.slice(0, 300));

const contact = await req(`/api/carts/${cartId}/contacts`, {
  method: "POST",
  body: { email, telephone: "+55 11 99999-0000" },
});
console.error(`[contact] ${contact.res.status}`, JSON.stringify(contact.json)?.slice(0, 200));

const methodCandidates = [
  ...(process.env.EVERSHOP_SHIP_METHOD_CODES
    ? process.env.EVERSHOP_SHIP_METHOD_CODES.split(",").map((s) => s.trim()).filter(Boolean)
    : []),
  "ef80576d-848d-48a1-87fd-f13f600cab42",
  "1",
  "flat",
  "standard",
  "pac",
];
let shipOk = false;
for (const method_code of methodCandidates) {
  const ship = await req(`/api/carts/${cartId}/shippingMethods`, {
    method: "POST",
    body: { provider_code: "core", method_code },
  });
  console.error(
    `[ship ${method_code}] ${ship.res.status}`,
    JSON.stringify(ship.json)?.slice(0, 250),
  );
  if (ship.res.ok && !ship.json?.error) {
    shipOk = true;
    break;
  }
}
if (!shipOk) throw new Error("shipping method failed");

const pay = await req(`/api/carts/${cartId}/paymentMethods`, {
  method: "POST",
  body: { method_code: "cod" },
});
console.error(`[pay] ${pay.res.status}`, JSON.stringify(pay.json)?.slice(0, 300));
if (!pay.res.ok || pay.json?.error) throw new Error("payment method failed");

const checkout = await req(`/api/carts/${cartId}/checkout`, {
  method: "POST",
  body: {
    cart_id: cartId,
    customer: { email, fullName: "Pedro Augusto de Oliveira" },
  },
});
console.error(`[checkout] ${checkout.res.status}`, JSON.stringify(checkout.json)?.slice(0, 600));
if (!checkout.res.ok || checkout.json?.error) throw new Error("checkout failed");

const order =
  checkout.json?.data?.order ||
  checkout.json?.data ||
  checkout.json;
console.log(
  JSON.stringify(
    {
      ok: true,
      email,
      cartId,
      order_number:
        order?.order_number || order?.orderNumber || order?.number || null,
      order_uuid: order?.uuid || order?.orderId || order?.order_id || null,
      order,
    },
    null,
    2,
  ),
);
