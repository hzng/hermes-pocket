<h1 align="center">Hermes Pocket</h1>

<p align="center">Chat with your own <a href="https://github.com/NousResearch/hermes-agent">Hermes Agent</a> from Android over Wi-Fi or mobile data.</p>

<p align="center">
  <a href="https://github.com/hzng/hermes-pocket/releases/download/v0.5.18/HermesPocket-v0.5.18.apk"><img src="docs/download.svg" alt="Download the Android APK for Hermes Pocket v0.5.18" width="328"></a>
</p>

<p align="center">
  <strong><a href="https://github.com/hzng/hermes-pocket/releases/download/v0.5.18/HermesPocket-v0.5.18.apk">Download APK</a></strong> · Android 8+ · 7.4 MiB · Preview<br>
  <a href="https://github.com/hzng/hermes-pocket/releases/tag/v0.5.18">Release notes and SHA-256</a> · <a href="docs/remote-access.md">Sign-in guide</a> · <a href="docs/phone-guide.md#connect-obsidian">Connect Obsidian</a>
</p>

<p align="center">
  <img src="docs/chat.png" alt="One chat with collapsed tool activity and linked text" width="23%">
  <img src="docs/cron.png" alt="Next scheduled job and controls for reading replies" width="23%">
  <img src="docs/skills.png" alt="Searchable skill library" width="23%">
  <img src="docs/graph.png" alt="Interactive Obsidian link graph in offline preview" width="23%">
</p>

## Sign in from Android

Already connected? Install the APK over your current version. Keep your sign-in and app data. **[Upgrade Pocket Notes on the Pi](docs/phone-guide.md#connect-obsidian)** to follow the Hermes vault setting and discover additional model effort levels.

1. **Pi** — Run `tailscale serve status` in your SSH terminal. Copy the HTTPS address ending in `.ts.net`. No address yet? Follow the [first-time setup](docs/remote-access.md#a-private-access-with-tailscale).
2. **Android** — Connect Tailscale. Open Pocket, choose **Private · Tailscale**, paste the address and tap **Connect to Hermes**.
3. **Browser** — Check the server name. If asked for a username and password, use the **Hermes Webapp account** created on your Pi. SSH and Nous have separate credentials.
4. **Android** — Tap **Open Hermes Pocket**. If the browser stays open, switch back through **Recent apps**. Wait for **Connected** below Hermes.

[Sign-in help](docs/remote-access.md#sign-in-help) · [Internet tunnel](docs/remote-access.md#b-internet-access-without-an-android-vpn) · [Security and privacy](SECURITY.md)

## What you can do

- **[Cron](docs/phone-guide.md#cron)** shows scheduled jobs and completed replies on your Hermes host. Review three starter schedules, add your own, pause or resume a job and run an active job on demand.
- **[Photos and files](docs/phone-guide.md#images-and-reasoning)** open from the paperclip. Send PDFs, documents, spreadsheets and photos in one message, with up to four attachments total.
- **[Reasoning effort](docs/phone-guide.md#images-and-reasoning)** shows levels reported by Hermes for this chat’s model and provider. Tap the waveform beside the model. Choose **Default** to use your profile again.

- **[Chat history](docs/phone-guide.md#chat-history)** syncs to your Pi and keeps the latest 100 messages on Android after verification. Scroll up to load older messages.
- Tap **Chat ⌄** below the Hermes header for Chat, Library and Setup. Navigation starts collapsed.

- **Chat** keeps one visible conversation through model changes, compaction and fresh contexts. Stream replies, expand tool details, follow links and type `/` for suggestions. A dropped connection triggers delivery checks before any retry.
- Type `@` or tap **@** to add up to five note paths and enabled skill names to your message. Review the chips before sending.
- Hold a message and choose **[Optimize Agent](docs/phone-guide.md#optimize-agent)**. Edit the format used by a reply or create a separate one. Review the preview before applying it. When copying a prompt to a new Codex session, check **Include setup context** to add project and design instructions.
- When a draft needs a new component, review **Hermes output format** and **Prompt**. Tap **Copy Codex prompt** to get the identifier, example fields and design instructions in one copy.
- **Library → Formats** groups versions by format ID. Supported drafts move to **Implemented** automatically. Check the draft code, then tap **Needs approval** to preview and apply it. Remove a format or draft separately, or restore an earlier copy from Obsidian.
- **[Transit timeline](docs/phone-guide.md#transit-timeline)** shows each leg’s notes, schedule changes, alternatives and timetable link directly beneath its ticket. Try “timeline” in Optimize Agent in offline preview.
- **[Flight comparison](docs/phone-guide.md#flight-comparison)** lists one flight per row. Swipe to see arrival details while the flight number stays pinned. Try “flights” in Optimize Agent in offline preview.
- **[General tables](docs/phone-guide.md#general-tables)** show just the columns used in each answer. Item names stay pinned as you swipe. Try “table” in Optimize Agent in offline preview.
- Tap the **mascot in Chat** to open **Vault**. Browse the folder tree, explore note links in Graph, or edit Markdown with conflict warnings. [Install Pocket Notes once on the Pi](docs/phone-guide.md#connect-obsidian) to enable vault access. The earlier plugin still supports vault browsing.
- **Setup** shows version and profile, checks the provider and runtime, separates available models from connected apps, and lets you set the profile default with confirmation.
- **Android Share** opens a draft for Ask Hermes or Save to Obsidian. **Reply & approval alerts** notify you when a background request finishes or needs input. Pocket watches active requests for up to 30 minutes while connected.

[Phone guide and upstream API map](docs/phone-guide.md) · [Recover access](docs/phone-guide.md#recover-access)

## Optional Pi setup

Chat and sign-in work without Pocket Notes. For history sync, Vault and Optimize Agent, run the [combined Pocket Notes installer on the Pi](docs/phone-guide.md#connect-obsidian) once. Skip earlier installers. Leave Pocket open until **Setup → Chat history** reports **History synced**. Unsynced messages stay on your phone.

<p align="center">
  <img src="docs/navigation.png" width="35%" alt="Expanded navigation under the Hermes header">
  <img src="docs/optimize.png" width="35%" alt="Previewing two Kyoto place cards and the rule for using them">
</p>

## Try the app

Download the APK on a trusted Android device, open it and choose **Install**. Launch Hermes Pocket and tap **Try offline preview** to explore a sample chat without signing in. Send a message for a scripted reply, tap a tool row or expand the sources. Leave preview through Setup.

> [!IMPORTANT]
> This unofficial preview has debugging disabled and retains the original Android debug signing certificate for updates. Tests use a simulated gateway. Read the [security notes](SECURITY.md) before connecting sensitive tools or data.

## Connection details

[Set up remote access on the Pi](docs/remote-access.md) once, then use the same HTTPS address at home and away. Pocket uses the Hermes gateway directly without WhatsApp or Discord. Keep SSH or local console access for recovery.

- **Private** is the recommended route for a personal Pi. Use Tailscale Serve on the Pi and Tailscale on Android. The login page stays private.
- **Internet** uses an outbound HTTPS tunnel such as Cloudflare Tunnel. No Android VPN is required. Use Nous or owner-only OIDC and disable password sign-in before publishing the route. Do not forward port 9120.

1. With Wi-Fi off, open the Pi’s HTTPS address in your Android browser. Verify that it requires the expected login. The Webapp must run at the root of the hostname with a certificate Android trusts.
2. Choose the matching mode, enter the same address in Pocket and tap **Connect to Hermes**. Enter credentials only on your own Hermes sign-in page. Complete the browser step within three minutes. Tap **Open Hermes Pocket**. If the browser stays open, use Android Recent apps within 90 seconds. Keep Pocket open until **Connected** appears under Hermes. If the code expires or Android closes Pocket, start a fresh sign-in from Pocket.
3. Check the connected host, returned version and profile in Setup. Only use a trusted personal Pi. A Webapp login can exercise operator privileges. No provider keys or full configuration are requested. The native tokens use AES-GCM with an Android Keystore key. The cache and unsynced messages reside in app-private SQLite. The Pi stores the archive outside the vault. Neither database has additional app-level encryption. Android backup is disabled. Clearing app storage or forgetting the device loses this phone’s timeline. Forgetting does not revoke the server session or stop active tools.
4. The app creates a dedicated GUI session with a stable request ID. No session picker, lookup by title or messaging adapter is used. **Fresh context** opens another session and leaves earlier bubbles available on this device. Avoid other writers in this session. Pocket displays exchanges started here, not every outside edit of the server transcript.

### Recover an unconfirmed send from v0.2.2 or earlier

Earlier builds included an empty attachment list on text messages, which [Hermes v1.0.3 rejects before accepting the request](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/gateway/session_ingress_media.py#L152-L163). New text messages omit that field.

Once connected, tap **Check again** if needed. Pocket reads pending work, replay and transcript data. When an old unconfirmed send has no matching receipt and the session is idle with a complete transcript page, **Review send** offers two choices.

- **Set aside** keeps the row and unlocks chat without sending or cancelling anything.
- **Retry send** resubmits the same text with the same request ID. Check the Pi first for anything that could have side effects. There is no automatic resend.

This recovery option is limited to older messages. Fresh ambiguous sends and unknown outcomes stay protected against retries.

## Protocol and failure behavior

The source baseline is [Hermes v1.0.3](https://github.com/NousResearch/hermes-agent/tree/v1.0.3), with v1.0.4 as a second target.

- [Native authentication](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/hermes_cli/dashboard_auth/routes.py) uses the browser, S256 PKCE, a state-checked 127.0.0.1 callback, token exchange and refresh after HTTP 401. Each connection checks the public /api/health endpoint, then requests a one-time ticket with POST /api/auth/ws-ticket, as in [Hermes Desktop](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/apps/desktop/electron/oauth-rest-request.ts). Pocket sends the ticket in the /api/ws subprotocol and verifies the saved profile before resuming the chat.
- [Owner RPCs](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/gateway/session_controls.py) include runtime.describe, client.capabilities, session.create, session.events.since, session.resume, prompt.submit and prompt.receipt. Stop uses prompt.cancel scoped to the admission. The Pi handles interruption of a started turn and cancellation of a queued turn.
- A pre-send SQLite commit records the frozen text, mobile session, submission ID and replay checkpoint. Account, HTTPS origin and profile remain pinned. Acknowledgements supply a separate admission ID. The app checks matching pending input IDs, replayed persisted turn IDs, receipts and stored user metadata. It never matches on question text. The Pocket timeline survives compaction. A replay gap can lose interim deltas or tool labels.
- **Acceptance unconfirmed** keeps the original row. **Check again** reads the owner without another submit. An unknown outcome or inconclusive read blocks further sends except for the explicit upgrade recovery described above. Review the mobile session on the Pi before resolving it. There is no automatic retry or claim of exactly-once execution when the host itself fails.
- Slash suggestions use `commands.catalog` and `complete.slash`. Shortcuts include `/model`, `/skills`, `/new`, `/compress`, `/setup`, `/vault` and `/connectors`. Other supported commands use `command.dispatch`. Interactive workflows can require the Webapp.
- Model choices come from `model.options`. Session changes use `session.mutate`. Connected apps use `connectors.list`. Approval and clarification replies use `approval.respond` and `clarify.respond`. See the [upstream files and API methods](docs/phone-guide.md#upstream-implementation-map).
- Pocket Notes adds chat history, vault access and format synchronization to the existing authenticated connection. The [plugin source](pi/pocketnotes/__init__.py), [optimizer skill](pi/pocket-optimizer/SKILL.md) and [installer](pi/install.py) are included.

## Build and verify

Open this directory in Android Studio with JDK 21 and Android SDK 36. From PowerShell with JAVA_HOME and ANDROID_HOME set, run the following.

```powershell
.\gradlew.bat :app:assemblePreview :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

The preview APK is written to `app/build/outputs/apk/preview/app-preview.apk`. A local build uses your own debug signing certificate, so test it on a separate emulator to preserve the installed public version.

The second command uses connected Android test devices. The instrumentation suite uses a local TLS test gateway, fake credentials and separate test databases. It exercises missing acknowledgements, replay gaps, a fresh client reading persistent state, a simulated route change during a tool call, login provider selection and PKCE. It also checks workspace features and a generic approval alert when notification permission is granted. The TLS test certificate is confined to instrumentation. The downloadable APK uses normal Android trust.

For live acceptance, use a harmless read-only tool on the dedicated session. Lock during the call, reopen and compare one phone bubble against one Pi admission and one invocation. Repeat across Wi-Fi and cellular with your chosen route, after Android process death, and with the network interrupted just after Send. If the outcome cannot be proved, expect **Check again** and no automatic resubmission. Confirm that WhatsApp received no input. Also check Stop, another model and Fresh context. Real credentials and a real Pi are outside the automated suite.

Test the optional plugin on Linux with `python3 -B -m unittest discover -s pi`. Build an installer with `python3 pi/build.py pocketnotes.pyz`.

## Interface and motion

The app adapts public [React Bits](https://reactbits.dev/get-started/index) patterns directly in Kotlin. The [component review](design/React-Bits-review.md) covers the full public source snapshot. [Mention Deck](https://reactbits.dev/micro/mention-deck), [Branched Menu](https://reactbits.dev/micro/branched-menu) and [Aero Shards](https://reactbits.dev/backgrounds/aero-shards) inspired the composer and vault. The effort picker adapts [Rubber Segment](https://reactbits.dev/micro/rubber-segment) and [Wake Slider](https://reactbits.dev/micro/wake-slider) with a native segmented control and a short waveform animation. See PocketMotion.kt for the sign-in waves, gradient text, button highlight, animated working label and the arrow-to-stop morph. Reply.kt renders the collapsible trace, command suggestions, source stack and reply transitions. No WebView or JavaScript runtime receives chat text or sign-in tokens. React Bits and Open Mascot license notices are in the design folder and APK assets.

Output supports headings, simple numbered and bulleted lists, quotes, bold, inline code, copyable fenced code, and labeled web links. It is a Markdown subset. Unsupported syntax may appear literally. Source initials are local. Expanding sources shows destination hosts. Only following a link opens the browser. The working timer measures elapsed time on the phone since Send, including disconnection.

## Sprig

Tap Sprig on the sign-in screen for a wink. In Chat, tapping Sprig opens your vault. The blue thinking dots change to a mint scanning gaze when Hermes uses a tool. An amber exclamation mark means Hermes needs your attention. Sprig celebrates completed replies and looks worried after an error.

[![Sprig’s seven expressions and the app icon](docs/sprig.png)](docs/sprig.gif)

[Watch the animation](docs/sprig.gif) · The app respects the Android setting to remove animations.

[Sprig.kt](app/src/main/java/dev/hermes/pocket/Sprig.kt) blends five projected vector poses from [Open Mascot Studio](https://github.com/0oooh/open-mascot-studio/tree/b83ca3863f4e35424342d42538873af1bacddf9f). [SprigMotion.kt](app/src/main/java/dev/hermes/pocket/SprigMotion.kt) controls blinking, posture and leaf movement. The MIT notice is included. Use Node 20+ and that source revision to rebuild the base poses. The APK uses native vector drawing.

```text
node design/export.mjs /path/to/open-mascot-studio
node design/preview.mjs
```

The second command writes an interactive Sprig.html file alongside the project directory using the checked-in gallery. To capture fresh frames, run the SprigTest instrumentation test with the argument `-e sprigPreview true`. It writes 80 PNGs to the debug app cache at 20 frames per second.
