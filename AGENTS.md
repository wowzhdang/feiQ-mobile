# AGENTS.md

## context-mode routing

When context-mode MCP tools are available, use them to protect the context window.

- For broad shell/file exploration, prefer `ctx_batch_execute` with focused queries.
- For data parsing, counting, filtering, or summarizing, prefer `ctx_execute` or `ctx_execute_file` and print only the final answer.
- For follow-up lookup, prefer `ctx_search` instead of rereading large command output.
- For web or large text ingestion, prefer `ctx_fetch_and_index` then `ctx_search`.
- Keep raw shell/file output small unless the user explicitly asks to see it.

## Jarvis / GBrain routing

When `mcp__gbrain` tools are available, treat GBrain as the durable Jarvis
memory/search layer and Obsidian/Jarvis vault as the human-facing source.

- For non-trivial questions about the user, prior decisions, projects,
  daily reviews, content scripts, saved articles/videos, or Jarvis knowledge,
  search GBrain first with `query` or `search`, then answer from the retrieved
  evidence plus current local state.
- For simple self-contained tasks, do not force a GBrain lookup.
- When the user explicitly asks to remember/save something, or gives material
  to ingest/deconstruct for future reuse, write the distilled result with
  `put_page`; keep raw-source and distilled-card boundaries clear.
- If `mcp__gbrain` is not exposed in an older thread, verify the global MCP
  config and use the local `gbrain` CLI as a fallback, but prefer starting a
  fresh Codex thread so the MCP tools are available directly.
