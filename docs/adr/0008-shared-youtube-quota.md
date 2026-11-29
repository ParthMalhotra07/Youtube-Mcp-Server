# ADR 0008 · Share a quota estimate across YouTube workflows

**Status** Accepted in the integration candidate, pending team review.

The API key and OAuth client use one Google Cloud project. Separate local counters could each admit work against the same project quota. Assign one local ledger to both provider paths. Reserve the bounded workflow before YouTube requests, account for actual attempts against the hold, and release unused units on completion. Discovery reservations include two possible retries per endpoint. Only charged requests persist in the ledger. A cache hit makes zero provider requests.

The ledger retains the existing conservative 100-unit local estimate for each search attempt. Google documents separate Search and general request quotas. The quota resource reports the local estimate, while Google Cloud Console remains authoritative for the team's exact limits and traffic from other processes. The estimates share one pool by design, so they can reject calls Google Cloud could otherwise accommodate.

See the [quota and OAuth research](../../brain/resources/youtube-oauth-and-quota.md), [current Google quota documentation](https://developers.google.com/youtube/data/determine_quota_cost), and [unified quota tests](../../src/test/java/com/YoutubeMcp/YoutubeMcp/UnifiedQuotaAccountingTest.java).
