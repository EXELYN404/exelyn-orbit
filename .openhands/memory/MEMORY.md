# EXELYN project memory

## Fixed viewport app shell (2026-12-08)
- Body is locked with inline `height:100dvh; overflow:hidden` in `src/root.tsx`; Tailwind utilities on `<body>` do not apply because app CSS is scoped under `[data-agent-server-ui]`.
- Home is a fixed two-row shell: middle `flex-1 overflow-y-auto` (title/mode/rail), bottom `shrink-0` footer with actions/status `order-1` and `CustomChatInput` `order-2` so the input is bottom-most.
- Landing and auth roots use `h-dvh overflow-y-auto` for their own internal scroll. Conversation route already scrolled only the message list; header `chat-pane-header` and composer are shrink-0.
- Commits `4aed4f4`, `68d3be0`, `2453586`; verified at 360x800 and 1440x900 (body hidden, home fills viewport, landing scrolls internally).

## Fast Telegram chat + mobile shell (2026-12-08)
- Telegram webhook on Vercel now has a direct fast path: `cloudflare-worker/telegram.js` `chatCompletion()` calls the Coarena proxy (`LLM_PROXY_BASE_URL`, `LLM_PROXY_KEY`, `LLM_MODEL`) for plain chat; `wantsAgent()` keeps coding/tool requests on the sandbox agent. `/agent` and `/chat` override. `api/telegram/webhook.ts` merges those LLM env vars into the bridge env.
- Canvas Vercel env `prj_qTQ8ghxRbylFYBhXpYoXRAckOMsS`: `LLM_PROXY_KEY`, `LLM_PROXY_BASE_URL=https://exelyn-coarena-proxy.vercel.app/api/v1`, `LLM_MODEL=openai/exelyn-v2`, `TELEGRAM_CHAT_TIMEOUT_MS=12000`, `TELEGRAM_TURN_TIMEOUT_MS=45000`. Live bot `ExelynAiBot` webhook is `https://exelyn-ai-cloud.vercel.app/api/telegram/webhook?setup=A6NFBBcoegRIpMzngrEuv3pe` with no last error.
- Mobile shell: the authenticated shell no longer scrolls (the public landing page still does); home rail hidden below `md`; mobile drawer opaque; app shell renders while config loads; i18n/MARS startup waits capped. `app-shell-safe-area`, `app-shell-titlebar-inset`, `mobile-sidebar-drawer-safe-area` are now real `@utility` classes in `src/tailwind.css` (they were previously undefined).
- Android 12 splash is a dark seamless background with a transparent icon (`android/res/values-v31/styles.xml`); APK rebuilt at 41,591 bytes.

- Agent backend lives in `lib/engine/`: `ToolLoopAgent` (`open-agent.ts`), tool set (`tools.ts`), DB-backed workspace + Vercel Sandbox adapter (`sandbox.ts`), prompt (`system-prompt.ts`), turn runner (`run.ts`). `app/api/chat/[project_id]/act/route.ts` calls `runEngineAgent` and keeps the old `status` / `tool_use` / `tool_result` / `chat` / `error` event contract, so the chat UI is untouched.
- Built-in model: `Exelyn-auto/free` → Kilo free router `https://api.kilo.ai/api/openrouter`, upstream model `kilo-auto/free`, key `KILO_API_KEY` (fallback `EXELYN_FREE_API_KEY`). `isExelynFreeModelId()` also accepts legacy ids (`exelyn-auto-free`, `openrouter/auto-free`, `auto`). `lib/engine/models.ts` never sends a built-in id to a BYOK upstream.
- `lib/sandbox/vercel.ts` is the only sandbox runtime. The VM working dir is `/vercel/sandbox`; `getVm()` creates it with `vm.fs.mkdir(..., { recursive: true })` because a fresh microVM does not ship it. `@vercel/sandbox` `writeFiles` defaults to `/vercel/sandbox` when paths are relative.
- Settings BYOK: `components/settings/LlmSettings.tsx` writes `{ provider, model, baseUrl, apiKey }`; a saved non-`exelyn` key wins over the free id in `run.ts` ("Own API key" mode), and clearing the key returns to built-in.
- `npm run test:unit` enumerates test files explicitly in `package.json`; add new `tests/*.test.ts` there or CI will skip them.
- `npx prisma validate` fails with `P1012 Environment variable not found: DIRECT_URL` unless dummy `DATABASE_URL`/`DIRECT_URL` are set; the schema itself is valid.
- HF Space artifacts (`hf-sandbox-server/`, `hf-llm-space/`, `lib/sandbox/hf.ts`, `lib/llm/providers/hf-space.ts`, HF deploy scripts) were deleted in the open-agents migration.
- Live Browser preview: `browser-store.liveUrl` + `open_preview` Canvas command (`src/services/canvas-ui.ts`, `src/api/preview-service.ts`); `BrowserPanel` renders an iframe and falls back to the screenshot. The HF Space backend (`preview_tunnel.py`, pushed as commits `4237377`/`01a5e8d`) proxies `/preview/<port>/` HTTP+WS to loopback and returns `/preview/expose`; Vite needs `--base=/preview/3000/`. Cloudflare quick tunnels from HF egress return HTTP 429, so the path proxy is the chosen route.
- **HF account `EXELYN404` was locked for a ToS violation on 2026-12-02**: API returns 403, the Space serves a 206 "Preparing Space" page, and `git push` to the Space fails. Pending local commit `87c4da2` in `/tmp/exelyn-space` fixes HTTPS preview URLs; push it after the account is restored. Contact safety@huggingface.co. The Vercel frontend is independent and still deploys.
- Conversations resolve their LLM from the **`default` LLM profile** (`/api/profiles/default`), not from `PATCH /api/settings`: `launch.resolve` copies the profile's LLM into every new agent (forcing only `stream=True`). Seeding just model/base_url/api_key left conversations on the SDK defaults (300 s timeout, 5 retries, high reasoning budget) and made each turn take ~60 s. `hf-space/app.py` `seed_profile` now merges `FAST_LLM_SETTINGS` and refreshes an existing profile in place (GET with `X-Expose-Secrets: plaintext` to keep the key). Verified 62 s → 7.3 s.
- The Kilo free route (`kilo-auto/free` → Nvidia) can answer HTTP 503 `{"message":"Service temporarily overloaded","type":"Overloaded"}`; this surfaces as `LLMServiceUnavailableError` in a conversation. It is upstream, not the profile. Kilo exposes other `:free` model ids, but they are not a drop-in replacement without checking tool-calling support.
- Fallback design (2026-12-02): the agent's `default` profile base_url is the Space's loopback `http://127.0.0.1:7860/llm-proxy/v1`, not Kilo. `hf-space/app.py` `llm_proxy_chat` tries `LLM_MODEL` then `LLM_FALLBACK_MODELS` (`baidu/ernie-5.5-flash-preview:free`, `nvidia/nemotron-3.5-lightning:free`, `openrouter/free`) on 403/404/408/409/425/429/5xx, transport error, or 20 s without headers; a failed model cools for 90 s. `GET /llm-proxy/health` shows the chain + cooldowns. The route requires `Authorization: Bearer $LLM_API_KEY` (verified 401 without it).
- Two bugs worth remembering in that proxy: (1) `StreamingResponse` consumed its generator *after* the handler returned, so an `async with httpx.AsyncClient()` closed the upstream and produced an empty 200 stream — keep the client alive and close it in the generator's `finally`; (2) `scaledown/toolcall:free` only answers with a tool call (400 without `tools`), so it cannot be a general fallback.
- Slow second turn is usually context, not the proxy: `GET /api/conversations/{id}` → `stats.usage_to_metrics.default.accumulated_token_usage.per_turn_token` showed ~40k tokens after one big task, with 38 s and 55 s LLM gaps (vs ~2-8 s on the short first turn). The proxy now also waits max 15 s for the **first byte** (a model can return 200 and then stall) and records `model/ms/ttfb_ms/outcome` in `GET /llm-proxy/health` → `recent`.
- Condenser (2026-12-02): SDK default `LLMSummarizingCondenserSettings` only triggers at `max_size=240` events, so a ~67-event coding chat never condensed and resent ~40k tokens. The Space now sets `max_tokens=24000`, `max_size=120` in `agent_settings.condenser` and in the active `default` agent profile (`apply_condenser()` in app.py, because settings only reach a profile at seed time). Live conversation detail confirmed `LLMSummarizingCondenser` with those thresholds; it condenses toward half.

## EXELYN branding (display-only fork)
- `src/extensions/exelyn/branding.ts`: `PRODUCT_BRAND_NAME`, `brandProfileName()`, `stripOpenHandsLink()`. `HelpLink.href` is optional; stripped links render as plain `<span>` text.
- Upstream links are stripped at render for docs/help links, add-backend deployment options, canvas extensions, add-skill docs, automation import docs, and sidebar checklist previews. The `join-slack` checklist item is filtered out of the hook (`use-sidebar-onboarding-checklist.ts`).
- i18n values no longer contain `OpenHands`/`@openhands`/`.openhands` paths; Electron loading splash says EXELYN AI; default git identity is `EXELYN AI <exelynbooks@gmail.com>`.
- `DEFAULT_OPENHANDS_CLOUD_HOST` is gone from `backend-form-modal.tsx`: the cloud login requires an explicit host (`CLOUD_HOST_PLACEHOLDER` is neutral), and `DeviceFlowAuth` is disabled until one is entered.
- Settings always opens the in-app `/settings` route: the backend selector and sidebar no longer branch to `${cloudHost}/settings`. `cloud-settings-link.tsx` and `integrations-settings-link.tsx` render nothing for upstream hosts; `cloudIntegrationsUrl()` returns `null` for `openhands.dev`/`all-hands.dev`; native/built-in integration flows fall back to local.
- `PRODUCT_URL` was removed; responder deployment is local-only; telemetry defaults to `us.i.posthog.com` (no `z.openhands.dev` proxy). `ADD_SKILL_DOCS_URL` is empty so the docs link stays hidden.
- Branding tests assert links are absent (`queryByTestId(...).not.toBeInTheDocument()`, `queryAllByRole("link")` length 0). Full suite: 11557 passed, only 3 pre-existing failures in `.agents/skills/verify-openhands/scripts/control-openhands.test.mjs`.
- Deployed commit `b613415` to Vercel production `https://exelyn-ai-cloud.vercel.app` (deployment `exelyn-ai-cloud-fdd1r6khr-...`); verified HTTP 200, title `EXELYN AI`, and no `all-hands.dev/settings` or `z.openhands.dev` in the built chunks. `.openhands/memory/` is now gitignored.

## LLM proxy (T1 multi-gateway)
- `hf-space/app.py` builds `LLM_PROVIDERS` from env: kilo (`KILO_API_KEY`/`LLM_API_KEY`, `KILO_MODELS`), openai (`OPENAI_API_KEY`, `OPENAI_MODELS`), hf-router (`HF_ROUTER_API_KEY`/`HF_TOKEN`, `HF_ROUTER_MODELS` default empty), github-models (`GITHUB_MODELS_TOKEN`/`GITHUB_TOKEN`, `GITHUB_MODELS_MODELS`). Providers without a key are skipped.
- Per-provider cooldown (`LLM_PROVIDER_COOLDOWN_SECONDS=120`, 600 s on 401) plus a sliding 60 s quota (`LLM_PROVIDER_RPM=60`). Model cooldown keys are `provider:model` (90 s). `llm_chain()` sorts healthy providers/models first; responses carry `x-exelyn-provider` and telemetry records `provider`.
- `/llm-proxy/health` lists providers, quota usage, and model/provider cooling. Live Space is `EXELYN404/exelyn-llm`; upload `hf-space/app.py` + `README.md` with `HfApi.upload_file(repo_type="space")`.

## Vercel deploy (Canvas)
- Project `exelyn-ai-cloud` (`prj_qTQ8ghxRbylFYBhXpYoXRAckOMsS`, team `team_sofg1c5R1TpGmYUyXcePCAxk`, alias `exelyn-ai-cloud.vercel.app`) has **no Git link** (`link: null`); pushes to `EXELYN404/exelyn-ai-canvas` do not auto-deploy.
- Deploy with `npx vercel --prod --yes --token $VERCEL_TOKEN` after writing `.vercel/project.json` `{projectId, orgId}`. The CLI creates the deployment and promotes the production alias.
- `POST /v13/deployments` with `gitSource` fails with `rate_limited` ("GitHub API rate limit exceeded"); the CLI path works.

## E2B backend (temporary)
- `e2b-backend/` is a FastAPI control plane; it owns one E2B sandbox, installs `uv` + Python 3.12 + `openhands-agent-server==1.63.1` inside it, and proxies `/api/*`, `/server_info`, `/sockets/*` to `https://<sandbox.get_host(8000)>`.
- `POST /preview/expose` returns `https://<sandbox.get_host(port)>/`; dev servers must bind `0.0.0.0`.
- E2B Cloud keys must match `e2b_...`; a UUID-only key (the one supplied 2026-12-02) is rejected with `401 API key is malformed: expected the "e2b_" prefix` before any sandbox is created. `e2b==2.64.0` is pinned (older than the repo's 7-day cutoff).
- `.env` (ignored) now points `VITE_BACKEND_BASE_URL` at `http://127.0.0.1:8787`; the HF Space remains the rollback path. A public WebSocket-capable control-plane host is still required for the Vercel frontend.

## Marketing video (Remotion)
- `video/` is a standalone Remotion project for the 9:16 demo: composition `ExelynDemo`, 1080x1920, 60fps, 3240 frames (54s). Source in `video/src`; assets `public/lo-fi.mp3` (54.02s) and generated `public/sfx/*.wav`.
- Root `tsconfig.json` excludes `video`; root `.gitignore` ignores `video/node_modules`, `video/out`, `video/.remotion`.
- Render command: `cd video && npx remotion render ExelynDemo out/exelyn-ai-demo.mp4 --browser-executable=/usr/bin/chromium`. Full render completed: `video/out/exelyn-ai-demo.mp4` (13.1 MB, 1080x1920, 60fps, 54.016s, H.264/AAC, audio peak ~-4 dBFS); `--concurrency=4` took ~19 min. `video/out` is gitignored, so the MP4 stays local unless explicitly uploaded.

## Backend registry / new-user recovery (2026-12-03)
- New users hit "did not return a valid version from `/server_info`" because `localStorage.openhands-backends` kept a stale `default-local` entry on the dead HF Space; prod env already points at `https://exelyn-control.exelynbooks.workers.dev`.
- Fix (commit `7816c5d`): `Backend.launcherManaged`; seeded `makeDefaultLocalBackend()` sets it; `readStoredBackends` rewrites host+key, bumps `connectionRevision`, and clears health only for launcher-owned entries; `MissingAgentServerScreen` auto-adopts the launcher host on failure; user edits detach. Tests in `__tests__/api/backend-registry/default-backend.test.ts`, `storage.test.ts`, `src/root.seeded-backend.test.tsx`.
- Full suite ~13 min: 11560 pass; only 2 pre-existing failures in `.agents/skills/verify-openhands/scripts/control-openhands.test.mjs` (skill route map lacks `/settings`, `/register`). `npm run build` passes.
- Lost-sandbox recovery: `GET /api/v1/app-conversations/search?limit=30`, then `GET /api/v1/conversation/{id}/events/search?limit=100&page_id=N` (limit max 100) with `Authorization: Bearer $OPENHANDS_API_KEY`; ActionEvents contain the full `file_text`/`old_str`/`new_str`, so prior edits can be replayed.
- 2026-12-03: `7816c5d` pushed to `main` and deployed to production (`dpl_H7QkmH65LoontMPJKuWiuYTU5Kiy`, alias `exelyn-ai-cloud.vercel.app`). Fresh sandboxes need `npx --yes vercel@68.4.0` because plain `npx vercel` waits on an install prompt. GitHub Actions is red on every recent commit (jobs fail before running steps), so ignore those failures.

## Agent/Chat modes + Coarena fallback (2026-12-03)
- Commit `d47cb67` deployed: launcher modes `agent`/`chat` with divider, tool-free `exelyn-chat` agent profile (`src/extensions/exelyn/chat-agent-profile.ts`, `tools: []`), composer pill shows `profile · model` and is labeled `Model`. Live `/locales/en/openhands.json` confirms `Agent`/`Chat`/`Model`.
- Coarena limits are **per key/account** (10 rpm, concurrency 2, $1/day), not per model; switching model cannot bypass a key limit. The proxy now does reactive fallback: primary → extra `COARENA_API_KEYS` → `COARENA_FALLBACK_MODELS=gemini-3-8-flash` → wait `retry-after` (max 50 s) → retry primary. Production test: 10th call returned 200 after ~42 s, no 429 surfaced.
- Proxy uses Vercel **Node** handlers (`(req,res)`, `Readable.fromWeb`); Edge/Web `Response` handlers hang. `COARENA_API_KEYS` supports multiple keys for real parallel capacity.
- E2B control plane can lose the LLM profile `default` on sandbox recreation; restore via `POST /api/profiles/default` + `POST /api/profiles/default/activate` (use `curl` + browser UA; Python urllib gets Cloudflare 403 1010). Control plane does not re-apply it on boot — follow-up.
- Accidental `usd_per_day: 5` limit request `lrq_KhFvJ66grSiz0fQpy6dbDyCE` submitted while probing `/limits/requests`; no cancel endpoint. Disclosed to user.

## Lite mobile + Telegram (2026-12-07)
- `public/lite.{html,css,js,webmanifest}`: vanilla JS chat (~37 KB raw) at `/lite.html`; `fetchWithTimeout`, localStorage config (`exelyn.lite.backend/key/dir/conv`), `window.EXELYN_BACK` closes overlays. Vercel prod alias `https://exelyn-ai-cloud.vercel.app` redeployed; `lite.*` 200.
- `android/`: no-Gradle WebView APK that loads the **full production web app** (`appUrl` in `android/assets/config.json`, default `https://exelyn-ai-cloud.vercel.app/`), not `/lite.html`. Package `ai.exelyn.lite`, label `EXELYN AI`, version 1.1.0 (code 2), minSdk 26, ~41 KB. The shell adds back, file picker, downloads (public Downloads + cookie jar), mic permission, cookies/DOM storage, external links, popup handling, and renderer-crash recovery. Output `dist/exelyn-ai.apk`; `exelyn-lite.apk` is an alias.
- Telegram: `cloudflare-worker/telegram.js` + `telegram-core.mjs` (webhook, `x-telegram-bot-api-secret-token`, deny-by-default allow-list), `telegram-bot/bot.mjs` long-polling (no deps, Node 20+), `/start /new /status /stop /id /help`, state in `telegram-bot/.state.json`.
- Allow-list: empty denies all; `/id` still replies so the owner can configure. `TELEGRAM_ALLOWED_CHAT_IDS` must be set.
- Worker was not redeployed (no Cloudflare token), so `/api/telegram/webhook` is not live yet; the long-polling bot works against the existing Worker.
- Pre-existing `npm run lint` failures: `lib/m365/graph-client.ts` missing `@microsoft/microsoft-graph-client`, `src/components/features/home/home-chat-launcher.tsx` prop typo `dississible`.
- Vercel webhook `api/telegram/webhook.ts` (commit `a001f37`) reuses `cloudflare-worker/telegram.js` by constructing a Request at the Worker origin; maps `TELEGRAM_BOT_TOKEN`/`TELEGRAM_WEBHOOK_SECRET`/`TELEGRAM_ALLOWED_CHAT_IDS` and falls back to `VITE_BACKEND_BASE_URL`/`VITE_SESSION_API_KEY`. `vercel.json` has the route + `maxDuration: 60`. Live route returns 503 until env vars are set. `cloudflare-worker/package.json` is now `"type": "module"` so Node/Vercel import the bridge.
- APK is published at `https://exelyn-ai-cloud.vercel.app/exelyn-lite.apk` (Vercel serves `application/vnd.android.package-archive`); `android/build.sh` copies the signed APK into `public/` after signing (commit `222a0cd`).

## Self-service Telegram setup (2026-12-07)
- Settings → Integrations now hosts `TelegramSetupCard`: each signed-in user connects their own bot. The token is POSTed to `api/telegram/setup.ts`, validated with Telegram `getMe`, stored in the server-only `telegram_setups` Supabase table, and never returned to the browser. The webhook resolves `?setup=<id>` and falls back to the env bot.
- Vercel Node functions compile to **ESM**: relative imports in `api/` and the traced `lib/` files must use explicit `.js` specifiers. Without them the function dies at import with `ERR_MODULE_NOT_FOUND` and the route returns a bare 500. `tsconfig` uses `moduleResolution: bundler`, so `.js` specifiers typecheck against `.ts` files.
- Migration `supabase/migrations/20261207_telegram_setups.sql`; env `SUPABASE_SERVICE_ROLE_KEY` plus `VITE_SUPABASE_URL`/`VITE_SUPABASE_ANON_KEY` are present in Vercel production.
- Verified production: unauthenticated GET → 401; signed-in GET → 200 `{connected:false}`; invalid token POST → 400; UI card renders and shows the server error in a toast.
- Added missing `@microsoft/microsoft-graph-client@3.1.0` and fixed pre-existing `dississible` / `qt-8` typos so the pre-commit typecheck/eslint pass. `npm run lint` still reports many unrelated pre-existing errors (unknown `app-shell-*` classes, raw colors); the hook only checks staged files.
- Commits `904b0a9`, `743bd2f`, `96813a0` pushed to `main`; production alias `https://exelyn-ai-cloud.vercel.app`.

## Full-app Android APK (2026-12-08)
- The APK is a thin WebView shell around the real production UI; do not point it back at `/lite.html`. `android/assets/config.json` only has `appUrl`.
- Build needs **JDK 17**, not 21: d8 8.2.2 from build-tools 34.0.0 crashes with `NullPointerException: Cannot invoke "String.length()"` on anonymous inner classes compiled by JDK 21. This sandbox now has `/opt/jdk-17` and `/opt/android-sdk` (platform 34 + build-tools 34.0.0). Build with `ANDROID_SDK_ROOT=/opt/android-sdk JAVA_HOME=/opt/jdk-17 bash android/build.sh`.
- Mobile verification with Playwright at 360x800: landing, `/conversations`, and `/settings/integrations` render with zero horizontal overflow; Telegram card visible; no `unauthorized` (only 404s for `/api/automation/*`).
- The old Lite APK showed `unauthorized` because its `sessionKey` query param was empty; the full app bakes `VITE_SESSION_API_KEY` into the build.
- `public/exelyn-ai.apk` and `public/exelyn-lite.apk` both serve the same 41,510-byte APK (sha256 `7d22adee...`), deployed to production; commit `189b6f8`.
- Old Android WebView compatibility: Chrome <103 lacks `AbortSignal.timeout` and <116 lacks `AbortSignal.any`, both used by `@openhands/typescript-client` on every request. The APK showed "Manage backends / AbortSignal.timeout is not a function". `src/utils/abort-signal-polyfill.ts` (imported first in `src/entry.client.tsx`, tested in `src/utils/abort-signal-polyfill.test.ts`) installs spec-compatible versions before hydration. Commit `f5a360e`; production verified with both APIs deleted before page load: sign-in reaches `/conversations`, no Manage backends, no AbortSignal error.


## Direct Chat mode (2026-12-07)
- `Chat` launcher/sidebar mode routes to `/chat` (no conversation, no sandbox). Client: `src/extensions/exelyn/direct-chat-api.ts` streams from same-origin `POST /api/chat/completion`; sessions persist in `localStorage` (`exelyn-direct-chat-*`) with a history popover in the chat header.
- Vercel function `api/chat/completion.ts` (node runtime, `maxDuration=30`) proxies the Coarena/LLM proxy SSE. Requires Supabase auth when configured. `vercel.json` must list it in `builds` + `routes`, otherwise production returns 405.
- `WEB_CHAT_MODEL` must be a Coarena model (`openai/exelyn-v2`); a provider-only id such as `openai/gpt-oss-120b` returns 404 because the proxy tries Coarena first and surfaces the primary 404.
- Measured first byte: ~1.35-1.6 s warm, ~2.9 s cold; reply appears incrementally. No sandbox/conversation is created; sidebar conversation list stays empty.

## Mobile-first app shell + APK v1.1.0 (2026-12-08)
- Latest release: `v2.8.0` (commit `cd50d97`), release id `478485645`, assets `exelyn-babu-linux.tar.gz`, `exelyn-babu-termux.tar.gz`, `install-v2.8.0.sh`, `install.sh`. Old `v2.7.0` release/tag removed per single-release policy. Use `GH_PAT` for GitHub API; `GITHUB_TOKEN` currently returns 401.
- `agent/auto_context.js` automatically injects relevant workspace snippets when the user does not type `@file`; it is cached, skips skills/tests/sensitive files, and is budgeted against the prompt cap. Explicit `@file/@folder/@diff/@url` still wins.
- `src/extensions/exelyn/app-shell.ts` defines `?app=1` / sessionStorage `exelyn-app-shell`; `landing.tsx` redirects to `/login?app=1` (or `/conversations` when signed in), and `AuthView` keeps the marker on Sign in/Create account. CSS disables backdrop blur and decorative grid in the shell.
- APK package `ai.exelyn.lite`, versionCode 2 / versionName 1.1.0, minSdk 26 / target 34, 41,591 bytes; `android/assets/config.json` points at `https://exelyn-ai-cloud.vercel.app/login?app=1`. Published at `/exelyn-lite.apk` (and `public/exelyn-ai.apk`).
- Mobile-first pass covers chat, settings, history, projects, factories, extensions, sidebar drawer; 390x844 Playwright audits show no horizontal overflow.
- `Settings -> Integrations -> Telegram` is per-user; `public.exelyn_telegram_setups` exists and one bot (`@ExelynAiBot`) is connected. Vercel production has `VITE_SESSION_API_KEY`, `SUPABASE_SERVICE_ROLE_KEY`, `TELEGRAM_PUBLIC_ORIGIN`; webhook route `?setup=<id>`.
- Full suite after fixes: 11612 passed; remaining failures are unrelated: `file-content-viewer` (`https:` ESM loader in Node), 3 verify-openhands route/id drift tests, and 2 `llm-proxy` files with no suite. `npm run build`, `npx tsc --noEmit`, and targeted mobile/settings tests pass.
- **Security hardening (2026-12-08):** RLS is now enabled on all 15 legacy `public` tables (`users`, `accounts`, `auth_sessions`, etc.) with no policies, and `anon`/`authenticated` grants were revoked. Anon REST checks: legacy tables → `401 permission denied`; `exelyn_conversations`/`exelyn_settings` → `200 []` (RLS owner policy); `exelyn_telegram_setups` → `401` after revoking API grants (server uses `service_role`, verified still has SELECT). Legacy `project-assets` storage bucket made private (public URL now 404). Applied migration `20261208133304 enable_rls_on_legacy_public_tables`; tables are owned by `exelyn_open_agents`, so the migration used `set role` (postgres is admin but not owner). Supabase HIBP leaked-password protection is **Pro-plan only**; free project returns `402 entitlement_required`, so it remains disabled. Remaining advisor INFO is expected `rls_enabled_no_policy`; mutable-search-path warnings are test/system schemas only.

## CLI perf work (2026-12-11, exelyn-babu repo)
- Streaming SSE (`provider/chat_stream.js` + `chatStream` in every provider) is now the default in the TUI; `assistant_reset` clears preamble before tool calls. `finalAnswer` takes `skipToken` to avoid duplicate text.
- Skills index is cached by directory fingerprint; `repo_map` only writes when changed and caches `summary`/ensure 60 s; MCP refresh is capped at 1.5 s.
- `buildPrompt` x5: 1096 ms -> 186 ms. Judge timeout default 8 s; recovery defaults 2x12. Full suite: 309 pass.
- Sandbox needs `npm install` before `npm test`, otherwise `dotenv` is missing.

## Agent parity research (2026-12-11)
- Studied Hermes Agent (`NousResearch/hermes-agent`, MIT) at commit `7e0c21cc`; full comparison in `.openhands/hermes-parity-report.md` (gitignored; never put third-party names in public docs).
- Exelyn already has `skills.autoCreate`, MEMORY/USER, subagents+worktrees, MCP, LSP, browser, scheduler, autonomy routines. Missing intelligence layer: background review, curator lifecycle, memory nudge/approval, FTS session search, goals/loops, scratch workspace, code-exec RPC, hooks/plugin SDK.
- Planned next: P0 self-improving core (report section 6).

## Agent parity implementation (2026-12-11)
- Commit `046ae3b` adds the missing self-improvement/runtime layer: hooks, background review with staged approvals, skill lifecycle store + curator, goals/loops, scratch workspace, code-exec RPC, and an inverted session index.
- Per-turn overhead reductions: hook config load cached 5 s (`EXELYN_HOOKS_TTL_MS`), skill list fingerprint cached 2 s (`EXELYN_SKILL_SCAN_TTL_MS`), session search no longer scans every JSON file, and successful turns auto-clean only manifest-tracked scratch files.
- Parallel delegation now runs tasks in isolated git worktrees and merges non-conflicting results; `skill_delete` archives by default (`hard=true` for permanent removal).
- Verification: `npm test` 326/326, targeted ESLint on all changed files clean.

## v1.9.0 release (2026-12-11)
- Commit `be21c77`, tag `v1.9.0`, pushed to `origin/main`; GitHub release published with linux/termux archives and `install-v1.9.0.sh` + `install.sh` assets.
- Final parity additions: memory write approval via `EXELYN_WRITE_APPROVAL=1`, locked-skill guards on all file/shell write paths, per-entry skill backups + ledger rollback, scratch artifact promotion, goal contracts (`--outcome/--verification/--gate/--max`), loop flags (`--times/--until/--self-paced`), tool-calling code exec RPC (`rpc:true`), scheduler pause/resume/history, external skill security scan.
- Verification: 331/331 tests, targeted ESLint clean, release docs test pass, `npm pack --dry-run` includes new worker/guard files.
- Still not full-product parity: desktop/ACP/cloud browser/computer use/Kanban multi-agent, multi-platform messaging, media providers, 30+ model providers, MCP OAuth/sampling, delegation steering/background/resume, provider-side prompt caching.


## exelyn-babu v2.0.0 (2026-12-11)
- Durable autonomy: `agent/job_store.js`, `delegation.js`, `kanban.js`, `batch.js`, `cron.js`, `trajectory.js`, `autonomy/engine.js`; jobs/checkpoints/leases survive restarts, Kanban cards use isolated worktrees.
- Added MCP sampling (`agent/mcp_sampling.js`) and OAuth token flows (`agent/mcp_oauth.js`), plus local OpenAI-compatible provider (`provider/local.js`, `AI_PROVIDER=local`).
- Latency root cause found: `repo_map.summary` had a 3 s cache, so non-fast turns re-walked the repo almost every step; now 60 s + ensure cache. Also explicit fast tool sets skip expensive `capabilities.select`, and autonomy tools are not in `FAST_TOOLS`.
- Tests 345/345; release tarballs SHA-256 `7de9cc68...`; commits `5a46aa0`, `442b49d` pushed to `main`, tag/release `v2.0.0` published (latest).

## exelyn-babu CLI (2026-12-11)
- v2.1.0 added local-first replay, budget governor, impact tests, policy engine/audit, memory provenance, blackboard, and benchmark gate; `/judge` is still on for mutating coding turns but skipped for non-mutating TUI chat to cut final-answer latency.
- The main latency wins were removing the unconditional judge LLM round-trip and reducing MCP refresh blocking from 1.5 s to 300 ms. Repo-map caching and streaming were already in place from v2.0.0.
- Full suite 353 tests; release build `bash scripts/build-release.sh` produces `dist/exelyn-babu-linux.tar.gz` and `dist/exelyn-babu-termux.tar.gz`.

## Brand assets (2026-12-11)
- `assets/axo-mascot*.png`, `axo-avatar.png`, `axo-hero.png` are the Exelyn mascot assets; README has a `Meet Axo` section and uses `axo-mascot-512.png`. `assets/tui-preview.png` was replaced with the new TUI+mascot screenshot. Commit `7b08978` pushed to `main`.

## Provider latency pass (2026-12-11)
- Slow turns came from unbounded provider fallback: 60-300 s request timeouts, retries on timeout, paid providers in the free fallback chain, serial local probes, and auto-provider detection blocking TUI launch.
- `provider/router.js` now bounds each provider with `withDeadline` (default 30 s), bounds the whole fallback chain at 45 s, and filters fallback to free-tier providers unless the active provider is explicit.
- Groq/OpenRouter/NVIDIA/Gemini/OpenAI/Ollama/local adapters honor `options.timeoutMs`; timeouts are no longer retried. `provider/hub.detectLocal()` probes local ports in parallel. TUI auto-config runs after `term.enter()`.
- `agent/judge.js` default timeout is 5 s. Tests: 363/363. Added regression test `call abandons a hung provider at the per-request deadline` (~31 ms fallback).

## v2.2.0 release (2026-12-11)
- Commit `bba0c28` on `main`, annotated tag/release `v2.2.0`; assets: linux/termux tarballs + `install-v2.2.0.sh` + `install.sh`. SHA-256 `5dfc005ad506d117e4da615c72e0c195e73a8f86d14a71651f812ab93a4c7597`.
- Release notes use AI-assistance disclosure without naming a vendor, matching repo publication rules.
- GitHub had 58 releases from 2026-12-09 to 2026-12-11 (37 on 2026-12-10 alone); after explicit user approval, 57 old releases/tags and local tags were deleted. Only `v2.2.0` remains.
- `AGENTS.md` now requires deleting all previous GitHub releases/tags after a new release is verified, keeping only the latest version.

## Turn latency + delivery workflows (2026-12-11)
- Provider stall was the largest remaining latency source: `provider/chat_stream.js` now aborts a stream with no first token after `EXELYN_FIRST_TOKEN_TIMEOUT_MS` (default 15000, `0` off) so router fallback starts early. Prompt cache can also cache exact native tool turns via router `cacheTools: true`.
- Per-step CPU: `agent/capabilities.js` caches 165 tool + 530 skill entries for 2 s; `agent/skills.js` caches `recommend()` and `indexText()` for 30 s and invalidates capability cache on skill changes. First `capabilities.select` ~74 ms, cached ~2 ms.
- Added semantic search, GitHub API/CI autofix, PR review, security pack/SBOM, memory bundles, skill marketplace, remote runner, and session recall; TUI commands documented in README.
- `test/performance_features.test.js` 13 tests; full suite 376/376; commit `41a93b5` local only; version 2.3.0.

## v2.3.0 release (2026-12-11)
- `main` at `41a93b5`; annotated tag `v2.3.0`; GitHub release with Linux/Termux archives and installers. Asset SHA-256: archives `336db6b0...`, installers `dee65a8b...`. `releases/latest` is v2.3.0; v2.2.0 release/tag removed per single-release policy.
- `gh` needs `-R EXELYN404/exelyn-babu` in this checkout because no default remote is configured; push with token URL then reset origin to the clean URL.

## Setup and latency pass (2026-12-11)
- Interactive setup is the default path for provider/model/approval; `/setup`, `/provider use`, `/model`, `/models`, `/settings`, `/mode` use arrow-key TUI pickers (no typed filtering). `setup.js` also uses arrow pickers with a numeric fallback for non-TTY runs.
- Fast defaults: NVIDIA Lightning, pinned order lightning/bolt/super/ultra; request timeout 20 s, fallback 30 s, first token 12 s; free profile skips judge. `exelyn-auto/free` was removed; all provider models are listed free-first. Full suite 377/377.

- TUI selection is arrow-only: all pickers/actions and the command palette use `openItems`/`openActions` (palette is grouped by category, no typed filter); `test/tui-menus.test.js` covers it. Full suite 382/382.

- TUI colors follow the Axo mascot (teal gills, amber check, slate body): `tui/theme.js`, `tui/banner.js`, `assets/banner.svg`, and plain-CLI `main.js`; full suite 382/382.

- v2.4.0 was superseded by v2.4.1; v2.3.0 and v2.4.0 releases/tags were deleted.

- v2.4.1 fixed NVIDIA empty-stream stops; superseded by v2.5.0 (release/tag deleted).

- v2.6.0: hard stops are now recovery triggers, not terminal. `recover()` blocks the exact signature, injects a new-strategy directive, extends steps, optionally switches model, and continues (6 attempts default). Orchestrator opens up to 3 fresh rounds; TUI timeout is inactivity-based; judge LLM is skipped when latest verification passed. Tests 407; `main` `d55a9ff`; only release v2.6.0 (archives SHA `3488f4c3...`, installers `0939f4be...`); v2.5.1 deleted.
- Git push needs `https://x-access-token:${GH_PAT}@github.com/EXELYN404/exelyn-babu.git`; `GITHUB_TOKEN` fails git auth. Use `GH_TOKEN="$GH_PAT" gh ...`.
- v2.6.0 agent-intelligence pass: 719 imported skills, cached skill prompt blocks, BM25 tool/skill routing, durable `.exelyn/turn-state.json` auto-resume, parallel independent writes (auto-approve only), failed-turn reviewer learning, `job_result`; full suite 424 pass.
- v2.7.0 released 2026-12-11: commit `bed65a6`; assets 44.27MB, sha256 `544226a0...`; README features tightened; only v2.7.0 release/tag remains (v2.6.0 deleted).

## Latency + parity (2026-12-11)
- Biggest perceived slowness was the recovery loop, not prompt build: stuck small tasks could run 72 model calls. Defaults now 2 recovery rounds × 8 steps, total cap 64 (`EXELYN_RECOVERY_MAX_TOTAL`); `canRecover()` stops after 2 repeated action-gate/protocol/guardrail observations, and extensions require new observations.
- New modules: `agent/context_refs.js` (`@file/@folder/@diff/@staged/@url`), `agent/condenser.js` (prune old tool output, then deterministic/LLM condensation), `agent/critic.js` (deterministic completion check + one refinement), `agent/security_analyzer.js` (HIGH-risk command/path approval).
- `skill_run` runs `scripts/` inside a skill; path-scoped skills activate after edits; `delegate_task` accepts `schema`/`output_schema` and validates subagent JSON.
- `test/intelligence-parity.test.js` covers these; full suite 433 pass. JSON `buildPrompt` ~159 ms cold/~50 ms warm; native builds system prompt once.
- NIM showcase: `provider/nvidia_endpoint.js` + NIM catalog/registry/setup; `agent/tool_call_args.js`, `agent/audit.js`, `agent/safety_rails.js` (`config/rails.json`), Docker/Brev, `benchmarks/` (mock smoke only). `provider/vault` maps `NIM_API_KEY` to nvidia. Latency fix: `nvidia.chatStream` stops after first timeout instead of retrying four models; 4xx no extra non-stream retry. Full suite 457 pass.
- v2.9.0 released 2026-12-11: commit `9bee897` pushed to `main`; tag/release `v2.9.0` is the only active release (v2.8.0 deleted). Assets: linux/termux 44,317,275 bytes, sha256 `de11710b...`; installers `install.sh` / `install-v2.9.0.sh` sha256 `95c82715...`. Release notes product-focused; installer default resolves `v2.9.0`.

## TUI/agent responsiveness (2026-12-11)
- v2.10.0 commit `88511c6`: removed synchronous full-session saves from the message path (debounced `saveSessionSoon`, bounded/compacted session files), made render cache stable for completed messages, render only the visible transcript window with bounded large/streaming text, and moved verification/syntax/impact commands to async `spawn`; trace/audit writes batch. Full suite 461 pass.
- Benchmark: 300 x 20 KB messages first render ~1.7 s -> ~0.04 s; 20 spinner frames ~0.2 s; session save ~37 ms.

## Web task quality + fast routing (2026-12-11)
- Web tasks now get a task frame (`agent/task_frame.js`), web project context, web guidance only when relevant, and a mandatory verification gate (`agent/web_quality.js`): `web_audit` static scan, `web_verify` Chromium render audit at 390/768/1440, screenshots, and final-answer blocking until high findings are fixed.
- `web_audit` resolves relative paths against the session workspace (not process cwd). Repeat guard clears `web_audit`/`web_verify`/`security_scan`/`browser_screenshot` after an edit so a fixed page can be re-audited; this was required to avoid a stale cached result.
- `tool_router` caches route results for 30 s and routes web tasks to the `coder` profile (including in free mode) so `web_audit` and `web_verify` are actually allowed; first route ~218 ms, cached ~0 ms.
- Added tracked packs `web-anti-slop`, `web-hallmark`, `web-taste`, and local `web-quality`; total skills 723. Working memory records `taskKind`, constraints, acceptance, and verification evidence.
- Full suite 469 pass; `npm run benchmark:gate` PASS (avg 2317 ms); commit `15f457c` local, not pushed.
- v2.11.0 released 2026-12-11: `main` `808473f`, tag/release `v2.11.0` is the only active release. Assets: linux/termux 45,547,574 bytes, sha256 `26e2da56...`; installers `install.sh` / `install-v2.11.0.sh` 3,417 bytes. README feature count 723 and web quality section updated. Old v2.10.0 release/tag deleted.

## Long-horizon thinking + context (2026-12-11, local v2.12.0)
- Added `agent/thinking.js`: active phase plan for coding/web/research, plan advances from observations, reflection every 4 steps or on failure, replan notes, plan/evidence included in prompts and resume checkpoints.
- Added `agent/evidence.js`: mutation/verify/source ledger, stale-verification and false-success contradiction gate. Final answers are blocked when they claim success but the latest verification/audit failed or a mutation happened after verification.
- `agent/auto_context.js` now merges lexical path/content, semantic index, and repo symbols; `pathTokens` splits underscores (fixes `web_quality` matching); support paths (`skills/`, `.openhands/`, `.exelyn/`) are filtered; default 6 files.
- `agent/condenser.js` adds `compactAtBoundary()`; plan/evidence blocks are retained in the summary. Native loop compacts at phase boundaries; JSON loop stores `observationSummary`.
- `agent/modern_loop.js` wires plan/reflection/evidence into native and JSON loops, prompt sections, resume state, results, and events. Auto context is a fixed prompt section with a 14k cap, not appended after the prompt is full.
- Added `test/thinking.test.js` (10 tests) and `scripts/long-horizon-bench.js` (`npm run benchmark:long`): hybrid context, boundary compaction, contradiction gate, long loop. Full suite 479 pass; benchmark gate PASS; long benchmark 4/4.
- v2.12.0 released 2026-12-11: `main` `1f8bd38`, tag/release `v2.12.0` is the only active release. Assets: linux/termux 45,560,199 bytes, sha256 `98f2906086c15edb...`; installers 3,417 bytes. Old v2.11.0 release/tag deleted; latest installer resolves v2.12.0.
- README banner (2026-12-11): `assets/banner-tui.svg` is generated from `banner exelyn.txt` (the 3-line TUI banner, "EXELYN AGENT") using the same xterm-256 gradient palette; README alt is "EXELYN AGENT — banner TUI". Use the new filename to bypass GitHub image cache; commits `9d9bad6` and `2ce5637` pushed to `main`.
- Bot avatar (2026-12-11): `assets/exelyn-bot-avatar.svg` + 1024/512 PNG. Axo head crop from `axo-mascot.png`, teal→amber ring, dark radial background, bottom mask fade, small EXELYN wordmark. Commit `aa2816b` pushed to `main`.
- Bot avatar v2 (2026-12-11): removed all circular border/ring strokes so the square image crops cleanly into a symmetric profile circle; kept radial background, mascot, and EXELYN wordmark. Commit `b7ffc31` pushed to `main`.
- README rewrite (2026-12-11): English `README.md` + Indonesian `README.id.md`, each 109 lines. Cut the old 492-line reference dump; focus on differentiators (durable autonomy, replay/fork, evidence gate, hybrid context, skill intelligence, verified web work, bounded recovery). Full provider/env/command tables replaced with compact links to `.env.example` and `/help`. Commit `818dd30` pushed to `main`.
- Git identity fix (2026-12-11): local repo config was `openhands <openhands@all-hands.dev>`, so public commits showed the tool name even though README content was clean. Set local `user.name=EXELYN404`, `user.email=gegenasrul@gmail.com`. Existing 29 commits still carry the old author; removing them requires history rewrite + force-push (and moving tag `v2.12.0` if all history is rewritten).
- History cleanup (2026-12-11): rewrote all local history authors/committers from `openhands <openhands@all-hands.dev>` to `EXELYN404 <gegenasrul@gmail.com>`, recreated annotated tag `v2.12.0` with clean tagger, and force-pushed `main` + tag. New main `2b04194`; tag object `b0f4894` -> commit `0ffa91c`. GitHub API audit: 128 EXELYN404 + 12 upstream monggosu, zero openhands. Release `v2.12.0` still Latest with all four assets (HTTP 200). Backup bundle: `/tmp/exelyn-babu-before-author-rewrite.bundle`.
- Telegram live telemetry (2026-12-11): `gateway/telegram_live.js` streams thinking (`<blockquote expandable>`), tool activity, terminal output (`<pre><code>`), and answer via throttled `editMessageText` (default 1300 ms, 1200-1500 clamp), HTML-escaped, changed-only, ignores `message is not modified`, and paginates at 3800 chars (hard 4096). Wired in `gateway/telegram.js` with `stream:true` + `onEvent`/`onToken`; fallback typing/send remains if start fails. Env: `TELEGRAM_LIVE_STREAM`, `TELEGRAM_STREAM_INTERVAL_MS`, `TELEGRAM_STREAM_MAX_CHARS`. Tests: `test/telegram-live.test.js`; 56 related agent/stream tests pass; eslint clean. Commit `0d6e637` (not pushed).
- Release v2.13.0 (2026-12-11): Telegram live telemetry. `package.json`/`.version` 2.13.0; `scripts/sync-release-docs.js` now syncs README.md and README.id.md; release assets built with `bash scripts/build-release.sh` (linux/termux 46,449,742 bytes, sha256 `3e0fd058...`). Main pushed `43377b1`; tag `v2.13.0` pushed. GitHub release `v2.13.0 — Telemetri Telegram live` is Latest, all 4 assets HTTP 200; old `v2.12.0` release/tag deleted. Latest installer serves `VERSION=v2.13.0`.
- Telegram community automation (2026-12-11): `gateway/telegram_publisher.js` (HTML-safe publisher, release/admin templates, CLI, 429 retry) and `scripts/telegram_bootstrap.js` (idempotent forum bootstrap, close/pin). `telegram_topics.json` maps `@exelynagentcommunity` (`-1005897833836`): kenalan 4, general 1, rilis_update 5, artikel 7, tanya_jawab 9, skill_agent 10, self_host 11, mcp_tools 12, log_admin 13; guide message 15 pinned, admin test message 16 sent. Gateway auto-welcomes in kenalan and only responds in group topics from `TELEGRAM_RESPONSE_TOPICS` (default `tanya_jawab`). Permanent Major Release Protocol in `AGENTS.md`; local ignored copy `.openhands/microagents/repo.md`. Commit `7e19b84` (not pushed).
- Telegram topic content (2026-12-11): `scripts/telegram_seed_topics.js` / `npm run telegram:seed` seeds all 9 topics idempotently (`content_message_id` stored in `telegram_topics.json`; `--force` republishes). General (thread 1) sends must omit `message_thread_id`; publisher handles this. Seeded IDs: kenalan 17, general 18, rilis_update 19, artikel 20, tanya_jawab 21, skill_agent 22, self_host 23, mcp_tools 24, log_admin 25. 26 Telegram/release tests pass; lint clean; commit `50f4ae8` (not pushed).
- TUI lag (2026-12-11): `auto_context` synchronously scanned the ~71 MB semantic index (~1.45 s per new input), freezing the TUI. Semantic search is now opt-in (`EXELYN_AUTO_CONTEXT_SEMANTIC=1`); auto-context runs in a persistent worker (`agent/auto_context_worker.js`, `discoverAsync()`), streaming render is tail-bounded (`EXELYN_TUI_STREAM_CHARS`), tool previews no longer split full output, prompt-leak scanning is incremental, repo map cache TTL 5 min, and skills/repo map prewarm after launch. Agent-turn max event-loop delay measured ~6.5 ms; full suite 505 pass; commit `c0a4fb2` local (not pushed).
- v2.14.0 released (2026-12-11): `main` `a6781f7`, tag `v2.14.0`; release "v2.14.0 — TUI lebih responsif" Latest, assets 46,465,112 bytes (sha256 `05cd214e...`), installers 3,417 bytes; old v2.13.0 release/tag removed. Telegram announcement blocked: no bot token/group id in session.
- Telegram credentials are in the gitignored `.env` (0600); bot `@exelyntopics_bot` verified in `@exelynagentcommunity`. Release/admin announcements for v2.14.0 sent (message ids 26/27).

## Diff/render responsiveness (2026-12-11)
- `agent/diff.js` now uses prefix/suffix + unique-line anchors + bounded LCS, with a coarse fallback for huge rewrites. 10k sparse diff ~14-17 ms (was ~3 s); 100k rewrite ~161 ms.
- Diff cards, generic TUI cards, overlays, tool results, and final agent output are bounded. `tui/text.js` long-line wrapping is linear. New env knobs: `EXELYN_DIFF_MAX_CELLS`, `EXELYN_TUI_DIFF_LINES`, `EXELYN_TUI_DIFF_HUNKS`, `EXELYN_TUI_CARD_LINES`, `EXELYN_TUI_BLOCK_LINES`, `EXELYN_TUI_OVERLAY_LINES`, `EXELYN_TOOL_RESULT_CHARS`.
- Full suite 510 pass; commit `cb441cd` local (not pushed). `EXELYN_ENV_FILE` isolates Telegram tests from the real `.env`.

## v2.14.1 release (2026-12-11)
- `main` `531cc0d`; tag/release `v2.14.1` is Latest ("v2.14.1 — Diff dan TUI lebih cepat"). Assets: linux/termux 46,473,184 bytes sha256 `48b62b9a...`; installers 3,417 bytes sha256 `3fe13bc9...`; all latest-download URLs 200.
- Old `v2.14.0` release/tag removed; only `v2.14.1` remains. Full suite 510 pass. Telegram announcement not sent.

## Agent tool-loop latency fixes (2026-12-11, local)
- Root cause: `skill_store.lockedDirs()`/`isLockedPath()` parsed the 464 KB `skills/.usage.json` on every write/command (~1.47 s). `usage()` now caches for 2 s (`EXELYN_SKILL_USAGE_CACHE_MS`) and `saveUsage()` refreshes the cache; warm lookup ~0.2 ms.
- `repo_map.updateFile()` now edits the cached in-memory index instead of invalidating it; disk save is debounced 250 ms with an exit flush. Edit update ~0.2 ms, next summary ~2-3 ms (was ~20 ms + full re-index).
- `repo_map.ensureAsync()` runs indexing in `agent/repo_map_worker.js`, shares an in-flight promise, and loads the finished disk index into the main process. `modern_loop` awaits it before non-fast prompts, so the TUI never blocks on a cold repo scan.
- Skill BM25 stats are cached in a `WeakMap`; TUI prewarms the skill index only when idle (defers while busy/typing). `sandbox.run()`/`run_script` use an async `backendAsync()` docker probe instead of `spawnSync` (up to 1.5 s freeze).
- Full suite 512 pass; targeted lint clean. Streaming render benchmark ~4.7 ms/frame.

## Workspace loop and new-project fixes (2026-12-11, local)
- New `agent/workspace_state.js` inspects the real workspace root, marks an empty root as a valid new-project state, renders a `WORKSPACE STATE` + `TASK CONTRACT` block, and switches `thinking` to `coding-new`/`web-new` phases.
- New `agent/workspace_guard.js` blocks shell access outside the workspace (`ls /`, `find /`, `cat /etc/passwd`, `cd ..`, `$HOME`, `$PWD/..`, output redirects) while still allowing absolute paths inside the root.
- `modern_tools`: `read_file`/`list_files`/`search_files` explain empty/missing files instead of returning blank; empty code/config writes are rejected; repeated empty/missing reads and repeated empty-root lists are capped; `reviewDiff` now calls `require('./diff').applyHunks` (fixes `diff.applyHunks is not a function`).
- Prompt/routing: new-project mode forces write/edit/run tools, blocks read/list before the first file, and keeps a verbatim current-task block. Full suite 518 pass; lint clean. Changes uncommitted.

## v2.15.0 persona + English prompts (2026-12-11)
- `EXELYN.md` is the canonical persona; `agent/persona.js` loads it with `SOUL.md` fallback. It is packaged via `pkg.assets`. Compact mode uses a short `COMPACT_IDENTITY` instead of the full persona, and the fast skill list is capped at 8.
- All agent-facing prompts, tool guidance, guardrails, evidence/judge prompts, and working-memory labels are English. The persona still answers in the user's latest language.
- Bilingual action/blocker detection and `File written:` progress detection keep guardrails working after the English switch. `failed()` also recognizes `Verification failed:`.
- Full suite 521 pass; lint clean. Commit `19b21b0` pushed to `main`.
- Release `v2.15.0` is Latest; assets linux/termux 46,493,659 bytes sha256 `2f0f9da5...`; installers 3,417 bytes sha256 `918786ac...`; latest installer resolves `v2.15.0`; old `v2.14.1` release/tag removed.

## Agent reliability + long-command loop (2026-12-11, local)
- Root causes of slow/stuck turns: provider request timeout 20s, first-token 10s, fallback deadline 30s; heavy `run_command` capped at 120s; repeated successful commands were treated as progress so the stuck detector never fired; no explicit finish action; provider timeouts were treated as hard stops.
- Centralized in `utils/timeouts.js`: request 180s, first token 60s, fallback 240s, command 600s, command max 900s, tool 960s, 2 provider attempts. Router retries transient errors globally before model/provider fallback; provider adapters use the same values. `.env.example` updated.
- `agent/command_jobs.js` adds background jobs (`run_command background=true`) with `command_status`, `command_output`, `command_stop`, `command_list`; long builds no longer block a turn.
- `finish` tool added to JSON and native loops; it runs the completion gate and returns feedback for repair. Prompt now prioritizes preloaded skills before the large skill index and documents the action-observation loop.
- `agent/stuck_detector.js` treats changing command output as progress, but identical repeated output as stuck; recovery triggers after repeated failures/results.
- Verification: full suite 526 pass; targeted tests in `test/agent-openhands-loop.test.js`; commits `be93634`, `439af7e` local (not pushed).

## Continuous autonomy (2026-12-11, pushed)
- Root cause: `maxSteps` (including free-profile 16/24) was treated as a hard cap by `canRecover`/`ensureRecoveryBudget`; auto-continue only ran 2 orchestrator rounds; blocked results cleared the turn checkpoint; checkpoints were written before a tool ran, not after.
- `modern_loop` now treats `maxSteps` as an initial budget, extends JSON/native loops until completion or a real blocker, defaults to unlimited recovery rounds/steps (no cap unless explicitly configured), and keeps a checkpoint after every tool result. `orchestrator` also defaults to unlimited automatic rounds. Optional `EXELYN_HARD_MAX_STEPS` is the only hard cap.
- `finishBlocked` marks recovery-exhausted/terminal-provider blockers non-retryable; max-step blocks remain retryable. Prompt explicitly forbids asking the user to type continue.
- Verification: 531/531 tests pass; JSON/native 30-step simulation, cross-turn checkpoint resume, and default >2-round orchestrator tests pass. Commits `eb5946e` and `8666c2e` pushed to `main`.

## OpenHands-parity recovery audit (2026-12-11, pushed)
- Native loop now treats an empty model response as recoverable instead of returning an unblocked `success:false`; invalid tool args are marked `ok:false` and fed to the stuck detector.
- Stuck detector now matches OpenHands patterns: 3 consecutive non-action observations (monologue), 6 alternating action/observation cycles, repeated action/result, and repeated failures. Recovery runs after JSON/native final gates, plans, invalid actions, unknown tools, and empty finish calls.
- `completionGate` syncs the evidence ledger immediately after verification, so a successful verification is not rejected as stale; successful verification is cached until the next mutation.
- `orchestrator` stops automatic retries after 2 consecutive rounds with no successful-step/observation/file/output progress, while still allowing unlimited rounds when progress continues. Safety-rail blocks are non-retryable.
- Prompt contradictions fixed: JSON uses `final` canonically (`finish` alias), todo updates only on status change, native/JSON batching semantics clarified.
- Verification: 538/538 tests pass; targeted lint/syntax clean. Commit `71644e0` pushed to `main`.

## Latency reduction (2026-12-11, local)
- Root cause measured: a complex native turn sent a 36,000-character system prompt (cap) plus 33 tool schemas (~12.9k chars), and autonomous continuation/recovery defaults were `Infinity`, so turns could keep re-sending that payload.
- `agent/modern_loop.js`: native prompt cap 20,000 chars; compact base prompt by default (`EXELYN_COMPACT_BASE=0` or `EXELYN_FULL_SYSTEM_PROMPT=1` restores full); auto-context 6k, context files 2.5k, preloaded skill body 1.2k, skill index 6/12, repo map 10; max steps 32/16; recovery defaults 8 rounds / 120 total steps.
- `agent/capabilities.js`: default tool budget 20 tools / 8,000 tokens (was 28 / 12,000).
- `orchestrator.js`: automatic continuation default 6 rounds (was `Infinity`).
- Result: complex native prompt 36k -> 20k chars; tool schema ~12.9k -> ~10k chars. Full suite 543/543 pass.

## Web UI + EXEL removal (2026-12-18, local)
- Removed `web/`, `public/`, `agent/exel/`, web/exel/model-intent tests, web scripts and `--web*` flags. UI is TUI/CLI only; setup and `/interface` no longer offer `web`.
- `agent/web_quality.js` is unrelated and kept. Commit `7d24a79` local (not pushed); 964 pass / 1 skipped / 0 fail; eslint 0 errors.

## Android dark mode + desktop mode (2026-12-19, local)
- Dark pages stayed light because `WebContentContext` changed only the theme `isLightTheme`, not the context `Configuration.uiMode`; WebView's `prefers-color-scheme`, native darkening, and page background all read that config. `contentContext()` now always returns the wrapper, which overrides `getResources()`/`getAssets()` with a night-pinned `Configuration`. Theme strings are normalized (`trim().lowercase()`) in `WebAppearance`, `ThemeMode`, `OrbitActivity`, and `OrbitApplication`.
- Desktop mode leaked because one global `DesktopMode.enabled` was applied to every tab and was not reset for unsaved sites. It is now per-domain (`manualDomains` + `lockedHost`), `settleFor` never inherits another domain, `toggleDesktopMode` ignores the home/no-site page, and UA/viewport/metadata/scripts/headers are applied per tab via `OrbitWebView.appliedDesktopMode`.
- `dark_mode.js` is now a fallback only: it skips pages native darkening already handles and inverts pages with `color-scheme: only light`.
- Theme reads are normalized in Compose/widget/settings paths too; `OrbitActivity.syncSystemTheme` uses `onConfigurationChanged(newConfig)`; custom tab reloads on resume when its web dark state changed; UA metadata derives the Chrome version from the actual WebView UA.
- Build/release is verified through GitHub Actions, not a local Gradle install. The hosted `android-actions/setup-android@v3` step fails by default because `sdkmanager tools` was removed; set `packages: ''`. The Kotlin Compose plugin marker on the Gradle portal failed to resolve; `pluginManagement.resolutionStrategy` maps it to `org.jetbrains.kotlin:compose-compiler-gradle-plugin`.
- Release `v1.0.1-orbit` (commit `d76317c`) built and signed successfully: arm64-v8a APK, 39,854,411 bytes, sha256 `7bc9c6d7878fdc252b67818617b2efc63aaa0e1252802a6cbf5e6ae832e699db`. GitHub `releases/download` paths are lowercased: a mixed-case asset name returns 404, so upload release assets with lowercase filenames.
- Compile fixes needed after the edits: `syncSystemTheme(resources.configuration)` in `onResume`, and remove the duplicate `WebAppearance` import in `CustomTabActivity`. Details in `2026-12-19.md`.
- Follow-up viewport fix (1.0.2): setting `useWideViewPort=false`/`loadWithOverviewMode=false` for mobile was wrong. It ignores the page's viewport meta and can use a stale wide layout width before the WebView is measured, producing a desktop-width page that is cropped. Use `true`/`true` for both modes; the page meta gives `width=device-width` on mobile, overview fit prevents cropping, and the desktop UA/script still supplies the wide layout. Applied to tabs, custom tabs, previews, and desktop switches.
- Release `v1.0.2-orbit` is Latest; APK arm64, 39,854,411 bytes, sha256 `9afec2d695c22b1a2744571cf86747b700a21ef70787a73792043a0ee022d318`.
