# Changelog

All notable changes to Openwill are recorded here. Entries reflect the actual project history and `version.json` releases without fabricated metrics.

## Unreleased

### Added
- **In-chat search** with live match count and clear button inside active conversations.
- **Full-history drawer search** backed by a Room query across cached chat message contents (not just titles/previews).
- **Conversation export & sharing** sheet supporting Markdown (`.md`), plain text (`.txt`), and Copy Markdown via Android's share sheet.
- **Enhanced Markdown rendering** supporting unclosed streaming code fences, bullet lists, blockquotes, italics, and inline link styling, plus haptic `"Copied"` confirmation on code block copy buttons.
- **Focused unit & Robolectric tests** replacing placeholder template tests, covering Markdown parsing/formatting, chat export, `AiEngine` URL/response parsing and error messages, `AppUpdateManager` URL normalization and `version.json` checks, `LocalKeyStore`, and Room message search.
- **Project health docs**: `CONTRIBUTING.md`, `CHANGELOG.md`, and `SECURITY.md`.

### Improved
- **Accessibility & contrast**: raised muted text luminance and adjusted primary on-accent foreground color for stronger contrast, added a light color scheme fallback in `Theme.kt`, and moved interactive icon labels into `strings.xml`.
- **Network error handling**: clearer user-friendly error messages for offline, timeout, SSL, and connection failures in `AiEngine`.

## v1.0.10 (versionCode 10)

### Added
- Added MIT `LICENSE` and updated project `README.md`.

## v1.0.8 (versionCode 8)

### Fixed
- Simplified Android 16 startup in `MainActivity.kt` and `AuthScreen.kt` to avoid launch blocking or crashes.
- Paused automatic startup update checks during launch stabilization (manual check remains available in Settings).

## Earlier quality & theme updates (v1.0.2 – v1.0.7)

### Added
- Dismissible first-run **Quick Tour** onboarding card introducing Chat, Files, Terminal & Git, and 3D Studio.
- Actionable empty states in Code Editor, Terminal Console, 3D Studio custom code view, and API Providers.
- Explicit **On-Device API Key Privacy** notice, show/hide key toggle, and clearer key storage labels in Settings.
- Anime cinema theme palette, generated anime key visuals, and custom adaptive launcher icon.
- `OpenwillApplication` uncaught-exception handler routing fatal crashes to an isolated `CrashReportActivity` (`:crash` process).
- Pinned `compileSdk` and `targetSdk` to `36` for Android 16 compatibility.
- Added safe API 24 fallbacks in `RealShellRunner.kt`, runtime `resolveWebClientId` lookup in `AuthHelper.kt`, and hardened `SkillSecurityAuditor.kt`.
