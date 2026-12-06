# Yalla room relay

Cloudflare Worker + Durable Objects relay for rooms that span different networks.

## API

- `GET /health`
- `POST /v1/rooms` JSON: `{"game":"Dominoes","maxPlayers":4}`
  - returns a six-character room code and a private host token.
- `POST /v1/rooms/{code}/join` JSON: `{"game":"Dominoes","playerId":"stable-device-id"}`
  - returns a private player token; existing player IDs can reclaim a seat.
- `GET /v1/rooms/{code}/ws?token=...` WebSocket
  - relays `{senderId,type,payload}` packets to the other room members.
  - host-only `type:"snapshot"` packets are persisted and sent to reconnecting clients.
- `GET /v1/rooms/{code}/status`

Room capacity is limited to 2–10. Tokens are private credentials and must never be embedded in a share URL or logged. The public invitation contains only the room code; joining requires the app to call the join endpoint and receive its own token.

## Deploy

1. Create/login to a Cloudflare account and install Node.js 20+.
2. From this directory run `npm install`.
3. Run `npx wrangler login` once.
4. Run `npm run typecheck`, then `npm run deploy`.
5. Copy the deployed Worker URL (for example `https://yalla-room-relay.<your-subdomain>.workers.dev`).
6. In the Yalla app, open the selected game's room panel, paste this URL into **عنوان خادم Yalla**, then create or join an internet room. The URL is saved on that device.

Cloudflare account authorization and deployment are intentionally not automated here; no account credentials are stored in this repository.

## Important integration contract

The Android client must create/join a room over HTTPS, then open the returned authenticated WebSocket. Game packets must preserve each game's existing packet types and payload JSON exactly. The host remains authoritative for game rules and must validate every incoming action before broadcasting. Do not treat a relay connection as proof that a game action is legal.

The Android app now includes a `RelayRoomNetwork` adapter wired through `LocalRoomNetwork`, and the game room controls expose internet-room creation, code entry, QR invitations, and deep-link joining. Local Wi-Fi/Hotspot TCP and NSD remain available independently and do not require internet.

**Current deployment:** the configured Worker endpoint is `https://yalla-room-relay.fouadkhed431.workers.dev`. The deployment workflow publishes changes under `server/relay/**` when the repository's Cloudflare secrets are configured. Check the latest `Deploy Yalla internet room relay` workflow run before testing internet rooms. The app already uses this endpoint by default; players should not need to enter a server URL manually.
