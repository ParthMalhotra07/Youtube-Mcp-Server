---
name: brain-ingest
description: Capture a project document, API reference, or discussion as a sourced note in the YouTube MCP Second Brain.
---

# Ingest Second Brain material

Input is a project source and any known requirement IDs. Output is a distilled vault note and a run log entry.

1. Read [the vault schema](../../brain/schema.md) and find related notes from [the index](../../brain/index.md). Update a related note when the new source adds to the same finding.
2. Record what the source establishes and what it changes for the project. Cite the source and add known requirement IDs and links to any relevant notes, issues, or PRs. Preserve uncertainty explicitly if a claim still needs checking.
3. File verified reusable findings in `brain/resources/`, active work and AI sessions in `brain/projects/`, and unresolved material in `brain/inbox/`. Exclude secrets and personal account data.
4. Record the run in `brain/log.md`, validate the notes and links, and include the changes in a reviewed PR.

Use the [distilled maintenance note](../../brain/areas/knowledge-base-maintenance.md) for the intake and evidence rules.
