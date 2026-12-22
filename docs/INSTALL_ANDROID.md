# Install JARVIS on your Android phone

JARVIS is installed from an APK file instead of the Play Store. It takes about two minutes.

**Requirements:** Android 8.0 or newer, an internet connection, and the Google app (or another speech-recognition service) for voice input. Most Android phones already have this.

## 1. Download the APK

On your phone, open the project's Releases page:

```
https://github.com/<your-github-username>/jarvis-ai-assistant/releases/latest
```

Under **Assets**, tap **`JARVIS-AI-vX.Y.Z.apk`** (for example `JARVIS-AI-v1.0.0.apk`).

A direct link to a specific version looks like this:

```
https://github.com/<your-github-username>/jarvis-ai-assistant/releases/download/v1.0.0/JARVIS-AI-v1.0.0.apk
```

If Chrome warns that "this type of file can harm your device", tap **Download anyway**. The APK is built from this repository's source code by GitHub Actions.

## 2. Allow the installation

1. Open the downloaded file from the notification, or from **Files › Downloads**.
2. Android will say *"For your security, your phone is not allowed to install unknown apps from this source."* Tap **Settings**.
3. Turn on **Allow from this source**, then go back.

(The exact wording differs between Samsung, Pixel, Xiaomi, Tecno and others, but it's always "install unknown apps" for the browser or Files app you used.)

## 3. Install and open

1. Tap **Install**. If Google Play Protect shows "App scan recommended" or "Unsafe app blocked", tap **More details › Install anyway**. This happens with any app that doesn't come from the Play Store.
2. Tap **Open**. The JARVIS icon is now on your home screen and in your app drawer.

## 4. Connect JARVIS to your backend (one time)

You'll need the two values from [BACKEND_DEPLOY.md](BACKEND_DEPLOY.md):

| Setting | Example |
|---|---|
| Backend URL | `https://jarvis-backend-xxxx.onrender.com` |
| Access token | the `APP_ACCESS_TOKEN` value from Render |

1. Tap the ⚙️ **Settings** icon in the top bar.
2. Paste the **Backend URL** and the **Access token**.
3. Tap **Test connection**. You should see *"Connected. Backend is using anthropic."* (On the Render free tier the first test can take up to a minute while the server wakes up.)
4. Tap **Save settings**.

## 5. Start talking

* Tap the big **microphone** button and speak. The first time, Android asks for microphone permission. Tap **While using the app**.
* JARVIS answers out loud. Tap the mic while it's speaking to interrupt, or tap **Stop**.
* **Hands-free**: JARVIS listens again after every answer. It pauses itself after two quiet turns.
* **Wake word**: say *"Jarvis, what's on my mind today?"* without touching the phone. Works while the app is open; a notification shows whenever it may listen. Tap **Stop** in the notification to end it.
* Type in the text box when you'd rather not talk.
* 🕘 **History** shows past conversations; 🧠 **Memory** shows what JARVIS remembers about you ("Jarvis, remember that my sister's birthday is 3 March").

## Updating to a new version

1. Download the newer `JARVIS-AI-vX.Y.Z.apk` from the Releases page.
2. Open it and tap **Update** (or **Install**).

Your conversations, memories and settings are kept. If Android says *"App not installed as package conflicts with an existing package"*, the new APK was signed with a different key (see the note on the release page). Uninstall JARVIS, then install the new APK. This deletes the conversation history stored on the phone.

Tip: on GitHub, tap **Watch › Custom › Releases** on the repository to get an email whenever a new version is published.

## Troubleshooting

| Problem | Fix |
|---|---|
| "Speech recognition isn't available" | Install or update the **Google** app, then check **Settings › System › Languages & input › On-screen keyboard / Voice input**. |
| JARVIS doesn't speak | Install or update **Speech Services by Google** and set it under **Settings › Accessibility › Text-to-speech output**. Check that media volume is up. |
| "The backend rejected the access token" | Copy `APP_ACCESS_TOKEN` again from Render (no spaces) into Settings. |
| "Took too long to answer" | A free Render server sleeps after 15 minutes. Try again after a few seconds. |
| Microphone permission denied | **Settings › Apps › JARVIS › Permissions › Microphone › Allow only while using the app**. |
| Wake word misses "Jarvis" | Speak clearly with a short pause after "Jarvis", or change the wake word in Settings. Some phones play a short beep each time listening restarts; that's the phone's speech service. |
