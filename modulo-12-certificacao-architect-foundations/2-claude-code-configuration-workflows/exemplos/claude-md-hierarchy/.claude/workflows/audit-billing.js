export const meta = {
  name: "audit-billing",
  description:
    "List billing/payment files and audit each for auth, PII logging, and refund HITL gaps",
}

const found = await agent(
  "List every .ts/.tsx/.js file under apps/billing/ and any **/payments*.ts in the repo. Return { files: string[] }.",
  {
    schema: {
      type: "object",
      required: ["files"],
      properties: {
        files: { type: "array", items: { type: "string" } },
      },
    },
  },
)

const audits = await pipeline(found.files, (file) =>
  agent(
    `Audit ${file} for: missing auth checks, PAN/CVV logging, refunds without HITL when amount > 100. Report gaps only.`,
    { label: file },
  ),
)

return audits.filter(Boolean)
