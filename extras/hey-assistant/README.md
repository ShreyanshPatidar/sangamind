# Hey Assistant (Android) — optional extra

Not part of the Sangamind plugin; nothing here loads into Claude. It's a small Android app:
say a wake phrase and Claude or Gemini opens straight into voice mode, even with the screen off.

| Say | Opens |
|---|---|
| Hey Claude / OK Claude | Claude voice mode |
| Hey Gemini / OK Gemini | Gemini Live |
| Hey <your name> / OK <your name> | whichever you pick in the app (Claude by default) |

Name your assistant on the app's first screen (Jarvis until you change it). Any one-word name
the offline dictionary knows works; the app tells you if it doesn't.

Wake-word detection is fully offline (Vosk). Nothing is recorded or sent anywhere.

## Install

1. On the phone, open the repo's **Releases → Hey Assistant (Android)** and download `HeyAssistant.apk`.
2. Open it and allow installs from your browser when Android asks.
3. In the app, do setup steps 1–4 (microphone, Accessibility, battery, autostart), then **Start listening**.
4. Use the **Test** buttons to check each app opens in voice mode.

If the phone is locked, the wake phrase lights the screen and asks for fingerprint/face/PIN;
the assistant opens right after unlock (Android doesn't let either app run over the lock screen).

## How it works

- `ListenService` — foreground service, Vosk limited to the wake phrases plus sound-alike decoys,
  fires only on a finished utterance with every word ≥ 0.85 confidence.
- `VoiceButtonService` — accessibility service: after the app opens, presses its voice button
  ("Voice Mode" in Claude, "Live" in Gemini), then restarts listening when you leave the app.
- `Phrases.kt` — phrase → app routing. Add a phrase there to add a wake word
  (words must be in Vosk's English vocabulary).

## Build

Pushing a change under `extras/hey-assistant/` runs `.github/workflows/hey-assistant-apk.yml`,
which tests, builds and replaces the APK on the release. Each build is signed with a fresh debug
key, so uninstall the old version before installing a new one.

The APK is about 39 MB, nearly all of it the offline speech engine and model. The build drops
the model's 23 MB general-English language model (unused: the app always listens with its own
wake-phrase grammar), but only after `scripts/slim_model.sh` checks, on spoken samples, that the
slim model hears every wake phrase exactly as the full one does.

If Gemini or Claude renames its voice button, update `Assistant.kt`.
