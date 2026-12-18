# SMS-C — Open-source Android SMS app with end-to-end encryption (no internet)

[Versión en español → README.md](README.md)

**SMS-C** is an open-source **Android SMS messenger with optional end-to-end encryption (AES-256-GCM)** that **never touches the internet**. Its interface closely mirrors Google Messages, so anyone can use it right away. It is designed for **crisis situations where privacy matters most**: natural disasters, censorship, mobile-data shutdowns, or areas with no Wi-Fi where an SMS can still get through.

![MIT License](https://img.shields.io/badge/license-MIT-green)
![Android 7.0+](https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
![No internet](https://img.shields.io/badge/INTERNET%20permission-none-blue)
![Status](https://img.shields.io/badge/status-beta-orange)

> ## ⚠️ Disclaimer: unstable or very slow connections
>
> **The app has known issues when the mobile signal is unstable or very slow**: sending may be delayed, a message may show as "Not sent" even though it is later delivered, and delivery status may update late. SMS-C relies on your carrier's network and, with weak coverage, Android may delay or retry sends.
>
> **I am working on this and an update is coming soon** to improve behavior on poor networks. Meanwhile, if a message shows "Not sent", tap it to **retry**, and for anything critical confirm delivery through another channel.
>
> This is beta software: **do not rely on it as your only means of communication where someone's life or safety is at stake.**

## What it does

SMS-C replaces your default SMS app. You see your conversations, type, and send as usual. For the chats **you choose**, you and your contact set the same shared password; from then on messages travel **encrypted**, so your carrier and anyone intercepting the SMS cannot read them.

## Features

- 🔒 Optional **per-chat end-to-end encryption**: AES-256-GCM, key derived with PBKDF2-HMAC-SHA256 (150,000 iterations).
- 📵 **No internet permission** — the app cannot send data to any server. No analytics, ads or accounts.
- 💬 **Google-Messages-style UI** (Material 3): conversation list, search, bubbles, sent/delivered status.
- ✅ **Interoperable**: unencrypted messages are plain SMS; encrypted ones appear as `SMSC:…` text on other apps.
- 🔔 Notifications with **quick reply** and *mark as read*.
- 🔁 **One-tap retry** for failed messages, with a plain-language reason.
- 📱 Dual-SIM support.
- 🔑 Passwords stored with the **Android Keystore**, excluded from backups and device transfers.
- 🪶 Tiny APK (~1.4 MB), **Android 7.0 (API 24)+**.

## Install

1. Download the latest `SMS-C-x.y.apk` from the **[Releases](../../releases)** page.
2. Allow installs from unknown sources, open the APK and install.
3. Verify the SHA-256 shown in the release notes: `sha256sum SMS-C-x.y.apk`.

Or build it yourself — see below.

## How to use it

1. **First launch:** tap *Set as default* (Android requires this to receive SMS) and grant permissions (SMS, contacts, notifications).
2. **Plain message:** tap *Start chat*, type a name or number, send. Without encryption it is a regular SMS.
3. **Enable encryption:** agree on a password **in person or by phone — never by SMS**. Open the chat → tap the ⓘ (contact details) icon → *Set encryption* → enter the password (min. 8 chars with a letter, a digit and a symbol). **Your contact must do the same with the exact same password.**
4. From then on, outgoing messages to that contact are encrypted and incoming ones are decrypted automatically (green lock).
5. Change or disable it in the chat's *Details*, and tell your contact.

See [`docs/USAGE.md`](docs/USAGE.md) for the full guide.

## How the encryption works

1. Both users enter the **same password** on their phones; it never travels over the network.
2. For each sender a random **salt** is generated and a **256-bit key** is derived with **PBKDF2-HMAC-SHA256**.
3. The text is encrypted with **AES-256-GCM** using a random IV per message; GCM authenticates it, so tampering or a wrong password fails loudly.
4. The output is Base64-encoded with an `SMSC:` prefix and sent as a normal text SMS (GSM-7 characters only).
5. The receiver detects the prefix, re-derives the key from the salt in the message and decrypts.

Full details: [`docs/HOW_IT_WORKS.md`](docs/HOW_IT_WORKS.md).

## Security model

**Protects:** message **content** against carriers and SMS interception.
**Does not protect:** metadata (who/when), forward secrecy (a leaked password exposes captured past messages), malware or an unlocked phone. It does not hide that you use encryption. **No independent security audit has been performed.** Report vulnerabilities via [`SECURITY.md`](SECURITY.md).

## Known limitations

- ⚠️ Unstable/slow networks (see disclaimer) — fix in progress.
- MMS: existing media messages can be **read**; incoming MMS download and MMS sending are **not supported** yet. Group chats are read-only.
- Both parties need SMS-C for encryption; ~80 plain characters fit in one encrypted SMS part.
- Android only; Spanish UI only for now.

## Build from source

```bash
git clone https://github.com/kriswarrior/SMS-C.git && cd SMS-C
export ANDROID_HOME=$HOME/Android/Sdk      # or create local.properties with sdk.dir=...
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease                  # unsigned unless keystore.properties exists
```

Requires JDK 17+ and the Android SDK (API 37). To sign releases, copy `keystore.properties.example` to `keystore.properties`.

## Tech stack & licenses

Kotlin · Jetpack Compose · Material 3 · platform `javax.crypto` + Android Keystore (no third-party crypto libraries) · Gradle 9.9 · AGP 9.5. Third-party licenses: [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md). Built from scratch with the assistance of an AI tool.

## Contributing

PRs welcome — see [`CONTRIBUTING.md`](CONTRIBUTING.md).

## License

[MIT](LICENSE)

---

<sub>Keywords: encrypted SMS app Android, secure messaging without internet, offline end-to-end encryption, AES-256-GCM SMS, PBKDF2, emergency and crisis messaging, Google Messages alternative, open source, Kotlin, Jetpack Compose, privacy.</sub>
