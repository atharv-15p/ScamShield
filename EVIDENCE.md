# ScamShield | Evidence for HWA26-YMCE

**The Unstoppables · Android 2.3 · Phase 2**

For the original dashboard see [scanner output and feature audit](#dashboard-and-scanner-evidence). The evidence below separates software measurements, implementation and remaining phone checks. All call examples are fictional. Paths refer to the source ZIP. The walkthrough and PNGs are labeled UI reconstructions. They do not prove device behavior.

## Reproduce the run

From the extracted root in Windows PowerShell with JDK 17 and Node 24, run `& ".\Run checks.cmd"`. Inspect [checks.txt](evidence/checks.txt) for verbatim output, individual additional predictions and coverage. See [architecture.pdf](evidence/architecture.pdf) and [narration.md](evidence/narration.md). Android classes below live under `ScamShield/app/src/main/java/com/theunstoppables/scamshield/`.

## R1 · Real-time analysis · MC-2

- VoiceEngine.java reads roughly 100 ms mono PCM blocks. The Indian English recognizer takes 8 kHz, Hindi and Telugu take 16 kHz. SpeechPack.java extracts bundled models. DemoActivity.speech checks partial and final text against recent context, preserves peak severity and triggers a local response.
- The signed 2.3 build passed APK alignment and signature verification during preparation. Both regional archives were extracted through the Java installer from the finished APK. No claim of native model accuracy follows from archive extraction.
- **Not measured on a physical phone** — five-second audio-to-warning latency and uninterrupted ten-minute listening. To verify, keep a second clock in frame. Play a consented fictional recording, mark the first recognizable cue with “Mark cue now” and measure to the visible alert. Repeat early and late in a continuous ten-minute session. Confirm fresh words throughout and document device, language, noise and any dropouts. The manual marker is approximate.

## R2 · Detection metrics · MC-2

High risk (level 2) is the positive class. Caution and no obvious red flags count as negative. Accuracy = (TP + TN) / total. False alarm rate = FP / (FP + TN). The threshold is 85% accuracy and at most 10% false alarms.

| Text set | N | TP | FN | TN | FP | Accuracy | False alarms |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Development, all | 60 | 30 | 0 | 30 | 0 | 100% | 0/30 |
| Additional English | 20 | 8 | 2 | 10 | 0 | 90% | 0/10 |
| Additional Hindi | 20 | 9 | 1 | 10 | 0 | 95% | 0/10 |
| Additional Telugu | 20 | 9 | 1 | 10 | 0 | 95% | 0/10 |
| Additional, all | 60 | 26 | 4 | 30 | 0 | 93.3% | 0/30 |

- [Development CSV](evidence/development.csv) mirrors CallMetrics.java. Twenty translated scenarios give 60 rows. Each language scored 20/20 with 0/10 false alarms. Rules were tuned on these examples.
- [Additional TSV](evidence/additional.tsv) contains 60 more examples written during submission preparation with knowledge of the detector. Columns are language, expected label (1 scam, 0 genuine) and transcript. Additional.java evaluates the unchanged v2.3 CallRisk code. These examples are neither an independent blind study nor recorded calls.
- The four false negatives include an English “wire your savings” request classified as caution and three voucher or gift card variants missed across languages. Broader phrasing and noisy audio need further evaluation. Zero observed false alarms in 30 genuine examples does not guarantee a zero population rate.

## R3 · Family and privacy · MC-3

DemoActivity requires consent and offers separate sharing. DemoClient.java sends only the category in the alert request. [The integration test](DemoServer/server.test.cjs) signs in over TLS, rejects extra text, posts OTP, checks the four allowed history fields, acknowledges delivery and verifies senior status. The recorded 4 ms local round trip excludes the phone polling interval. **Not run** on two physical phones. Test opt-in, opt-out and receipt separately as described in README.

## R4 · Access controls · MC-3

DemoServer/server.cjs uses salted scrypt hashes, random one-hour sessions, endpoint role checks, request size and schema limits, rate limiting and in-memory audits. The test checks 400 invalid payload, 401 missing credentials and logout, 403 cross-role attempts, 200 administrator access and 429 excessive audit reads. It verifies audit actions and checks that test passwords and tokens are absent from the returned audit. These tests cover the family service only. The optional legacy URL service is outside that boundary.

## R5 · Language and accessibility · MC-4

The primary flow uses languages.json, an English/Hindi/Telugu selector, three-step replayable guide, scalable text, vertical scrolling, haptics and offline speech output when a matching voice is installed. Original team tools remain English. **Not run** — 360 dp layout, large fonts, screen reader, voice availability and Accessibility Scanner. Test all three languages with system text enlarged. Check controls, focus order, spoken warning, wrapping and replay. No accessibility score claimed.

## NFR · Testing, timing and setup · MC-4

- 41 rule checks passed. Synthetic model archives passed positive and malformed-input checks. The separate encrypted UDP loopback and simulated clock tests passed. The primary shared path uses HTTPS.
- 600 JVM classifications measured p95 0.263 ms and maximum 26.831 ms. Microphone capture, Vosk decoding and display are excluded.
- Node integration passed. server.cjs line coverage 60.96%, branch 77.27%, functions 84.62%. No Android or combined project coverage figure is available.
- Setup.cmd invokes keytool, tests, Gradle assembly and service startup. Test runs used a locally generated identity. The previous APK used compiled team resources and DEX plus newly compiled Java. Clean Gradle sync, full clean-machine setup and installation remain unverified. The API 35 platform and Gradle 8.9 were unavailable locally.
- The original checkout contained no commits. There is no historical GitHub activity or phase2-final tag to substantiate. The team did not reconstruct a commit timeline.

## Dashboard and scanner evidence

[The screen index](evidence/screens.md) lists all 120 labeled reconstructions. The walkthrough spans the main app, the four dashboard tabs, the two scanner routes and the direct Wi-Fi shortcut. The six photos supplied by the team informed the illustrations. No photo of a real contact, URL from the photo, password or usable pairing code is included.

### Seven direct Kotlin evaluations

Run `& ".\ScamShield\check-scanners.cmd"` with JDK 17 and Kotlin on Windows. The harness in ScamShield/checks/ScannerExamples.kt calls UrlAnalyzer.analyze and SmsAnalyzer.analyze directly. See [scanners.tsv](evidence/scanners.tsv) for exact inputs, outputs, rule contributions, warnings and next steps. Columns are type, input, label, points, factors, warnings and recommendation.

| Fictional input or test case | Observed Kotlin output | PNG |
| --- | --- | --- |
| HTTPS example domain | SAFE, 0/100 | 21 |
| HTTP example domain with login path | SUSPICIOUS, 22/100 | 22 |
| Documentation IP, verify-account and APK path | DANGEROUS, 77/100 | 23 |
| Malformed address | SUSPICIOUS, 50/100 | 24 |
| Books ready for collection | SAFE, 0/100 | 29 |
| Request to share OTP | SUSPICIOUS, 35/100 | 30 |
| Urgency, OTP and remote access | DANGEROUS, 80/100 | 31–32 |

The third URL combines HTTP (10), an IP destination (25), keywords (12) and a risky download (30). The final SMS combines credential theft (35), remote access (35) and urgency (10). The points are deterministic weights. The call classifier independently treats an explicit OTP request as high risk. These seven examples exercise local Kotlin logic and are excluded from call accuracy calculations.

### Feature-to-source audit

| Feature | Source and scope | Evidence type |
| --- | --- | --- |
| Navigation and home analytics | navigation/AppNavigation.kt, navigation/Screen.kt, ui/screens/HomeScreen.kt and ShieldApplication.java. Four bottom tabs, top shortcut, session switch, last seven days, risk breakdown, top three warning strings and latest three threats. | Source and supplied photos. Counts are illustrative scan data. |
| URL detection | detection/UrlAnalyzer.kt checks protocol, IP destinations, domain encoding, disguise, shorteners, keywords, downloads, structure, length and formatting. ui/screens/DetectionScreen.kt merges a listed result at a minimum score of 90. | Local analyzer run. External result states reconstructed. |
| External service | data/remote/UrlhausApi.kt calls the host emulator address. ScamShieldBackend/main.py validates HTTP(S), host and credentials before urlhaus_service.py requests URLhaus. | Source only. No external submission or API key used. The client uses HTTP and is outside the protected family API. |
| Manual SMS | sms/SmsAnalyzer.kt and ui/screens/SmsDetectionScreen.kt cover credentials, KYC, payment, remote control, urgency, prizes, impersonation and links. | Local analyzer run. No inbox access. |
| Alerts and local persistence | data/repository/ScanHistoryRepository.kt and data/local/ScanHistoryEntity.kt store URL and SMS content with scores and warnings in Room. SimpleScreens.kt separates scan records and emergency events, including details, delete and clear. | Source and history photo. No device deletion test. |
| Family and Settings | ui/screens/SimpleScreens.kt handles validation, duplicates, confirmation, runtime permission and app details. SmsSentReceiver.kt records Android sending callbacks locally. | Source and photos. No SMS sent. |
| Quick checks and sign-in | DemoActivity.java handles local input, reset on edit, guide replay, voice fallback, roles, session state, receipt and error UI. | Source, JVM text checks and server integration. Android interaction remains unmeasured. |
| English call shortcut | CallAnalysisActivity.java, FamilyChannel.java, SessionEvidence.java and CallHistory.java implement temporary code pairing, AES-GCM, UDP acknowledgement, local history and reviewed SMS drafts. | Loopback, wrong-key and simulated-clock checks. No physical LAN or Messages test. |

On the six photo references, 43 URL scans plus 15 SMS scans equal 58 saved records. The 18 threat alerts plus 40 low-risk records reconcile to the same total. Average risk was 23/100. The seven-day panel separately showed 54 scans, including eight dangerous and seven suspicious. The example daily distribution and individual entries are illustrative. The settings photo and shipped source have wording differences. The reconstructions use both references.

### Manual review boundaries

Use fictional data only. Verify settings in both permission states, cancel the send dialog, expand one saved result and clear only disposable records. For a private-channel rehearsal, use two test phones and observe an acknowledgement. Never infer a human response from a callback. Live network response, URLhaus, device storage transitions and Android permission dialogs are not validated by the images.
