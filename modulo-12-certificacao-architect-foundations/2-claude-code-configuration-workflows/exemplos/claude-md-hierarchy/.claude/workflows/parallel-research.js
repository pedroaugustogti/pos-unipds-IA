export const meta = {
  name: "parallel-research",
  description:
    "Spawn parallel research passes (web angles + synthesis notes) for a topic in args.topic",
}

const topic = (typeof args === "object" && args && args.topic) || "Acme billing reliability"

const [web, docs, risks] = await parallel([
  agent(`Web-oriented research angles on: ${topic}. Return 5 bullet findings with source placeholders.`, {
    label: "web",
  }),
  agent(`Internal-docs oriented questions to ask about: ${topic}. Return a checklist.`, {
    label: "docs",
  }),
  agent(`Risk and compliance angles for: ${topic} (PII, refunds, HITL). Return gaps only.`, {
    label: "risks",
  }),
])

return {
  topic,
  web,
  docs,
  risks,
}
