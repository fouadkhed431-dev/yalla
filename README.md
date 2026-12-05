# Yalla — Android Gaming Platform

Yalla is a Kotlin + Jetpack Compose Android game collection designed around Egyptian card games, board games, party games and local Wi-Fi play.

## Current implementation status

### Playable offline games
- **Dominoes:** classic double-six engine, 2–4 seats, seven tiles per player, draw/pass, legal endpoint placement and round scoring. The current screen is local pass-and-play.
- **Basra:** two-player deal, matching-rank and sum captures, Jack sweep, Basra tracking and end-of-round scoring. The current screen is local pass-and-play.
- **Dama:** interactive 8×8 draughts board, mandatory captures, promotion and win detection. This is a basic draughts ruleset; flying kings and multi-capture chains are not yet implemented.
- **UNO:** standard 108-card deck, color/number/action matching, wild color choice, reverse/skip/draw effects, basic Wild Draw Four restriction and three automated opponents. This is a local single-device mode, not online multiplayer.
- **Chess:** legal move validation, check/checkmate and stalemate, castling, en passant and automatic queen promotion. Local two-player pass-and-play; advanced draw rules (repetition/50-move/insufficient material) are not yet included.
- **Tarneeb:** 4-player bidding, trump selection, follow-suit enforcement, trick winner and contract scoring to 31. Local hot-seat play.
- **Rummy:** 2–4 players, two-deck deal with jokers, draw/discard turns, Ace-high/low sequences, sets and declaration validation. Local hot-seat play.
- **Estimation:** playable 4-player trick-taking prototype with 0–13 estimates, follow-suit and exact-bid scoring. The full regional 18-round auction/trump/risk scoring sequence still needs implementation.
- **41 (Tarneeb 41):** 4 players in two teams, trump changes each deal based on the revealed indicator card, individual bids from 2–13, follow-suit play and team victory at 41 while the partner remains positive.
- **Tawla:** 24-point board, dice and doubles, bar entry, hits, blocked points and bearing off. Local play; advanced dice-use priority and full match scoring still need refinement.
- **Trix:** five contract modes (king of hearts, queens, diamonds, collections and Trix sequence), follow-suit rules, trick penalties and sequence scoring. Local hot-seat play; full kingdom rotation and double rules remain.
- **400:** four-player partnerships, hearts always trump, individual bids and scores, rising minimum bids, contract scoring and victory at 41 with a positive partner. Uses the documented Jawaker-style scoring table.
- **Ludo:** 2–4 players, base entry on six, exact home finish, safe squares, captures and extra turns. Local pass-and-play; the current UI is a functional move/turn interface rather than a finished illustrated Ludo board.

### Party games
- Eight Egyptian party categories with team scoring and prompt/answer reveal.
- Prompt packs are being expanded; content is not yet a comprehensive question database.

### Local network multiplayer
- Android NSD discovery and TCP room transport are implemented in LocalRoomNetwork.
- **Dominoes now has a two-phone LAN match mode:** create/discover/join a room, host-authoritative move validation, synchronized table/turn state, private per-player hand delivery, draw/pass and next-round flow.
- The current Dominoes LAN mode supports one host and one guest (2 players). It has not yet been physically validated across two separate Android devices in this development session.
- Reconnect recovery, host migration, room authentication and online integration for the other games are still pending.

#### Trying Dominoes LAN mode
1. Connect both Android phones to the same Wi‑Fi network, or connect the guest phone to the host phone's hotspot.
2. On the host phone, open **Dominoes → أونلاين → استضافة مباراة**.
3. On the guest phone, open **Dominoes → أونلاين → البحث عن مباراة**, then tap the host room.
4. The host is player 1 and the guest is player 2. Each phone receives only its own seven tiles; the host validates moves and sends the updated public table.
5. The host can start the next round after the previous round ends.

The LAN mode is currently a two-player implementation. Device-to-device testing is still required; if room discovery fails on a router, try a phone hotspot with both devices connected to it.

## Catalog
Basra, Estimation, Tarneeb, Trix, Rummy, 400, 41, Dominoes, Tawla, Ludo, Dama, Chess, UNO, plus Egyptian party games.

All 13 catalog games have local playable screens. Dominoes additionally has a first two-phone LAN mode; physical device-to-device validation is still required. Some rulesets need deeper validation/refinement (especially Estimation and Trix).

## Build
- Android Gradle Plugin 8.7.3
- Kotlin 2.0.21
- Jetpack Compose
- JDK 17
- minSdk 26 / targetSdk 35
- Application ID: com.yalla.games

Open the repository in Android Studio, use JDK 17, sync Gradle and run on an Android device or emulator.

## Repository
https://github.com/fouadkhed431-dev/yalla
