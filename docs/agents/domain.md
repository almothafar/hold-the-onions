# Domain docs

How the engineering skills should use this repo's domain documentation when exploring the code.

## Before exploring, read

- **`GLOSSARY.md`** at the repo root: the terms the code, API and UI use, and the Spoonacular names they map to.
- **`docs/adr/`**: decision records touching the area you are about to work in. The directory does not exist until the first decision is recorded; if it is missing, carry on without flagging it.

This is a single-context repo: one glossary for `api/`, `gateway/` and `ui/` together.

## Use the glossary's vocabulary

When your output names a domain concept (an issue title, a test name, a refactor proposal, UI text), use the glossary's term and avoid the synonyms it lists. If the concept you need is missing, either you are inventing language the project doesn't use, or there is a real gap worth adding through `/domain-modeling`.

## Flag ADR conflicts

If your output contradicts an existing ADR, say so explicitly instead of silently overriding it:

> _Contradicts ADR-0002 (gateway owns authentication), but worth reopening because…_
