/**
 * Alinha createPaymentIntent com Payment Element (card+pix+boleto) e currency lowercase.
 */
import fs from "node:fs";
import path from "node:path";
import { createRequire } from "node:module";

const require = createRequire(import.meta.url);
const evershopRoot = path.dirname(require.resolve("@evershop/evershop/package.json"));

const targets = [
  "dist/modules/stripe/api/createPaymentIntent/createPaymentIntent.js",
  "src/modules/stripe/api/createPaymentIntent/createPaymentIntent.ts",
];

const fromJs = `const paymentIntent = await stripe.paymentIntents.create({
            amount: toStripeMinorUnit(order.grand_total, order.currency),
            currency: order.currency,
            metadata: {
                order_id: order.uuid
            },
            automatic_payment_methods: {
                enabled: true
            },
            capture_method: stripePaymentMode === 'capture' ? 'automatic_async' : 'manual'
        });`;

const toJs = `const paymentIntent = await stripe.paymentIntents.create({
            amount: toStripeMinorUnit(order.grand_total, order.currency),
            currency: String(order.currency || 'brl').toLowerCase(),
            metadata: {
                order_id: order.uuid
            },
            payment_method_types: stripePaymentMode === 'capture'
                ? ['card', 'pix', 'boleto']
                : ['card'],
            capture_method: stripePaymentMode === 'capture' ? 'automatic_async' : 'manual'
        });`;

const fromTs = `const paymentIntent = await stripe.paymentIntents.create({
      amount: toStripeMinorUnit(order.grand_total, order.currency),
      currency: order.currency,
      metadata: {
        order_id: order.uuid
      },
      automatic_payment_methods: {
        enabled: true
      },
      capture_method:
        stripePaymentMode === 'capture' ? 'automatic_async' : 'manual'
    });`;

const toTs = `const paymentIntent = await stripe.paymentIntents.create({
      amount: toStripeMinorUnit(order.grand_total, order.currency),
      currency: String(order.currency || 'brl').toLowerCase(),
      metadata: {
        order_id: order.uuid
      },
      payment_method_types:
        stripePaymentMode === 'capture'
          ? ['card', 'pix', 'boleto']
          : ['card'],
      capture_method:
        stripePaymentMode === 'capture' ? 'automatic_async' : 'manual'
    });`;

let patched = 0;
for (const rel of targets) {
  const file = path.join(evershopRoot, rel);
  if (!fs.existsSync(file)) {
    console.warn(`[stripe-pi] skip missing ${rel}`);
    continue;
  }
  let src = fs.readFileSync(file, "utf8");
  if (src.includes("payment_method_types:") || src.includes("payment_method_types :")) {
    console.log(`[stripe-pi] already OK ${rel}`);
    continue;
  }
  const isTs = rel.endsWith(".ts");
  const from = isTs ? fromTs : fromJs;
  const to = isTs ? toTs : toJs;
  if (!src.includes(from)) {
    console.warn(`[stripe-pi] pattern not found ${rel}`);
    continue;
  }
  fs.writeFileSync(file, src.replace(from, to));
  patched += 1;
  console.log(`[stripe-pi] patched ${rel}`);
}
console.log(`[stripe-pi] done (patched=${patched})`);
