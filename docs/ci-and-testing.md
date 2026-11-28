# CI and local verification

## Branch workflow

Use `feature/*` for product changes and `docs/*` for documentation, skills, and Second Brain work. Link PRs to their issue and SRS requirement IDs, get a teammate's review, and merge to `main` with green checks. When a feature depends on work in another PR, record the dependency and retarget the dependent PR after the base merges.

## Repository CI

[Repository CI](../.github/workflows/ci.yml) runs on pull requests and pushes to `main`, `feature/*`, and `docs/*`. It uses Java 21, scans Git history with Gitleaks, lints Java with Checkstyle, validates every project skill and the Second Brain, and runs Maven `verify` using mocks and fixtures. Surefire XML files are attached to the run. The Java checks allow the existing formatting conventions while checking package declarations, top-level types, type filenames, and empty statements.

## Live smoke check

The [separate live workflow](../.github/workflows/youtube-live-smoke.yml) makes at most one official YouTube API request per run. It reads public category metadata and has a fixed budget of one quota unit. It starts on a weekly schedule after the workflow reaches the default branch. It also supports a manual run. The repository maintainer sets `YOUTUBE_API_KEY` as an Actions secret for the team's Google Cloud project. A run without a key reports a skip. The live smoke is distinct from the OAuth and playlist-write demo.

## Local validation

Run `bash scripts/local-check.sh` to package, test, start the server on loopback, and read the health endpoint. The four results and log directory are printed. For the vault and skills, install PyYAML or use:

```sh
uv run --with pyyaml python scripts/validate_brain.py
uv run --with pyyaml python scripts/validate_skills.py
```

Record stage evidence and significant regressions in the relevant feature documentation and [Second Brain run log](../brain/log.md).
