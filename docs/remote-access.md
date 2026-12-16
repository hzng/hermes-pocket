# Reach Hermes from mobile data

Pocket uses the existing [Hermes gateway](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/apps/docs/content/en/user-guide/desktop.md#open-it-from-your-phone-or-another-computer). The Pi must be online. Pick **one** route and use the same HTTPS address on both Wi-Fi and cellular.

| Pocket mode | What runs on the Pi | What runs on Android | Sign-in |
|---|---|---|---|
| **Private** (recommended for a personal Pi) | Tailscale Serve | Tailscale and Pocket | Hermes Basic, Nous or OIDC |
| **Internet** (no VPN app) | A stable HTTPS tunnel such as cloudflared | Pocket and the system browser | Nous or owner-only OIDC |

Both routes reach the Webapp HTTP API and its live WebSocket. Neither requires WhatsApp, Discord or router port forwarding. Hermes’s [experimental messaging relay](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/apps/docs/content/en/user-guide/messaging/relay.md) requires a separate messaging connector. Pocket retains the native gateway protocol so you keep tools, commands, skills and delivery checks.

## Before changing the Pi

- Keep SSH or local console access. Back up the active profile's configuration privately. Finish running tasks before restarting the gateway. Restarting can briefly interrupt other adapters.
- A signed-in Webapp user can run commands and access the host as the Hermes OS account. Limit access to yourself. Read [Hermes Webapp authentication](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/apps/docs/content/en/user-guide/features/webapp-auth.md) before changing sign-in.
- Examples assume the default gateway, port 9120, and a proxy on the same Pi. Use your configured port if different. Keep Hermes on loopback. Do not forward the port on your router.
- The address belongs to the host. Pocket cannot create a tunnel through an unreachable Pi. The app never takes a tunnel token, provider API key or Pi password.

## A. Private access with Tailscale

1. [Set up Tailscale](https://tailscale.com/download) on the Pi and Android. Sign in to the same private network and restrict access to your devices. Enable HTTPS certificates for [Tailscale Serve](https://tailscale.com/docs/features/tailscale-serve). Find the full DNS name of the Pi in Tailscale, for example `pi.example-tailnet.ts.net`. Check `tailscale serve status` first to avoid replacing an existing route.
2. If you have no Hermes Webapp sign-in, set a password **only for this private route**. Skip this command if you already have working authentication. Running it again changes the password.

   ```sh
   hermes webapp password --username admin
   ```

3. On the Pi, substitute the actual HTTPS name in the first line. This sets the externally visible origin for the sign-in gate, even though the Pi listens locally. If using Nous, register that exact URL with Nous as in section B.

   ```sh
   hermes config set webapp.public_url https://pi.example-tailnet.ts.net
   hermes webapp --host 127.0.0.1 --port 9120 --no-open
   hermes gateway restart
   hermes webapp --status
   ```

4. Verify the sign-in gate is active for that HTTPS origin. Then share the local listener with your private network using [Serve in the background](https://tailscale.com/docs/reference/examples/serve).

   ```sh
   sudo tailscale serve --bg http://127.0.0.1:9120
   tailscale serve status
   ```

5. Choose **Private** in Pocket and enter the exact HTTPS address Serve prints. Leave Tailscale connected on Android. Avoid Tailscale Funnel for this route, as it publishes a service to the Internet.

## B. Internet access without an Android VPN

This option makes the Hermes sign-in page publicly reachable. A TLS-terminating tunnel operator can see traffic, including chat content and tokens. Use only an operator you trust. Prefer option A if you want to keep the endpoint private.

1. Choose a stable hostname you control, such as `hermes.example.com`. Keep the public route disabled until the local sign-in checks pass. The following uses [Nous Webapp registration](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/apps/docs/content/en/user-guide/features/webapp-auth.md#nous-research). Sign in to Nous on the Pi first if necessary with `hermes auth add nous`.
2. Disable password sign-in before exposing this instance. If the bundled Basic plugin is configured, add `basic` to the existing `plugins.disabled` list in the gateway's config, preserving the other entries. Check other enabled providers and remove unintended access. A public Webapp with Basic enabled is unsafe even when you personally use OAuth.
3. On the Pi, replace the example with the real hostname.

   ```sh
   hermes config set webapp.host 127.0.0.1
   hermes webapp register --public-url https://hermes.example.com
   hermes webapp --host 127.0.0.1 --port 9120 --no-open
   hermes gateway restart
   hermes webapp --status
   curl -fsS http://127.0.0.1:9120/api/auth/providers
   ```

   Expect the registered origin and the `nous` provider with no password option. If you use [self-hosted OIDC](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/apps/docs/content/en/user-guide/features/webapp-auth.md) instead, restrict the IdP application to your own account and use `hermes config set webapp.public_url https://hermes.example.com` in place of the Nous registration command. Expect `self-hosted`. Stop if you cannot confirm the sign-in gate and permitted account.
4. Set up a [named Cloudflare Tunnel](https://developers.cloudflare.com/cloudflare-one/networks/connectors/cloudflare-tunnel/get-started/create-remote-tunnel/) with the connector on the Pi. Add a published application for your hostname pointing to `http://127.0.0.1:9120`. The connector establishes an [outbound connection](https://developers.cloudflare.com/cloudflare-one/networks/connectors/cloudflare-tunnel/). Keep its credentials on the Pi. Use the root of the hostname, preserve the external Host header, bypass caching and allow [WebSockets](https://developers.cloudflare.com/network/websockets/). The route must serve the Hermes API directly. A separate browser-only access challenge can block the native client.
5. Check from a signed-out browser that opening the public address requires the expected login. Disable the tunnel immediately if it opens a session without authentication. Choose **Internet** and enter the HTTPS origin in Pocket. Pocket checks the advertised providers before sign-in. This check is not a server security audit.

## Verify with Wi-Fi off

1. On Android, disable Wi-Fi, keep mobile data on and open the HTTPS address in a browser. Resolve any DNS, certificate, tunnel or login problem here before pairing.
2. Tap **Connect to Hermes** in Pocket. Finish sign-in and return to the app. A temporary `127.0.0.1` browser redirect hands the sign-in code to the app on your phone. The chat WebSocket uses the Pi's HTTPS hostname.
3. Send a harmless request such as asking Hermes to read a test note. Switch Wi-Fi on during the tool call. Expect one user bubble and one reply. Verify the admission and tool count on the Pi. If delivery is uncertain, use **Check again**. Never send the same task again while a prior action is unresolved.

Existing v0.1.1 pairings keep their original host and login. If your saved URL already uses Tailscale, just connect Tailscale on both devices. For a different host, Pocket requires fresh pairing. **Forget this device** removes local history and credentials. It does not cancel running work or revoke the server login. Review pending tasks first and only use this if you accept losing this phone’s history.

## If the browser says to return but you still see the pairing screen

1. Switch to Pocket using Android Recent apps immediately. Keep the app open while it says **Finishing sign-in…**. With v0.2.1, Pocket waits for you to return before it exchanges the code on a fresh HTTPS connection. It waits up to 90 seconds. Hermes [expires the one-time code after 120 seconds](https://github.com/NousResearch/hermes-agent/blob/v1.0.3/hermes_cli/dashboard_auth/native_flow.py).
2. Look under **Hermes** for **Connected**. The empty chat says **What’s on your mind?**. If you see an error on the address screen, note the wording before trying again. Start any new sign-in in Pocket. Reloading a browser callback cannot create a new code.
3. For an optional check on a default Pi installation, use the following command over SSH. It prints only event names.

   ```sh
   grep -oE 'native_code_issued|native_token_success|native_token_failure' ~/.hermes/logs/dashboard-auth.log | tail -10
   ```

   A code issued without a subsequent result means the log does not confirm that the exchange finished. A success followed by an offline chat points to a later step, such as opening the gateway socket. Never share the callback URL, raw logs, sign-in codes or tokens.

## Recovery

If locked out, disable the tunnel route or remove only the Serve route you added. Use SSH or the console to restore your saved Webapp and authentication settings. Restart the gateway after the previous configuration is restored. Keep any tunnel token out of issues, screenshots and chat.
