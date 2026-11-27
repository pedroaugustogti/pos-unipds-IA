// Agent SDK com guardrails: allowlist, hook PreToolUse e canUseTool.
// Confirme nomes de opcoes na doc atual (TS e Python diferem).
import { query } from "@anthropic-ai/claude-agent-sdk";

const BLOCKED = [/rm\s+-rf/, /curl\s/, /\.env/, /git\s+push/];

async function main() {
  for await (const msg of query({
    prompt: "Corrija os testes falhando em src/payments e abra o diff para revisao humana.",
    options: {
      permissionMode: "acceptEdits",
      allowedTools: ["Read", "Edit", "Grep", "Glob", "Bash(npm run test:*)"],
      disallowedTools: ["WebFetch"],
      maxTurns: 15,
      settingSources: ["project"],

      // Decisao programatica por chamada (ex.: consultar sistema de tickets/policy engine)
      canUseTool: async (toolName, input) => {
        if (toolName === "Bash" && BLOCKED.some((r) => r.test(String((input as any).command ?? "")))) {
          return { behavior: "deny", message: "Comando bloqueado pela politica de seguranca." };
        }
        return { behavior: "allow", updatedInput: input };
      },

      hooks: {
        PreToolUse: [
          {
            matcher: "Bash",
            hooks: [
              async (input: any) =>
                BLOCKED.some((r) => r.test(String(input.tool_input?.command ?? "")))
                  ? {
                      hookSpecificOutput: {
                        hookEventName: "PreToolUse",
                        permissionDecision: "deny",
                        permissionDecisionReason: "Politica: comando proibido",
                      },
                    }
                  : {},
            ],
          },
        ],
        PostToolUse: [
          {
            hooks: [
              async (input: any) => {
                console.error(JSON.stringify({ audit: input.tool_name, t: Date.now() }));
                return {};
              },
            ],
          },
        ],
      },
    },
  })) {
    if (msg.type === "result") console.log(msg.result);
  }
}

main().catch((e) => { console.error(e); process.exit(1); });
