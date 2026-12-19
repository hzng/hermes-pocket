# Hermes Pocket security

Use a private Hermes profile on a machine you control. A signed-in client has broad access to the agent and its enabled tools. Keep the gateway private with [Tailscale Serve](https://tailscale.com/docs/features/tailscale-serve) and restrict access to your devices. The Private selector in Pocket cannot verify who else can reach a server.

## Installing updates

Download the APK from [this repository’s releases](https://github.com/hzng/hermes-pocket/releases). Compare its SHA-256 with the release checksum before installing. Keep your existing installation and data. Starting with v0.5.2 the published Android preview has debugging disabled. It still uses the original Android debug signing certificate for compatible upgrades. Treat this as a personal preview. A production signing key has not been provisioned.

The expected preview signing certificate SHA-256 is `2704eca5c881f99f1a5f1c17a209dbda07a4749c4dfbc455120655703b67af8f`. Android SDK users can check it with `apksigner verify --print-certs`. If the signature changes unexpectedly, stop and investigate before installing.

## What stays where

| Data | Location |
| --- | --- |
| Webapp password | Entered in the browser on your Hermes Webapp. Pocket never asks for it. |
| Sign-in | A one-time code goes to a short-lived listener on this phone. Pocket verifies state and uses PKCE. The return button only opens the app. Login tokens are protected with Android Keystore and AES-GCM. |
| Phone data | The server address, account and profile identifiers, cached messages, pending work, layouts and drafts live in app-private SQLite without additional database encryption. Android backup is disabled. |
| Pi data | Hermes keeps its own sessions. Pocket Notes can also save a separate plaintext archive under `$HERMES_HOME/pocket-history/`. Protect access to the Pi and its backups. |
| Dictation | Android’s [speech recognizer](https://developer.android.com/reference/android/speech/RecognizerIntent#ACTION_RECOGNIZE_SPEECH) handles the microphone and may use its own servers. Pocket requests offline recognition and receives text. The recognition request excludes your existing draft. Tap Send to share the completed message with Hermes. |
| Images | Pocket re-encodes selected images as JPEG and uploads them on Send. The Webapp stages them on the host and the configured provider may receive them. Removing metadata does not hide visible content. The app keeps thumbnails in memory and records only the image count alongside the chat text. |
| Explore places | Tapping **Show map** requests tiles for the visible area and can send unresolved place names, areas and addresses to Android’s geocoder. The public build uses OpenStreetMap and a separate 32 MiB tile cache. Configured Google Maps builds use Google Play services. No device location permission is requested. |
| Obsidian | Authenticated session controllers can access Markdown in the configured vault through Pocket Notes. Format preferences may be sent to the configured model automatically. Samples and backups can contain personal information. |

The [sign-in implementation](app/src/main/java/dev/hermes/pocket/Network.kt) uses a system browser and a local [callback](app/src/main/java/dev/hermes/pocket/BrowserReturn.kt). See [RFC 8252](https://www.rfc-editor.org/rfc/rfc8252.html#section-7.3) for the native loopback flow. The app requires HTTPS for the server. A public tunnel operator terminating TLS can see requests and responses.

## Reporting a concern

Avoid pasting private information into public issues, screenshots or recordings. Redact addresses, usernames, note names, messages and the complete sign-in URL. Never post codes, passwords, tokens, raw logs or database files. Use a private report if GitHub offers one. Otherwise open a minimal issue requesting a private channel and omit sensitive details.

If a credential was exposed, revoke or rotate it at its source. Removing text from a new commit leaves older copies in Git history. [GitHub’s removal guide](https://docs.github.com/en/authentication/keeping-your-account-and-data-secure/removing-sensitive-data-from-a-repository) explains the additional steps.
