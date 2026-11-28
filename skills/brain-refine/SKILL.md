---
name: brain-refine
description: Organize existing YouTube MCP Second Brain notes, consolidate overlapping findings, and repair Obsidian links.
---

# Refine the Second Brain

Input is a set of existing vault notes or folders. Output is an organized set of notes with valid links and a run log entry.

1. Use [the vault index](../../brain/index.md) to choose a PARA folder for each note's current purpose.
2. Consolidate overlapping findings into the best existing note. Preserve distinct sources, requirement IDs, and useful historical evidence. Keep inactive material under `brain/archive/` when it remains useful for traceability.
3. After moving or renaming a note, update its incoming wikilinks and relevant links in the index. Verify links and metadata with [the validator](../../scripts/validate_brain.py).
4. Update `brain/log.md` with the notes moved or consolidated and any unresolved gaps. Include the changes in a reviewed PR.

Use the [distilled maintenance note](../../brain/areas/knowledge-base-maintenance.md) when deciding what evidence to retain.
