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
5. Set the deployed Worker URL as the Android relay base URL in the app build configuration.

Cloudflare account authorization and deployment are intentionally not automated here; no account credentials are stored in this repository.

## Important integration contract

The Android client must create/join a room over HTTPS, then open the returned authenticated WebSocket. Game packets must preserve each game's existing packet types and payload JSON exactly. The host remains authoritative for game rules and must validate every incoming action before broadcasting. Do not treat a relay connection as proof that a game action is legal.

The current Android app still uses `LocalRoomNetwork` TCP for local play. The relay is a backend foundation and is not active in the released APK until the Android transport adapter and room UI are connected to this API. Local Wi-Fi/Hotspot play remains independent and does not require internet.
