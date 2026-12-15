/**
 * Liga Pix + Boleto na Payment Method Configuration default da conta Stripe (test/live).
 * Requer STRIPE_SECRET_KEY no .env. Conta BR + BRL.
 */
import { readFileSync } from "fs";
import Stripe from "stripe";

function loadEnv() {
  const map = {};
  for (const line of readFileSync(".env", "utf8").split(/\r?\n/)) {
    const t = line.trim();
    if (!t || t.startsWith("#")) continue;
    const i = t.indexOf("=");
    if (i <= 0) continue;
    let v = t.slice(i + 1).trim();
    if (
      (v.startsWith('"') && v.endsWith('"')) ||
      (v.startsWith("'") && v.endsWith("'"))
    )
      v = v.slice(1, -1);
    map[t.slice(0, i).trim()] = v;
  }
  return map;
}

const env = loadEnv();
if (!env.STRIPE_SECRET_KEY) {
  console.error("STRIPE_SECRET_KEY ausente no .env");
  process.exit(1);
}

const stripe = new Stripe(env.STRIPE_SECRET_KEY);
const account = await stripe.accounts.retrieve();
console.log(`Conta ${account.id} (${account.country}/${account.default_currency})`);

const configs = await stripe.paymentMethodConfigurations.list({ limit: 10 });
const cfg = configs.data.find((c) => c.is_default) || configs.data[0];
if (!cfg) {
  console.error("Nenhuma payment method configuration encontrada");
  process.exit(1);
}

const updated = await stripe.paymentMethodConfigurations.update(cfg.id, {
  boleto: { display_preference: { preference: "on" } },
  pix: { display_preference: { preference: "on" } },
  card: { display_preference: { preference: "on" } },
});

console.log(
  JSON.stringify(
    {
      id: updated.id,
      card: updated.card?.display_preference?.value,
      pix: updated.pix?.display_preference?.value,
      boleto: updated.boleto?.display_preference?.value,
      available: {
        card: updated.card?.available,
        pix: updated.pix?.available,
        boleto: updated.boleto?.available,
      },
    },
    null,
    2,
  ),
);

const pi = await stripe.paymentIntents.create({
  amount: 1000,
  currency: "brl",
  automatic_payment_methods: { enabled: true },
  capture_method: "automatic_async",
  metadata: { probe: "configure-stripe-br-methods" },
});
console.log("Probe payment_method_types:", pi.payment_method_types.join(", "));
await stripe.paymentIntents.cancel(pi.id);
console.log("OK Pix + Boleto habilitados (use STRIPE_PAYMENT_MODE=capture)");
