# ScamShield | Android call warnings and family alerts

**HackWithAditya 2026 · Phase 2 · HWA26-YMCE · The Unstoppables · v2.3**

A senior puts a consenting caller on speaker or plays a fictional recording near the listening phone. ScamShield transcribes speech locally, explains risk and gives one immediate action. The senior can share a warning category with a family member. Offline listening works without an account or server. Ordinary SIM audio is not intercepted. Keep the listening app in the foreground.

**Review navigation** — See the [full feature guide](#feature-guide-and-screen-map) and [120-screen index](evidence/screens.md).

**Start with [the evidence](EVIDENCE.md)** or [the one-page architecture diagram](evidence/architecture.pdf). The call datasets, seven separate Kotlin scanner examples and raw console output are in [evidence](evidence/). The initial three-step guide can be replayed from the protection centre.

## Run on Windows

Extract the whole archive, including hidden files, to a short local path such as C:\Shield. Work from the folder containing this README. Use JDK 17 with java, javac and keytool on PATH, Node.js 24 and Android Studio with SDK Platform 35, Build Tools and Platform Tools. Set JAVA_HOME to the JDK and ANDROID_HOME to your Android SDK. The first Android build requires network access to the Gradle distribution and Maven repositories. Android 8 or later is required. Allow space for Gradle and the three offline models.

**One-command setup** in PowerShell

```powershell
.\Setup.cmd
```

This creates a local TLS identity, runs the checks, calls the Gradle 8.9 wrapper to build the debug app, copies it to ScamShield-Studio.apk and starts the HTTPS service. Create distinct 8–64 character demo passwords for senior, family and admin when prompted. Input is hidden. Keep this window open. Stop it with Ctrl+C after the demo. Restart only the service with `& ".\DemoServer\Start Demo.cmd"`.

**Android Studio** — Open the ScamShield subfolder that contains settings.gradle.kts. Use Gradle JDK 17. Run the app module on a USB debugging phone or emulator. For manual builds run `node DemoServer/identity.cjs` from the submission root before building. Alternatively install the locally built APK on one authorized device at a time with `adb install -r ScamShield-Studio.apk`. A clean source build has its own .finalstudio package suffix.

**Tests without Android Studio** — Only JDK 17 and Node 24 are required. The suite creates a disposable local identity if one is absent. It uses loopback and fictional inputs. No npm install, external AI service or phone is needed.

```powershell
& ".\Run checks.cmd"
```

For classifier timing and Java checks alone run `& ".\ScamShield\check-calls.cmd"`. The full suite adds Node TLS integration and enforces 60% line coverage for server.cjs. View [the saved run](evidence/checks.txt). Timing varies by host. Source packaging adds the extra TSV evaluation and automatic identity initialization to the test commands without changing the Android classifier.

## Reproduce the main flow

1. Choose English, Hindi or Telugu. Review the guide. Select **Listen offline** and obtain consent from everyone. Grant microphone access. The app unpacks the selected Vosk model locally. Keep the app open and wait for Listening. Text-to-speech needs a compatible offline voice in Android settings.
2. From another speaker play “Your parcel is out for delivery.” Expect no obvious red flags. “Can you send me some money?” should give caution. “Please tell me your one time password” should give a high-risk warning. Never provide an actual code. Restart between examples because the highest severity remains visible.
3. Try “अपना ओटीपी बताइए” and “మీ ఓటీపీ చెప్పండి”. Check the recognized text before judging the rule. **Detection metrics** scores the bundled text cases. **Check a message or URL** uses local analyzers. **Team dashboard** opens the original English Compose tools.
4. For paired mode use two devices on a trusted network that permits peer traffic. Enter the laptop Wi-Fi IPv4 address without scheme or port. Android Studio emulator uses 10.0.2.2. Keep port 8790 private. Use the same build on both devices.
5. On device B open **Family protection → Family member** and sign in. Keep it visible. On A sign in as **Senior**, consent and enable automatic alerts. Speak a fictional high-risk request. Check the reason on A, category on B and acknowledgement on A. Repeat with sharing off. B should receive no new event. The two-second polling interval is separate from the senior's warning latency.
6. On B try **Check restricted access** for 403. Sign out and sign in as **Administrator** to see timestamped actions. Use the automated suite for 429. Credentials belong to a single demo household.

## Architecture and data boundaries

```text
Consenting speaker -> AudioRecord -> Vosk -> CallRisk -> warning, vibration, speech
                                              |
                                 opt-in + high risk only
                                              v
            Senior -> pinned HTTPS -> Node.js :8790 <- Family polls and acknowledges
                                          |
                                    Admin audit
```

| Location | Responsibility |
| --- | --- |
| ScamShield/app/src/main/java/com/theunstoppables/scamshield/ | DemoActivity, VoiceEngine, SpeechPack, LocalSpeech, CallRisk, CallMetrics and DemoClient |
| ScamShield/app/src/main/assets/ | languages.json, three speech models, public review.cer and model notices |
| ScamShield/checks/ | Java checks, additional transcript evaluation and Perf benchmark |
| DemoServer/ | Node HTTPS service, certificate initialization and integration test |
| ScamShieldBackend/ | Optional Python FastAPI URLhaus service for legacy URL checks |

The primary call path processes raw audio and short-lived transcript context in memory. The family server accepts a cue and produces an ID, time and receipt flag. Only the most recent 30 alerts and 80 audit events stay in server memory. Restarting clears them. A receipt means device processing, not human attention. Legacy message/URL tools have separate local history and optional SMS sending. Avoid real personal data.

## Configuration and troubleshooting

- DemoServer/.env is generated locally and excluded from submission. PASS and PFX protect/load the TLS identity. DEMO_SENIOR, DEMO_FAMILY and DEMO_ADMIN store salted password hashes. Do not share this file. The APK embeds the matching public certificate. A replacement identity requires a rebuild and reinstall on both devices.
- For a connection error, check the printed Wi-Fi address, server window, matching build, date/time and network isolation. Use a private hotspot if necessary. A 401 indicates credentials or session expiry. After a 429 wait a minute.
- The optional legacy URL service needs Python, its requirements.txt and URLHAUS_AUTH_KEY in a private environment. From ScamShieldBackend run `python -m pip install -r requirements.txt` then `python -m uvicorn main:app --host 127.0.0.1 --port 8000`. Its emulator client targets 10.0.2.2 and may send the submitted URL to URLhaus. This service is separate from the pinned family API. Leave it off for the call demo.
- Speech models come from [Alpha Cephei](https://alphacephei.com/vosk/models) under Apache 2.0. The model files are included. No cloud transcription key is needed.

## Scope and provenance

The current Android flow uses Kotlin/Compose and Java with Vosk, local rules and Android TextToSpeech. The laptop service uses Node built-ins. Language coverage applies to the primary monitoring flow. The legacy dashboard remains English. Microphone quality, accents, noise and code-switching can change results. The detector does not establish caller identity. No automated police report or background push is claimed.

The supplied checkout had no commits or remotes. The source archive preserves available Git metadata. No historical commits, contributor records or phase2-final tag were invented. The submission is source-only. Generate a matching APK locally. The narrated walkthrough and PNGs use labeled UI reconstructions with fictional values. See EVIDENCE.md for actual test scope. Codex assisted with implementation, testing, documentation and the reconstruction. Team members are Swaraj (lead), Atharv P., Saish and Atharv A.

## Feature guide and screen map

The photo references show **Team dashboard**, a second interface inside the Android app. From the multilingual protection centre, choose **Team dashboard • English**. Its fixed bottom bar opens Home, Alerts, Family or Settings. The top **Live call analysis** shortcut opens the separate English listener. **Open Live Detection** inside Home opens the URL and SMS scanners. These controls lead to different tools.

The portal's screenshots.zip contains 120 numbered PNG reconstructions. [The screen index](evidence/screens.md) maps every image. The index is also useful when reviewing the code without a phone. Labels and layouts follow the source and supplied photos. Scrolled views, permissions, network responses and history entries are illustrative. Reused destinations such as Back and Cancel return to the earlier view.

| Open or select | What to try | PNG numbers |
| --- | --- | --- |
| First launch → How to use | Switch the saved language, replay the three steps, read them aloud and continue | 01, 11, 89–92 |
| Listen offline | Grant microphone permission, consent, wait for model preparation, try sound and silence, mark the cue, stop and restart | 02–05, 74–81, 85–88 |
| Hindi or Telugu | Check a spoken request and try the language-specific quick example | 09–10, 89–92, 119–120 |
| Family protection → Sign in | Select senior, family or administrator. Inspect connecting, rejected password, connection failure and throttling | 56–63 |
| Senior | Compare local-only analysis with sharing enabled. Inspect sent, acknowledged and unconfirmed states | 02, 82–84, 108–110 |
| Family member and administrator | Review empty and populated history, refresh the audit, try restricted access, then sign out | 06–07, 64–66, 110 |
| Check a message or URL | Submit blank input, fill the fictional example, check the explanation, edit to clear and rescan | 67–73, 119–120 |
| Detection metrics | Inspect overall and per-language results, false alarms and misses | 08, 100 |
| Team dashboard → Home | Toggle the session preference. Inspect totals, average risk, URL/SMS split, weekly activity, risk distribution, frequent indicators, recent activity and threats | 12–18 |
| Home → Open Live Detection | Check a public test URL, read its indicator weights, warnings, recommendation and optional URLhaus result | 19–27 |
| Open SMS Detection | Paste fictional text, analyze it and review a low, suspicious or dangerous finding | 28–32 |
| Alerts | Expand and collapse details. Delete one record or confirm clearing all. Scan history and emergency SMS events have separate controls | 33–38, 112–113 |
| Family | Validate name and number, reject duplicates, add or remove a contact, review the emergency SMS prompt and permission flow | 39–50 |
| Settings | Check protection limitations, SMS permission, delivery information, privacy, storage, app details and team credits | 51–55, 118 |
| Top shortcut → Live call analysis | Start the English-only listener, inspect pairing, metrics and memory-only history. Review a draft, choose a contact or cancel | 93–104, 116–117 |
| Receive family alerts | Keep the private receiver open, pair, check a warning, stop receiving or handle a missing receipt | 105–107, 111, 114–115 |

### Understand the three kinds of results

- **Call warnings** use categorical risk. The listener reads partial and final speech. It can combine up to 120 recent characters with the next segment within six seconds. It vibrates on escalation and can speak a high-risk warning. No confidence percentage is assigned.
- **Quick check** accepts up to 2,000 characters. It routes HTTP(S) input to the local URL analyzer and other text to the local SMS analyzer. A positive call-rule cue takes priority over the fallback local label. Editing clears the result and stops readout. This path does not write to scan history.
- **Dashboard scans** use weighted rule points capped at 100. URLs score suspicious at 20 and dangerous at 60. SMS thresholds are 30 and 65. Malformed URLs follow a separate validation path. SAFE is the original dashboard label for low rule scores. It does not establish authenticity. The weekly chart and counts describe locally saved scans, not speech accuracy.

### Separate sharing paths

1. **Signed-in family protection** uses pinned HTTPS and server roles. A high-risk warning may be shared once per listening session when the senior opts in. The foreground family dashboard can vibrate, read the warning and acknowledge it. The administrator can inspect actions and times.
2. **English call tools** use a separate private Wi-Fi pairing code. On B choose Receive family alerts. On A enter B's temporary 22-character code, agree and enable. Use only a trusted LAN that permits UDP broadcast on port 38479. This shared-key mode uses AES-GCM, time checks, duplicate suppression and receipts. Keep the code private. It does not provide per-user roles. Stop the receiver to invalidate that session. The local call history retains up to 30 category, time and delivery entries in memory. Review family alert opens a Messages draft for a user-selected recipient. The user controls sending.
3. **Family → Send Alert** is a separate manual emergency SMS. The contact needs a name and 10–15 digits. Check the confirmation prompt and cancel during a demonstration. Sending requires SMS permission and a suitable SIM/network. Operator charges may apply. A send callback cannot prove recipient delivery.

### Data and external services

| Data | Destination and lifetime |
| --- | --- |
| Nearby call audio and recent words | In-memory recognition. Stops on leaving the monitoring screen. No call recording is saved by this path. |
| Dashboard scan inputs | Room stores the submitted URL or message text, label, score, warnings, recommendation and time until deleted. Avoid private data. |
| Contacts and SMS events | SharedPreferences on this device. Up to 100 SMS events. Delete contact data separately from event history. |
| Dashboard URL lookup | Optional FastAPI route on the emulator host. The client attempts an HTTP request and may forward the submitted URL to URLhaus. Use a reserved or public test address only. |
| Preferences | Language and guide completion persist locally. Home's protection switch is a UI session preference, not an always-on service. |

The Android scanner status panel contains static availability text. Check the individual lookup response to determine whether an external result actually arrived. The older “Coming soon” row refers to that panel. Use the main listener or top shortcut for implemented audio analysis.

**Optional Kotlin scanner replay** from the extracted root with a Kotlin compiler on PATH or Android Studio's bundled compiler in its default Windows location

```powershell
& ".\ScamShield\check-scanners.cmd"
```

Compare the seven rows with [scanners.tsv](evidence/scanners.tsv). The command compiles the shipped Kotlin analyzers and evaluates local strings without visiting links, querying URLhaus or sending SMS.
