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
- minSdk 21, targetSdk 28 (see Known gaps), compileSdk 35

## Inherited features (upstream, as-is)

- Android 14+ support, Android 16 network/compatibility hardening
- Work Profile support
- APKS / split APK installation
- Backup / restore / cloning via `.00z` packages, with or without app data
- Virtual Android IDs stable between launches
- Per-virtual-process WebView data directory
- Freeze / auto-freeze
- Device spoofing: custom device model, manufacturer, and Android ID
- DNS ad blocking: **local, on-device only** — no external VPN
  provider. A DNS-only local VPN filters ad/tracker domains using the
  StevenBlack hosts list (refreshed about every 4 hours while active).
  Needs Android 10+ and VPN consent; another VPN cannot run at the
  same time; encrypted DNS / direct-IP traffic may bypass it
- Fake location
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

- **Spoofing is shallow today:** only model / manufacturer / Android ID.
  Precise per-space identity (advertising/app-set/Widevine IDs,
  fingerprint, telephony, MAC/BSSID, timezone/locale, screen, sensors,
  ABI, GL renderer, shader precision — consistent across surfaces) is
  the main VSekat development work. Inconsistent spoof presets must be
  fixed or disabled, never shipped as decoration.
- **ARM only:** no x86/x86_64, so ordinary x86_64 emulator e2e does not
  work; testing is ARM emulator / device.
- **targetSdk 28** is old and likely load-bearing for hook
  compatibility; raising it needs its own strategy + evidence.
- **Lint is report-only** in CI until the upstream baseline is cleaned.
- Dependency sources include JitPack and Aliyun mirrors and some old
  libraries; supply-chain hardening is pending before any wide release.
- The legacy upstream "Use VPN Network" toggle was removed: it was a
  stub with no packet forwarding and no provider (black-holed traffic
  on modern Android). There is no general-traffic VPN in VSekat; the
  only VPN surface is the local DNS ad-blocking filter above.
- Engine internals keep the upstream `top.niunaijun.blackbox` package
  (stub class names are load-bearing); only the app identity was
  rebranded to `com.vsekat.space` / gallery stub `com.vsekat.gallery`.

## Docs rule

Every update syncs the docs in the same change: README features/gaps,
release notes say what changed since the previous official tag. Stale
docs are a defect.

## License

Apache-2.0, see [LICENSE](LICENSE) and [NOTICE](NOTICE). VSekat is a
modified work based on Blacks-BlackBox; modified files are part of the
VSekat rebrand/development history in this repository.
