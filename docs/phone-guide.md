# Hermes Pocket on Android

Install the [v0.5.23 APK](https://github.com/hzng/hermes-pocket/releases/download/v0.5.23/HermesPocket-v0.5.23.apk) over an older Pocket build to keep its data. If already paired over Tailscale, keep your current address and sign-in. For a new phone, follow [remote access](remote-access.md) and choose **Private · Tailscale**.

## Everyday use

Tap **Chat ⌄** directly below the Hermes header to expand navigation. Choose Chat, Library or Setup. The menu collapses after you choose a page. The mascot still opens Vault.

## Chat history

1. **Pi** — Use the [combined installer](#connect-obsidian) once. It covers chat history, the vault and Optimize Agent. You can skip all earlier installers. Wait for active work to finish before restarting the gateway.
2. **Android** — Update the existing app in place. Keep its data and login. Open Pocket with Tailscale connected and keep it open for the first transfer. Expand the navigation row and choose **Setup → Chat history**.
3. Wait for **History synced**. Pocket copies completed exchanges to the Pi in order. It compares the SHA-256 of each saved exchange with the original and checkpoints the result. It checks for already accepted batches after a disconnect. No old prompt is submitted to the model again. If a transfer fails, the original unsynced messages remain on your phone. Reconnect or tap **Sync history** to continue.
4. Return to Chat and scroll up. Pocket loads older messages in pages of up to 20 exchanges. The recent 100 individual messages remain available offline, counting each question and reply separately. Older pages are held in memory while you read and released when you return to the latest messages. Unsynced exchanges and pending sends can temporarily exceed the limit. Without the updated Pi plugin, the phone keeps its local originals.

The archive is one SQLite file per Pocket installation under `$HERMES_HOME/pocket-history/` (normally `~/.hermes/pocket-history/`). It lives outside Obsidian and survives model changes and fresh contexts. Protect and back up this folder on the Pi. It contains chat text and tool summaries in plaintext with private filesystem permissions. A trusted session controller can access the archive with its stream ID. The phone keeps that ID in private app data. **Do not clear storage, uninstall Pocket or forget the device to fix a sync problem.** Re-pairing creates a new timeline. This version has no automatic import from an earlier installation.

The [Android migration and paging code](../app/src/main/java/dev/hermes/pocket/Timeline.kt) uses the [history RPC](../pi/pocketnotes/history.py) over the existing authenticated WebSocket. A separate archive preserves the phone’s original timeline across multiple Hermes sessions, including turns no longer available in the active model context.

## Images and reasoning

Tap **+** to add a source. Choose **Notes & skills** to mention a vault note or enabled skill, or **Slash commands** in an empty draft to browse Hermes actions. You can still type `@` or `/` directly.

Tap the **microphone** to dictate. Android’s speech recognizer returns editable text that Pocket adds to the end of the draft. Canceling preserves the draft. Review it before tapping **Send**. Offline recognition is requested, but [your speech service](https://developer.android.com/reference/android/speech/RecognizerIntent#EXTRA_PREFER_OFFLINE) may still process audio online. If no recognizer is installed, try voice typing on your keyboard.

<img src="prompt-bar.png" width="280" alt="The source menu above the Android prompt bar">

Tap **+** and choose **Photos** or **Files**. Select items in the Android picker and confirm to add them to your draft. You can mix photos and files with up to four attachments total. Tap **×** to remove an item. Type a question and tap **Send**.

**Files** accepts PDFs, Word and Excel documents, CSV, Markdown, plain text and other formats that Android can open for selection. Each file can be up to 16 MiB. Hermes reads files with the tools available on your host. Scanned PDFs may require OCR. Without a caption, Pocket asks Hermes to summarize the files or describe the photos.

Pocket streams the selected file to Hermes on Send. Chat history keeps the filename with the message. Hermes may retain a copy of the uploaded file even if the message fails to send. [Hermes file upload](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/hermes_cli/web_routers/uploads.py) · [Session attachment handling](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/gateway/session_ancillary.py#L159).

The Photos picker prepares still JPEGs up to 2,048 pixels on the longest side and removes metadata. Choose images under 24 MB. Each prepared image must fit 4 MB. Your Pi and its configured vision provider may receive and retain the contents. Some models need a configured vision tool. If upload fails, Pocket keeps your draft for another attempt.

Thumbnails stay in memory for up to 12 recent image messages. After a restart the chat shows an image count. The Pocket history archive stores the count and message text, without image bytes or Pi file paths. Offline preview keeps the images on the phone.

Tap the **waveform** beside the model. Drag the handle or tap along the wave to preview a level. Each dot is one stop. The stops depend on your current model. Tap **Apply** to change the effort for this chat. Closing the sheet discards the preview. Slide to **Default** at the left and tap **Apply** to clear the override. Your profile default can still be Max.

<img src="effort.png" width="280" alt="The reasoning effort waveform slider set to High in the offline preview">

Pocket checks `model.options` for the active provider and model, then asks Pocket Notes 1.3 when the list is missing or empty. If both sources omit the levels for `muse-ember-1.1`, Pocket labels and offers [Meta’s published choices](https://dev.meta.ai/docs/reasoning) from the [bundled catalog](../app/src/main/assets/effort-catalog.json). Muse Ember does not support Off. A provider that explicitly disables reasoning keeps it disabled. Use **Refresh levels** to request a fresh catalog from Hermes when the fallback or missing-level notice appears.

To try this without a host, enter **Try offline preview**, tap the model name, choose **muse-ember-1.1** and tap **Max**. Select **Medium → Apply** and reopen the picker. This only changes the sample chat.

Higher effort can take longer and use more tokens. Pocket uses the levels the model reports when available. Some providers limit or ignore the requested level. Changing reasoning effort leaves the model and its tool access unchanged.

Pocket uses the existing [Webapp image upload](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/hermes_cli/web_routers/files.py#L799), [prompt attachments](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/gateway/session_ingress_media.py#L152) and [session reasoning control](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/gateway/session_setting_commands.py#L75).

### Change the model for this chat

1. Wait for the current reply to finish. Tap the model beside the message box, or open **Setup → Model**, and choose the provider and model. **Default for new chats** changes a different setting.
2. If Hermes asks for confirmation, read the warning. **Switch in this chat** confirms that selection. **Cancel** leaves the current setting alone.
3. After the switch finishes, open **Effort** and choose a level for the new model. If the picker is empty, tap **Refresh levels** and check the provider in Setup.

If Hermes rejects a choice, Pocket shows a reason such as `permission_denied` or `session_busy`. For a session version conflict with fresh counters, Pocket can try the same unconfirmed choice once after Hermes explicitly refuses the first attempt. If a reply is lost, Pocket reads the active settings on reconnect without repeating the request. For a persisting refusal, check **Setup → Check provider and runtime** and share only the reason code, provider and model name when reporting the problem.

## Shortcuts

- **Chat** keeps a single timeline on this phone. Tap a faint tool row to expand it or tap a link label to open its destination. Check the destination host in Sources when unsure. Type `/` for live suggestions. Use `/model` for this session, `/connectors` for connected services, `/compress` to summarize context or `/new` to start fresh. Some interactive commands require the Webapp.
- **Library → Skills** searches the current library and opens skill instructions. Confirming a toggle changes that skill on the Pi for this profile. Other clients can be affected.
- Tap **+ → Notes & skills** or type `@` at the start of a word to search loaded note paths and enabled skills. Add up to five, tap a chip to remove it, and press Send to share the names and paths as text. Hermes can use its own configured tools to read the referenced notes.
- Tap the **mascot at the top left of Chat** or use `/vault`. **Vault** browses, creates and edits Markdown after the one-time setup below. Search filters loaded paths. Load more for larger vaults. Save before leaving the app. An unsaved draft can survive tab changes but can be lost if Android stops the process.
- **Setup** shows connection details, checks provider readiness on request, changes the session model and offers a separate confirmed default for new chats. Keep provider sign-in and advanced settings on the host or in its Webapp. Pocket has no general remote shell.
- **Android Share** accepts plain text, including URLs. Choose Hermes Pocket, then **Ask Hermes** or **Save to Obsidian**. Review the draft before pressing Send or Save. An existing note draft must be closed before creating another.
- Turn on **Setup → Reply & approval alerts** and allow Android notifications. During a request Pocket can keep the connection open for up to 30 minutes. A private notification opens chat for a decision or answer. **Hermes replied** appears once for a completed request while the app is in the background. Tap it to open chat. Android’s **Completed replies** notification channel controls the sound. Review tool details there. Unsupported approval types need the Webapp. This relies on the app staying alive and connected. A killed process, Android background limits or lost connectivity can interrupt alerts. Reliable alerts after process death would need a push service or another always-on component.

## Cron

Tap the navigation bar below Hermes and choose **Cron**, or send `/cron`. Pocket uses your existing login and the current profile on the Pi. The [Hermes scheduling API](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/hermes_cli/web_routers/cron.py) handles execution. The Pi and scheduler must be running at the scheduled time. You can close Pocket. No additional Pi plugin is needed for Cron.

1. **On Android**, open **Cron → Add jobs**. Tap any starter to customize the prompt, time zone or five-field cron schedule. Choose **Custom job** for a blank form.
2. Tap **Review starter jobs** to see all missing starters together, or **Review schedule** for one job. Check the times and tap **Start jobs**. Installing the APK alone doesn't schedule work. **Offline preview** only uses temporary examples.
3. **Jobs → Manage** lets you pause, resume or run a scheduled job now. A manual run can use tools, cost tokens and deliver results to a job’s existing destination. Check that destination first. Use the Hermes dashboard to modify or delete existing jobs.
4. Tap **Replies** on a job or at the top for recent history across jobs. Pocket fetches up to 20 recent runs per job, initially checking the eight most recently run jobs. Open a row for the final assistant reply. Script-only records may have just an output preview. Refresh to see newly finished runs.

| Starter | Schedule | What it checks |
| --- | --- | --- |
| Morning inbox | Daily at 08:00 | Up to five unread messages from the last 24 hours that need attention |
| Today’s calendar | Daily at 07:30 | Events, conflicts and preparation |
| Weekly open tasks | Friday at 17:00 | Open tasks in recently changed Obsidian notes |

The starter zone comes from your phone when you create the jobs. It stays fixed when you travel. Next and last run timestamps display in the phone’s current zone. New jobs use local Hermes delivery and skip missed runs. If setup is interrupted, refresh first. Pocket skips existing job names even when paused.

**Before scheduling**, check that Hermes on the Pi can read the account or vault. Pocket never asks for email credentials. The starter prompts request read-only summaries. For enforced restrictions use read-only connector permissions on the Pi. Hermes may process content through your configured model provider and retain it in cron history. Pocket loads replies on demand without adding them to the mobile chat archive. The existing background reply alerts cover chat requests only.

## Explore your notes

Tree shows nested folders. Tap a folder to fold or expand it. Search expands matching paths. Tap a file to edit it.

Graph reads up to 32 source notes per group from the installed Pocket Notes plugin. It resolves common wiki links and Markdown links against loaded paths, including links to other groups. A view shows at most 48 nodes and 144 connections. Load more notes for links beyond the current directory listing. Tap a node and then Open, drag to pan, or pinch to zoom. Search narrows the source notes. Use Refresh after editing elsewhere.

Graph reads note bodies into memory on the phone and keeps a small cache of link targets. The graph sends no note content to the model. It can miss ambiguous titles, complex Markdown, links inside oversized notes and backlinks from other groups.

## Optimize Agent

**On the Pi**, use the [Pocket Notes 1.3 installer](#connect-obsidian) to update an existing installation or set up the plugin and [pocket-optimizer skill](../pi/pocket-optimizer/SKILL.md). Keep the existing Tailscale address. You can still use chat and browse skills without the plugin.

**On Android**, install the APK over your existing copy. Open **Library → Formats** and check for **Synced with Obsidian**. If the Pi was offline or you just upgraded the plugin, reconnect and tap **Sync**.

1. Hold a message and tap **Optimize Agent**. For a formatted reply, hold either the card or the note below it. Pocket shows the format name and ID before you type. Choose **Edit existing format** to revise that format in a draft or **Create new format** for a separate design. Plain messages open a blank draft directly.
2. Tap **Review context** to choose what Hermes receives. Pocket initially selects that exchange and the previous three. You can include up to 24 individual messages from your timeline. Long excerpts are limited to the first 2,500 characters of each question and 5,000 of each answer.
3. Describe a change, for example “Give each destination a card with the opening time and a Directions button.” Tap **Create preview** for a new format or **Refine** for an edit. Pocket opens a separate Hermes session. You can close it while it works and return through **Library → Formats**. **Check request** looks up a pending submission after a disconnect.
4. Check the sample data, choose a parent category and edit the matching rule. Type feedback and tap **Refine** for another version. **Apply format** saves the approved version on this phone. An updated parent flows through to compatible children. If a child needs different sample data or fields, its previous version stays live and a draft appears.
5. Ask for a new recommendation. Hermes chooses the matching format from the approved rules sent with your question. Pocket renders up to 40 items in groups of four and offers **Show original**. Invalid or missing data falls back to text. Matching depends on the model. Checkboxes are temporary controls within the displayed reply.
6. If you see **Needs an app update**, check **Hermes output format** for the identifier and fields. Under **Prompt**, check **Include setup context for a new Codex session** to add the repository, UI conventions, integration files, tests and release instructions. Leave it unchecked for the shorter prompt. Review the visible prompt for personal details, tap **Copy Codex prompt** and paste it into Codex. Both versions use placeholder values and ask Codex to use the [React Bits skill](https://terminalskills.io/skills/react-bits).
7. Install the updated APK and open **Library → Formats**. Pocket automatically groups supported drafts under **Implemented**, even before you reconnect. Tap **Needs approval** to preview a draft and leave the feedback box empty to tap **Apply format**. Typing feedback enables **Refine** instead. If requirements are still outstanding, reconnect so Hermes can reassess them.

### Transit timeline

Open **Library → Formats → Implemented** and find `travel.transit.timeline.v1`. Open the draft marked **Needs approval**, check the ticket preview and tap **Apply format**. An update never turns on a draft automatically. Already approved timelines use the new ticket layout immediately.

Ask for an itinerary with timed legs, transfers or a scheduled arrival. Each ticket shows the available route, stops and times. Tap the boarding stop for directions. Read the trip note, schedule caveat and **Alternative** directly below that ticket. Tap **View timetable** to check the operator’s schedule. **Show more legs** reveals another four tickets with their details.

Hermes should put backup departures in the affected leg’s `fallback` field. For older replies with separate backup rows, Pocket looks for a single matching pair of stops. Otherwise it uses the preceding leg, or the first leg for a leading backup. Check the stops if a route appears more than once.

To try a fictional example without a server, use offline preview, hold a message, choose **Optimize Agent**, enter **timeline** and tap **Create preview**. Offline preview changes are temporary.

### Flight comparison

In **Library → Formats → Implemented**, find `travel.flights.table.v1` and tap **Needs approval**. Check the sample table, leave the feedback box empty and tap **Apply format**. A draft with additional unsupported requests remains under **Drafts**.

Ask Hermes to compare flights in a table. Swipe sideways or tap **Show arrivals** to see expected times and statuses. The flight number stays visible. A dash marks missing data. Use **Next** for more than four flights and **Show original** to read the Markdown reply. The table displays information supplied by Hermes and does not monitor live flights.

For a fictional example, enter **flights** in Optimize Agent in offline preview.

### General tables

Open **Library → Formats → Implemented** and find `general.table.v1`. Tap **Needs approval**, review the sample and tap **Apply format** with the feedback box empty. Installing the update keeps the draft for your review. To see a sample without a server, enter **table** in Optimize Agent in offline preview.

Try asking “Compare single, day and weekly transit passes in a table with price, validity and routes.” Pocket pins the first column as you swipe. Tap **More columns** to move across and **Next** to see the next four rows. A dash fills a missing cell. A column disappears only if every row leaves it empty.

Pocket asks Hermes to end the Markdown reply with a matching table. Its headings label the numbered fields in that answer. If the headings are missing or the table dimensions differ, Pocket uses the saved field labels. The format supports 1–12 columns and up to 40 rows. **Show original** opens the Markdown. Pocket displays Markdown directly for incomplete or invalid data.

### Explore places

<img src="places.png" width="280" alt="Three pins in Kyoto with the Kiyomizu-dera details selected in chat">

*Android preview with map data [© OpenStreetMap contributors](https://www.openstreetmap.org/copyright).*

After updating, open **Library → Formats → Implemented → places.explore.v1 → Needs approval**. Review the sample and tap **Apply format** with the feedback box empty. Your existing draft stays pending until you approve it. To try a sample, open the offline preview, hold a chat reply, choose **Optimize Agent**, type `places` and tap **Create preview**.

Tap **Show map** to load the map. Select a numbered pin or swipe the list of names and tap a place. The same card shows the area, category, why it fits, what to do, cost and links when supplied. Pinch with two fingers to zoom and drag inside the map to pan. Drag outside it to scroll the conversation. **Show all** restores the overview. On the public OpenStreetMap build, **Zoom to pin** centers the selected place. After panning, tap a name to bring that pin back into view at the current zoom. Tap **Directions** or **Website** to open destination links. **Show original** reveals the Markdown reply.

The format needs only a name. For accurate pins, ask for a verified decimal latitude and longitude in `where` (for example `35.0050, 135.7648`) or a street address and city. After you tap **Show map**, Pocket asks Android’s geocoder about names or addresses without coordinates. Lookups are approximate. Ambiguous or unavailable results stay in the list without a pin. If two places overlap, select either from the list. Your current location is never required.

The GitHub APK uses [OpenStreetMap](https://www.openstreetmap.org/copyright). Loading tiles discloses the viewed area to the tile provider. A separate 32 MiB cache stores recently loaded map tiles. Android’s geocoder may send place queries to its provider. Pocket does not forward your Hermes credentials, other chat messages or notes to these services.

**Google Maps builds.** To use the native Google map, follow [Google’s Android setup](https://developers.google.com/maps/documentation/android-sdk/config). Enable Maps SDK for Android and restrict the key to that API and the Android package `dev.hermes.pocket` with the signing certificate’s SHA-1. Provide `POCKET_MAPS_KEY` in your build environment or user-level Gradle properties, then build `:app:assemblePreview`. Never commit the key. Android keys are extractable from the APK, so restrictions matter. A differently signed build cannot upgrade the GitHub APK in place. Devices without Google Play services use the open map.

### Manage formats

**Library → Formats** groups cards by the full format ID, such as `travel.transit.timeline.v1`. Each draft also has its own short code at the top of the card and in the editor. You can distinguish several drafts for the same format even when their titles match.

**Implemented** includes supported drafts marked **Needs approval**, along with approved formats marked **Active** or **Off**. Applying one draft replaces the approved version for its ID and leaves other drafts available. Unfinished drafts and those waiting for additional features stay under **Drafts**.

**Preview & edit** and **Edit existing format** open a temporary preview. Close it or press Back without creating a draft. **Refine** submits feedback and creates a draft for review. **Apply changes** saves a changed rule or parent directly. Existing drafts remain available.

Use the switch to pause a format. **Remove format** removes it from this phone after confirmation. Replies using that format revert to readable text. Child formats retain their current fields independently.

Choose **Remove draft** on the draft card or in its editor. Confirm to remove only that draft. Work already sent to Hermes may still finish on the host. Removing a format or draft leaves existing vault copies available through **Vault history**. A restored copy needs approval again.

### Storage and privacy

The phone saves approved definitions, active drafts and pending writes in private app storage. The APK supplies the native controls. The catalog contains their names, capabilities and limits. Pocket sends the catalog after a fingerprint check and includes it in optimization requests. Routine chat receives only active rules and field contracts. A format is a data description. The renderer cannot install executable components.

The plugin creates three folders in your selected vault.

- `Hermes Pocket/Instructions` contains ordinary Markdown preferences. Edit the note named after a format ID. Pocket creates the initial note and preserves later edits. On open or reconnect, a changed file here is sent automatically to your Hermes model for a draft. **Only put display preferences in this folder.** Each changed file can use model credits.
- `Hermes Pocket/Drafts` stores generated revisions with sample data. The selected excerpts and feedback go to the separate Hermes session. Examples generated from them can contain personal details. Use a private vault and review the context before sending.
- `Hermes Pocket/Backups` stores approved revisions and rules. **Backup pending** means a copy is still waiting for verification. Reconnect and tap **Sync**. A changed revision will not be overwritten. Under **Vault history**, tap a saved revision to restore it for review, then apply it. Restore parent formats first on a new phone. Avoid uninstalling or clearing app data while changes are pending.

**Offline preview** uses a scripted Kyoto example. Hold the sample reply and request a place card, or request an “interactive map” to see the update workflow. Demo changes are temporary.

## Connect Obsidian

Pocket Notes 1.3 follows [Hermes’s Obsidian setting](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/skills/note-taking/obsidian/SKILL.md). Edit the existing `OBSIDIAN_VAULT_PATH` line in the active profile’s `.env` on the Pi (normally `nano ~/.hermes/.env`). Add the line if missing. Use your real absolute folder containing `.obsidian`, for example `OBSIDIAN_VAULT_PATH="/home/your-user/Documents/Travel Notes"`. Keep other settings private.

The plugin checks that line on each request, then the gateway environment, then the installation fallback if neither is set. An invalid configured folder stops vault access. Changing the variable in an SSH shell alone does not update a running service. Use a trusted vault because format backups and instructions also follow this setting. Finish edits and allow pending backups to sync before switching. Previous notes and backups stay where they were. After a change, reopen the vault or tap **Refresh**, then **Library → Formats → Sync**. The phone receives the folder name and an opaque vault ID. It never receives the absolute path or credentials.

Chat history sync, Vault, Save to Obsidian and Optimize Agent use this [optional plugin](../pi/pocketnotes/__init__.py). The regular [Obsidian skill](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/skills/note-taking/obsidian/SKILL.md) helps the model use files. Pocket needs a direct editor with version checks. Viewing and saving ordinary notes uses the plugin directly. Edited format instructions are sent separately to the optimizer.

1. Back up the vault. Check that the actual vault folder, including `.obsidian`, is present on the Pi and writable by your Hermes user. If it only exists on another device, sync it to the Pi first. Use a trusted, personal Hermes profile. **All authenticated clients with session control on that gateway can call the plugin.** The vault restriction applies to the plugin only. Existing Hermes tools retain their own permissions.
2. SSH to the Pi as the same Linux user that runs Hermes. Use the correct `HERMES_HOME` if you selected a non-default profile. Run these commands without sudo.

```bash
curl -fLO https://github.com/hzng/hermes-pocket/releases/download/v0.5.23/pocketnotes-v0.5.23.pyz
echo 'fa538ea7e8befc733cd5f6f90184891b3927cc787d0c58e231a0f043f5708d94  pocketnotes-v0.5.23.pyz' | sha256sum -c - && python3 pocketnotes-v0.5.23.pyz
```

3. Check the vault shown by the installer. When Hermes has no configured vault, press Enter for the suggested fallback or type the full vault path. Type `install` to confirm. The plugin goes under `$HERMES_HOME/plugins/pocketnotes`. The installer keeps your history, the vault contents and the Hermes configuration intact.
4. Wait for running tasks to finish, then enable the plugin and restart the gateway.

```bash
hermes plugins enable pocketnotes
hermes gateway restart
```

5. Reconnect in Pocket and tap the mascot in **Chat** to open **Vault**. Test with a throwaway note first. To remove access, run `hermes plugins disable pocketnotes` and restart the gateway. No new port, domain or password is needed.

Use relative Markdown paths in existing folders. Hidden paths, links and parent traversal are blocked. Only UTF-8 Markdown up to 192 KiB is editable. Each save checks a hash of the original file. If Obsidian saved first, Pocket keeps your draft and offers **Save as copy** or reload. Choose a new filename and press Save to keep both. These checks cannot prevent a separate editor writing at the exact instant of replacement. If the connection drops during Save, check the file on the Pi before retrying.

## Recover access

Keep SSH or a physical console available independently of Pocket. On the Pi, check the service, local Webapp and Tailscale separately.

```bash
hermes --version
hermes gateway status
curl -fsS http://127.0.0.1:9120/api/auth/providers
tailscale serve status
```

If the local request works, test the same path at your private HTTPS address in the phone browser with Tailscale enabled. For basic authentication, use the Webapp account you set up. See [connection troubleshooting](remote-access.md). Avoid clearing Pocket data to fix a network problem.

When a request says **Acceptance unconfirmed**, use **Check again**. Avoid sending another copy. A stored submission ID is checked against pending work, replay, receipts and transcript metadata. Unresolved outcomes stay blocked. See [upgrade recovery](../README.md#recover-an-unconfirmed-send-from-v022-or-earlier) for rejected messages from older releases.

## Why the Desktop protocol

The Pi’s [v1.0.3](https://github.com/NousResearch/hermes-agent/tree/v1.0.3) revision starts with `0d1146454c1f`. The latest stable tag checked on December 16, 2026 was [v1.0.4](https://github.com/NousResearch/hermes-agent/releases/tag/v1.0.4). [Changes between tags](https://github.com/NousResearch/hermes-agent/compare/v1.0.3...v1.0.4) include media attachment support via `media.attach_bytes`. Pocket’s plain-text path targets the earlier protocol and checks live capabilities. These are source checks. The emulator suite uses a simulated gateway.

| Interface | Best use here |
| --- | --- |
| [Built-in Webapp](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/hermes_cli/web_routers/chat_ws.py) | Quick browser access, authentication, advanced settings and recovery. Reuse its HTTP endpoints for skills and profile settings. |
| [HTTP API server](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/gateway/platforms/api_server.py) | Useful for standalone integrations via POST `/v1/chat/completions`, `/v1/responses` or `/v1/runs` and GET `/v1/runs/{run_id}` or its `/events` stream. Pocket does not require this additional server. |
| [Desktop WebSocket](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/gateway/session_controls.py) | Start here for native chat. Session ownership, replay, prompt receipts, commands and approval events share one authenticated connection. No WhatsApp, Discord or separate chat backend is needed. |

### Upstream implementation map

| Feature | Hermes v1.0.3 entry points |
| --- | --- |
| Pairing | [Health](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/hermes_cli/web_routers/status.py) GET `/api/health`, [native auth](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/hermes_cli/dashboard_auth/routes.py) GET `/api/auth/providers`, `/auth/native/authorize`, `/auth/native/token`, `/auth/native/refresh`, POST `/api/auth/ws-ticket`, [Desktop client](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/apps/desktop/electron/oauth-rest-request.ts) and [socket](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/hermes_cli/web_routers/chat_ws.py) `/api/ws`. |
| Discovery and chat | [Controls](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/gateway/session_controls.py) `runtime.describe`, `client.capabilities`, `session.create`, `session.resume`, `session.events.since`, `prompt.submit`, `prompt.receipt`, `prompt.cancel` and [stored reads](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/gateway/session_stored_reads.py) `session.transcript`. Only operational metadata is requested at pairing. Provider secrets and full configuration stay on the host. |
| Working status and replies | [Events](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/tui_gateway/contracts/events.py) including `tool.start`, `message.delta`, `message.complete`. [Turn.kt](../app/src/main/java/dev/hermes/pocket/Turn.kt) builds short labels. [Reply.kt](../app/src/main/java/dev/hermes/pocket/Reply.kt) formats links and collapsible traces locally. |
| Commands | [Discovery](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/tui_gateway/command_discovery.py) `commands.catalog`, `complete.slash` and [execution](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/gateway/session_commands.py) `command.dispatch`. Returned message drafts require review. |
| Models and compaction | [Provider choices](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/gateway/session_config.py) `model.options`, [session changes](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/gateway/session_mutations.py) `session.mutate` with `model` or `compress`, [profile default](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/hermes_cli/web_routers/models.py) POST `/api/model/set`. |
| Connected apps | [Managed connectors](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/tui_gateway/methods_connectors.py) `connectors.list` with the account owner. Independent of provider choices. |
| Skills | [Skills router](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/hermes_cli/web_routers/skills.py) GET `/api/skills`, GET `/api/skills/content?name=…` and PUT `/api/skills/toggle`. |
| Setup and approvals | [Readiness](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/gateway/session_readiness.py) `setup.status`, `setup.runtime_check` and [pending controls](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/gateway/session_pending_controls.py) `approval.respond`, `clarify.respond`. Android [TurnWatch](../app/src/main/java/dev/hermes/pocket/TurnWatch.kt) handles notifications. |
| Vault | [Registration](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/hermes_cli/plugin_rpc.py) and [session plugin dispatcher](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/gateway/session_plugin_rpc.py) expose the custom `plugin.pocketnotes.vault` method with list, read and save operations. |
| Optimize Agent | [Session creation](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/gateway/session_controls.py) and [skill preloading](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/gateway/session_policy.py) support `session.create` with `skills`. [FormatStudio](../app/src/main/java/dev/hermes/pocket/FormatStudio.kt) uses `prompt.submit`, `prompt.receipt`, `session.resume`, `session.events.since` and `session.transcript` in this separate session. |
| Formats | [Pocket Notes](../pi/pocketnotes/__init__.py) adds `plugin.pocketnotes.formats` with check, publish, index, fetch and store operations. [Pocket](../app/src/main/java/dev/hermes/pocket/Formats.kt) validates and resolves layouts locally and [draws cards](../app/src/main/java/dev/hermes/pocket/FormatCards.kt) in Compose. |

The app creates its own GUI session. Never point it at a WhatsApp conversation. A phone-side SQLite row keeps each exchange tied to its original session and submission IDs. A model switch changes the active session, compaction summarizes model context, and Fresh context starts another session. Earlier bubbles stay visible across all three. The phone does not resend that entire history to the model. Clearing app storage or forgetting the connection deletes the local timeline. This is single-device history, without cross-device sync.
