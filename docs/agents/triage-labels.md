# Triage labels

The skills speak in terms of five triage roles. This maps them to the label strings in this repo's tracker.

| Role in mattpocock/skills | Label in our tracker | Meaning |
| --- | --- | --- |
| `needs-triage` | `needs-triage` | Maintainer needs to evaluate this issue |
| `needs-info` | `needs-info` | Waiting on the reporter for more information |
| `ready-for-agent` | `ready-for-agent` | Fully specified, ready for an AFK agent |
| `ready-for-human` | `ready-for-human` | Requires human implementation |
| `wontfix` | `wontfix` | Will not be actioned |

When a skill mentions a role (e.g. "apply the AFK-ready triage label"), use the label from the second column.

## The other label groups

Triage labels sit alongside three groups every issue carries:

- **Type**: `bug`, `enhancement`, `refactor`, `security`, `testing`, `performance`, `documentation`, `dependencies`, and `tracking` for umbrella issues.
- **Area**: `area: api`, `area: gateway`, `area: ui`, `area: infra` (Docker, compose, runtime config), `area: ci` (Actions, Dependabot, Pages). Use more than one when a change spans them.
- **Priority**: `priority: critical`, `priority: high`, `priority: medium`, `priority: low`.

Dependabot labels its own PRs `dependencies` plus the matching `area:`.
