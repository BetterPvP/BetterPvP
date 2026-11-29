# Agent guidelines

Rules for AI agents (Claude Code, Codex, Junie and others) working in this repository.

## Branches

- Never put an agent or tool name such as `claude`, `codex` or `junie` in a branch name.
- Work that has a ticket on [plan.brauw.dev](https://plan.brauw.dev/betterpvp) uses the ticket's key: `feature/CLANS-123-short-description`.
- For work with no ticket, create one on plan.brauw.dev first and use its key. If the work is too small for a ticket, use `feature/short-description`.
- Branch off `network/preview` and open the pull request back into `network/preview`, unless the ticket says otherwise.

## Commits and pull requests

- Never attribute a commit to an AI. Leave out `Co-Authored-By` trailers that name an agent, such as `Co-Authored-By: Claude ...`.
- Never add "Generated with Claude Code" or a similar line to a commit message or pull request description.
- Commits use the git identity configured on the machine.
- When squash-merging, give the commit message explicitly so GitHub doesn't copy co-author trailers from the branch's commits.
- Start a commit message or pull request title with the ticket key when there is one, such as `CLANS-123 Short summary`, and follow `.github/pull_request_template.md`.
