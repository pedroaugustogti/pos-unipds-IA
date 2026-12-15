/**
 * Pix/Boleto ficam em requires_action enquanto o QR/boleto não é pago.
 * O core EverShop trata requires_action como falha → stripe_failed + volta ao cart.
 * Corrige para pending (vai ao sucesso; webhook finaliza).
 */
import fs from "node:fs";
import path from "node:path";
import { createRequire } from "node:module";

const require = createRequire(import.meta.url);
const evershopRoot = path.dirname(
  require.resolve("@evershop/evershop/package.json"),
);

const targets = [
  {
    rel: "dist/modules/stripe/services/returnOutcome.js",
    from: "if (status === 'processing') {\n        return 'pending';\n    }",
    to: "if (status === 'processing' || status === 'requires_action') {\n        return 'pending';\n    }",
    done: "status === 'processing' || status === 'requires_action'",
  },
  {
    rel: "src/modules/stripe/services/returnOutcome.ts",
    from: "if (status === 'processing') {\n    return 'pending';\n  }",
    to: "if (status === 'processing' || status === 'requires_action') {\n    return 'pending';\n  }",
    done: "status === 'processing' || status === 'requires_action'",
  },
];

let patched = 0;
for (const t of targets) {
  const file = path.join(evershopRoot, t.rel);
  if (!fs.existsSync(file)) {
    console.warn(`[stripe-return] skip missing ${t.rel}`);
    continue;
  }
  let src = fs.readFileSync(file, "utf8");
  if (src.includes(t.done)) {
    console.log(`[stripe-return] already OK ${t.rel}`);
    continue;
  }
  if (!src.includes(t.from)) {
    console.warn(`[stripe-return] pattern not found ${t.rel}`);
    continue;
  }
  fs.writeFileSync(file, src.replace(t.from, t.to));
  patched += 1;
  console.log(`[stripe-return] patched ${t.rel}`);
}
console.log(`[stripe-return] done (patched=${patched})`);
