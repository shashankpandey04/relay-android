# Relay Android

Official Android SMS companion app for the **[Relay](https://github.com/shashankpandey04/relay)** project — an open-source, offline-first, privacy-first personal agent.

Built with **Kotlin** and **Jetpack Compose**, this app acts as your default SMS client and secure local bridge to your self-hosted Relay backend.

---

## Features

- **Default SMS App (`ROLE_SMS`)**: Read, manage, and send real SMS messages directly via Android's `Telephony.Sms` and `SmsManager`.
- **120-Second QR Device Pairing**: Scan a short-lived QR code from your Relay web dashboard to receive a scoped, revocable device token.
- **TRAI-Aware SMS Filtering**: Deterministic parsing for Indian A2P sender suffixes:
  - `-P` (Promotional): Ignored / kept out of the main inbox.
  - `-S` (Service) & `-T` (Transactional): Synced and encrypted to your self-hosted vault.
  - `-G` (Government): Tracked separately.
- **Ephemeral Live Sync for Personal Chats**: Real-time WebSocket relay (`/ws/device/live`) lets you view and reply to personal (10-digit) chats in your browser without ever saving personal messages to the server database.
- **Cross-Device Outbox Sending**: Polls your self-hosted Relay outbox queue to send queued A2P/non-personal messages via `SmsManager` and reports delivery status back.
- **Smart Local Parsing (Zero AI Required)**: Rule-based extraction for UPI debit/credit/refund alerts and telecom recharge expiry reminders.
- **Optional On-Device AI Boost**: Uses **ML Kit GenAI / Gemini Nano (AICore)** when supported by your device for thread summaries and fuzzy reminder suggestions—with zero cloud API calls and graceful fallback to fast deterministic rules.
- **Reply-Safe Composer**: Automatically disables replying for alphanumeric A2P headers (`-S`, `-T`, `-P`, `-G`) and only enables the composer for valid dialable phone numbers.

---

## Privacy & Security

- **No Cloud AI**: Everything runs via local deterministic rules or optional on-device NPU inference.
- **Personal Chats Never Stored on Server**: Personal SMS threads stay live over WebSocket only while connected and are never uploaded to MongoDB.
- **No Plaintext Logging**: SMS bodies, phone numbers, and contact names are never logged to Logcat.
- **Scoped Device Tokens**: Tokens are stored securely using `EncryptedSharedPreferences` / DataStore and can be revoked anytime from the Relay web dashboard.

---

## Tech Stack

- **Language & UI**: Kotlin, Jetpack Compose, Material 3
- **Networking**: OkHttp (WebSockets), Retrofit / Ktor, Kotlinx Serialization
- **QR Scanning**: CameraX + ML Kit Barcode Scanning
- **Background Sync**: WorkManager (`PeriodicWorkRequest`)
- **Optional On-Device AI**: ML Kit GenAI / AICore (Gemini Nano)

---

## Getting Started

1. Clone this repository and open it in **Android Studio**.
2. Make sure you have your self-hosted **[Relay](https://github.com/shashankpandey04/relay)** backend running (FastAPI + MongoDB).
3. Build and run the app on an Android device (**API 26 / Android 8.0+** recommended).
4. Grant the requested permissions (`SMS`, `Camera`, `Notifications`) and set Relay Android as your default SMS app if prompted.
5. Open your Relay web dashboard → **Pair Device**, generate a QR code, and scan it from the app's **Settings / Pairing** screen.

> **Note for local dev:** If testing against a local `http://<ip>:8000` backend, ensure `usesCleartextTraffic="true"` is enabled for debug builds. Use `https://` / `wss://` in production.

---

## Part of the Relay Ecosystem

- **Main Project (Backend + Web Dashboard):** [github.com/shashankpandey04/relay](https://github.com/shashankpandey04/relay)

---

## License

MIT License — see the main [Relay repository](https://github.com/shashankpandey04/relay) for details.
