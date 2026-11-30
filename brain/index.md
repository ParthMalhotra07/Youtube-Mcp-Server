# YouTube MCP Second Brain

Open `brain/` as an Obsidian vault and start here. Use the same folders in a Markdown editor or GitHub.

| Folder | Use |
| --- | --- |
| [Inbox](inbox/) | New material that still needs review or a permanent home. |
| [Projects](projects/) | Active feature work, stage reviews, and significant AI sessions. |
| [Areas](areas/) | Ongoing team responsibilities and operating practices. |
| [Resources](resources/) | Reusable findings and references that support the project. |
| [Archive](archive/) | Inactive material kept for history and existing references. |

## Start here

- [[projects/personalised-recommendations|Personalised recommendations]] links FR-07–09 to implementation, tests, and current evidence gaps. The note is an AI-assisted draft awaiting the feature owner's review.
- [[projects/ai-session-personalised-recommendations|Recommendations AI session]] records the implementation and verification work.
- [[resources/personalised-recommendations-profile|Recommendation profile signals]] distills the metadata and cache policy.
- [[projects/engagement-and-playlists|Engagement analysis and playlist creation]] links FR-10–18 to research, implementation and test evidence.
- [[projects/similar-channels-resources-quota|Similar channels, MCP resources, and unified quota]] links assignment FR-2, SRS FR-01/FR-02, and NFR-03/TQ-6 to implementation and verification.
- [[areas/knowledge-base-maintenance|Knowledge base maintenance]] explains note intake, refinement and evidence-based queries.
- [[resources/local-verification-and-ci|Local verification and CI]] describes the offline checks and the separate live smoke run.
- [[schema|Note format]] and [[log|Run log]] record the vault conventions and completed runs.

## Similar video discovery

- [[projects/similar-video-discovery/feature-overview|Feature overview]] links FR-01 to FR-05 to issues #1 to #5, PR #7, research, implementation and test evidence. Owner: `PARTH-SUTARIA`.
- Stages:
  1. **Requirements:** [[projects/similar-video-discovery/stage-1-requirements|Requirements]] · review: [[projects/similar-video-discovery/stage-1-review|Stage 1 review]]
  2. **Design:** [[projects/similar-video-discovery/stage-2-design|Design]] · review: [[projects/similar-video-discovery/stage-2-review|Stage 2 review]]
  3. **Testing and CI:** [[projects/similar-video-discovery/stage-3-build-and-tests|Build and tests]] · [[projects/similar-video-discovery/stage-3-defect-log|Defect log]] · [[resources/similar-video-local-verification|Local check and CI]] · review: [[projects/similar-video-discovery/stage-3-review|Stage 3 review]]
  4. **Review:** [[projects/similar-video-discovery/stage-4-requirement-walkthrough|Requirement walkthrough]] · review: [[projects/similar-video-discovery/stage-4-review|Stage 4 review]]
- Research: [[resources/youtube-videos-list|videos.list]] · [[resources/youtube-search-list|search.list]] · [[resources/youtube-quota-costs|Quota costs]] · [[resources/youtube-api-error-reasons|Error reasons]] · [[resources/youtube-api-key-handling|API key handling]] · [[resources/tf-idf-and-cosine-similarity|TF-IDF and cosine]] · [[resources/mcp-tools-in-spring-boot|MCP tools in Spring Boot]] · [[resources/mcp-endpoint-security|Endpoint security]] · [[resources/similar-video-output-for-playlists|Output for the playlist skill]] · [[resources/caching-and-retry-for-youtube-calls|Caching and retry]] · [[resources/untrusted-video-metadata|Untrusted metadata]]
- AI sessions: [[projects/similar-video-discovery/ai-session-build|Building the feature]] · [[projects/similar-video-discovery/ai-session-integration|Integrating with the team]] · [[projects/similar-video-discovery/ai-session-spec-gaps|Closing the spec gaps]]
- Practice: [[areas/similar-video-quality-and-security|Quality and security practice]]

## Submission

- [[projects/submission-stage-review|Integrated stage review]] links the requirements, design, testing and live review evidence.
- [[projects/ai-session-submission-integration|Integration AI session]] records the branch conflicts, fixes and evaluation work.
