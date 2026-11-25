---
name: subagent-brief
description: >
  Build a non-overlapping Task prompt for any subagent spawn.
  Use before every Task/Agent call (billing-triage, web_search, synthesis, Explore)
  so each worker gets ROLE/OWNERSHIP/GOAL/IN/OUT/CASE FACTS/DONE WHEN/ANTI-OVERLAP.
allowed-tools: Agent(billing-triage), Agent(billing-explorer), Agent(code-reviewer)
argument-hint: [agent-role] [resource-id] [one-line goal]
---

# Subagent brief (anti-overlap)

Fill `$ARGUMENTS` as: `<agent-role> <resource-id> <goal>`  
Example: `billing-triage ORD-88421 refund eligibility read-only`

Then **spawn exactly one** `Task`/`Agent` whose `prompt` is the block below
(replace placeholders; drop unused CASE FACTS lines). Do **not** invent IDs.

```text
ROLE: {{agent-role}}
OWNERSHIP: você é o ÚNICO agent neste run responsável por {{resource-id}}.
DO NOT spawn other agents. DO NOT re-do the same {{resource-id}}.

GOAL (1 outcome):
  {{goal}}

IN SCOPE:
  - only tools/actions for this ROLE
  - report fields required by DONE WHEN

OUT OF SCOPE (other agents / lead own these — do not touch):
  - work belonging to a different ROLE
  - process_refund / payment mutation (unless ROLE explicitly owns it)
  - asking the user clarifying questions (escalate to lead)
  - re-checking CASE FACTS already listed below

CASE FACTS (authoritative — do not invent):
  {{case_facts_bullets}}

DONE WHEN:
  ≤10 lines back to lead with the fields this ROLE must return
  + next_owner=lead

ANTI-OVERLAP:
  If work looks like another ROLE, STOP and return
  "out_of_scope → escalate_to_lead" — do not broaden brief.
```

## Rules for the lead

1. One resource → one Task (no parallel Tasks with the same ROLE + same id)
2. Parallel only when roles/resources are **independent**
3. Paste CASE FACTS into the prompt — subagent does not inherit lead chat
4. Prefer named agent file (e.g. `billing-triage`) in `description` / agent pick
