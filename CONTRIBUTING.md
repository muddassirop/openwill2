# Contributing to Openwill

Thank you for helping improve Openwill. Contributions of bug reports, documentation updates, tests, accessibility fixes, and focused code improvements are welcome.

## Prerequisites

- Android Studio (recent stable) with **JDK 17+**
- Android SDK **36** (minimum supported API level is **24** / Android 7.0)
- No Firebase project is required to build or run **Guest mode** or **bring-your-own-key (BYOK)** providers

## Build & Run Locally

```bash
git clone https://github.com/muddassirop/openwill2.git
cd openwill2
./gradlew assembleDebug
```

If you want optional cloud features (Google Sign-In, Firestore sync, or built-in Firebase AI Logic Gemini), configure your own Firebase project locally and do **not** commit your private configuration or tokens.

## Running Tests

Run the local JVM and Robolectric unit test suite before opening a pull request:

```bash
./gradlew :app:testDebugUnitTest
```

(Note: Robolectric tests are pinned to `@Config(sdk = [36])`.)

## Reporting Bugs

Please open a GitHub Issue and include:

1. **Android version and device model** (for example, Android 16 on Realme C75)
2. **Openwill version / build number** (visible in Settings → App Updates)
3. **Steps to reproduce** the issue
4. **Expected vs. actual behavior**
5. **Crash report stacktrace** (if the built-in crash report screen appeared — copy the trace without including any API keys or personal tokens)

## Pull Request Guidelines

- Keep changes focused and minimal; avoid unrelated refactors or rewrites.
- Follow existing Kotlin and Jetpack Compose / Material 3 patterns in the repository.
- Maintain **accessibility** standards: include `contentDescription` on icon buttons, keep `48.dp` minimum touch targets (`minimumInteractiveComponentSize()`), and ensure readable contrast.
- Keep **Guest mode** and **offline use** working without requiring Firebase sign-in.
- Keep **startup fast and non-blocking** — do not add synchronous network calls or blocking SDK initialization to `MainActivity.onCreate()`.
- Do not change `applicationId`, `namespace`, `signingConfigs`, or `minSdk`/`compileSdk`/`targetSdk` unless explicitly coordinating a release change.
- Add or update unit tests when modifying core logic (markdown parsing, export formatting, model/provider discovery, update checking, or Room queries).
- Verify `./gradlew :app:testDebugUnitTest` and `./gradlew assembleDebug` pass before submitting.

## Secrets & Security Rules

- **Never commit API keys, secrets, keystores, or `.env` files.**
- Copy `.env.example` to `.env` only for local development (`.env` is git-ignored).
- Do not add code that logs API keys or uploads custom BYOK keys to Firebase or external analytics.
- For security vulnerabilities, please follow [SECURITY.md](SECURITY.md) instead of filing a public issue.
