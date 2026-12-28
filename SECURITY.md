# Security policy

## Scope

Please report issues in the current `main` branch or the Android 2.3 demo. Include the affected component and commit or app version. This project is a prototype. Earlier builds have no scheduled security updates.

## Report a vulnerability

1. Open [ScamShield's Security page](https://github.com/atharv-15p/ScamShield/security). If **Report a vulnerability** is available, use it to send a private report.
2. If private reporting is unavailable, [open a contact request](https://github.com/atharv-15p/ScamShield/issues/new?title=Private%20security%20contact%20request) asking [the maintainer](https://github.com/atharv-15p) for a private channel. Keep the public request free of technical details.
3. In private, describe the impact, expected and observed behaviour, and the steps to reproduce it using fictional input. Include Android and server versions where relevant.

Keep real calls, transcripts, phone numbers, one-time passwords, server credentials and private keys out of reports. Redact screenshots and logs. Test only with devices and accounts you control.

## Demo precautions

- Obtain consent before microphone use. Use fictional recordings and demo accounts.
- Keep the family service on a trusted private network. Never commit or distribute `DemoServer/.env`. A new server identity requires a matching app build.
- Dashboard scans can retain message and URL content on the device. Optional URL lookups may send URLs to an external service. Use public test links only.
- Review the recipient before confirming an emergency text. Avoid sending real messages during testing.

See the [test record](EVIDENCE.md) for the scope of the automated checks and remaining device tests.
