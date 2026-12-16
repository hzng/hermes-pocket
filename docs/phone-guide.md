# Hermes Pocket on Android

Install the [v0.4.0 APK](https://github.com/hzng/hermes-pocket/releases/download/v0.4.0/HermesPocket-v0.4.0-debug.apk) over an older Pocket build to keep its data. If already paired over Tailscale, keep your current address and sign-in. For a new phone, follow [remote access](remote-access.md) and choose **Private**.

## Everyday use

- **Chat** keeps a single timeline on this phone. Tap a faint tool row to expand it or tap a link label to open its destination. Check the destination host in Sources when unsure. Type `/` for live suggestions. Use `/model` for this session, `/connectors` for connected services, `/compress` to summarize context or `/new` to start fresh. Some interactive commands require the Webapp.
- **Skills** searches the current library and opens skill instructions. Confirming a toggle changes that skill on the Pi for this profile. Other clients can be affected.
- Tap **@** or type `@` at the start of a word to search loaded note paths and enabled skills. Add up to five, tap a chip to remove it, and press Send to share the names and paths as text. Hermes can use its own configured tools to read the referenced notes.
- Tap the **mascot at the top left of Chat** or use `/vault`. **Vault** browses, creates and edits Markdown after the one-time setup below. Search filters loaded paths. Load more for larger vaults. Save before leaving the app. An unsaved draft can survive tab changes but can be lost if Android stops the process.
- **Setup** shows connection details, checks provider readiness on request, changes the session model and offers a separate confirmed default for new chats. Keep provider sign-in and advanced settings on the host or in its Webapp. Pocket has no general remote shell.
- **Android Share** accepts plain text, including URLs. Choose Hermes Pocket, then **Ask Hermes** or **Save to Obsidian**. Review the draft before pressing Send or Save. An existing note draft must be closed before creating another.
- Turn on **Setup → Approval alerts** and allow Android notifications. During a request Pocket can keep the connection open for up to 30 minutes. A generic notification opens the chat for a decision or answer. Review tool details there. Unsupported approval types need the Webapp. This relies on the app staying alive and connected. A killed process, Android background limits or lost connectivity can interrupt alerts. Reliable alerts after process death would need a push service or another always-on component.

## Explore your notes

Tree shows nested folders. Tap a folder to fold or expand it. Search expands matching paths. Tap a file to edit it.

Graph reads up to 32 source notes per group from the installed Pocket Notes plugin. It resolves common wiki links and Markdown links against loaded paths, including links to other groups. A view shows at most 48 nodes and 144 connections. Load more notes for links beyond the current directory listing. Tap a node and then Open, drag to pan, or pinch to zoom. Search narrows the source notes. Use Refresh after editing elsewhere.

Graph reads note bodies into memory on the phone and keeps a small cache of link targets. The graph sends no note content to the model. It can miss ambiguous titles, complex Markdown, links inside oversized notes and backlinks from other groups.

## Connect Obsidian

Only the Vault and Save to Obsidian features need this [optional plugin](../pi/pocketnotes/__init__.py). The regular [Obsidian skill](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/skills/note-taking/obsidian/SKILL.md) helps the model use files. Pocket needs a direct editor with version checks. It sends notes to the authenticated Hermes plugin without putting them into the model conversation.

1. Back up the vault. Check that the actual vault folder, including `.obsidian`, is present on the Pi and writable by your Hermes user. If it only exists on another device, sync it to the Pi first. Use a trusted, personal Hermes profile. **All authenticated clients with session control on that gateway can call the plugin.** The vault restriction applies to the plugin only. Existing Hermes tools retain their own permissions.
2. SSH to the Pi as the same Linux user that runs Hermes. Use the correct `HERMES_HOME` if you selected a non-default profile. Run these commands without sudo.

```bash
curl -fLO https://github.com/hzng/hermes-pocket/releases/download/v0.3.0/pocketnotes-v0.3.0.pyz
echo '2c4ec03f45e60087f419f4b1c7a82094877ea9189925eba1f3c16f36a621de91  pocketnotes-v0.3.0.pyz' | sha256sum -c - && python3 pocketnotes-v0.3.0.pyz
```

3. Press Enter if the suggested path is correct or type the full path to the vault. The [installer](../pi/install.py) checks `OBSIDIAN_VAULT_PATH` in the environment and Hermes home’s `.env`. Review the selected directory and type `install`. The files go under `$HERMES_HOME/plugins/pocketnotes` (normally `~/.hermes/plugins/pocketnotes`).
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

When a request says **Acceptance unconfirmed**, use **Check again**. Avoid sending another copy. A stored submission ID is checked against pending work, replay, receipts and transcript metadata. Unresolved outcomes stay blocked. See [upgrade recovery](../README.md#upgrading-with-a-stuck-text-message) for rejected messages from older releases.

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

The app creates its own GUI session. Never point it at a WhatsApp conversation. A phone-side SQLite row keeps each exchange tied to its original session and submission IDs. A model switch changes the active session, compaction summarizes model context, and Fresh context starts another session. Earlier bubbles stay visible across all three. The phone does not resend that entire history to the model. Clearing app storage or forgetting the connection deletes the local timeline. This is single-device history, without cross-device sync.
