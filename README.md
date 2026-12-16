<h1 align="center">Hermes Pocket</h1>

<p align="center">Chat with your own <a href="https://github.com/NousResearch/hermes-agent">Hermes Agent</a> from Android over Wi-Fi or mobile data.</p>

<p align="center">
  <a href="https://github.com/hzng/hermes-pocket/releases/download/v0.2.3/HermesPocket-v0.2.3-debug.apk"><img src="docs/download.svg" alt="Download the Android APK for Hermes Pocket v0.2.3" width="328"></a>
</p>

<p align="center">
  <strong><a href="https://github.com/hzng/hermes-pocket/releases/download/v0.2.3/HermesPocket-v0.2.3-debug.apk">Download APK</a></strong> · Android 8+ · 9.6 MiB · Debug build<br>
  <a href="https://github.com/hzng/hermes-pocket/releases/tag/v0.2.3">Release notes and SHA-256</a> · <a href="docs/remote-access.md">Set up mobile data</a> · <a href="https://github.com/hzng/hermes-pocket/releases/download/v0.1.1/HermesPocket-demo.mp4">v0.1.1 chat demo</a>
</p>

<p align="center">
  <img src="docs/welcome.png" alt="Choose Internet or Private to reach your Hermes gateway" width="30%">
  <img src="docs/chat.png" alt="Chat with links, a collapsed tool trace and the message composer" width="30%">
  <img src="docs/sources.png" alt="Expanded tool activity and source destinations" width="30%">
</p>

## Upgrading with a stuck text message

Install v0.2.3 over the previous version. Keep the saved chat and login. Earlier builds included an empty attachment list on text messages, which [Hermes v1.0.3 rejects before accepting the request](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/gateway/session_ingress_media.py#L152-L163). New text messages omit that field.

Once connected, tap **Check again** if needed. Pocket reads pending work, replay and transcript data. When an old unconfirmed send has no matching receipt and the session is idle with a complete transcript page, **Review send** offers two choices.

- **Set aside** keeps the row and unlocks chat without sending or cancelling anything.
- **Retry send** resubmits the same text with the same request ID. Check the Pi first for anything that could have side effects. There is no automatic resend.

This recovery option is limited to older messages. Fresh ambiguous sends and unknown outcomes stay protected against retries.

## Try the app

Download the APK on a trusted Android device, open it and choose **Install**. Launch Hermes Pocket and tap **Try offline preview** to explore a sample chat without signing in. Send a message for a scripted reply, tap a tool row or expand the sources. Leave preview through Settings.

> [!IMPORTANT]
> This is an unofficial, debug-signed preview for testing. The automated Android tests use a simulated gateway. Live Raspberry Pi compatibility still needs verification. Use a test profile before connecting sensitive tools or data.

## What you can do

- Keep one mobile chat across fresh model contexts, with history stored on your phone.
- Stream replies, stop a request and reconnect when Android switches networks. Pocket checks pending requests before sending anything again.
- Type `/` for command suggestions, switch models, browse skills and review managed apps.
- Share text from Android into a draft. You choose when to send it.

## Connect to your Pi

[Set up remote access on the Pi](docs/remote-access.md) once, then use the same HTTPS address at home and away. Pocket uses the Hermes gateway directly without WhatsApp or Discord. Keep SSH or local console access for recovery.

- **Private** is the recommended route for a personal Pi. Use Tailscale Serve on the Pi and Tailscale on Android. The login page stays private.
- **Internet** uses an outbound HTTPS tunnel such as Cloudflare Tunnel. No Android VPN is required. Use Nous or owner-only OIDC and disable password sign-in before publishing the route. Do not forward port 9120.

1. With Wi-Fi off, open the Pi’s HTTPS address in your Android browser. Verify that it requires the expected login. The Webapp must run at the root of the hostname with a certificate Android trusts.
2. Choose the matching mode, enter the same address in Pocket and tap **Connect to Hermes**. Enter credentials only on your own Hermes sign-in page. Complete the browser step within three minutes. When the browser asks you to return, switch back using Android Recent apps within 90 seconds. Keep Pocket open until **Connected** appears under Hermes. If the code expires or Android closes Pocket, start a fresh sign-in from Pocket.
3. Check the connected host, returned version and profile in Settings. Only use a trusted personal Pi. A Webapp login can exercise operator privileges. No provider keys or full configuration are requested. The native tokens use AES-GCM with an Android Keystore key. The history itself resides in app-private SQLite without additional encryption. Backup is disabled. Clearing app storage or forgetting the device loses this phone’s timeline. Forgetting does not revoke the server session or stop active tools.
4. The app creates a dedicated GUI session with a stable request ID. No session picker, lookup by title or messaging adapter is used. **Fresh context** opens another session and leaves earlier bubbles available on this device. Avoid other writers in this session. Pocket displays exchanges started here, not every outside edit of the server transcript.

## Protocol and failure behavior

The source baseline is [Hermes v1.0.3](https://github.com/NousResearch/hermes-agent/tree/v1.0.3), with v1.0.4 as a second target.

- [Native authentication](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/hermes_cli/dashboard_auth/routes.py) uses the browser, S256 PKCE, a state-checked 127.0.0.1 callback, token exchange and refresh after HTTP 401. Each connection checks the public /api/health endpoint, then requests a one-time ticket with POST /api/auth/ws-ticket, as in [Hermes Desktop](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/apps/desktop/electron/oauth-rest-request.ts). Pocket sends the ticket in the /api/ws subprotocol and verifies the saved profile before resuming the chat.
- [Owner RPCs](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/gateway/session_controls.py) include runtime.describe, client.capabilities, session.create, session.events.since, session.resume, prompt.submit and prompt.receipt. Stop uses prompt.cancel scoped to the admission. The Pi handles interruption of a started turn and cancellation of a queued turn.
- A pre-send SQLite commit records the frozen text, mobile session, submission ID and replay checkpoint. Account, HTTPS origin and profile remain pinned. Acknowledgements supply a separate admission ID. The app checks matching pending input IDs, replayed persisted turn IDs, receipts and stored user metadata. It never matches on question text. Local history survives compaction. A replay gap can lose interim deltas or tool labels.
- **Acceptance unconfirmed** keeps the original row. **Check again** reads the owner without another submit. An unknown outcome or inconclusive read blocks further sends except for the explicit upgrade recovery described above. Review the mobile session on the Pi before resolving it. There is no automatic retry or claim of exactly-once execution when the host itself fails.
- Slash suggestions use commands.catalog and complete.slash. Executable shortcuts in this build are /model, /skills, /new and /connectors. Model selection uses model.options and session.mutate. Managed apps use connectors.list separately. Skills use read-only /api/skills and /api/skills/content. Additional commands, guarded model changes, edits, and clarification prompts may still require the Webapp. Basic foreground approval events support Allow once or Deny. Test on your gateway before relying on them.
- Android Share accepts text into the draft. Nothing is submitted until Send. Vault editing, Save to Obsidian, remote setup and disconnected push notifications remain future milestones. No broad Pi filesystem endpoint is exposed by this client.

## Build and verify

Open this directory in Android Studio with JDK 21 and Android SDK 36. From PowerShell with JAVA_HOME and ANDROID_HOME set, run the following.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

The second command uses connected Android test devices. The instrumentation suite uses a local TLS test gateway, fake credentials and separate test databases. It exercises missing acknowledgements, replay gaps, a fresh client reading persistent state, a simulated route change during a tool call, login provider selection and PKCE. The TLS test certificate is confined to instrumentation. The downloadable APK uses normal Android trust.

For live acceptance, use a harmless read-only tool on the dedicated session. Lock during the call, reopen and compare one phone bubble against one Pi admission and one invocation. Repeat across Wi-Fi and cellular with your chosen route, after Android process death, and with the network interrupted just after Send. If the outcome cannot be proved, expect **Check again** and no automatic resubmission. Confirm that WhatsApp received no input. Also check Stop, another model and Fresh context. Real credentials and a real Pi are outside the automated suite.

## Interface and motion

The app adapts nine public [React Bits](https://reactbits.dev/get-started/index) patterns directly in Kotlin. The [component review](design/React-Bits-review.md) covers the full public source snapshot. See PocketMotion.kt for the sign-in waves, gradient text, button highlight, animated working label and the arrow-to-stop morph. Reply.kt renders the collapsible trace, command suggestions, source stack and reply transitions. No WebView or JavaScript runtime receives chat text or sign-in tokens. React Bits and Open Mascot license notices are in the design folder and APK assets.

Output supports headings, simple numbered and bulleted lists, quotes, bold, inline code, copyable fenced code, and labeled web links. It is a Markdown subset. Unsupported syntax may appear literally. Source initials are local. Expanding sources shows destination hosts. Only following a link opens the browser. The working timer measures elapsed time on the phone since Send, including disconnection.

## Sprig

Original lime pebble character. The [Open Mascot Studio](https://github.com/0oooh/open-mascot-studio/tree/b83ca3863f4e35424342d42538873af1bacddf9f) definition is in design/sprig.json. The MIT notice is included. The build bundles five projected vector poses, drawn and interpolated by Sprig.kt with separate eye movement and blink timing. It honors disabled system animations. Rebuild the poses with Node 20+ and a checkout of that revision. No Node runtime ships in the app.

```text
node design/export.mjs /path/to/open-mascot-studio
node design/preview.mjs
```

The second command writes an interactive Sprig.html file alongside the project directory.
