<p align="center"><img src="docs/assets/icon.png" width="160" alt="VSekat icon"></p>

# VSekat — Virtual Space

**Satu HP, banyak ruang.**

VSekat runs apps inside isolated virtual spaces on one phone: each space
has its own data directory and identity, without registering duplicate
packages with the system. It is a rebranded, further-developed fork of
[Blacks-BlackBox](https://github.com/Black00Z/Blacks-BlackBox)
(Apache-2.0), itself part of the BlackBox / NewBlackbox lineage. See
[NOTICE](NOTICE) and [docs/upstream-readme.md](docs/upstream-readme.md)
for upstream attribution and history.

- Package: `com.vsekat.space`
- Version: 0.1.0 (initial VSekat baseline, upstream v4.9)
- ABIs: `arm64-v8a`, `armeabi-v7a` (no x86/x86_64 — the engine is ARM-only)
- minSdk 21, targetSdk 30 (see Known gaps), compileSdk 35

## Inherited features (upstream, as-is)

- Android 14+ support, Android 16 network/compatibility hardening
- Work Profile support
- APKS / split APK installation, including components declared only
  in split manifests (definitions_in_split apps such as Chrome, whose
  MAIN/LAUNCHER alias lives in a split); older clones missing their
  launcher are healed on load
- Backup / restore / cloning via `.00z` packages, with or without app data
- Virtual Android IDs stable between launches
- Per-virtual-process WebView data directory
- Freeze / auto-freeze
- Spoofing: randomized coherent identity per space (Generate button;
  whole real-device presets, never mixed fields, fresh serial +
  SecureRandom Android ID, stable until regenerated; manual edit is
  Advanced-only). Applied surfaces: Build
  manufacturer/brand/model/device/product/fingerprint/serial,
  ro.product.*/ro.build.fingerprint/ro.serialno, Settings.Secure
  Android ID, per-space WiFi MAC/BSSID (wifi hook) and Bluetooth
  MAC (IBluetoothManager getAddress + Settings.Secure
  bluetooth_address). Not covered yet: advertising ID, app set
  ID, Widevine, IMEI, locale/timezone, GPU/sensor/ABI
- Clone details (long-press a guest → Clone details): real storage
  breakdown (Total/App size/User data/Cache from the virtual paths;
  Clear Cache/Data live on the guest's home menu, not duplicated
  here), plus this space's Device Info (Android Id, Bluetooth Mac,
  Wifi Mac, Serial, model, fingerprint) with Randomize, Reset,
  inline Advanced manual edit (every applied field:
  manufacturer/brand/model/device/product/fingerprint/serial/
  Android ID/Wifi Mac/Bluetooth Mac, format-validated, expandable
  below Device Info) and copy. Spoofing has no separate
  home overflow entry or Settings screen; Clone details is its one
  place
- Clone version sync: update the original app outside VSekat and the
  clone follows — on list refresh a guest whose host versionCode is
  newer is updated to the host APK, preserving space data and
  spoofing profile. Guests installed from a local file with no host
  original stay as they are; in-guest install prompts are answered
  with that guidance instead of leaking to the host installer
- Port forwarding per guest (Clone details → Port forwarding), like
  `adb forward`: guests share the host network namespace, so a guest
  server port collides with the same app outside the space (e.g. Sky
  Browser MCP). A forward exposes a chosen host port relaying to
  127.0.0.1:<guest port>; loopback-only by default, LAN binding is an
  explicit opt-in, status is shown in Clone details, and the forward
  stops itself when the guest stops
- Add App picker filter All / User / System (search combines with
  the filter); System is bundled apps (FLAG_SYSTEM or
  FLAG_UPDATED_SYSTEM_APP, or a system-partition source), so updated
  bundled Chrome appears under System/All and not User. System is a
  complete index: every bundled package is listed alphabetically with
  its package name, including non-launcher and disabled components
  (Analytics, WebView, Setup, shared libraries); no launcher or ABI
  requirement hides a system package
- File picker import/export inside a space: Storage Access Framework
  document URIs (Downloads, ExternalStorage, Media, MTP documents
  providers) pass through to the host system providers with the host
  package as caller, because the picker grant is issued to the host;
  no storage permission is needed for picker-chosen files
- Fake location
- Google Play services per space via GMS Manager (host GMS/GSF/
  Play Store installed as virtual system packages, split APKs
  included; guests then see Play services as installed). Guest
  identity is rewritten to the host uid's package for system
  services that check package ownership (clipboard, usage stats,
  telephony registry, GMS/vending content providers, broadcasts
  as USER_ALL), so Chromium guests survive window-focus clipboard
  reads and GMS does not crash-loop on standby/broadcast checks
- Host UI: Material 3 (Views, existing material library — no Compose
  rewrite, no extra UI libraries), neutral near-black / dark-grey surfaces with a
  teal-blue accent (light: neutral bright, same accent), vector
  icons only; compact home grid with an add-app FAB
- Settings: search on top (filters title+summary, matching categories
  auto-expand, clearing restores), collapsible categories
  (General / Appearance & updates / Compatibility / Support / About,
  expand state remembered, General open by default), full-width rows
- Theme: Follow system (default), Light, or Dark
  (Settings → Theme; legacy dark-mode switch migrates:
  on → Dark, off/absent → Follow system)
- Per-guest **Clear Cache** vs **Clear Data** (long-press a guest):
  Clear Cache stops the guest and deletes only its cache/code_cache
  (internal, device-encrypted, external) in that space — login,
  settings and files stay; Clear Data wipes everything for that
  guest in that space, login included. **Bulk actions:**
  long-press a guest → Select, tap more guests to multi-select,
  long-press again for bulk Clear Cache / Clear Data / Stop /
  Uninstall (with confirmation, a per-app result list, and a
  per-app timeout so one wedged guest cannot leave the loading
  spinner up forever), plus Select all / Deselect all. App lists
  are cached per space and refresh incrementally — returning home
  reuses icons/labels unless the installed set changed, and
  duplicate scans never run in parallel. Uninstall is journaled
  and self-healing: a leftover/corrupt uninstall journal or
  quarantine never blocks later installs (no clear-data needed)
- **Update check (not auto-install):** VSekat checks when the
  app opens (throttled to once an hour) and shows one
  notification per new version; tapping it opens a dialog with
  the version and short notes, and **you** choose Download &
  install or Later. Nothing downloads or installs by itself.
  Channel in Settings: Beta (rolling `dev` prerelease, default
  while no official release exists) or Stable (Latest official;
  shows "not available yet" until the first one). Source is only
  `github.com/skynight137/vsekat` releases; sha256 from
  `update.json` is verified before Android's install prompt.
  Toggle in Settings → Check for updates; manual "Check for
  updates now" also there
- Diagnostics (home overflow menu): **Quick diagnostics** writes a
  small current-status report (app/Android/device, spaces + guests,
  GMS status, spoofing per space, daemon, storage); **Record logs**
  captures only the window between start and stop while you reproduce
  an issue in a guest — no stale historical dump; **Diagnostic logs**
  lists saved reports (time, kind, size) to view, share, or delete
  one/all. A guest that never takes the foreground no longer leaves
  the launch splash stuck forever: after 25 s it logs
  `Guest launch stuck` (package/user/component/dispatched/elapsed)
  and returns with a toast pointing at Record logs
- Daemon (Settings): a foreground service that keeps the VSekat
  core process active in the background so guests stay reachable.
  It is **not** a wake lock and does not hold the CPU awake
  (unlike Termux `termux-wake-lock`); package backup/restore enable
  it temporarily when needed
- "Fallback for Some Apps" (default off): attaches real host
  signing/certificate data for certain package checks. This reduces
  sandbox privacy; enable only if an app fails to start or shows
  Google/Meta certificate errors

These are inherited claims from upstream; VSekat device e2e proof is
tracked per release, not assumed from this list.

## Install

- **Dev (trial):** rolling `dev` prerelease, asset `VSekat-dev.apk`
  (+ `.sha256`, `update.json`). Every `main` push overwrites it.
- **Official:** manual batch releases only, asset `VSekat-<tag>.apk`
  (+ `.sha256`, `update.json`), published after device e2e on the
  owner's word. Merges never auto-publish a Latest release.
- **Obtainium:** add `https://github.com/skynight137/vsekat`, pick the
  `dev` prerelease for trials or official tags for stable; the stable
  asset name `VSekat-<tag>.apk` is Obtainium-friendly.

## Build

JDK 21, Android SDK (compileSdk 35, NDK 28.2.13676358).

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest :Bcore:testDebugUnitTest
```

Release builds require signing via env (`KEYSTORE_PATH`,
`STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`) or a local
`keystore.properties`; without it `assembleRelease` fails loudly —
never unsigned, never a different key. CI sets epoch-seconds
`APP_VERSION_CODE` / `APP_VERSION_NAME` so dev and official builds
install over each other; local fallback is 0.1.0 / 100.

## CI / release policy

- `ci.yml` — PR + push to `main`: unit tests, debug build, package/ABI
  verification, lint report (report-only until the upstream baseline
  is lint-cleaned; see Known gaps).
- `dev.yml` — push to `main` → signed rolling `dev` prerelease.
- `release.yml` — `workflow_dispatch` only → signed official release
  with changelog since the previous official tag.
- Dependabot weekly (Monday), Gradle + GitHub Actions,
  `open-pull-requests-limit: 20`; patch/minor PRs auto-merge when CI
  is green, majors stay manual.

## Known gaps (honest)

- **Spoofing coverage is partial:** applied surfaces are listed under
  Spoofing above; advertising/app-set/Widevine IDs, IMEI,
  locale/timezone and GPU/sensor/ABI still show
  host values, so a
  determined checker can spot inconsistency. Expanding coverage
  consistently is the main VSekat development work.
- **ABIs:** arm64-v8a, armeabi-v7a and x86_64 (x86 32-bit: Dobby upstream build broken, registers-x86.h includes missing core/arch/Cpu.h). Release pages
  carry a universal APK (update checker / Obtainium) plus per-ABI
  splits (`VSekat-<tag>-<abi>.apk`, dev likewise), each with
  sha256. Dobby x86/x86_64 is built in CI from official source
  (pinned commit, `scripts/build-dobby-x86.sh`); arm prebuilts are
  vendored. x86_64 guest behaviour is proven only where a live
  emulator run says so.
- **targetSdk 30** (raised from 28 on 2026-12-30): 30 is the
  minimum for `MANAGE_EXTERNAL_STORAGE` eligibility — at target 28
  the system Files-and-media screen showed only
  all-files/don't-allow (no media-only tier, `READ_MEDIA_*` is
  API 33+ so it cannot provide one on Android 12) and the
  All-files-access special-access toggle was disabled. Audit for
  the bump: scoped storage is enforced at 30 (the virtual external
  root is app-specific `getExternalFilesDir`, real shared storage
  needs the all-files grant), package visibility is covered by
  the declared `QUERY_ALL_PACKAGES`, heap pointer tagging is
  opted out (`allowNativeHeapPointerTagging=false`) for the
  native hook engine, non-SDK restrictions rely on the LSPosed
  AndroidHiddenApiBypass exemption (Maven Central, Unsafe route;
  the in-house meta-reflection route is blocked on Android 11+
  at target 30 — live 2026-12-30 guest attach was killed with
  exemption native=false java=false — and remains only as a
  fallback for older Android). Batch25 live correction: the
  empty exemption prefix returned true but did not exempt
  (java=false again on dev-79, PairIP guests died on the hidden
  InstallSourceInfo constructor); the canonical `L` prefix is
  used now and verification checks members the engine needs
  (getApplicationThread, InstallSourceInfo constructor), with
  Field.artField diagnostic-only. Guest tasks carry a stable
  per-guest/space document identity so relaunching a guest
  reuses its task instead of stacking duplicate recents tasks.
  Batch26: launcher relaunch resumes the existing guest activity
  (no recreate), external intents from a guest route to the same
  app installed in that space instead of escaping to the host,
  and connectivity *ForUid uid rewriting also applies on the raw
  binder-transact path Cronet actually takes.
  Raising past 30 (31 exported /
  PendingIntent mutability, 33 media split, 34 FGS types) needs
  its own audit + live evidence; guest behaviour at 30 is proven
  only where a live run says so.
- **Lint is report-only** in CI until the upstream baseline is cleaned.
- **Dependency supply chain:** official sources only
  (google(), mavenCentral(), gradlePluginPortal()) since
  2026-12-28. Aliyun (Alibaba Cloud) mirrors and JitPack/Gitee
  were removed; the GitHub/Gitee-only libraries were replaced
  with in-house implementations: RVAdapter, StateView,
  CornerLabelView, SimpleSearchView (now SearchView),
  FreeReflection (now LSPosed AndroidHiddenApiBypass from
  Maven Central, wrapped by Bcore HiddenApiBypass), and the source-less
  local AARs catloading/floatingview (now LoadingDialog /
  FloatingView). Remaining low-rate/legacy dependencies from
  Maven Central (hardening list):
  - `com.tbuonomo:dotsindicator:4.2`
  - `com.moandjiezana.toml:toml4j:0.7.2` (Bcore)
  - `org.osmdroid:osmdroid-android:6.1.11`
  - Old AndroidX in Bcore/app (appcompat 1.2.0, material 1.3.0,
    recyclerview 1.2.1, lifecycle 2.3.1, preference-ktx 1.1.1,
    work-runtime 2.7.1)
- The legacy upstream "Use VPN Network" toggle was removed: it was a
  stub with no packet forwarding and no provider (black-holed traffic
  on modern Android). There is no VPN in VSekat. The inherited local
  DNS ad-blocking filter was removed entirely on 2026-12-29.
- Engine internals keep the upstream `top.niunaijun.blackbox` package
  (stub class names are load-bearing); only the app identity was
  rebranded to `com.vsekat.space` / gallery stub `com.vsekat.gallery`.

- All-files access is special access, not a runtime permission:
  VSekat declares `MANAGE_EXTERNAL_STORAGE`, prompts on launch with an
  explanation (Later snoozes 3 days), and opens the system
  `ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION` screen; status is also
  in Settings. Guests share the host uid, so the host grant decides.
  Files-and-media tiers: all-files (`MANAGE_EXTERNAL_STORAGE`),
  media-only (`READ_EXTERNAL_STORAGE` maxSdk 32 on Android 11/12,
  `READ_MEDIA_*` on 13+), don't allow.
- The host browser role is reported unavailable inside spaces
  (`isRoleAvailable(ROLE_BROWSER)=false`, held=false, role requests
  declined): a guest can never hold it, and claiming availability
  trapped Chromium first-run (Chrome/Lemur) on the default-browser
  step at Welcome until close/reopen. Browsers must run without
  GMS and without the browser role, as in other virtual spaces.
- The ActivityThread H callback never crashes the main thread:
  reflection results are null-checked before unboxing (a null
  `getTaskForActivity` result falls back to taskId -1 with a context
  log) and handler failures are logged with message/guest context.
  ActivityThread H message codes are stable AOSP constants, not
  reflection: at targetSdk 30 hidden-API enforcement returned null
  for those static fields and crashed the server process on install.
- Install-path PackageParser access is reflection-only
  (`PackageParserAccess`, null-safe fallbacks): direct stub field
  access is linking access, and at targetSdk 30 the platform denies
  max-target-* members at link time — live proof was
  `SigningDetails.pastSigningCertificates` (max-target-o)
  NoSuchFieldError failing every guest install. Denied optional
  members degrade to empty/null with a once-per-member log,
  certificate collection falls back across signatures, missing
  signer identity is filled from the public archive-info API, and
  the Java hidden-API exemption always runs alongside the native
  one in non-main processes (native success alone did not prove
  the exemption took effect). `Package.baseCodePath` is also
  max-target-o and reflection-denied at target 30: it falls back
  to the public `ApplicationInfo.sourceDir` (same base APK path),
  the installer heals it from the APK it parsed, settings
  persisted with a null baseCodePath heal on load, and
  post-install verification logs the exact failing check instead
  of only "settings or code files could not be verified".
- Guest install source is reported consistently as Play Store
  (`com.android.vending`) in both `getInstallerPackageName` and
  `getInstallSourceInfo`; PairIP-wrapped guests (e.g. X-plore, Chrome)
  refuse to create their Application when the install source is null.

## Docs rule

Every update syncs the docs in the same change: README features/gaps,
release notes say what changed since the previous official tag. Stale
docs are a defect.

## License

Apache-2.0, see [LICENSE](LICENSE) and [NOTICE](NOTICE). VSekat is a
modified work based on Blacks-BlackBox; modified files are part of the
VSekat rebrand/development history in this repository.
