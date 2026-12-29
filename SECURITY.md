# Security Policy

## Supported Versions

Openwill is actively maintained on the latest release published in `version.json` and the [GitHub Releases page](https://github.com/muddassirop/openwill2/releases/latest).

| Version | Supported |
| --- | --- |
| Latest release (`v1.0.10+`) | Yes |
| Older builds | Please update to the latest release |

## Reporting a Vulnerability

Please **do not** open a public GitHub Issue for security vulnerabilities (such as key exposure, code execution flaws, or unsafe update/FileProvider behavior).

Instead, report privately using GitHub Security Advisories:

- Open the repository on GitHub → **Security** → **Report a vulnerability** (`https://github.com/muddassirop/openwill2/security/advisories/new`).

Please include:
- A clear description of the vulnerability and potential impact
- Affected Openwill version / build number and Android version
- Steps to reproduce or a minimal proof of concept
- Any suggested fix or mitigation (optional)

You can expect an acknowledgement as soon as the maintainer reviews the report, and fixes will be prioritized for the next release once verified.

## Security & Privacy Architecture

- **API keys stay strictly on-device**: Custom BYOK provider API keys entered by users are saved only in app-private local storage (`LocalKeyStore`, `MODE_PRIVATE` SharedPreferences). They are **never** uploaded to Firebase/Firestore, never included in crash reports, and never logged. Keys are sent only in request headers to the provider endpoint configured by the user.
- **No hardcoded secrets**: Build-time optional environment values belong in `.env` (git-ignored) and `.env.example` contains only empty/placeholder keys.
- **Optional Firebase & Guest mode**: Users can operate completely locally in Guest mode. Cloud sync and sign-in only occur when a user explicitly authenticates.
- **Skill Security Auditor**: External GitHub repositories, URLs, scripts, and custom skills are screened by the built-in `SkillSecurityAuditor` before download or installation.
- **Update integrity**: `AppUpdateManager` normalizes GitHub links, requires HTTPS public URLs, validates downloaded APK archives via `PackageManager.getPackageArchiveInfo`, and uses `FileProvider` with scoped permissions before invoking Android's system package installer.
- **Crash isolation**: Uncaught exceptions are caught and displayed in a dedicated `:crash` process (`CrashReportActivity`) so users can inspect failures safely without silent launch loops.
