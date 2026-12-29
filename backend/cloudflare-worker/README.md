# ALIN4K Internet Device Pairing

This Worker is the short-lived relay required for phone-to-TV and phone-to-phone transfers across different networks.

## Deploy

1. Create a Cloudflare account and install Wrangler.
2. From this folder run `npx wrangler login`.
3. Deploy with `npx wrangler deploy`.
4. Copy the HTTPS Worker URL.
5. In the Android project, add this Gradle property to the build environment:
   `-PPAIRING_API_BASE_URL=https://YOUR-WORKER.workers.dev`
   (The property name is exactly `PAIRING_API_BASE_URL`.)
6. Rebuild the app. The app deliberately refuses non-HTTPS pairing endpoints.

## Flow

- Receiver creates a six-digit PIN (valid for 120 seconds).
- Sender enters the PIN and sends one Xtream or M3U profile.
- Receiver checks for the pending transfer, explicitly approves it, and imports it.
- The session is deleted after retrieval or expires automatically.

## Security notes

- The relay uses HTTPS in transit, a 256-bit receiver token, one-time sessions, a 120-second TTL, and a maximum payload size.
- Subscription credentials are temporarily present in the relay's Durable Object storage until retrieval/expiry, and the relay operator can access them. This is not end-to-end encryption; do not describe it as E2E.
- The Worker applies a built-in limit of 8 PIN-create/send requests per source IP per 60 seconds. Add Cloudflare edge rate-limiting/WAF rules as an additional production layer. Six-digit PINs are short-lived, so layered rate limiting is important to reduce guessing and denial-of-service.
- Only transfer playlists and credentials the sender is authorized to share.
- The Worker must be deployed and its URL supplied to the Android build before the feature can operate. A source-code commit alone does not deploy the cloud service.


## Hidden official subscription (optional)

The built-in ALIN4K subscription is proxied through this Worker. The provider host and
provider credentials stay in Cloudflare Worker secrets; they are never committed to Git
or embedded in the APK. The Android client only knows this Worker URL and a client token.

Configure these secrets in the Cloudflare Worker (use the temporary trial account only
if you are authorized to use and distribute it):

- `OFFICIAL_PROVIDER_URL` — provider base URL, e.g. `http://provider.example:80`
- `OFFICIAL_PROVIDER_USERNAME` — upstream username
- `OFFICIAL_PROVIDER_PASSWORD` — upstream password
- `OFFICIAL_CLIENT_TOKEN` — a long random token; use the exact same value as the GitHub Actions secret of the same name

Set each with `npx wrangler secret put SECRET_NAME`, then deploy with `npx wrangler deploy`.
Add `OFFICIAL_CLIENT_TOKEN` to the GitHub repository Actions secrets so the release build
can configure the client. If it is not configured, the app will simply omit the built-in
subscription and user-added playlists continue to work normally.

The Worker exposes only the fixed Xtream API and stream paths; it does not accept arbitrary
upstream URLs. It strips upstream direct-source URLs from API responses. The client token
is still present in the APK and can be extracted by a determined reverse engineer; rotate
it if exposed. This hides the provider host/credentials from the normal app UI and keeps
the provider password server-side, but it is not DRM or a guarantee against stream capture.


### One-click deployment from GitHub Actions

To avoid typing any provider password into source files or chat, add these repository
Actions secrets under **Settings → Secrets and variables → Actions**:

- `CLOUDFLARE_API_TOKEN` — token with permission to deploy Workers and edit Worker secrets
- `CLOUDFLARE_ACCOUNT_ID` — the Cloudflare account ID that owns `alin4k.rokhoualin.workers.dev`
- `OFFICIAL_PROVIDER_URL`
- `OFFICIAL_PROVIDER_USERNAME`
- `OFFICIAL_PROVIDER_PASSWORD`
- `OFFICIAL_CLIENT_TOKEN` — at least 32 random characters

Then open **Actions → Deploy ALIN4K Official Worker → Run workflow**. The workflow writes
the provider values as Cloudflare Worker secrets and deploys the proxy. After that, run
**Build ALIN4K APK** on this same branch to package the matching client token. Never paste
the provider password or Cloudflare API token into a source file or a chat message.


**Transport warning for the supplied trial:** if the upstream provider URL uses plain HTTP
(port 80), the Cloudflare-to-provider connection is not encrypted. Use an HTTPS provider
endpoint if one is available, and rotate the temporary provider password after testing.
The app-to-Worker connection remains HTTPS.
