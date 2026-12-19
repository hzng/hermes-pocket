<h1 align="center"><img src="docs/pocket.svg" width="100%" alt="Hermes Pocket — Your Hermes Agent on Android"></h1>

<p align="center">
  Keep one conversation with <a href="https://github.com/NousResearch/hermes-agent">Hermes</a>, turn replies into reusable layouts, and edit your Obsidian notes from your phone.
</p>

<p align="center">
  <a href="https://github.com/hzng/hermes-pocket/releases/download/v0.5.23/HermesPocket-v0.5.23.apk"><img src="docs/download.svg" alt="Download the Android APK for Hermes Pocket v0.5.23" width="302"></a><br>
  <strong><a href="https://github.com/hzng/hermes-pocket/releases/download/v0.5.23/HermesPocket-v0.5.23.apk">Download APK</a></strong> · Android 8+ · 8.1 MiB · Preview<br>
  <a href="https://github.com/hzng/hermes-pocket/releases/tag/v0.5.23">Release notes &amp; SHA-256</a> · <a href="SECURITY.md">Security</a>
</p>

<p align="center">
  <a href="#sign-in-from-android">Quick start</a> ·
  <a href="#pocket-or-hermes-mobile">Compare apps</a> ·
  <a href="#reply-formats">Format IDs</a> ·
  <a href="docs/phone-guide.md">Guide</a>
</p>

<p align="center">
  <a href="docs/chat.png"><img src="docs/chat.png" width="31%" alt="Chat showing a Kyoto day plan with collapsed tool calls and linked places"></a>
  <a href="docs/transit.png"><img src="docs/transit.png" width="31%" alt="Optimize Agent preview with two bus tickets, a transfer and an alternative departure"></a>
  <a href="docs/graph.png"><img src="docs/graph.png" width="31%" alt="Obsidian graph showing how the Japan note connects to Kyoto, Osaka and other notes"></a>
</p>
<p align="center"><em>Chat &nbsp; · &nbsp; Transit timeline &nbsp; · &nbsp; Obsidian graph</em><br>
<sub>Android screenshots from the offline preview. Tap any screen for the full image.</sub></p>

## Try it without a server

Choose **Try offline preview** on the sign-in screen. Hold the Kyoto reply, tap **Optimize Agent**, type `timeline`, then tap **Create preview**. You’ll see the sample bus itinerary above. Tap the leafy mascot in Chat to explore the sample vault.

Preview changes are temporary. For live replies, Pocket connects directly to the Hermes Webapp on your own computer or Pi over HTTPS. You can use Wi-Fi or mobile data without routing messages through WhatsApp or Discord.

## Pocket or Hermes Mobile?

Both Android apps connect to a Hermes host and support chat, model selection, skills and scheduled jobs. **Pocket is a good fit if most of your work starts in chat and ends in a note, a decision or a plan.** If you spend more time managing the server, [Hy4ri’s Hermes Mobile](https://github.com/Hy4ri/hermes-mobile#features) has a broader set of admin tools.

| What matters to you | Hermes Pocket | [Hermes Mobile](https://github.com/Hy4ri/hermes-mobile#features) |
| --- | --- | --- |
| Picking up a conversation | One timeline stays visible through model switches, compaction and fresh contexts. | Browse separate sessions or jump into recent conversations from the launcher. |
| Keeping history on the host | With Pocket Notes, the host archives verified exchanges. Pocket keeps the latest 100 messages offline and loads older pages on scroll. | Keeps local chat history in Android’s Room database. |
| Working with the answer | Approve a reusable reply layout, then follow a ticket, compare rows or edit a linked vault note. | Organize work on Kanban boards and track milestones. |
| Checking scheduled work | Read recent job replies in a separate inbox. Start with an email, calendar or weekly tasks template. | Manage jobs and opt into completion alerts while connected. |
| Managing Hermes | Check the active profile, choose a model and change reasoning effort when supported. | Manage profiles and plugins, inspect live logs and edit environment settings. |

Pocket’s **[optional host plugin](#optional-pi-setup)** enables live Obsidian access, history sync and Optimize Agent. See [Pocket’s phone guide](docs/phone-guide.md) and [Hermes Mobile’s feature list](https://github.com/Hy4ri/hermes-mobile#features) for details.

## Reply formats

**Teach Pocket how you want a recurring answer to look.** For example, ask for each bus leg on its own ticket, with the backup departure underneath. That keeps a backup bus from looking like the next stop.

1. Hold a reply and choose **Optimize Agent**. Edit the existing format or create one. Review the context before sharing it with a separate Hermes session.
2. Describe the change, tap **Create preview**, then review the sample and matching rule. Tap **Apply format** when you’re happy with it.
3. If a new control needs app code, tap **Copy Codex prompt**. For a new Codex session, select **Include setup context** before copying. The draft waits for a compatible build. Once supported, find it under **Library → Formats → Implemented → Needs approval**.

| Built-in layout | Format ID | What you see |
| --- | --- | --- |
| [Explore places](docs/phone-guide.md#explore-places) | `places.explore.v1` | Pinch to zoom, drag to pan and tap a pin or name for details. The public build uses OpenStreetMap. Google Maps requires a configured build. |
| [Transit timeline](docs/phone-guide.md#transit-timeline) | `travel.transit.timeline.v1` | Tickets in travel order, with notes, alternatives and timetable links under each leg. |
| [Flight comparison](docs/phone-guide.md#flight-comparison) | `travel.flights.table.v1` | Flight numbers stay visible as you swipe across departure and arrival details. |
| [General table](docs/phone-guide.md#general-tables) | `general.table.v1` | A pinned item column and up to 11 additional columns. Empty columns stay hidden. |

A format ID identifies the layout. The short code above a draft identifies a particular revision. **Implemented** means Pocket can render it. **Active** means you approved it. [Manage drafts, rules and backups →](docs/phone-guide.md#manage-formats)

## Everyday use

<p align="center">
  <a href="docs/skills.png"><img src="docs/skills.png" width="30%" alt="Library search and enabled skills"></a>
  <a href="docs/cron.png"><img src="docs/cron.png" width="30%" alt="Cron jobs showing Morning inbox scheduled and Today’s calendar paused"></a>
  <a href="docs/tree.png"><img src="docs/tree.png" width="30%" alt="Expanded Obsidian folder tree with travel notes"></a>
</p>

- **[Chat](docs/phone-guide.md#everyday-use)** · Type `/` for commands or `@` to reference a skill or note. Expand tool activity when you want details. If the connection drops after Send, Pocket checks the original request before offering recovery.
- **[Photos, files and effort](docs/phone-guide.md#images-and-reasoning)** · Tap **+** to attach photos or files, mention notes or skills, or browse commands. Tap the microphone to dictate a draft. Drag the waveform slider to preview the model’s effort levels, then tap **Apply**. For Muse Ember 1.1, Pocket can also show Meta’s documented levels when Hermes omits them.
- **[Obsidian](docs/phone-guide.md#explore-your-notes)** · Open the tree or graph and edit Markdown. If a note changed elsewhere, reload it or save a copy. Android Share opens a draft for **Ask Hermes** or **Save to Obsidian**.
- **[Cron](docs/phone-guide.md#cron)** · Review and schedule **Morning inbox**, **Today’s calendar** or **Weekly open tasks**. Check account access first. Jobs run on your host, can use model tokens and start only after you confirm. Read results under **Cron → Replies**.
- **[Chat alerts](docs/phone-guide.md#shortcuts)** · Enable **Setup → Reply & approval alerts**. Pocket can watch an active chat request for up to 30 minutes while connected. Android background limits can interrupt alerts. Cron results stay in the Replies panel.

## Sign in from Android

Already paired? Install the APK over your current version to keep your sign-in and app data. Pocket Notes 1.3 is unchanged across v0.5.15–v0.5.23.

1. **Pi or computer** · Follow the [first-time Tailscale guide](docs/remote-access.md#a-private-access-with-tailscale). If Serve is already running, use `tailscale serve status` to find your HTTPS address ending in `.ts.net`.
2. **Android** · Connect Tailscale. Open Pocket, choose **Private · Tailscale**, paste the address and tap **Connect to Hermes**.
3. **Phone browser** · Verify the server name. For password sign-in, use the Hermes Webapp account you created on the host. SSH and Nous accounts have separate credentials.
4. **Android** · Tap **Open Hermes Pocket** or return through **Recent apps**. Wait for **Connected** below Hermes. Expand the navigation pill to open Chat, Library, Cron or Setup.

[Sign-in help](docs/remote-access.md#sign-in-help) · [Internet access without an Android VPN](docs/remote-access.md#b-internet-access-without-an-android-vpn) · [Recover access](docs/phone-guide.md#recover-access)

> [!IMPORTANT]
> Use a trusted personal host. A Webapp login can grant operator privileges. This unofficial preview has debugging disabled and uses the original Android debug signing certificate for updates. Tests use a simulated gateway. Read the [security notes](SECURITY.md) before connecting sensitive tools or data.

## Optional Pi setup

Chat, skills and cron work with your existing Hermes connection. [Install Pocket Notes on the host](docs/phone-guide.md#connect-obsidian) for Obsidian, Optimize Agent and [chat history sync](docs/phone-guide.md#chat-history).

Keep Pocket open until **Setup → Chat history** shows **History synced**. Unsynced messages stay on the phone and can exceed the cache limit. Without the plugin, history stays local. Clearing app data or forgetting the connection loses this installation’s timeline.

## Meet Sprig

Tap Sprig on the sign-in screen for a wink. In Chat, the blue thinking dots turn into a mint scanning gaze during tool calls. An amber exclamation mark means Hermes needs you. Tap Sprig to open your vault.

<p align="center">
  <a href="docs/sprig.gif"><img src="docs/sprig.png" width="680" alt="Sprig’s seven expressions and Android launcher icon"></a><br>
  <a href="docs/sprig.gif">Watch Sprig in motion</a>
</p>

## For developers

[Source and API map](docs/phone-guide.md#upstream-implementation-map) · [Security model](SECURITY.md) · [Design notes](design/React-Bits-review.md)

<details>
<summary><strong>Connection, storage and recovery</strong></summary>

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

</details>

<details>
<summary><strong>Protocol and delivery checks</strong></summary>

## Protocol and failure behavior

The source baseline is [Hermes v1.0.3](https://github.com/NousResearch/hermes-agent/tree/v1.0.3), with v1.0.4 as a second target.

- [Native authentication](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/hermes_cli/dashboard_auth/routes.py) uses the browser, S256 PKCE, a state-checked 127.0.0.1 callback, token exchange and refresh after HTTP 401. Each connection checks the public /api/health endpoint, then requests a one-time ticket with POST /api/auth/ws-ticket, as in [Hermes Desktop](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/apps/desktop/electron/oauth-rest-request.ts). Pocket sends the ticket in the /api/ws subprotocol and verifies the saved profile before resuming the chat.
- [Owner RPCs](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/gateway/session_controls.py) include runtime.describe, client.capabilities, session.create, session.events.since, session.resume, prompt.submit and prompt.receipt. Stop uses prompt.cancel scoped to the admission. The Pi handles interruption of a started turn and cancellation of a queued turn.
- A pre-send SQLite commit records the frozen text, mobile session, submission ID and replay checkpoint. Account, HTTPS origin and profile remain pinned. Acknowledgements supply a separate admission ID. The app checks matching pending input IDs, replayed persisted turn IDs, receipts and stored user metadata. It never matches on question text. The Pocket timeline survives compaction. A replay gap can lose interim deltas or tool labels.
- **Acceptance unconfirmed** keeps the original row. **Check again** reads the owner without another submit. An unknown outcome or inconclusive read blocks further sends except for the explicit upgrade recovery described above. Review the mobile session on the Pi before resolving it. There is no automatic retry or claim of exactly-once execution when the host itself fails.
- Slash suggestions use `commands.catalog` and `complete.slash`. Shortcuts include `/model`, `/skills`, `/new`, `/compress`, `/setup`, `/vault` and `/connectors`. Other supported commands use `command.dispatch`. Interactive workflows can require the Webapp.
- Model choices come from `model.options`. Session changes use `session.mutate`. Connected apps use `connectors.list`. Approval and clarification replies use `approval.respond` and `clarify.respond`. See the [upstream files and API methods](docs/phone-guide.md#upstream-implementation-map).
- Pocket Notes adds chat history, vault access and format synchronization to the existing authenticated connection. The [plugin source](pi/pocketnotes/__init__.py), [optimizer skill](pi/pocket-optimizer/SKILL.md) and [installer](pi/install.py) are included.

</details>

<details>
<summary><strong>Build the APK and run tests</strong></summary>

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

</details>

<details>
<summary><strong>Native UI, motion and credits</strong></summary>

## Interface and motion

The app adapts public [React Bits](https://reactbits.dev/get-started/index) patterns directly in Kotlin. [Prompt Bar](https://reactbits.dev/micro/prompt-bar) inspired the source menu, voice shortcut, and glow at maximum effort. The [component review](design/React-Bits-review.md) covers the full public source snapshot. [Mention Deck](https://reactbits.dev/micro/mention-deck), [Branched Menu](https://reactbits.dev/micro/branched-menu) and [Aero Shards](https://reactbits.dev/backgrounds/aero-shards) inspired the composer and vault. The effort picker adapts [Wake Slider](https://reactbits.dev/micro/wake-slider) with a native slider and a waveform that responds as you drag. See PocketMotion.kt for the sign-in waves, gradient text, button highlight, animated working label and the arrow-to-stop morph. Reply.kt renders the collapsible trace, command suggestions, source stack and reply transitions. No WebView or JavaScript runtime receives chat text or sign-in tokens. React Bits and Open Mascot license notices are in the design folder and APK assets.

Output supports headings, simple numbered and bulleted lists, quotes, bold, inline code, copyable fenced code, and labeled web links. It is a Markdown subset. Unsupported syntax may appear literally. Source initials are local. Expanding sources shows destination hosts. Only following a link opens the browser. The working timer measures elapsed time on the phone since Send, including disconnection.

[Sprig.kt](app/src/main/java/dev/hermes/pocket/Sprig.kt) blends five projected vector poses from [Open Mascot Studio](https://github.com/0oooh/open-mascot-studio/tree/b83ca3863f4e35424342d42538873af1bacddf9f). [SprigMotion.kt](app/src/main/java/dev/hermes/pocket/SprigMotion.kt) controls blinking, posture and leaf movement. The MIT notice is included. Use Node 20+ and that source revision to rebuild the base poses. The APK uses native vector drawing.

```text
node design/export.mjs /path/to/open-mascot-studio
node design/preview.mjs
```

The second command writes an interactive Sprig.html file alongside the project directory using the checked-in gallery. To capture fresh frames, run the SprigTest instrumentation test with the argument `-e sprigPreview true`. It writes 80 PNGs to the debug app cache at 20 frames per second.

</details>
