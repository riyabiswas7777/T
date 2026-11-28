# CHANGES — "✦ AyX updates" system channel

Implemented against the copy at `~/workspace/ayxwa-work/impl/AyXwhatsapp`
(original at `~/workspace/ayxwa-work/extracted/AyXwhatsapp` untouched).
Follows `docs/ANDROID_CONTRACT.md` **except FCM** (this app has no Firebase;
delivery is polling + local notifications — see "Deliberate deviations").

## v312 (8.47, versionCode 311) — header search swap, deleted statuses, background diagnostics

- HEADER: default = "WhatsAyX" title in the pill (double-tap / long-press hidden-chat reveal
  untouched). Right buttons = search + settings (the "+" is gone). Tap search -> the title fades
  out and the search field grows in the same pill (AnimatedContent 220ms); X restores the title.
- SEARCH MODE transparency: results used to start BELOW the header so it looked opaque over
  black; now the list scrolls UNDER the header like the other tabs (blur strip applies).
- DELETED STATUS: the tombstone kept only media, so a deleted TEXT status lost its text and
  showed nothing. Gateway now keeps text / background / music on the tombstone and /statuses
  returns them. UI: "deleted it" sits beside the NAME (list rows + viewer header); the time stays
  under it. Photo/video tombstones use the same label.
- BACKGROUND KILL: Settings > Background & battery > "Connection diagnostics" shows WHY Android
  stopped the process (ApplicationExitInfo history: FREEZER / SIGNALED / LOW_MEMORY / USER_REQUESTED
  ...), battery-optimisation, background-restricted, standby bucket and the gateway /diag - copyable.
- OPTIONAL KEEP-ALIVE: "Keep connected (silent notification)" (OFF by default - v307 user order).
  ON = NodeService runs as a foreground service with an IMPORTANCE_MIN silent notification, the
  only reliable way to stop Android freezing/killing the connection. Manifest: NodeService now
  declares foregroundServiceType=specialUse. "Run in background" row text corrected (it never
  showed a notification any more).

## v311 (8.46, versionCode 310) — reconnect fix, header v2, DP, dialogs

- RECONNECT (root cause): my v308 changes made the watchdog treat 2 minutes of silence as a
  zombie (v304 had set 4 min on purpose) and zeroed the activity clock on every app resume,
  so the socket was restarted for no reason. Fixed in nodejs-project/main.js: zombie limit back
  to 4 min (own const), no clock hack, /ensure-live probes with ONE retry before it declares
  the socket dead, never piles a reconnect on one already running. Background probe is faster
  (idle 30s, every 15s) so a really dead socket is found sooner.
- NOTIFICATION DELAY: NodeService probes the WhatsApp socket as soon as the /events stream
  (re)connects (process came back) instead of waiting for the next tick; plus the faster probe.
  Without a foreground service Android can still freeze the process - that part is the OS.
- UPDATE DIALOG: release JSON without "force" defaulted to forced (no Later button, could not
  dismiss) -> default false. Card is opaque. The battery-optimization system sheet was opened on
  EVERY launch (even over the update dialog, causing pause/resume + reconnect probes) -> asked once.
- OWN DP: /dp returned 404 when the socket was not open yet (= "no picture") and the app never
  asked again. Now 503 (retry) + Avatar(retry) for header/profile, normalised jid, image->preview
  fallback, LID fallback for own number, cache invalidated for the normalised jid on change.
  /diag shows dpErr.
- HEADER v2: pill is the SEARCH bar ("Search WhatsAyX", type in place), right buttons = new chat (+)
  and settings. No sheen/glow; tint + blur follow Settings > "Chat header blur" (Off..40dp);
  settings/profile headers are more transparent. The old search box under the header is hidden
  when the floating header is on.
- SCROLL BLUR v2: true crossfade (strong -> soft -> sharp); the sharp content is no longer drawn
  under the blur, which removed the glow around bright avatars/emoji.
- ANIMATION STYLE dialog: new md styles (Fade+Scale, Slide Bottom, Slide End, Fragment) in the list
  and wired into screen transitions + tab settle; dialog is opaque and scrollable.

## v310 (8.45, versionCode 309) — floating glass header + scroll blur

Reference: user's Revolut-style screenshots/video (layout + behaviour only; all code original).
- NEW AyxHeader.kt: AyxHeaderSettings (prefs "ayxheader"), AyxGlassCircle / AyxGlassPill /
  AyxFloatingHeader, Modifier.ayxGlass, Modifier.ayxTopBlur.
- HOME header (settings/profile/new-chat too): [profile avatar] [WhatsAyX title pill]
  [search circle] [settings circle]. Title keeps the double-tap hidden-chat reveal; avatar
  tap = profile, long-press = account switcher; back circle on sub-screens; search mode
  shows a close circle. No bar behind it - glass pieces float over a blurred strip.
- CHAT header: [back circle] [avatar + name/presence pill] [menu circle]; selection mode
  header unchanged.
- SCROLL BLUR: content scrolling up under the header is blurred progressively (2 passes,
  gradient-masked) on home and chat. GraphicsLayer + RenderEffect, no library; Android 12+
  only (older: normal content, no crash).
- SETTINGS: Chat style -> "Floating header": Floating glass header ON/OFF (OFF = the old
  v307 header + old chat pill), Blur content under header ON/OFF, blur strength 8/12/18/24dp.
- Old headers kept as the OFF fallback; splash, status bar and v309 animations untouched.

## v309 (8.44, versionCode 308) — animation system replaced

Source: COMPLETE_ANIMATION_A2Z.md (parameters; original code, no third-party assets).
- NEW AyxAnimations.kt: AyxAnim specs (200ms fade+scale 0.8->1, slide-bottom 50% + fade,
  FAB scale+fade, shake 550ms, tab wobble +-1.2deg/200ms, splash reveal 400ms, status icons,
  chart loading, confetti, shimmer + header skeleton, balance header). Lottie replaced by
  Canvas drawing (no new dependency).
- NEW res/anim (54), res/animator (14), res/interpolator (6), AVD arrow bounce. Every
  resource is prefixed ayx_ so nothing overrides appcompat/material/fragment resources.
  Only parameters fully listed in the md were generated; checkbox/radio path-morph
  anims, truncated entries and Lottie JSONs are not in the md and are not included.
- REMOVED old animation: v308 AyxMotion.kt (press-scale + AyxFab), per-style bubble
  pop/smooth/slide/fade tracks in MessageMotion.kt, old screen-transition curves
  (ayxTransitionFor: 300/320ms FastOutSlowIn zoom/slide/scale), Zoom/Smooth/ScrollFade
  durations. All of them now use the md values (screen styles map to md anims).
- Wired: chat bubbles (fade+scale), screen transitions, jump-to-latest FAB (scale+fade),
  reply box (slide-bottom+fade), expandable cards, list fade-in (md fade_in_fragments).
- Settings pages/prefs are unchanged; Message Motion style/speed choices are now
  ignored (single md animation), master switch + Off still work.
- Splash/header/status bar untouched.

## v308 (8.43, versionCode 307)

- STATUS BAR GREY BAND: Theme.WAGateway (Light parent) showed its default #757575
  status bar until Compose's SideEffect ran. Bars are now transparent at THEME
  level (values + values-v29: statusBarColor/navigationBarColor transparent,
  enforceStatus/NavigationBarContrast=false, cutout shortEdges) + SideEffect
  disables contrast enforcement. enableEdgeToEdge() NOT re-added; header code untouched.
- LIVE MESSAGES: poll used getMessages()/getChats() that returned emptyList() on ANY
  error, wiping the UI and marking dataRev as fetched (no retry until the next change).
  Now nullable variants: a failed fetch keeps the last good list and retries next cycle.
- NO-FGS LIVENESS: onResume -> POST /ensure-live on both gateways (iq-ping probe, forced
  reconnect if the socket died while frozen). New GET /diag (ws state, idle, last upsert,
  last close code) logged to logcat tag AyxDiag. Watchdog zombie idle 4min -> 2min.
- CACHE: save throttle 10s -> 3s, forced on onStop, MAX_MSGS 500 -> 2000.
- MOTION: AyxMotion.kt (tokens + ayxPress/ayxPressClick, iOS press-scale 0.985 on chat
  rows) and AyxFab/AyxSmallFab (0.95/0.92) on all FABs. FGS intentionally NOT restored (v307 user decision).
- .gitignore: .env.local, *.jks, *.keystore, keystore.properties.

## v307 (8.42, versionCode 306)

- **HOME HEADER STILL "SEPARATED" IN v306 — REAL ROOT CAUSE FOUND.** The
  v303/v306 revert was faithful: v295→v306 header code is identical. The
  bar's only container was a StyledSurface filled with the PAGE
  BACKGROUND at ayxGlassAlpha(0.80) = 0.50 under the default/persisted
  blur setting, and StyledSurface's glassmorphism branch (persisted
  UiStyle) multiplies face alpha ×0.55 → ~0.27 of the exact page colour:
  invisible on a black theme at rest. The visible remains (bare avatar,
  bare centred title, the actions row's own 0.06-alpha pill) ARE the
  "separated layout" in the user's screenshots (measured: status band
  #757575 = the LIGHT platform parent theme's grey showing where the
  sheet should read; app bg #0F1012). Fix: same v8.30 geometry and
  TopAppBar content, but the sheet is now a plain Surface with FIXED
  parameters, so no persisted style/blur/theme state can hide the pill
  again. Style (user order, from his exteraGram BlurBGMessage plugin,
  spec extracted from its dex): frosted glass on the home pill ONLY —
  surfaceContainer tint @ 0.50 (the plugin's ~50% theme tint), the app
  glass branch's diagonal sheen, and a 1dp white @ 0.28 (0x48) outline,
  both themes. Honest limit: the app has no true backdrop-blur sampler
  (StyledSurface glass = alpha + sheen; BlurHelper blurs a provided
  background layer, a Scaffold topBar has none), so the list behind the
  pill is tinted, not blur-sampled — a real backdrop blur would need a
  new dependency (e.g. Haze), flagged for the user's decision.
- **NOTIFICATIONS ~15-25s LATE IN v306 — NOW EVENT-DRIVEN.** The FGS
  worked, but NodeService's poll re-fetched and re-parsed the FULL
  200-message feed (base64 thumbs, org.json) for BOTH accounts every
  cycle, then slept 4s: effective period 15-25s. Also, a cache-miss DP
  fetch (3 retries, up to 20s timeouts) ran BEFORE notify. Fix: the
  gateway pushes each incoming message to NodeService the moment it is
  stored (GET /events NDJSON stream, replay-on-connect via ?since=,
  emitted in handleMessagesBatch right after remember(), before any
  auto-read/AI work); NodeService posts on receipt (designed latency
  sub-second), DP from the disk cache only, message-id dedupe shared
  with a 15s since-based reconciliation poll (kept as fallback, also
  carries the send-queue flush + AyxSync tick). /messages?since= added.
- **BOTH PERSISTENT NOTICES REMOVED (user order "Dono hata de").**
  The user saw the two v306 foreground-service notices ("WhatsAyX —
  Connected" + "Account 2 connected"), was told plainly that removing
  them means the services can die and the delay returns (v292 state),
  and still ordered full removal. So: NO foreground service and NO
  persistent notification for the gateways — NodeService and
  Gateway2Service are plain background services again (startForeground
  calls, startForegroundService starts and the manifest
  foregroundServiceType/specialUse declarations from v306 all removed;
  stopWithTask=false kept — not an FGS attribute). Behaviour split:
  while the process is alive, both accounts connect and notifications
  are event-driven/instant (above); if the process is killed,
  notifications wait until the app next runs — the accepted
  consequence of this decision. BroadcastService is untouched (its
  transient broadcast-progress FGS is separate and pre-existing).

## v306 (8.41, versionCode 305)

- **NOTIFICATIONS ONLY ARRIVED AFTER OPENING THE APP (user report 2026-11-19 20:07 IST).**
  Root cause: since v292 the gateway services (NodeService, Gateway2Service)
  were PLAIN background services (the "AyX running" foreground notice had
  been removed on user order). A plain background service dies with the app
  process (recents swipe / Doze / OEM cleaner), and on Android 12+ it
  cannot restart itself from the background — `startService` throws
  `BackgroundServiceStartNotAllowedException` — so the START_STICKY /
  onDestroy / alarm restarts were best-effort and the gateway (Node socket
  + the 4 s notification poll loop) stayed dead until the user reopened
  the app. Everything received in that window only surfaced on reopen.
  Fix: both services are FOREGROUND services again (manifest
  `foregroundServiceType="specialUse"` + `stopWithTask="false"`, the
  already-declared FOREGROUND_SERVICE / _SPECIAL_USE permissions),
  started via `startForegroundService`, calling `startForeground` first
  in `onStartCommand`; restarts go through the same path (the exact-alarm
  NodeRestartReceiver delivery is exempt from the Android 12+ background
  FGS-start ban). The notice is the quietest Android allows: a dedicated
  IMPORTANCE_LOW channel, no sound, no badge
  (`NotificationHelper.gatewayNotification`). This deliberately reverses
  the v292 "no persistent notice" choice — on modern Android there is no
  other way to keep a gateway alive; WhatsApp itself runs one.
- **RAW BLOB AS MESSAGE TEXT (same report — a 54-char "AQ.…" string shown
  as a chat's last message and in its notification).** Root cause: the
  gateway's `extractText` falls back to `deepText`, a heuristic harvester
  that returns the first string found under keys like text/caption/title
  at ANY depth of the message object; for uncommon message types that is
  an encoded protocol payload (base64/base64url), not user text. Fix
  (gateway, `nodejs-project/main.js`): `looksLikeOpaqueBlob` — a single
  long token of encoding characters with a mixed-case + digit mix is
  never text; `deepText` no longer descends into `messageContextInfo` /
  `senderKeyDistributionMessage` / `deviceListMetadata` and rejects blob
  candidates; `extractText` blanks a blob body/footer; `enrichMedia`
  captions go through `cleanText`; entries already stored on disk with a
  blob text are healed (blanked → media placeholder) on load, for both
  messages and statuses. App-side backstop with the same heuristic
  (`GatewayClient.isOpaqueBlobText`) in the chat-list preview and the
  notification poll, so even a cached blob never renders. Also defensive:
  a hung `groupMetadata` can no longer stall a group chat's processing
  queue (4 s race; the subject backfills from cache).
- **HOME HEADER BROKE AFTER APP RESTART (same report — correct right
  after the update, ruined after restarting: avatar / title / action
  icons floating as separate pieces instead of the single v8.30 glass
  pill).** Root cause: the v304 header "overlap fix" cluster — Scaffold
  `contentWindowInsets = 0`, `WindowInsets.statusBars` on the
  CenterAlignedTopAppBar, the -4dp offset removed, `topBorder = false`
  (new border-skipping-top drawing), plus `enableEdgeToEdge()` and the
  window-background drop in onCreate. v303's header (the exact v8.30
  build the user approved) had none of it. Fix: the whole cluster is
  reverted — the header block, Scaffold insets and startup window
  behaviour are byte-for-byte v303 again (v305's splash-exit NPE fix,
  myJid seeding, isSessionActive and the connection hardening all stay).
  StyledSurface keeps its `topBorder` parameter (default = full border);
  nothing passes `false` anymore.

## v305 (8.40, versionCode 304)

- **STARTUP CRASH FIX (user-reported 2026-11-19 00:23 IST, Nothing Phone / Android 17, v304).**
  `java.lang.NullPointerException` in the v304 Orion M3 splash exit listener
  (`MainActivity.onCreate$lambda$25$lambda$24`, `S.d.onSplashScreenExit`).
  Root cause: `SplashScreenViewProvider.iconView` is NULLABLE — the OS returns
  null when the splash has no icon view — and the v304 listener called
  `p.iconView.animate()` with no null check and no try-catch at all (the
  `runCatching` in the fix doc was never actually in the code), so the NPE
  crashed the app on splash exit. Fix: `p.iconView?.animate()?.let { ... }`
  (icon scale only when the icon view exists), the whole listener body in an
  explicit `try { ... } catch (t: Throwable) { runCatching { p.remove() } }`,
  and `withEndAction { runCatching { p.remove() } }` — `p.remove()` is now
  always called even if animation setup throws. Orion M3 behaviour unchanged
  when the icon view exists (1.6x scale, 320ms, PathInterpolator
  0.3/0/0.8/0.15, view alpha fade). Nothing else changed.

## v303 (8.38, versionCode 302)

- **v8.30 home header RESTORED verbatim (user order 2026-11-18 21:04 IST — v302 got it WRONG).**
  v302 replaced the pill style with a solid rectangular bar + left-aligned title; the
  user says that is wrong — the v8.30 header had the "WhatsAyX" name in its v8.30 place
  AND a TRANSPARENT pill style. Restored from the v295 commit (`deeb05a`, vc 294,
  8.30) byte-for-byte: glass header — page background at 0.80 glass alpha
  (`ayxGlassAlpha(0.80f, BlurElement.NAVIGATION)`), rounded bottom corners 26dp,
  -4dp offset, `CenterAlignedTopAppBar` (CENTERED bold "WhatsAyX" title, double-tap
  broadcast reveal), avatar (tap = profile, long-press = account switcher) /
  back button navigation icon, and the search/settings icons inside a pill container
  (`uiShapeFor(22)`, onSurface 0.06 alpha). Bottom nav is back to the FLOATING
  rounded glass pill overlaid on the content (`uiShapeFor(30)`, surface at 0.92 glass
  alpha, 14dp shadow, 1dp 0.08-alpha border, 12dp bottom gap, two 104dp Home/Status
  columns) with an empty Scaffold `bottomBar = {}`. The chat screen header
  (locked `ChatGlassHeader`) is untouched — the restored topBar only renders when
  `openChat == null`, exactly as in v8.30.
- **KEPT from v302 (user did not complain about these):** Orion-store splash screen
  (`ic_splash.xml` / `ic_splash_animated.xml`, system splash, 900ms) and the data
  reload + lag fix (poll assigns only on real change; no forced splash hold).

## v302 (8.37, versionCode 301)

- **ORIGINAL home header restored, pill style removed (user order 2026-11-18 20:30 IST).**
  The chats-list home header is back to the classic WhatsApp AyX layout:
  a single full-width rectangular bar, flush to the notification bar
  (solid page background, no glass, no rounded bottom, no -4dp offset),
  title "WhatsAyX" on the LEFT, plain search/settings icon buttons on
  the right — no pill container around the actions, no centered title.
  The bottom nav is the same treatment: a full-width rectangular bar
  docked at the bottom (solid surface, no rounded corners, no floating
  glass pill, no gap), now in the Scaffold `bottomBar` slot so the FAB
  docks above it. Home/Status tabs keep the same icons, labels and tap
  behaviour; the title double-tap (broadcast reveal), avatar tap
  (profile) / long-press (account switcher) and search mode are all
  unchanged. The chat screen header is untouched (permanent lock).
  Reference: git history only goes back to v254, so no pre-pill home
  header could be recovered from it; the restoration follows the
  classic WhatsApp layout + the v188 single-box (one full-width
  rectangular bar) design language.
- **Orion-store splash screen (user order, same message).** The Android
  12 system splash now shows Orion's animated icon, AyX branded:
  `ic_splash.xml` (Orion's exact cookie blob in AyX teal #4DD0C4, white
  AyX X inside) + `ic_splash_animated.xml` (blob springs open while
  turning -120°→0, X pops in — 900ms, hardware-accelerated on the
  RenderThread, no main-thread work). `Theme.WhatsAyX.Starting` points
  at it (was an invisible blank icon); `installSplashScreen()` holds
  only until the local chat cache is ready (capped 1200ms) and fades
  out in 250ms. The Compose splash is now a static brand screen (blob
  + AX emblem + name, no entrance pops) — the two infinite transitions
  (continuously-spinning blob, pulsing dots) are removed.
- **Data reload + lag on restart fixed (user report, same message).**
  (1) The 1s poll no longer replaces the whole `messages`/`chats`
  lists on every cycle: it assigns only when the fetched data actually
  differs (structural equality — Msg/ChatInfo are data classes), so an
  unchanged fetch skips the assignment and the merged/sorted list is
  not rebuilt + the LazyColumn not recomposed every second. (2) The
  forced 700ms splash hold is gone — the splash exits the moment the
  disk cache is ready; the Orion system splash carries the launch
  animation. Chats render from the local cache on the first frame and
  live sync replaces them in the background only when they change.

## v301 (8.36, versionCode 300)

- **Launcher icon white-circle fix (user report 2026-11-18 13:05 IST).**
  The 6 new launcher icons (v298) are legacy PNGs; the Nothing launcher
  puts a legacy icon on a white circular background, so the black-square
  icon showed inside a big white circle on the home screen. Fix: each
  icon is now an **adaptive icon** (`mipmap-anydpi-v26/
  ic_launcher_<id>.xml`, 6 files) — background black, foreground the
  512px preview PNG (`@drawable/ic_preview_<id>`). All 6 previews are
  black squares with a circular logo (corner pixel #000000, verified),
  so the launcher's circular mask now shows a clean circle with the
  logo and no white ring. The manifest aliases (`@mipmap/
  ic_launcher_<id>`) resolve to the adaptive XML on API 26+ and fall
  back to the PNG on older APIs; no change to `AppIconManager`, the
  picker, or the icon resources themselves.

## v300 (8.35, versionCode 299)

- **CRASH FIX — Appearance screen crashed on open (v299).**
  `IllegalArgumentException: Only VectorDrawables and rasterized asset
  types are supported` from `painterResource()` in the App Icon picker.
  Root cause: the Default icon's preview was `R.mipmap.ic_launcher`,
  which resolves to the `<adaptive-icon>` XML in `mipmap-anydpi-v26`
  (not a raster image), and Compose `painterResource()` cannot load
  adaptive-icon XML. v298 never crashed because the picker lived in the
  orphaned screen (never rendered); v299 made it reachable, so opening
  Appearance crashed. Fix: Default preview is now the adaptive icon's
  foreground raster PNG (`R.drawable.ic_launcher_teal`). One-line change
  in `AppIconManager.kt`; no change to the picker UI, the toggle, the
  manifest, or the other 6 icons (their previews were already PNGs).

## v299 (8.34, versionCode 298)

- **App Icon picker now reachable — Settings → Appearance → App Icon.**
  v298 put the picker in `AyxAppearanceScreen.kt`, but that screen is
  orphaned (defined, never called), so the picker never appeared in the
  app. Fixed: the picker is now a public Material-themed composable
  (`AppIconPicker()` in `AyxAppearanceScreen.kt`, using
  `MaterialTheme.colorScheme` like the rest of the Appearance hub) and is
  shown in `AppearanceSettings` as a new `SettingsGroup("App Icon")`,
  right after the "Icons" (Icon Style) group and before "Status". Same
  7 icons (Default + 6), same `AppIconManager` toggle — no change to the
  manager, the manifest aliases, or the icon resources.
- **Duplicate Font row removed from Look & feel.** Two rows opened the
  identical font picker (`.ttf` select): "Font" under Look & feel →
  Color & type, and "App font" under Appearance → Font & Emoji. The
  Look & feel duplicate is gone (Material You stays in that group);
  "App font" in Appearance is now the only font entry. No change to
  `FontStore`, the font picker page, or any font behaviour.

## v298 (8.33, versionCode 297)

- **App icons — Settings → Appearance → App Icon.** 6 new launcher icons
  plus the current Default (7 total): AX Aurora, AyX Aurora, AyX Green Glow,
  AX Periwinkle, AyX Periwinkle, AX Green Glow. Picking one swaps the
  launcher icon via a manifest `<activity-alias>` toggle
  (`PackageManager.setComponentEnabledSetting`, DONT_KILL_APP — no restart);
  the choice persists in SharedPreferences (`ayx_prefs` / `app_icon`).
  New: `AppIconManager.kt`, `ic_launcher_<id>.png` in every mipmap density,
  `ic_preview_<id>.png` (512px) in drawable, 6 alias entries in
  `AndroidManifest.xml`, App Icon grid in `AyxAppearanceScreen.kt`.
- **Reconnect fix — no more stuck "Reconnecting…".**
  Gateway `POST /reconnect` no longer calls `sock.logout()` (Baileys
  logout is the destructive unlink, not a reconnect); it now uses the same
  non-destructive teardown `startSocket()` uses (drop listeners, `end()`,
  close ws). `handleConnUpdate` no longer retries a dead session: once
  `needRelogin` is set, `scheduleReconnect` is skipped. The Settings
  status card is honest now: dead session → "Session expired / Scan the QR
  again to link" with a Relink button (existing unlink flow → QR screen);
  QR waiting → "Scan QR to link / Engine up · waiting for QR scan".
  `startSocket()` is now single-flight (concurrent callers share one run).
- **Gateway connection watchdog keeps the WhatsApp socket stable**
  (`nodejs-project/main.js`, every 30s): restarts a socket stuck on
  'close'/'connecting' with no reconnect pending, or an 'open' socket whose
  ws is not OPEN / idle past `PROBE_IDLE_MS` (zombie). Guards: never fights
  `scheduleReconnect`, never runs on `needRelogin`, never during a manual
  `/reconnect`, at most one restart per minute, and never kills a
  healthy-but-slow handshake (stuck state must persist 30s first).
  `keepAliveIntervalMs` and the B+ probe are unchanged — the watchdog
  complements them.

## New files

- `app/src/main/java/ayx/whatsapp/group/AyxModels.kt`
  `Announcement`, `AyxStatus`, `SyncCursor` (+ `NO_CURSOR`), ISO-8601 parsing
  via `SimpleDateFormat` (works on minSdk 24, no desugaring), `relativeTime()`
  ("5m ago", "Yesterday", …), JSON parse/serialize helpers using the app's
  existing `org.json` style.
- `app/src/main/java/ayx/whatsapp/group/AyxGroupApi.kt`
  Raw-`HttpURLConnection` client (same style as `GatewayClient`), base URL
  `https://api.imayx.in` (public hostname — **not a secret**).
  `register()` → `{installation_id, access_token}`;
  `bootstrap()` → announcements + statuses + cursor;
  `sync(cursor)` → upserts/deletes + new cursor;
  `rotateToken()`. 15s timeouts; exponential backoff 2s/4s/8s (max 4 tries) on
  network errors and 5xx only; 429 honors `Retry-After` (capped 120s);
  401 `{"code":"installation_revoked"}` throws `InstallationRevokedException`
  (never retried). **The token is never logged or put in error messages.**
- `app/src/main/java/ayx/whatsapp/group/AyxGroupStore.kt`
  `EncryptedSharedPreferences` (`androidx.security:security-crypto`,
  AES-256-GCM, `MasterKey` AES256_GCM) holding `installation_id`,
  `access_token`, sync `cursor`, `last_sync_at`. Cursor is persisted **only
  after** content writes succeed (enforced by callers). `wipe()` clears creds.
- `app/src/main/java/ayx/whatsapp/group/AyxGroupSync.kt`
  Sync engine, serialized with a coroutine `Mutex`:
  first-run `register → bootstrap → persist`; later `sync(cursor)` applying
  upserts/deletes idempotently by id, persisting cursor only after the JSON
  files land. Content cached in app-private `files/ayx_group/`
  (`announcements.json`, `statuses.json`) for offline reading.
  401-revoked → wipe + re-register + bootstrap (once). Status images:
  Bearer download, `https://api.imayx.in/`-only URLs, 25MB per-file cap,
  25MB total cache cap with oldest-first eviction, atomic temp-file writes.
  `foregroundSync()` — debounced 5-minute foreground trigger.
  `latestSnippet()` — latest announcement title for the pinned chat-list row.
- `app/src/main/java/ayx/whatsapp/group/AyxUpdatesWorker.kt`
  WorkManager `CoroutineWorker`, periodic every 15 min,
  `NetworkType.CONNECTED`. Runs `syncNow()`; notifies once per newly arrived
  announcement via `NotificationHelper.notifyUpdate()`. Idempotent: sync only
  reports announcements not previously known, so re-runs never re-notify.
  Retries transient failures up to 3 attempts, then waits for the next period.
- `app/src/main/java/ayx/whatsapp/group/AyxUpdatesScreen.kt`
  Compose Material3 screen: app bar "✦ AyX updates" (back + sync-now),
  announcement cards (title, body, relative time), statuses section
  (text + cached images), "Last synced …" footer. Requests
  `POST_NOTIFICATIONS` on first open (Android 13+). Syncs on open; works
  offline from cache.
- `app/src/main/res/drawable/ayx_updates_avatar.png`
  Real channel avatar (purple ✦ sparkle). Replaced the earlier vector
  placeholder — nothing to do.

## Modified files

- `app/src/main/java/ayx/whatsapp/MainActivity.kt` (surgical, existing
  behavior untouched):
  - Imports: `PushPin` icon, `painterResource`, `ayx.whatsapp.group.*`.
  - `handleDeepLink()`: honors `open_ayx_updates=true` intent extra →
    `AppNav.pendingOpenAyxUpdates`.
  - `onCreate()`: `AyxUpdatesWorker.enqueue(applicationContext)` (KEEP policy).
  - `onResume()`: `AyxGroupSync.foregroundSync()` (debounced 5 min).
  - `GatewayApp`: new `showAyxUpdates` nav state; `LaunchedEffect` opens it on
    notification tap; `BackHandler` + app-bar back button close it first;
    content `when` gains a `showAyxUpdates` branch (before link/settings).
  - `ChatsWithStatus()`: threads `ayxSnippet` / `onOpenAyxUpdates` through.
  - `ChatList()`: ONE pinned row at the very top — avatar drawable,
    "✦ AyX updates" (bold), snippet = latest announcement title or
    "Official updates from AyX", pin icon. Tap → updates screen.
    **Plain `clickable`, no `combinedClickable` — no long-press menu, no
    mute/block/hide/delete, no ChatFlags interaction.** Empty-state text
    preserved (now renders below the pinned row).
  - `StatusScreen()`: prepends a locked "✦ AyX" ring (avatar drawable, green
    ring, lock icon, tap → updates screen). **No `StatusFlags` checks, no
    long-press menu** — mute/hide/lock can never apply to it.
  - Nothing else changed: row rendering, `ChatFlags`, `StatusFlags`,
    conversation screen, bubbles, navigation all byte-identical in behavior.
- `app/src/main/java/ayx/whatsapp/NotificationHelper.kt`:
  - `AppNav.pendingOpenAyxUpdates` state.
  - New channel `ayx_updates` ("AyX updates", `IMPORTANCE_HIGH`).
  - `notifyUpdate(announcementId, title, body)`: BigTextStyle, tap →
    MainActivity with `open_ayx_updates=true`, stable id per announcement
    (re-delivery updates, never stacks). **Deliberately skips
    `ChatFlags.isMuted`** — this is a system channel, not a chat JID.
- `app/build.gradle.kts`:
  - New deps: `androidx.security:security-crypto:1.0.0`,
    `androidx.work:work-runtime-ktx:2.9.0`.
  - Release: `isMinifyEnabled = true` + `proguard-rules.pro` (see below).
- `app/proguard-rules.pro`: conservative keeps — `-keep class ayx.whatsapp.**
  { *; }`, explicit JNI keep for `NodeBridge.native*`, keep for
  `AyxUpdatesWorker`'s constructor, keeps for Compose / coroutines / zxing /
  emoji2 / security-crypto / work-runtime. Documents why there is **no
  certificate pinning** (Cloudflare Tunnel edge certs rotate).

## Deliberate deviations from ANDROID_CONTRACT.md

1. **No FCM.** The app has no Firebase and none was added (per task). Push
   delivery = WorkManager polling (15 min) + local notifications. Sections 6–7
   of the contract (FCM token, data-message payloads) do not apply.
2. **No Room.** The contract suggests Room tables; this app has no Room and
   adding it for two small lists was disproportionate — content is cached as
   JSON files in the app-private files dir with the same cursor-after-write
   guarantee. (User private messages / replies UI from contract §5 is out of
   scope for this task and was not built.)
3. **POST_NOTIFICATIONS at launch kept.** The app already requests it in
   `onCreate`; removing that would regress message notifications. It is now
   *also* requested on first AyX-updates open (no-op if already granted).
4. **No certificate pinning.** `api.imayx.in` is served through a Cloudflare
   Tunnel; edge certificates rotate, so pinning would break the app. Standard
   Android CA trust is used (same as the app's other api.imayx.in calls).

## USER ACTION REQUIRED

1. **Gradle sync.** Two new dependencies were added (`security-crypto`,
   `work-runtime-ktx`). Open the project and let Gradle sync / download them.
2. **Avatar PNG — DONE.** The real `ayx_updates_avatar.png` is in place
   (`res/drawable/`); the temporary vector placeholder was removed.
3. **No Firebase needed.** Nothing to configure — there is deliberately no
   `google-services.json`, no FCM code, no new manifest entries. `INTERNET`,
   `ACCESS_NETWORK_STATE`, and `POST_NOTIFICATIONS` were already declared.
4. **Build + test checklist** (no SDK was available here — code was
   hand-reviewed only):
   - [ ] `./gradlew :app:assembleDebug` compiles (new deps resolve).
   - [ ] Fresh install → open "✦ AyX updates" → registration happens silently;
     announcements/statuses appear; `POST_NOTIFICATIONS` requested once.
   - [ ] Chat list shows the pinned "✦ AyX updates" row on top; long-press on
     it does nothing (no menu); tap opens the screen; back returns.
   - [ ] Status tab shows the locked "✦ AyX" ring first; long-press does
     nothing; Status mute/hide cannot affect it.
   - [ ] Publish an announcement in the admin panel → within ~15 min a
     notification arrives; tap opens AyX updates; no duplicate notifications
     on subsequent syncs.
   - [ ] Revoke the installation in the admin panel → next sync wipes and
     re-registers silently (check logcat for `InstallationRevokedException`
     handling, no crash).
   - [ ] Airplane mode → screen still shows cached content with "Last synced …".
   - [ ] `./gradlew :app:assembleRelease` with R8 — if the release APK
     misbehaves, set `isMinifyEnabled` back to `false` in
     `app/build.gradle.kts` and report it.
   - [ ] Confirm no token/secrets in logcat during sync (grep `access_token`).
5. **Security posture.** Zero secrets in code — only the public
   `https://api.imayx.in` base URL. The per-install token lives in
   EncryptedSharedPreferences, is never logged, and all admin-side
   enforcement (revocation, blocking) stays server-side. The channel cannot
   be muted/blocked/hidden from inside the app by design (product decision
   recorded per the owner's request).

## Fix 2026-10-11 (build #124)
- `AyxGroupStore.kt`: `MasterKey` (singular) does not exist in
  `androidx.security:security-crypto:1.0.0` — verified against the published
  AAR, which ships only `MasterKeys` (plural). Switched to the 1.0.0 API:
  `MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)` + the
  `create(fileName, masterKeyAlias, context, …)` overload. Same AES-256
  security properties, no behavior change.

## G: send-path hardening (follow-up)
- forward, editmessage, status/post, status/text, status/voice now use ensureLive() (zombie-safe) instead of a passive connection check.
- Baileys pinned as an npm alias (npm:baileys@7.0.0-rc14) so the pin resolves even if the scoped package lags the unscoped one; imports of '@whiskeysockets/baileys' unchanged.

## H: status composer keyboard fix
- Status photo/video composer: dialog is now edge-to-edge with ADJUST_RESIZE; the caption row is lifted by WindowInsets.ime (manual detector kept as fallback). Media stays fixed, only the controls row rises.

## I/J: media tick + viewer headers
- Node remember()/handleUpdates: a late echo merge can no longer reset a sent message's status to the clock icon; receipts that arrive before the entry exists are kept and applied (fixes "photo read but still shows clock").
- Chat photo/video viewer: new ViewerTopBar — frosted rounded box starting behind the notification bar with round back/download/share/3-dot buttons (3-dot: Forward, Copy caption, Download, Share). Viewer dialogs are edge-to-edge.
- Status viewer: window forced edge-to-edge, opaque black, no dim; header block has a solid black background from the notification bar down (no status-list row leaking through the top).

## K: viewers as in-window overlays
- Status viewer + chat photo/video viewers are no longer Dialog windows (some phones lay Dialogs out inside the status/nav bar zones, so the screen underneath — status-list ring on top, Home/Status bar at the bottom — showed through). They are now opaque black top-z overlays inside the edge-to-edge activity window, with a touch blocker, BackHandler and white system-bar icons while open.

## L/M: status composer + fake views
- Status composer is an in-window overlay (not a Dialog): caption + green send row now sits above the keyboard (real IME inset + 10dp gap); previously it hid behind the keyboard so a status with a caption could not be sent.
- Composer header actions are icons: Crop (photo) / Trim (video) / Music (both, turns green when a song is set) + audience. "Edit image with AI" chip removed; text chips "Crop/Trim/Sound/Add music" removed from the preview.
- Node message-receipt.update: a status view = READ/played receipt only. Delivery receipts (and the Date.now() fallback) no longer create fake "Viewed by" rows.

## N: build fix + short status toast
- Added missing icon imports (Crop, ContentCut, MusicNote) that broke compileReleaseKotlin (#441).
- Status upload success toast is now just "✅ Status uploaded" (was "sent id=… to N contacts"); failures still show the error.
