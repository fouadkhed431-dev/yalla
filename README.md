# Yalla — Android Gaming Platform

Modern Android multiplayer game collection focused on Egyptian friends and local Wi-Fi play.

## Current starter milestone
- Native Kotlin + Jetpack Compose application shell
- Modern dark visual direction
- Searchable game catalog for the 13 selected games
- Arabic Egyptian labels with English names
- Category navigation: Cards, Board & Tiles, Party
- Room screen concept and project architecture notes

**This is the initial app foundation, not yet a playable multiplayer build.** Game rules, LAN discovery, WebSocket synchronization, host migration and persistence are subsequent implementation milestones.

## Open in Android Studio
1. Open this repository in Android Studio.
2. Use JDK 17.
3. Allow Gradle sync and Android SDK installation.
4. Run the app configuration on an Android device or emulator.

The project uses Android Gradle Plugin 8.7.3, Kotlin 2.0.21 and Compose.

## Planned architecture
- core/model: players, rooms, game metadata and shared events
- core/network: LAN discovery, WebSocket transport, reconnect protocol
- core/session: authoritative room state, event sequencing and snapshot recovery
- games: isolated game rules/state reducers
- data: Room database, preferences and match history
- feature: home, lobby, game tables, profile and party games

## Local multiplayer design
The initial implementation will use a host-authoritative room. A later host-migration layer will replicate versioned snapshots and event logs to eligible peers, elect a replacement host, and reject stale/duplicate actions. Card-game private state must be delivered only to the owning player.

## Selected games
Basra, Estimation, Tarneeb, Trix, Rummy, 400, 41, Dominoes, Tawla, Ludo, UNO, Dama, Chess, plus Egyptian party games.

## Package
com.yalla.games
