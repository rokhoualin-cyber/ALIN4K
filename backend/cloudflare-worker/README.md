# ALIN4K Internet Device Pairing

This Worker is the short-lived relay required for phone-to-TV and phone-to-phone transfers across different networks.

## Deploy

1. Create a Cloudflare account and install Wrangler.
2. From this folder run `npx wrangler login`.
3. Deploy with `npx wrangler deploy`.
4. Copy the HTTPS Worker URL.
5. In the Android project, add this Gradle property to the build environment:
   `-PP AIRING_API_BASE_URL=https://YOUR-WORKER.workers.dev`
   (Use the exact property name `PAIRING_API_BASE_URL`; there must be no space after `-P`.)
6. Rebuild the app. The app deliberately refuses non-HTTPS pairing endpoints.

## Flow

- Receiver creates a six-digit PIN (valid for 120 seconds).
- Sender enters the PIN and sends one Xtream or M3U profile.
- Receiver checks for the pending transfer, explicitly approves it, and imports it.
- The session is deleted after retrieval or expires automatically.

## Security notes

- The relay uses HTTPS in transit, a 256-bit receiver token, one-time sessions, a 120-second TTL, and a maximum payload size.
- Subscription credentials are temporarily present in the relay's Durable Object storage until retrieval/expiry. This is transient encrypted-at-rest platform storage, not end-to-end encryption; do not describe it as E2E.
- Add Cloudflare rate limiting/WAF rules for `POST /v1/pairings/*/send` and the create endpoint before production. Six-digit PINs are short-lived and rate limiting is important to reduce guessing/denial-of-service.
- Only transfer playlists and credentials the sender is authorized to share.
- The Worker must be deployed and its URL supplied to the Android build before the feature can operate. A source-code commit alone does not deploy the cloud service.
