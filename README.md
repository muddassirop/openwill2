# Openwill

**An open-source AI workspace for Android** — chat with AI models, edit code, run a terminal, and create 3D video scenes, all from your phone.

Openwill is a native Kotlin / Jetpack Compose app. It works in offline Guest mode, supports bring-your-own-key (BYOK) custom AI providers with keys stored strictly on-device, and syncs through Firebase when you sign in.

[![Latest release](https://img.shields.io/github/v/release/muddassirop/openwill2)](https://github.com/muddassirop/openwill2/releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Android](https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com)

## Download

Grab the latest APK from the [Releases page](https://github.com/muddassirop/openwill2/releases/latest). The app also checks for updates in-app via `version.json`.

Requires Android 7.0 (API 24) or newer.

## Features

- **AI chat workspace** — conversational AI with persistent chat history, multimodal uploads (image, video, and file attachments), and multi-model support.
- **Bring your own key** — connect custom third-party AI providers with automatic model discovery. API keys you enter are stored strictly on-device (see `LocalKeyStore`); built-in Gemini features use Firebase AI Logic, so no Gemini API key is required.
- **Offline Guest mode** — use the app without an account; sign in (Google or email) only if you want cloud sync via Firestore.
- **Code editor** — built-in editor screen with syntax highlighting for working on code on the go.
- **Terminal** — an in-app terminal with a real shell runner.
- **3D video studio** — Three.js-based studio with templates and MP4 export.
- **Agent skills with a security auditor** — reusable AI skills, screened by a built-in skill security auditor before they run.
- **Workflow screen** — organize multi-step work inside the workspace.
- **Crash reporting** — robust uncaught-exception handler with a dedicated crash report screen, so failures are visible instead of silent.

## Tech stack

| Area | Technology |
| --- | --- |
| Language | Kotlin |
| UI | Jetpack Compose (Material 3) |
| Local data | Room |
| Cloud | Firebase (Auth, Firestore, App Check, AI Logic) |
| Networking | OkHttp, Coil |
| 3D / video | Three.js templates, custom MP4 exporters |
| Build | Gradle (Kotlin DSL), version catalog |

## Project structure

```
app/src/main/java/com/example/
├── ai/         AI engine and agent tools
├── core/       Auth, App Check, local key storage, media helpers
├── data/       Models, workspace repository, local cache, skills
├── editor/     Syntax highlighting
├── security/   Skill security auditor
├── studio/     Three.js templates and MP4 export
├── terminal/   Terminal engine and shell runner
├── ui/         Compose screens, components, and theme
└── update/     In-app update manager
```

## Build from source

Prerequisites: Android Studio (recent stable) with JDK 17+, Android SDK 36.

```bash
git clone https://github.com/muddassirop/openwill2.git
cd openwill2
./gradlew assembleDebug
```

Notes:

- Firebase features (sign-in, cloud sync, built-in Gemini) need your own Firebase project configuration. Guest mode and BYOK providers work without it.
- Copy `.env.example` to `.env` if you need local environment values. Never commit real keys — `.env` is git-ignored.
- Run unit tests with `./gradlew test`.

## Privacy

- Custom provider API keys are stored on your device only and are never sent anywhere except to the provider you configured.
- Guest mode keeps your workspace local. Cloud sync only happens after you explicitly sign in.

## Roadmap

- More AI provider presets and model discovery improvements
- Expanded agent skills library
- Richer studio templates and export options
- Continued startup/performance hardening across Android versions

## Contributing

Issues and pull requests are welcome — see [CONTRIBUTING.md](CONTRIBUTING.md). If you find a bug, please include your Android version, device model, and steps to reproduce.

## License

Openwill is released under the [MIT License](LICENSE).

Maintained by [Muzammil Hussain](https://github.com/muddassirop).
