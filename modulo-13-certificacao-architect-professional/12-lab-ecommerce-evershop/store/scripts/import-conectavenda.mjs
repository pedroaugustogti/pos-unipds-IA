/**
 * Importa catálogo ConectaVenda → EverShop (variantes por tamanho).
 * Uso (cwd=store):
 *   node scripts/run-with-dotenv.mjs scripts/import-conectavenda.mjs
 *   node scripts/run-with-dotenv.mjs scripts/import-conectavenda.mjs --limit=20
 */
import { createRequire } from "node:module";
import { spawnSync } from "node:child_process";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const storeRoot = path.resolve(__dirname, "..");
const importRoot = path.join(storeRoot, "media", "import", "conectavenda");
const catalogPath = path.join(importRoot, "listar.json");
const progressPath = path.join(importRoot, "import-progress.json");
const imgCacheDir = path.join(importRoot, "img-cache");

const BASE = process.env.EVERSHOP_URL || "http://127.0.0.1:3001";
const EMAIL = process.env.ADMIN_EMAIL || "pedroaugusto.gti@gmail.com";
const PASSWORD = process.env.ADMIN_PASSWORD;
if (!PASSWORD) throw new Error("ADMIN_PASSWORD obrigatório");

const limitArg = process.argv.find((a) => a.startsWith("--limit="));
const LIMIT = limitArg ? Number(limitArg.split("=")[1]) : Infinity;
const groupArg = process.argv.find((a) => a.startsWith("--group="));
const ONLY_GROUP = groupArg
  ? groupArg.split("=")[1].split(",").map((s) => s.trim().toUpperCase()).filter(Boolean)
  : null;

const CAT_MAP = {
  ANEL: "anel",
  BRINCO: "brinco",
  CORRENTE: "corrente",
  PINGENTE: "pingente",
  PULSEIRA: "pulseira"
};

const FFMPEG =
  process.env.FFMPEG ||
  "C:\\Users\\Pedro Augusto\\AppData\\Local\\Microsoft\\WinGet\\Packages\\Gyan.FFmpeg_Microsoft.Winget.Source_8wekyb3d8bbwe\\ffmpeg-8.1-full_build\\bin\\ffmpeg.exe";

fs.mkdirSync(imgCacheDir, { recursive: true });

function loadProgress() {
  if (!fs.existsSync(progressPath)) return { doneBaseSkus: {}, doneSkus: {} };
  return JSON.parse(fs.readFileSync(progressPath, "utf8"));
}
function saveProgress(p) {
  fs.writeFileSync(progressPath, JSON.stringify(p, null, 2));
}

function collectCookies(res, jar) {
  const raw = res.headers.getSetCookie?.() || [];
  const list = raw.length
    ? raw
    : String(res.headers.get("set-cookie") || "")
        .split(/,(?=\s*[^;=]+=)/)
        .filter(Boolean);
  for (const c of list) {
    const [pair] = String(c).split(";");
    const eq = pair.indexOf("=");
    if (eq > 0) jar.set(pair.slice(0, eq).trim(), pair.slice(eq + 1).trim());
  }
}
function cookieHeader(jar) {
  return [...jar.entries()].map(([k, v]) => `${k}=${v}`).join("; ");
}
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function req(p, { method = "GET", body, jar } = {}) {
  let attempt = 0;
  while (true) {
    attempt++;
    const res = await fetch(`${BASE}${p}`, {
      method,
      headers: {
        Accept: "application/json",
        "Content-Type": "application/json",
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
      json = { raw: text.slice(0, 400) };
    }
    if (res.status === 429 && attempt < 8) {
      const wait = Math.min(30000, 1000 * 2 ** (attempt - 1));
      console.warn(`  429 on ${method} ${p} — wait ${wait}ms`);
      await sleep(wait);
      continue;
    }
    return { res, json };
  }
}

function slugify(s) {
  return String(s || "")
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-+|-+$/g, "")
    .slice(0, 180);
}

function titleCaseName(name) {
  const lower = String(name || "")
    .toLowerCase()
    .replace(/\s+/g, " ")
    .trim();
  return lower.replace(/(^|[\s/-])([\p{L}])/gu, (_, a, b) => a + b.toUpperCase());
}

function parseVariation(v) {
  const desc = String(v.variacao_descricao || "");
  const withSku = desc.match(/TAM\.\s*([^|<]+?)\s*(?:\|<br>|\|)\s*(\d+)/i);
  const sizeOnly = desc.match(/TAM\.\s*([^|<]+?)\s*$/i);
  const size = (withSku?.[1] || sizeOnly?.[1] || "").trim();
  const sku = (withSku?.[2] || String(v.variacao_id || "")).trim();
  if (!size || !sku) return null;
  return {
    size,
    sku,
    price: (Number(v.variacao_preco) || 0) / 100,
    weightG: Number(v.variacao_peso) || 0,
    qty: Math.max(0, Number(v.variacao_estoque) || 0),
    active: Number(v.variacao_ativo) === 1
  };
}

function editorDesc(text) {
  return [
    {
      id: `r__${slugify(text).slice(0, 24) || "desc"}`,
      size: 1,
      columns: [
        {
          id: "c__1",
          size: 1,
          data: {
            time: Date.now(),
            blocks: [{ id: "p1", type: "paragraph", data: { text } }],
            version: "2.30.7"
          }
        }
      ]
    }
  ];
}

async function ensureSizeOptions(jar, neededSizes) {
  const { default: pg } = await import("pg");
  const pool = new pg.Pool({
    host: process.env.DB_HOST || "localhost",
    port: Number(process.env.DB_PORT || 5435),
    user: process.env.DB_USER || "evershop",
    password: process.env.DB_PASSWORD,
    database: process.env.DB_NAME || "evershop"
  });
  const { rows: existing } = await pool.query(
    `SELECT attribute_option_id, option_text FROM attribute_option WHERE attribute_code='tamanho'`
  );
  const have = new Set(existing.map((r) => r.option_text));
  const attrUuid = (
    await pool.query(`SELECT uuid FROM attribute WHERE attribute_code='tamanho'`)
  ).rows[0]?.uuid;
  const options = existing.map((r) => ({
    option_id: String(r.attribute_option_id),
    option_text: r.option_text
  }));
  for (const s of neededSizes) {
    if (!have.has(s)) options.push({ option_text: s });
  }
  if (options.length > existing.length) {
    const r = await req(`/api/attributes/${attrUuid}`, {
      method: "PATCH",
      jar,
      body: {
        attribute_name: "Tamanho",
        groups: [1],
        options
      }
    });
    if (!r.res.ok || r.json?.error) {
      throw new Error(`update tamanho options failed: ${JSON.stringify(r.json)}`);
    }
  }
  const { rows: all } = await pool.query(
    `SELECT attribute_option_id, option_text FROM attribute_option WHERE attribute_code='tamanho'`
  );
  await pool.end();
  return Object.fromEntries(all.map((r) => [r.option_text, String(r.attribute_option_id)]));
}

async function downloadAndConvert(url) {
  const id = path.basename(url).replace(/\.webp$/i, "");
  const jpg = path.join(imgCacheDir, `${id}.jpg`);
  if (fs.existsSync(jpg) && fs.statSync(jpg).size > 500) return jpg;
  const webp = path.join(imgCacheDir, `${id}.webp`);
  const res = await fetch(url);
  if (!res.ok) throw new Error(`download ${url} -> ${res.status}`);
  fs.writeFileSync(webp, Buffer.from(await res.arrayBuffer()));
  const ff = spawnSync(
    FFMPEG,
    ["-y", "-i", webp, "-q:v", "3", jpg],
    { encoding: "utf8" }
  );
  if (ff.status !== 0 || !fs.existsSync(jpg)) {
    throw new Error(`ffmpeg fail ${id}: ${ff.stderr?.slice(-200)}`);
  }
  return jpg;
}

async function uploadImage(jar, filePath) {
  const buf = fs.readFileSync(filePath);
  let attempt = 0;
  while (true) {
    attempt++;
    const form = new FormData();
    form.append(
      "images",
      new Blob([buf], { type: "image/jpeg" }),
      path.basename(filePath)
    );
    const upRes = await fetch(`${BASE}/api/images/catalog`, {
      method: "POST",
      headers: { Accept: "application/json", Cookie: cookieHeader(jar) },
      body: form
    });
    collectCookies(upRes, jar);
    const upJson = await upRes.json().catch(() => ({}));
    if (upRes.status === 429 && attempt < 8) {
      const wait = Math.min(30000, 1000 * 2 ** (attempt - 1));
      console.warn(`  429 upload — wait ${wait}ms`);
      await sleep(wait);
      continue;
    }
    const url = upJson?.data?.files?.[0]?.url;
    if (!upRes.ok || !url) throw new Error(`upload fail ${JSON.stringify(upJson)}`);
    await sleep(250);
    return url;
  }
}

async function main() {
  const catalog = JSON.parse(fs.readFileSync(catalogPath, "utf8"));
  const progress = loadProgress();

  const jar = new Map();
  const login = await req("/admin/user/login", {
    method: "POST",
    body: { email: EMAIL, password: PASSWORD },
    jar
  });
  if (!login.res.ok || login.json?.error) {
    throw new Error(`login failed ${JSON.stringify(login.json)}`);
  }
  console.log("login ok");
  if (ONLY_GROUP) console.log("filter groups", ONLY_GROUP.join(","));

  const { default: pg } = await import("pg");
  const pool = new pg.Pool({
    host: process.env.DB_HOST || "localhost",
    port: Number(process.env.DB_PORT || 5435),
    user: process.env.DB_USER || "evershop",
    password: process.env.DB_PASSWORD,
    database: process.env.DB_NAME || "evershop"
  });
  const { rows: cats } = await pool.query(
    `SELECT c.uuid, cd.url_key FROM category c
     JOIN category_description cd ON cd.category_description_category_id=c.category_id
     WHERE c.status=true`
  );
  const catBySlug = Object.fromEntries(cats.map((c) => [c.url_key, c.uuid]));
  const { rows: existingSkus } = await pool.query(`SELECT sku FROM product`);
  const skuExists = new Set(existingSkus.map((r) => r.sku));
  for (const s of Object.keys(progress.doneSkus || {})) skuExists.add(s);
  await pool.end();

  const neededSizes = new Set();
  const products = [];
  for (const row of catalog) {
    if (!row.produto_ativo) continue;
    const group = String(row.produto_grupo_descricao || "").toUpperCase();
    if (ONLY_GROUP && !ONLY_GROUP.includes(group)) continue;
    const catSlug = CAT_MAP[group];
    if (!catSlug) continue;
    const variants = (row.produto_variacoes || [])
      .map(parseVariation)
      .filter((v) => v && v.active);
    if (!variants.length) continue;
    variants.forEach((v) => neededSizes.add(v.size));
    products.push({
      baseSku: String(row.produto_referencia),
      name: titleCaseName(row.produto_nome),
      rawName: row.produto_nome,
      category: catSlug,
      images: (row.produto_imagens || []).filter((u) => /\/900\//.test(u) || /alinare_1/.test(u)),
      variants
    });
  }

  const sizeOptions = await ensureSizeOptions(jar, [...neededSizes].sort());
  console.log("tamanho options", Object.keys(sizeOptions).length);

  let processed = 0;
  let created = 0;
  let skipped = 0;

  for (const p of products) {
    if (processed >= LIMIT) break;
    if (progress.doneBaseSkus[p.baseSku]) {
      skipped++;
      continue;
    }
    // skip if all variant skus already exist
    if (p.variants.every((v) => skuExists.has(v.sku))) {
      progress.doneBaseSkus[p.baseSku] = { skipped: true };
      skipped++;
      saveProgress(progress);
      continue;
    }

    processed++;
    const catUuid = catBySlug[p.category];
    if (!catUuid) {
      console.warn("no category", p.category, p.baseSku);
      continue;
    }
    if (!sizeOptions[p.variants[0].size]) {
      console.warn("missing size option", p.variants[0].size, p.baseSku);
      continue;
    }

    console.log(`[${processed}] ${p.category} ${p.baseSku} ${p.name.slice(0, 60)} (${p.variants.length} vars)`);

    let imageUrls = [];
    try {
      const imgs = p.images.slice(0, 5);
      for (const src of imgs) {
        const file = await downloadAndConvert(src);
        imageUrls.push(await uploadImage(jar, file));
      }
    } catch (e) {
      console.warn("  images fail", e.message);
      imageUrls = [];
    }

    const desc =
      `${p.name}. Peça do catálogo Moissanite/Alinare (prata 925 / ródio). ` +
      `Referência ${p.baseSku}.`;

    const multi = p.variants.length > 1;
    let groupUuid = null;
    if (multi) {
      const vg = await req("/api/variantGroups", {
        method: "POST",
        jar,
        body: { attribute_codes: ["tamanho"], attribute_group_id: 1 }
      });
      if (!vg.res.ok || vg.json?.error) {
        console.warn("  vg fail", JSON.stringify(vg.json).slice(0, 200));
        continue;
      }
      groupUuid = vg.json.data.uuid;
    }

    const createdUuids = [];
    for (let i = 0; i < p.variants.length; i++) {
      const v = p.variants[i];
      if (skuExists.has(v.sku)) {
        console.log("  skip existing sku", v.sku);
        continue;
      }
      if (!sizeOptions[v.size]) {
        console.warn("  skip unknown size", v.size);
        continue;
      }
      const urlKey = slugify(`${p.name}-${v.size}-${v.sku}`);
      const body = {
        name: multi ? `${p.name} — ${v.size}` : p.name,
        sku: v.sku,
        url_key: urlKey,
        price: v.price.toFixed(2),
        weight: String(Math.max(0.01, Number(v.weightG) || 0.01)),
        qty: String(Math.max(0, v.qty)),
        status: 1,
        visibility: multi ? (i === 0 ? 1 : 0) : 1,
        manage_stock: 1,
        stock_availability: v.qty > 0 ? 1 : 0,
        group_id: 1,
        package_id: 1,
        attributes: [{ attribute_code: "tamanho", value: sizeOptions[v.size] }],
        images: imageUrls,
        short_description: `Tamanho ${v.size} · R$ ${v.price.toFixed(2).replace(".", ",")}`,
        meta_title: `${p.name} ${v.size}`.slice(0, 120),
        meta_description: desc.slice(0, 160),
        description: editorDesc(desc)
      };
      const createdProd = await req("/api/products", {
        method: "POST",
        jar,
        body
      });
      if (!createdProd.res.ok || createdProd.json?.error) {
        console.warn("  create fail", v.sku, JSON.stringify(createdProd.json).slice(0, 250));
        continue;
      }
      const uuid = createdProd.json.data.uuid;
      createdUuids.push(uuid);
      skuExists.add(v.sku);
      progress.doneSkus[v.sku] = uuid;
      created++;

      await req(`/api/categories/${catUuid}/products`, {
        method: "POST",
        jar,
        body: { product_id: uuid }
      });

      if (groupUuid) {
        const add = await req(`/api/variantGroups/${groupUuid}/items`, {
          method: "POST",
          jar,
          body: { product_id: uuid }
        });
        if (!add.res.ok || add.json?.error) {
          console.warn("  add variant fail", v.sku, JSON.stringify(add.json).slice(0, 200));
        }
      }
    }

    if (createdUuids.length) {
      progress.doneBaseSkus[p.baseSku] = {
        category: p.category,
        variants: createdUuids.length,
        groupUuid
      };
      saveProgress(progress);
    }
    await sleep(400);
  }

  console.log(JSON.stringify({ processed, created, skipped, limit: LIMIT }, null, 2));
}

main().catch((e) => {
  console.error(e);
  process.exit(1);
});
