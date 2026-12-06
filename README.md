# Yalla — Android Gaming Platform

Yalla is a Kotlin + Jetpack Compose Android game collection designed around Egyptian card games, board games, party games and local Wi-Fi play.

## Current implementation status

### Playable offline games
- **Dominoes:** classic double-six engine, 2–4 seats, seven tiles per player, draw/pass, legal endpoint placement and round scoring. The current screen is local pass-and-play.
- **Basra:** 2-player or 4-player partnership deal, matching-rank and sum captures, Jack sweep, Basra tracking, last-capture collection and majority-card/team scoring. Local pass-and-play.
- **Dama:** interactive 8×8 draughts board, mandatory captures, promotion and win detection. Local pass-and-play and host-authoritative two-phone LAN mode are available; flying kings and multi-capture chains are not yet implemented.
- **UNO:** standard 108-card deck, 2–10 local players, color/number/action matching, wild color choice, reverse/skip/draw effects, Wild Draw Four restriction, automated opponents, and correct draw-one-then-play-or-pass turn flow. A separate 2–4 player Wi-Fi mode is also available.
- **Chess:** legal move validation, check/checkmate and stalemate, castling, en passant and automatic queen promotion. Local pass-and-play and host-authoritative two-phone LAN mode are available; advanced draw rules (repetition/50-move/insufficient material) are not yet included.
- **Tarneeb:** 4-player bidding, trump selection, follow-suit enforcement, trick winner and contract scoring to 31. Local hot-seat and host-authoritative 4-phone LAN modes; each player receives only their own hand.
- **Rummy:** 2–4 players, two-deck deal with jokers, draw/discard turns, Ace-high/low sequences, sets and declaration validation. Local hot-seat play.
- **Estimation:** 4-player, 18-round cycle; local hot-seat and host-authoritative 4-phone LAN modes with private hands and host-validated bids/tricks; dealer-relative auction with pass/dash and 4–13 bids, caller-selected trump in rounds 1–13, fixed trump schedule in rounds 14–18, follow-suit/trump trick resolution, exact-bid, caller/risk/sole-success bonuses and consecutive no-success multipliers. Regional table rules can vary; the implementation follows the documented rules profile in the engine.
- **41 (Tarneeb 41):** 4 players in two teams, trump changes each deal based on the revealed indicator card, individual bids from 2–13, follow-suit play and team victory at 41 while the partner remains positive.
- **Tawla:** 24-point board, dice and doubles, bar entry, hits, blocked points and bearing off; legal move sequences enforce maximum dice usage and the higher-die rule when only one die can be used. Local play; match-level gammon/backgammon scoring and match score are not yet included.
- **Trix:** four rotating kingdoms with five different contracts each (20 contracts per complete game), declaration phase for King/Queens doubles, follow-suit rules, contract penalties, Trix sequence finish-order scoring and cumulative scores. Local hot-seat play; double transfer scoring uses the selected implementation profile and should be checked against the house rules used by the players.
- **400:** four-player partnerships, hearts always trump, individual bids and scores, rising minimum bids, contract scoring and victory at 41 with a positive partner. Uses the documented Jawaker-style scoring table.
- **Ludo:** full 15×15 board UI for 2–4 players, base entry on six, exact home finish, safe squares, captures, extra turns and the three-consecutive-sixes turn penalty. Local pass-and-play and host-authoritative 2–4 phone LAN mode.

### Party games
- Eight Egyptian party categories with team scoring and prompt/answer reveal.
- Prompt packs are being expanded; content is not yet a comprehensive question database.

### Local network multiplayer
- Android NSD discovery and TCP room transport are implemented in LocalRoomNetwork.
- **Dominoes and UNO have host-authoritative LAN match modes:** create/discover/join a room, host-side action validation, synchronized public state, and private per-player hands. Dominoes supports 2 phones; UNO supports 2–4 phones and its draw/play/pass flow.
- Dominoes currently supports one host and one guest (2 players); UNO supports one host and up to three guests (2–4 players); Tarneeb and Estimation each support one host and three guests (4 players); Dama and Chess each support one host and one guest (2 players); Ludo supports one host and up to three guests (2–4 players). None of these modes has yet been physically validated across separate Android devices in this development session.
- Reconnect recovery, host migration, room authentication and online integration for the other games are still pending.

#### Trying Dominoes LAN mode
1. Connect both Android phones to the same Wi‑Fi network, or connect the guest phone to the host phone's hotspot.
2. On the host phone, open **Dominoes → أونلاين → استضافة مباراة**.
3. On the guest phone, open **Dominoes → أونلاين → البحث عن مباراة**, then tap the host room.
4. The host is player 1 and the guest is player 2. Each phone receives only its own seven tiles; the host validates moves and sends the updated public table.
5. The host can start the next round after the previous round ends.

The Dominoes LAN mode is currently two-player; UNO LAN supports two to four players. Device-to-device testing is still required; if room discovery fails on a router, try a phone hotspot with all devices connected to it.

#### Trying Ludo LAN mode\n1. Connect 2–4 phones to the same Wi‑Fi network or hotspot.\n2. On the host, open **Ludo → أونلاين**, choose the player count, and tap **استضافة مباراة**.\n3. On the other phones, open **Ludo → أونلاين → البحث عن مباراة**, then join the host room.\n4. The match begins when all selected seats are filled. The host validates dice rolls, moves, captures and turn changes, then broadcasts the board.\n5. The host can start a new match after a winner is declared.\n\n#### Trying Chess LAN mode\n1. Connect both phones to the same Wi‑Fi network or hotspot.\n2. On the host, open **Chess → أونلاين → استضافة مباراة**.\n3. On the guest, open **Chess → أونلاين → البحث عن مباراة**, then join the host room.\n4. The host plays White and the guest plays Black. The host validates legal moves and synchronizes the board, castling rights and en-passant state.\n5. The host can start a new match after checkmate or stalemate.\n\n#### Trying Dama LAN mode\n1. Connect both phones to the same Wi‑Fi network or hotspot.\n2. On the host, open **Dama → أونلاين → استضافة مباراة**.\n3. On the guest, open **Dama → أونلاين → البحث عن مباراة**, then join the host room.\n4. The host plays the light pieces and the guest plays the dark pieces. The host validates every move and broadcasts the shared board.\n5. The host can start a new match after a win.\n\n#### Trying Estimation LAN mode\n1. Connect four phones to the same Wi‑Fi network or hotspot.\n2. On the host, open **Estimation → أونلاين → استضافة مباراة**.\n3. On the other three phones, open **Estimation → أونلاين → البحث عن مباراة**, then join the host room.\n4. The match begins when all four seats are filled. Each phone receives only its own 13 cards; the host validates bids, trump choice and card plays.\n5. The host advances to the next deal after the round ends.\n\n#### Trying Tarneeb LAN mode\n1. Connect four phones to the same Wi‑Fi network or hotspot.\n2. On the host, open **Tarneeb → أونلاين → استضافة مباراة**.\n3. On the other three phones, open **Tarneeb → أونلاين → البحث عن مباراة**, then join the host room.\n4. The match begins when all four seats are filled. Each phone receives only its own 13 cards; the host validates bids, trump selection and card plays.\n5. The host starts the next deal after the round ends.\n\n#### Trying UNO LAN mode
1. Connect the host and guest phones to the same Wi‑Fi network or hotspot.
2. On the host, open **UNO → أونلاين**, choose 2–4 players, and tap **استضافة**.
3. On each guest, open **UNO → أونلاين → البحث عن غرف**, then join the host's room.
4. Each phone receives only its own hand; the host validates plays, draws, passes and wild-color choices.
5. On Android 13 or later, approve the **Nearby devices** permission when prompted. On Android 12 or earlier, the app requests location permission only for local Wi‑Fi discovery.

The room transport and Dominoes, UNO, Tarneeb, Estimation, Dama, Chess and Ludo game protocols pass CI builds, but physical multi-phone gameplay and router/hotspot compatibility still need hands-on testing.

**Validation status:** CI compilation is not proof of end-to-end multiplayer. Each transport/game pair must pass the staged two-device test plan in [ROOM_ARCHITECTURE.md](docs/ROOM_ARCHITECTURE.md).

## Catalog
Basra, Estimation, Tarneeb, Trix, Rummy, 400, 41, Dominoes, Tawla, Ludo, Dama, Chess, UNO, plus Egyptian party games.

All 13 catalog games have local playable screens. Estimation, Trix, Tawla and Ludo received substantial rule/UI upgrades. Dominoes, UNO, Tarneeb, Estimation, Dama, Chess and Ludo have LAN modes; physical device-to-device validation is still required. Some regional card-game scoring details and UI flows still need real-player validation.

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
