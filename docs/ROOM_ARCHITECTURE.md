# Yalla multiplayer architecture and staged validation

## Agreed product decisions

- One room/session API for every game.
- Two interchangeable transports behind that API: internet relay and local Wi-Fi/hotspot.
- Internet and local modes are both first-class; neither may silently fall back to the other.
- An invite selects the game and room; after acceptance the player sees that game's tutorial, then enters the actual room.
- A successful Android build is only a compile check. Multiplayer is not complete until it passes the device tests below.

## Current implementation found in the repository

- `LocalRoomNetwork` is already a partial transport facade. It chooses either `RelayRoomNetwork` or the local NSD/TCP socket path.
- The internet relay is a Cloudflare Worker + Durable Object. It creates rooms, issues per-device tokens, forwards packets, and stores the host's last public snapshot.
- Local NSD/TCP and internet WebSocket use the same packet envelope: `senderId/type/payload`.
- Game authority is still implemented separately in individual game screens. The transport is more unified than the game session lifecycle.
- Dominoes currently performs host-side seat assignment and private hand delivery in its Compose screen. A transport event, a seat event, and a game-state event can become out of sync.
- CI compiles and runs local unit tests, but does not exercise a real two-device room, QR/deep-link flow, seat handshake, private hand delivery, or reconnect.
- The configured internet relay endpoint in the Android app is `https://yalla-room-relay.fouadkhed431.workers.dev`.

## Confirmed defect addressed in this audit

A saved Dominoes match was restored directly into the host's active `hostState`. The new-room join handler only assigned an unknown player a free seat when `hostState == null`. Therefore, a host starting a fresh room while an old saved match existed could reject a first-time guest even though the room had free capacity.

Creating a new Dominoes room now explicitly clears the previous room's saved match/seat mapping and starts with an empty authoritative state. This is separate from reconnect: reconnect must reuse the same room and stable player identity, not create a new room.

## Target session lifecycle

1. `RoomCoordinator` owns room identity, selected game, capacity, stable player IDs, seats, and lifecycle state.
2. `RoomTransport` exposes create/join/connect/send/broadcast/private-send/status/close operations.
3. `InternetRoomTransport` and `LocalRoomTransport` implement the same contract.
4. `GameSession` owns host-authoritative rules and serializable public/private state.
5. The host grants exactly one seat to a stable player ID. Duplicate join events are idempotent.
6. The host sends a seat acknowledgement, then a versioned public snapshot and that player's private state.
7. The guest declares itself ready only after it has a valid seat, a compatible public snapshot, and its own private state.
8. The host lobby displays connected, seated, and ready as separate states.
9. Reconnect re-authenticates the same stable identity and reclaims the same seat; it must not allocate a duplicate seat.
10. A local room remains usable without internet. An internet room works across unrelated networks. A mixed local/remote room is enabled only after both transports can be bridged through one authoritative host session.

## Staged test gates

### Gate 0 — Static and CI checks
- Kotlin compile and unit tests pass.
- Relay TypeScript typecheck passes.
- Deep-link parser tests cover malformed, local, and internet invitations.
- Packet protocol tests cover duplicate join, room full, unknown player, stale game key, and reconnect.

### Gate 1 — Internet room, two devices
- Host creates a two-player Dominoes room using the configured Worker.
- Guest joins from a different network using the shared invite.
- Host sees the guest's stable identity and assigned seat exactly once.
- Guest receives seat acknowledgement, public state, and exactly seven private tiles.
- Both screens leave the waiting state and show the same public table.
- A legal move on either turn is validated by host and appears on both devices.

### Gate 2 — Local room, two devices
- Same checks using same Wi-Fi and then phone hotspot with mobile data disabled.
- Confirm internet relay is not required for local play.

### Gate 3 — Recovery and negative cases
- Duplicate join packet does not allocate another seat.
- Reconnect returns to the same seat.
- Full room, wrong game, invalid token, and host disconnect show actionable errors.
- No infinite spinner: each waiting state has a timeout and a visible retry/error path.

### Gate 4 — Expand to other games
- Reuse the room coordinator and transport contract.
- Port each game session independently, preserving host-side rule validation and private information.
- Do not claim every catalog game supports online play until it passes the same gate.

## Next engineering tasks

1. Extract the seat/snapshot/ready handshake from Dominoes Compose UI into a testable session coordinator.
2. Add explicit protocol version and message IDs; make duplicate join and snapshot delivery idempotent.
3. Replace indefinite guest waiting with a bounded handshake timeout and useful diagnostic state.
4. Add unit tests for the coordinator and relay room lifecycle.
5. Run Gate 1 and Gate 2 on physical devices before moving to other game ports.
