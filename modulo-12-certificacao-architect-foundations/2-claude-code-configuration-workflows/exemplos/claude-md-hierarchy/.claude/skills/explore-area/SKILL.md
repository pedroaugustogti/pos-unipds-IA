---
name: explore-area
description: Discover how an unfamiliar area of the codebase works. Use for broad discovery before edits.
context: fork
agent: Explore
allowed-tools: Read, Grep, Glob
argument-hint: [area or question]
---
# Explore area

Question / area: $ARGUMENTS

- Map entrypoints, key modules, and data flow
- Prefer Grep/Glob before large Reads
- Return a short map: paths, responsibilities, risks
- Do not edit files in this pass
