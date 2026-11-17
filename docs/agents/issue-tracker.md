# Issue tracker: GitHub

Issues and specs for this repo live as GitHub issues. Use the `gh` CLI for every operation; it infers the repo from `git remote -v` when run inside a clone.

## Conventions

- **Create**: `gh issue create --title "..." --label "..." --body-file <file>`. Write multi-line bodies to a file or a heredoc. Every issue gets a type label, at least one `area:` label and a `priority:` label (see `triage-labels.md`).
- **Read**: `gh issue view <number> --json number,title,body,labels,comments`.
- **List**: `gh issue list --state open --label "area: api" --json number,title,labels`.
- **Sub-issue of a parent**: `gh issue create --parent <parent> ...`, or `gh issue edit <parent> --add-sub-issue <child>` afterwards. Multi-PR work is one parent issue holding the spec plus one sub-issue per independently mergeable slice.
- **Comment**: `gh issue comment <number> --body "..."`.
- **Labels**: `gh issue edit <number> --add-label "..."` / `--remove-label "..."`.
- **Close**: `gh issue close <number> --comment "..."`. PRs close their issue through `Closes #N` in the body instead.
- **Blocking**: GitHub's native issue dependencies. `gh api --method POST repos/<owner>/<repo>/issues/<child>/dependencies/blocked_by -F issue_id=<blocker-db-id>`, where the database id comes from `gh api repos/<owner>/<repo>/issues/<n> --jq .id` (not the `#number`). Fall back to a `Blocked by: #<n>` line at the top of the body.

Issue and PR numbers share one sequence, so a bare `#12` can be either: try `gh pr view 12`, then `gh issue view 12`.

## Pull requests as a triage surface

**PRs as a request surface: no.** _(Set to `yes` if external PRs should be triaged like feature requests.)_

## When a skill says "publish to the issue tracker"

Create a GitHub issue.

## When a skill says "fetch the relevant ticket"

Read it as in **Read** above.
