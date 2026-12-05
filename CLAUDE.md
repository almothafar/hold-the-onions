# Hold the Onions — Claude Code

The rulebook for this repo is [`AGENTS.md`](AGENTS.md), imported below so it loads on every session. Nothing in it is Claude-specific. Copilot reads a short pointer at [`.github/copilot-instructions.md`](.github/copilot-instructions.md).

@AGENTS.md

## Agent skills

### Issue tracker

Issues live in this repo's GitHub Issues, handled through the `gh` CLI. See [`docs/agents/issue-tracker.md`](docs/agents/issue-tracker.md).

### Triage labels

The five default triage roles, used as-is. See [`docs/agents/triage-labels.md`](docs/agents/triage-labels.md).

### Domain docs

Single context: one root [`GLOSSARY.md`](GLOSSARY.md) and `docs/adr/` (created when the first decision is recorded). See [`docs/agents/domain.md`](docs/agents/domain.md).
