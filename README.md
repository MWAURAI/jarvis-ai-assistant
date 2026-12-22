<p align="center">
  <img src="assets/icon/jarvis-icon-192.png" width="120" alt="JARVIS app icon">
</p>

<h1 align="center">JARVIS AI Assistant</h1>

<p align="center">
  A personal voice assistant for Android. Talk to it, it talks back.<br>
  Native Kotlin + Jetpack Compose app, a small secure backend, and one-tag APK releases.
</p>

---

## Deploy the backend (one click)

[![Deploy to Render](https://render.com/images/deploy-to-render-button.svg)](https://render.com/deploy?repo=https://github.com/MWAURAI/jarvis-ai-assistant)

Sign in with GitHub, paste your AI key, click **Apply**. Details: [docs/BACKEND_DEPLOY.md](docs/BACKEND_DEPLOY.md).

## Download

**[⬇ Download the latest APK](../../releases/latest)**: open this link on your Android phone and tap `JARVIS-AI-vX.Y.Z.apk`.

Step-by-step phone instructions: **[docs/INSTALL_ANDROID.md](docs/INSTALL_ANDROID.md)**

## What it does

| | |
|---|---|
| 🎙️ **Voice conversations** | Tap the mic, speak, and JARVIS answers out loud through the phone speaker |
| ✋ **Interruptible** | Tap the mic while JARVIS is talking to cut in, or tap **Stop** |
| 🔁 **Hands-free mode** | After each answer JARVIS listens again automatically |
| 👂 **Wake word (optional)** | Say "Jarvis, …" to start a request without touching the phone |
| 🔮 **Animated orb** | Breathes when idle, pulses with your voice, spins while thinking, ripples while speaking |
| 💬 **Text chat** | Type when you can't talk |
| 🕘 **History** | Every conversation saved on the phone; reopen or delete any time |
| 🧠 **Memory** | "Jarvis, remember that…" stores facts it uses in later conversations; view and delete them |
| ⚙️ **Settings** | Backend address, access token, voice speed and pitch, language, wake word |
| 📱 **Any screen size** | Phones, tablets, foldables, portrait and landscape |

## How it fits together

```
 Android phone                         Your backend (Render)               AI provider
┌──────────────────────┐   HTTPS +    ┌───────────────────────┐  API key  ┌──────────────┐
│ JARVIS app           │ access token │ jarvis-backend (Node) │ ────────▶ │ Claude or    │
│ speech-to-text (STT) │ ───────────▶ │ checks token, adds    │           │ OpenAI       │
│ text-to-speech (TTS) │ ◀─────────── │ memories, rate limits │ ◀──────── │              │
└──────────────────────┘    reply     └───────────────────────┘           └──────────────┘
```

* **The AI API key never goes into the app.** It lives only on the backend as an environment variable.
* The app authenticates with a personal **access token** (`APP_ACCESS_TOKEN`) that you type into Settings once. It is encrypted on the phone with the Android Keystore.
* Speech recognition and speech output use the phone's built-in Android speech services, so no extra keys are needed.
* Conversations and memories are stored only on your phone (excluded from cloud backup).

## Repository layout

```
jarvis-ai-assistant/
├── android/                 Android app (Kotlin, Jetpack Compose, Material 3)
│   └── app/src/main/java/com/jarvis/assistant/
│       ├── MainActivity.kt         permissions, navigation, snackbar
│       ├── ui/JarvisViewModel.kt   listen → think → speak loop, history, memory
│       ├── ui/components/Orb.kt    animated orb
│       ├── ui/screens/             main, history, memory, settings screens
│       ├── voice/                  SpeechInput (STT), SpeechOutput (TTS), VoiceService
│       ├── net/JarvisApi.kt        HTTPS client for the backend
│       └── data/                   conversation, memory and settings storage
├── backend/                 Node.js backend (Express) – holds the AI key
│   ├── src/                 server, providers (Anthropic + OpenAI), prompt
│   ├── test/                automated tests (npm test)
│   ├── Dockerfile
│   └── .env.example
├── assets/icon/             app icon (PNG)
├── docs/                    install, backend deployment and release guides
├── render.yaml              one-click Render deployment
└── .github/workflows/       CI and tag-triggered APK release
```

## Quick start

1. **Deploy the backend**: [docs/BACKEND_DEPLOY.md](docs/BACKEND_DEPLOY.md) (Render free tier, about 10 minutes).
2. **Install the app**: [docs/INSTALL_ANDROID.md](docs/INSTALL_ANDROID.md).
3. In the app open **Settings**, paste the backend URL and access token, tap **Test connection**, then **Save**.
4. Tap the microphone and say "Hello Jarvis".

## Building it yourself

Requirements: Android Studio (Ladybug or newer) with JDK 17, or just the command line with JDK 17 and the Android SDK.

```bash
cd android
./gradlew assembleDebug          # app/build/outputs/apk/debug/
./gradlew testDebugUnitTest      # unit tests
./gradlew lintDebug              # Android lint
```

Or open the `android/` folder in Android Studio and press **Run**.

Backend:

```bash
cd backend
cp .env.example .env    # fill in your keys
npm install
npm test
npm start               # http://localhost:8080/health
```

## Releasing a new version

```bash
git tag v1.0.1
git push origin v1.0.1
```

GitHub Actions runs the backend tests, Android unit tests and lint, builds and signs the release APK, and publishes **`JARVIS-AI-v1.0.1.apk`** on the Releases page with install notes. Details and the one-time signing setup: [docs/RELEASING.md](docs/RELEASING.md).

## Security notes

* No API keys, passwords or signing keys are stored in this repository. `.gitignore` blocks `.env`, keystores and APKs.
* Release signing uses GitHub Secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`).
* The app only talks to `https://` backends (cleartext traffic is disabled).
* The backend compares tokens in constant time, rate-limits each client, caps request sizes and never returns provider error details.
* The microphone is used only after you tap the mic, or while Hands-free / Wake word is on, and a notification is shown for as long as those modes are on.

## License

MIT, see [LICENSE](LICENSE).
