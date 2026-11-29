# Changelog

## Unreleased

- Use an explicitly supplied topic to constrain recommendation discovery while account signals personalise ranking within that topic.
- Added a one-hour public candidate metadata cache, bounded recommendation topics, and authenticated MCP end-to-end recommendation coverage.
- Added a recommendations skill, architecture decision, traceability draft, and Second Brain evidence notes.
- Added OAuth-backed engagement reporting over MCP with channel, category, duration, publication, playlist-addition, and coverage summaries.
- Added duration- and language-constrained playlist previews, browser approval tied to the exact revision, and recovery after partial YouTube writes.
- Added the playlist proposal resource, the video-to-playlist and local-check skills, and a Second Brain starter vault.
- Added repository CI for build, tests, lint, secret scanning, and vault and skill validation. A separate weekly live smoke workflow reads public YouTube metadata within a one-unit budget.
- Added Similar Channels discovery from channel IDs, handles and canonical URLs.
- Added read-only MCP capabilities and quota resources and one local quota ledger for discovery and OAuth workflows.
- Reserved quota for bounded discovery retries, kept bearer authentication on asynchronous MCP responses, and tested the full approval workflow with fixtures.
- Integrated the latest discovery scoring and the team's Second Brain notes. Added the system design, traceability index, and submission walkthrough.
