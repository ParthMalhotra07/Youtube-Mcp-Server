# Vault note format

Each note in a PARA folder starts with YAML metadata.

```yaml
---
title: Engagement date fields
requirements: [FR-11, FR-12]
type: research
author: GitHub handle
date: YYYY-MM-DD
---
```

Use a descriptive filename and an opening heading. A title and a list of requirement IDs are required. Use an empty list for notes with no requirement mapping. Use `type`, `author`, and `date` on new notes. Existing notes with the required fields may stay in their original format.

Use `research`, `project`, `area`, `ai-session`, or `stage-review` to describe the note. For a research note, record the source, what it establishes, and how the finding affects the project. For an AI-session note, record the goal, what worked or failed, and the outcome. For a stage review, record what worked, what did not, and what the team will change.

Connect related notes with Obsidian wikilinks such as `[[projects/engagement-and-playlists]]`. Use ordinary Markdown links for sources, issues, PRs, and commit or test evidence. Record unfiled or unresolved items as pending.

Root navigation files and folder READMEs can use plain Markdown. Run `python3 scripts/validate_brain.py` from the repo root with PyYAML installed. With uv, run `uv run --with pyyaml python scripts/validate_brain.py`.
