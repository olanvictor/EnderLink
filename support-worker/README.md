# EnderLink Support — Alpha 7 (experimental, deployed R4)

The Android app must not embed GitHub or Cloudflare tokens. This Worker mediates a **private** GitHub issues repository. D1 stores a random ticket ID, SHA-256 of a random 256-bit ticket credential, issue number, creation time, and bounded pseudonymous rate counters. No automatic logs, IP addresses, accounts, or device identifiers are submitted as ticket content. Cloudflare and GitHub process requests; do not submit personal information or credentials. No payment required by the app; confirm free-tier limits and account eligibility before deploying.

## Deployment (owner action)
1. Create private repository `olanvictor/EnderLink-Support` with Issues enabled. Do not ever make it public. Review privacy, retention and moderation; restrict access.
2. Create a fine-grained GitHub token scoped only to that private repository with Issues read/write and Metadata read. Use expiration/rotation. Never put the token in a chat, code, or Android build.
3. In this directory, using Node and Wrangler: `npx wrangler login`, then `npx wrangler d1 create enderlink-support`. Copy wrangler.toml.example to wrangler.toml, set the returned D1 ID. Keep it untracked.
4. `npx wrangler d1 execute enderlink-support --remote --file schema.sql`.
5. `npx wrangler secret put GITHUB_TOKEN` and `npx wrangler secret put RATE_SECRET` (independent random secret, at least 32 bytes). Then `npx wrangler deploy`. Avoid logging request headers or bodies.
6. Check /health and perform end-to-end tests with synthetic tickets only; review Worker quotas, abuse, privacy and cleanup before public deployment. Health is liveness only, not readiness.
7. Set the reviewed official HTTPS Worker URL in Android build configuration; never allow arbitrary user-controlled backend destinations. Rebuild/test before enabling.
8. Reply in private GitHub issues with a comment starting exactly `Resposta:`. Only comments by STAFF_LOGIN with this prefix are returned. Other staff notes stay private. Close the issue to mark the ticket closed.

## Known limitations
- Pending creation is reserved before the GitHub request, so ambiguous failures cannot silently duplicate issues. A maintainer must reconcile an orphan reservation using the ticket ID in GitHub and D1; do not automatically retry creation with a different ID.
- Ticket access is by random secret; losing app data loses access. Closing is not deletion. See the draft [privacy notice](../PRIVACY.md) and owner runbook below. Owner approval and operational configuration are release blockers.
- Optional Android polling alerts every 6 hours, no external push or message previews. No attachments. Manual refresh also available; replies up to 100 from the first 500 comments. Rate limits: 3 new tickets per pseudonymous IP/day, 40 globally/day, 10 user replies/ticket/day, 90 requests per pseudonymous IP/hour. Shared NAT may share limits; these are basic defenses, not a complete anti-abuse system.
- R4 deployed at https://enderlink-support.playsl3vi.workers.dev; synthetic ticket creation and staff reply retrieval confirmed 2026-12-14 UTC. Android physical tests, live reply/close operations, scheduled cleanup, retention policy and privacy review remain pending. Do not publish the APK yet.
- `node --test support-worker/test/worker.test.mjs` from repository root runs mocked API checks.

## Owner privacy and maintenance runbook (before release)
- Confirm an eligible responsible account owner approves the privacy notice and can administer the service. Keep the repository private and the fine-grained token restricted. Do not include secrets in logs or screenshots.
- In Cloudflare, disable Worker request/observability logs unless needed for a short, controlled troubleshooting session; never log authorization headers, bodies, or ticket credentials. Verify the production D1 binding and disable public preview URLs or isolate preview credentials/database.
- Configure a Cron Trigger `0 3 * * *` (UTC daily) for the deployed Worker. It removes only expired rate-limit counters; no issue data is deleted by this trigger.
- Review weekly: close inactive tickets after 90 days (last activity), remove closed tickets after 30 days, and handle deletion requests from the authenticated ticket. Never ask for the secret. Check the issue's ticket ID against D1 before deleting. Delete the private issue in GitHub first using an authorized owner account, verify it is gone, then delete the corresponding D1 mapping with a precise ID and issue-number match. Never run an unfiltered DELETE. Provider backups may have separate retention.
- For pending rows (issue NULL), reconcile against existing private issues by the exact ticket ID. Do not retry an ambiguous issue creation until reconciled. Remove stale orphan rows only after confirming no matching issue exists.
- For any suspected disclosure, temporarily disable the Worker route, rotate the scoped token and inspect access. Do not make the private repository public. Re-enable only after verifying the incident is addressed.
- Confirm the real synthetic message, close, wrong-token and Android tests before publishing. Remove the synthetic test ticket after verification using the same deletion workflow.
