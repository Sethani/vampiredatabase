# Investigating bugs (#45)

Start with the GitHub issue, comments, current branch/SHA and reproduction steps. Prefer backend/service or PostgreSQL integration tests when they reproduce the defect adequately. Browser tests complement those layers for login, navigation, rendering and interactions. Production is never a reproduction target. For a bug requiring existing production data or a particular real user's grants, use the separate [private snapshot workflow](snapshot-testing.md); keep production-derived data out of this synthetic suite and CI.

## Prerequisites and permissions

Use Node 24+, Java 25, Maven, and a local Docker Engine with Compose supporting `!override` and `!reset` (Compose 2.24.4+). Install with `npm ci`, then `npx playwright install chromium` (Linux CI: `npx playwright install --with-deps chromium`). Docker pulls, Maven/npm downloads and browser installation need network access.

Local Codex sandbox restrictions can block Docker Desktop's named pipe, browser child processes or temporary-file creation. Request narrowly scoped approval for `node scripts/browser-env.mjs`, Maven, npm installation or Playwright execution outside the sandbox when needed. Explain the exact operation. Do not disable sandboxing globally, change Docker security, expose Docker TCP or use privileged containers. Reusable approvals remain subject to client policy. A sandbox denial does not prove Docker is stopped.

Generated accounts, keys and state live under ignored `.browser-testing/`. On Unix they are owner-readable; on Windows they inherit the checkout ACL: use a private user-owned checkout. Never print account passwords or key contents into conversations, Issues or logs. Production secrets, data and network configuration are not needed.

Every time you share a preview URL, clearly include the absolute path to that preview's
`.browser-testing/accounts.json` and the role to use. Do not rely on an earlier message or a
relative path, and never paste passwords into chat. Leave one usable preview after testing;
clean up disposable test projects without deleting preserved data or recovery volumes.

## Complete suite

```text
npm ci
npx playwright install chromium
npm run browser:test
```

The runner creates a random `vampire-browser-*` project with a dynamically allocated IPv4-loopback web port, synthetic seed counts 40/14/16, generated role accounts and signing keys, and an isolated badge volume. It uses an empty env file instead of the real `.env`, removes application/Compose selector overrides, and has no database host port or tunnel service. The browser fixture blocks requests outside the allocated origin. After success or failure it removes only its project and generated secrets. Existing Dev, shared Test and unrelated containers are untouched.

The complete suite refuses to replace an active interactive environment. Stop that environment explicitly first, or run tests against it without resetting. An interrupted or killed process can leave resources behind: use `browser:status`, then `browser:down`. Images/build caches remain reusable; no global pruning occurs.

## Interactive investigation across sessions

```text
npm run browser:up
npm run browser:status
npm run browser:logs
npm run browser:inspect -- reader
npx playwright test --headed
npm run browser:down
```

`up` prints the loopback URL and private account-file path, not passwords. Re-running `up`, or opening a fresh Codex session in the same checkout, reuses the saved project and credentials. Read the selected disposable account locally from `.browser-testing/accounts.json` when authenticating; never attach that file. `down` discards only this synthetic database and badge volume. Startup/build failures retain interactive state for inspection; run `up` again after fixing startup.

`npx playwright test` uses that saved URL without recreating the environment. Add `--grep "issue 123"` for a regression, or `--debug` / `--headed` for inspection. Never supply a production base URL. Tests log in through the UI per context: the app stores JWT access tokens in sessionStorage, which saved Playwright storageState alone does not capture.

Accounts cover Reader, Writer, a separate Creator, Keeper, Developer, Admin and Owner with distinct data-security grants; see `browser/roles.json`. Tests discover UUIDs through application responses and navigate real pages. They do not depend on seed UUIDs. Use independent fixtures or uniquely named records for new regressions; interactive environments retain earlier test records.

## Diagnostics and regression tests

Application logs: `npm run browser:logs` (last 200 lines, owned project only). Inspect locally and review/redact before sharing. SQL diagnostics stay disabled. `npm run browser:inspect -- reader` opens Chromium logged into a synthetic role and streams console errors, uncaught exceptions, failed requests and HTTP errors to the terminal and private `.browser-results/interactive.jsonl`. Passwords, long token-like strings and URL queries are redacted; review before sharing any diagnostic. Close the browser or press Ctrl+C to leave the environment running. Add `--check` for a headless inspector startup/login check. Browser tests also write local `.browser-results/**/diagnostics.json`: error categories, paths and HTTP statuses, without headers, request bodies, tokens, query strings or console message text.

Traces, screenshots, videos, HAR and saved authentication state are disabled by default because they may capture credentials or cookies. The custom reporter also redacts generated passwords, token-like strings and URL queries from terminal output and textual failure artifacts: Playwright failure snapshots can otherwise contain input values. Do not bypass this reporter or enable richer capture in CI. CI publishes no browser artifacts. Keep tests free of assertions that print credentials or tokens. Local failure context and test output must still be reviewed before sharing.

Put browser regressions in `browser/issue-<number>.spec.js`, importing `test`, `expect`, `login` and `api` from `./fixtures.js`. Name the test `issue <number>: <expected behavior>`. Use the fixture browser session for API setup/assertions, semantic selectors or stable element IDs for UI actions, and a new context per scenario. Do not weaken authorization assertions to make a fix pass.

## Fresh Codex session workflow

1. Read AGENTS.md and this guide. Read the issue and comments through GitHub; do not ask reporters for details already present. Identify the application username reported in the form, separately from the GitHub author. For a profile-specific reproduction, use that preserved user's profile in the private snapshot workflow; do not substitute a broader administrator account.
2. Inspect branch, clean/dirty state and relevant code. Work through dev-ben; preserve existing edits and Jen's work.
3. Determine affected permission/data-security combinations and build a minimal synthetic example. Clarify only material ambiguities that evidence cannot resolve.
4. Choose the lowest adequate test layer. Run relevant baseline tests. For UI behavior use the isolated environment and record revision, role, steps and diagnostics.
5. Demonstrate the regression, implement a focused fix and verify it. Run `mvn -B -ntp -DskipITs=false verify` and applicable browser tests. Document unavailable checks honestly.
6. Clean up the owned project; inspect Git diff for generated code, secrets and unrelated changes.
7. Open an issue-referencing PR through the established development/integration route with reproduction and verification evidence. Human review and separately approved testing-to-production release remain required. Do not close an issue until acceptance criteria are met.

## Cloud and remote limitations

Local daemon access does not establish access from cloud tasks. Qualify Java 25, Docker/Testcontainers, Node, Chromium and loopback reachability in the actual remote environment. Reuse this synthetic workflow first. Never connect to production to work around a missing runtime. A shared private Test server, Tailscale identity and runtime credential provisioning are optional follow-ups requiring separate access review.

## Remaining roadmap

The offsite backup/restore workflow (#41), personal database accounts/auditing (#42), synthetic browser workflow (#45), PostgreSQL 18 and generator upgrades (#28/#32) are implemented. The private snapshot workflow (#44) adds production-data/user-specific reproduction without connecting the test app to production. Defer #43 replication until recovery needs justify its operational complexity. Retiring the retained PostgreSQL 17 recovery volume and demoting the legacy application bootstrap login remain separate owner-reviewed operations.
