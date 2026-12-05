# Yalla — Android Gaming Platform

Yalla is a Kotlin + Jetpack Compose Android game collection designed around Egyptian card games, board games, party games and local Wi-Fi play.

## Current implementation status

### Playable offline games
- **Dominoes:** classic double-six engine, 2–4 seats, seven tiles per player, draw/pass, legal endpoint placement and round scoring. The current screen is local pass-and-play.
- **Basra:** two-player deal, matching-rank and sum captures, Jack sweep, Basra tracking and end-of-round scoring. The current screen is local pass-and-play.
- **Dama:** interactive 8×8 draughts board, mandatory captures, promotion and win detection. This is a basic draughts ruleset; flying kings and multi-capture chains are not yet implemented.
- **UNO:** standard 108-card deck, color/number/action matching, wild color choice, reverse/skip/draw effects, basic Wild Draw Four restriction and three automated opponents. This is a local single-device mode, not online multiplayer.
- **Chess:** legal move validation, check/checkmate and stalemate, castling, en passant and automatic queen promotion. Local two-player pass-and-play; advanced draw rules (repetition/50-move/insufficient material) are not yet included.
- **Ludo:** 2–4 players, base entry on six, exact home finish, safe squares, captures and extra turns. Local pass-and-play; the current UI is a functional move/turn interface rather than a finished illustrated Ludo board.

### Party games
- Eight Egyptian party categories with team scoring and prompt/answer reveal.
- Prompt packs are being expanded; content is not yet a comprehensive question database.

### Local network foundation
- Android NSD discovery for the Yalla service and TCP room transport are implemented in LocalRoomNetwork.
- A room lobby can create/discover/join rooms and exchange basic room/chat packets.
- **Important:** the transport and lobby are not yet integrated with each game's authoritative state. Cross-phone multiplayer, private card hands, reconnect recovery and host migration are not complete.

## Catalog
Basra, Estimation, Tarneeb, Trix, Rummy, 400, 41, Dominoes, Tawla, Ludo, UNO, Dama, Chess, plus Egyptian party games.

The games listed above have playable local screens. Estimation, Tarneeb, Trix, Rummy, 400, 41 and Tawla still need their complete rules engines and game screens.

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
