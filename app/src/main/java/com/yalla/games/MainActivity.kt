package com.yalla.games

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Night = Color(0xFF090D18)
private val Panel = Color(0xFF151D2C)
private val Panel2 = Color(0xFF202B3D)
private val Gold = Color(0xFFC69A48)
private val GoldLight = Color(0xFFE0BD75)
private val Muted = Color(0xFF9AA4B5)

data class Game(
    val name: String,
    val arabic: String,
    val category: String,
    val players: String,
    val emoji: String,
    val description: String
)

private val games = listOf(
    Game("Basra", "بصرة", "Cards", "2–4 players", "🂡", "A classic Egyptian card game"),
    Game("Estimation", "استيميشن", "Cards", "4 players", "🎴", "Bid, predict and win tricks"),
    Game("Tarneeb", "طرنيب", "Cards", "4 players · 2 teams", "♠️", "Partnership trick-taking"),
    Game("Trix", "تريكس", "Cards", "4 players", "🃏", "Contracts and changing objectives"),
    Game("Rummy", "رامي", "Cards", "2–4 players", "♦️", "Build sets and sequences"),
    Game("400", "أربعمية", "Cards", "4 players", "♥️", "Partnership card competition"),
    Game("41", "واحد وأربعين", "Cards", "Configurable", "🂱", "A fast card challenge"),
    Game("Dominoes", "دومينو", "Board & Tiles", "2–4 players", "🁣", "Classic tile matching"),
    Game("Tawla", "طاولة", "Board & Tiles", "2 players", "🎲", "Backgammon-style strategy"),
    Game("Ludo", "لودو", "Board & Tiles", "2–4 players", "🔴", "Race your tokens home"),
    Game("Dama", "دامة", "Board & Tiles", "2 players", "⚫", "Capture and strategy"),
    Game("Chess", "شطرنج", "Board & Tiles", "2 players", "♟️", "Classic strategy"),
    Game("UNO", "أونو", "Cards", "2–10 players", "🟨", "Match colors and numbers")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleRoomInvite(intent)
        setContent { YallaApp() }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleRoomInvite(intent)
    }

    private fun handleRoomInvite(intent: android.content.Intent?) {
        val uri = intent?.data ?: return
        YallaPendingRoomInvite.accept(YallaRoomInvite.decode(uri.toString()))
    }
}

@Composable
private fun YallaApp() {
    var showLanding by remember { mutableStateOf(true) }
    var selectedCategory by remember { mutableStateOf("All") }
    var query by remember { mutableStateOf("") }
    var selectedGame by remember { mutableStateOf<Game?>(null) }
    var showParty by remember { mutableStateOf(false) }
    var showRooms by remember { mutableStateOf(false) }
    var roomMode by remember { mutableStateOf("CREATE") }
    val incomingInvite = YallaPendingRoomInvite.invite
    var tutorialGame by remember { mutableStateOf<String?>(null) }
    var inviteAccepted by remember(incomingInvite) { mutableStateOf(false) }

    LaunchedEffect(incomingInvite, inviteAccepted) {
        if (incomingInvite != null && inviteAccepted) {
            val base = incomingInvite.game.removeSuffix(" Online")
            val gameInfo = when (base.lowercase()) {
                "dominoes" -> Game("Dominoes Online", "دومينو أونلاين", "Online", "2 players", "🁣", "Play across two phones")
                "basra" -> Game("Basra Online", "بصرة أونلاين", "Online", "2–4 players", "🂡", "Play across phones")
                "dama" -> Game("Dama Online", "دامة أونلاين", "Online", "2 players", "⚫", "Play across two phones")
                "uno" -> Game("UNO Online", "أونو أونلاين", "Online", "2–4 players", "🟨", "Play UNO across phones")
                "chess" -> Game("Chess Online", "شطرنج أونلاين", "Online", "2 players", "♟️", "Play across two phones")
                "ludo" -> Game("Ludo Online", "لودو أونلاين", "Online", "2–4 players", "🔴", "Play across phones")
                "tarneeb" -> Game("Tarneeb Online", "طرنيب أونلاين", "Online", "4 players", "♠️", "Play across four phones")
                "rummy" -> Game("Rummy Online", "رامي أونلاين", "Online", "2–4 players", "♦️", "Play across phones")
                "estimation" -> Game("Estimation Online", "استيميشن أونلاين", "Online", "4 players", "🎴", "Play across four phones")
                "41", "fortyone" -> Game("41 Online", "41 أونلاين", "Online", "4 players", "♠️", "Play across four phones")
                "400", "fourhundred" -> Game("400 Online", "أربعمية أونلاين", "Online", "4 players", "♥️", "Play across four phones")
                "trix" -> Game("Trix Online", "تريكس أونلاين", "Online", "4 players", "🃏", "Play across four phones")
                "tawla" -> Game("Tawla Online", "طاولة أونلاين", "Online", "2 players", "🎲", "Play across two phones")
                else -> null
            }
            if (gameInfo != null) {
                selectedGame = gameInfo
                tutorialGame = gameInfo.name
                roomMode = "JOIN"
                showLanding = false
                showRooms = false
            } else {
                YallaPendingRoomInvite.consume()
            }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Night, surface = Panel, primary = Gold,
        onBackground = Color.White, onSurface = Color.White
    )) {
        Surface(Modifier.fillMaxSize(), color = Night) {
            when {
                incomingInvite != null && !inviteAccepted -> AlertDialog(
                    onDismissRequest = { },
                    title = { Text("دعوة للانضمام إلى غرفة Yalla") },
                    text = { Text("اللعبة: ${incomingInvite.game.removeSuffix(" Online")}\nرمز الغرفة: ${incomingInvite.code.ifBlank { "دعوة محلية" }}\nهل تريد الانضمام؟") },
                    confirmButton = { TextButton(onClick = { inviteAccepted = true }) { Text("موافقة وانضمام") } },
                    dismissButton = { TextButton(onClick = {
                        YallaPendingRoomInvite.consume()
                        inviteAccepted = false
                        showLanding = true
                        selectedGame = null
                    }) { Text("رفض") } }
                )
                tutorialGame != null -> GameTutorialScreen(game = tutorialGame!!, onBack = { tutorialGame = null; showRooms = false }, onStart = { tutorialGame = null; showRooms = false })
                showLanding -> LandingScreen(
                    onCreateRoom = { roomMode = "CREATE"; showLanding = false; showRooms = true },
                    onJoinRoom = { roomMode = "JOIN"; showLanding = false; showRooms = true }
                )
                selectedGame?.name == "Dominoes" -> DominoesScreen(onBack = { selectedGame = null }, onOnline = { selectedGame = Game("Dominoes Online", "دومينو أونلاين", "Online", "2 players", "🁣", "Play across two phones") })
                selectedGame?.name == "Dominoes Online" ->  DominoesOnlineScreen(roomMode = roomMode, onBack = { selectedGame = Game("Dominoes", "دومينو", "Board & Tiles", "2–4 players", "🁣", "Classic tile matching") })
                selectedGame?.name == "Dama" -> DamaScreen(
                    onBack = { selectedGame = null },
                    onOnline = { selectedGame = Game("Dama Online", "دامة أونلاين", "Online", "2 players", "⚫", "Play across two phones") }
                )
                selectedGame?.name == "Dama Online" ->  DamaOnlineScreen(roomMode = roomMode, onBack = {
                    selectedGame = Game("Dama", "دامة", "Board & Tiles", "2 players", "⚫", "Capture and strategy")
                })
                selectedGame?.name == "Basra Online" ->BasraOnlineScreen(roomMode = roomMode, onBack = { selectedGame = null })
                selectedGame?.name == "Basra" -> BasraScreen(onBack = { selectedGame = null })
                selectedGame?.name == "UNO" -> UnoScreen(
                    onBack = { selectedGame = null },
                    onOnline = { selectedGame = Game("UNO Online", "أونو أونلاين", "Online", "2–4 players", "🟨", "Play UNO across phones") }
                )
                selectedGame?.name == "UNO Online" ->  UnoOnlineScreen(roomMode = roomMode, onBack = {
                    selectedGame = Game("UNO", "أونو", "Cards", "2–10 players", "🟨", "Match colors and numbers")
                })
                selectedGame?.name == "Chess" -> ChessScreen(
                    onBack = { selectedGame = null },
                    onOnline = { selectedGame = Game("Chess Online", "شطرنج أونلاين", "Online", "2 players", "♟️", "Play across two phones") }
                )
                selectedGame?.name == "Chess Online" ->  ChessOnlineScreen(roomMode = roomMode, onBack = {
                    selectedGame = Game("Chess", "شطرنج", "Board & Tiles", "2 players", "♟️", "Classic strategy")
                })
                selectedGame?.name == "Ludo" -> LudoScreen(
                    onBack = { selectedGame = null },
                    onOnline = { selectedGame = Game("Ludo Online", "لودو أونلاين", "Online", "2–4 players", "🔴", "Play across phones") }
                )
                selectedGame?.name == "Ludo Online" ->  LudoOnlineScreen(roomMode = roomMode, onBack = {
                    selectedGame = Game("Ludo", "لودو", "Board & Tiles", "2–4 players", "🔴", "Race your tokens home")
                })
                selectedGame?.name == "Tarneeb" -> TarneebScreen(
                    onBack = { selectedGame = null },
                    onOnline = { selectedGame = Game("Tarneeb Online", "طرنيب أونلاين", "Online", "4 players", "♠️", "Play across four phones") }
                )
                selectedGame?.name == "Tarneeb Online" ->  TarneebOnlineScreen(roomMode = roomMode, onBack = {
                    selectedGame = Game("Tarneeb", "طرنيب", "Cards", "4 players · 2 teams", "♠️", "Partnership trick-taking")
                })
                selectedGame?.name == "Rummy Online" ->  RummyOnlineScreen(roomMode = roomMode, onBack = { selectedGame = null })
                selectedGame?.name == "Rummy" -> RummyScreen(onBack = { selectedGame = null })
                selectedGame?.name == "Estimation" -> EstimationScreen(
                    onBack = { selectedGame = null },
                    onOnline = { selectedGame = Game("Estimation Online", "استيميشن أونلاين", "Online", "4 players", "🎴", "Play across four phones") }
                )
                selectedGame?.name == "Estimation Online" ->  EstimationOnlineScreen(roomMode = roomMode, onBack = {
                    selectedGame = Game("Estimation", "استيميشن", "Cards", "4 players", "🎴", "Bid, predict and win tricks")
                })
                selectedGame?.name == "41 Online" ->  FortyOneOnlineScreen(roomMode = roomMode, onBack = { selectedGame = null })
                selectedGame?.name == "41" -> FortyOneScreen(onBack = { selectedGame = null })
                selectedGame?.name == "Tawla Online" ->  TawlaOnlineScreen(roomMode = roomMode, onBack = { selectedGame = null })
                selectedGame?.name == "Tawla" -> TawlaScreen(onBack = { selectedGame = null })
                selectedGame?.name == "Trix Online" ->  TrixOnlineScreen(roomMode = roomMode, onBack = { selectedGame = null })
                selectedGame?.name == "Trix" -> TrixScreen(onBack = { selectedGame = null })
                selectedGame?.name == "400 Online" ->  FourHundredOnlineScreen(roomMode = roomMode, onBack = { selectedGame = null })
                selectedGame?.name == "400" -> FourHundredScreen(onBack = { selectedGame = null })
                selectedGame != null -> GameDetails(selectedGame!!, onBack = { selectedGame = null })
                showParty -> PartyGamesScreen(onBack = { showParty = false })
                showRooms -> LocalRoomsScreen(
                    mode = roomMode,
                    onTutorial = { key -> tutorialGame = key; showRooms = false },
                    onBack = { showRooms = false },
                    onGame = { key ->
                        showRooms = false
                        selectedGame = when (key) {
                            "Basra Online" -> Game(key, "بصرة أونلاين", "Online", "2–4 players", "🂡", "Play across phones")
                            "Rummy Online" -> Game(key, "رامي أونلاين", "Online", "2–4 players", "♦️", "Play across phones")
                            "Tawla Online" -> Game(key, "طاولة أونلاين", "Online", "2 players", "🎲", "Play across two phones")
                            "400 Online" -> Game(key, "أربعمية أونلاين", "Online", "4 players", "♥️", "Play across four phones")
                            "41 Online" -> Game(key, "41 أونلاين", "Online", "4 players", "♠️", "Play across four phones")
                            "Trix Online" -> Game(key, "تريكس أونلاين", "Online", "4 players", "🃏", "Play across four phones")
                            "Dominoes Online" -> Game(key, "دومينو أونلاين", "Online", "2 players", "🁣", "Play across two phones")
                            "UNO Online" -> Game(key, "أونو أونلاين", "Online", "2–4 players", "🟨", "Play UNO across phones")
                            "Tarneeb Online" -> Game(key, "طرنيب أونلاين", "Online", "4 players", "♠️", "Play across four phones")
                            "Dama Online" -> Game(key, "دامة أونلاين", "Online", "2 players", "⚫", "Play across two phones")
                            "Chess Online" -> Game(key, "شطرنج أونلاين", "Online", "2 players", "♟️", "Play across two phones")
                            "Ludo Online" -> Game(key, "لودو أونلاين", "Online", "2–4 players", "🔴", "Play across phones")
                            else -> Game("Estimation Online", "استيميشن أونلاين", "Online", "4 players", "🎴", "Play across four phones")
                        }
                    }
                )
                else -> HomeScreen(
                    selectedCategory, { selectedCategory = it },
                    query, { query = it }, { selectedGame = it }, { showParty = true }, { showRooms = true }
                )
            }
        }
    }
}

@Composable
private fun HomeScreen(
    selectedCategory: String,
    onCategory: (String) -> Unit,
    query: String,
    onQuery: (String) -> Unit,
    onGame: (Game) -> Unit,
    onParty: () -> Unit,
    onRooms: () -> Unit
) {
    val filtered = games.filter {
        (selectedCategory == "All" || it.category == selectedCategory) &&
            (it.name.contains(query, true) || it.arabic.contains(query, true))
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("YALLA", color = GoldLight, fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    Text("PLAY FAIR  •  PLAY FRIENDLY  •  ENJOY TOGETHER", color = Muted, fontSize = 9.sp, letterSpacing = 0.6.sp)
                }
                Box(Modifier.size(46.dp).background(
                    Brush.linearGradient(listOf(Gold, Color(0xFF8A642B))), CircleShape
                ), contentAlignment = Alignment.Center) {
                    Text("Y", color = Night, fontSize = 25.sp, fontWeight = FontWeight.Black)
                }
            }
        }
        item {
            Column(
                Modifier.fillMaxWidth()
                    .background(Brush.linearGradient(listOf(Color(0xFF17243A), Color(0xFF0D1322))), RoundedCornerShape(24.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("اللعب أحلى مع الصحاب", color = GoldLight, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                Text("Play fair. Play friendly. Enjoy together.", color = Muted, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onParty, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night)) {
                        Text("ألعاب اللمة", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = onRooms) { Text("غرف Wi-Fi", color = Color.White) }
                }
            }
        }
        item {
            OutlinedTextField(
                value = query, onValueChange = onQuery, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search games / ابحث عن لعبة", color = Muted) },
                singleLine = true, shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Gold, unfocusedBorderColor = Panel2,
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White
                )
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Cards", "Board & Tiles").forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { onCategory(category) },
                        label = { Text(category) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Gold, selectedLabelColor = Night, labelColor = Muted
                        )
                    )
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Game collection", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("${filtered.size} games", color = Muted, fontSize = 12.sp)
            }
        }
        items(filtered) { game -> GameRow(game) { onGame(game) } }
        item { Text("LOCAL MULTIPLAYER  •  WI-FI / HOTSPOT", color = Muted, fontSize = 10.sp, letterSpacing = 1.sp) }
    }
}

@Composable
private fun GameRow(game: Game, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(Modifier.size(54.dp).background(Panel2, RoundedCornerShape(15.dp)), contentAlignment = Alignment.Center) {
            Text(game.emoji, fontSize = 27.sp)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(game.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(game.arabic, color = Gold, fontSize = 13.sp)
            Text(game.description, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(game.players, color = Muted, fontSize = 10.sp)
            Text("›", color = Gold, fontSize = 27.sp)
        }
    }
}

@Composable
private fun GameDetails(game: Game, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text("‹  Back", color = Gold, modifier = Modifier.clickable(onClick = onBack), fontSize = 17.sp)
        Spacer(Modifier.height(20.dp))
        Text(game.emoji, fontSize = 58.sp)
        Text(game.name, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text(game.arabic, color = Gold, fontSize = 20.sp)
        Text(game.description, color = Muted, fontSize = 15.sp)
        Text("Players: ${game.players}", color = Color.White)
        Text("Game setup is coming in the next development milestone.", color = Muted)
        Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night)) {
            Text("Back to games")
        }
    }
}

@Composable
private fun PartyScreen(onBack: () -> Unit) {
    val partyGames = listOf(
        "خمن الفيلم" to "Guess the Egyptian movie",
        "مين أنا؟" to "Who am I?",
        "معلومات عامة" to "Egyptian and general trivia",
        "ممنوع تقول" to "Describe without forbidden words",
        "كمل المثل" to "Complete the Egyptian proverb",
        "تمثيل وتخمين" to "Charades",
        "خمن الأغنية" to "Guess the song",
        "صح ولا غلط" to "True or false"
    )
    Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("‹  Back", color = Gold, modifier = Modifier.clickable(onClick = onBack), fontSize = 17.sp)
        Text("لمة صحاب", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text("Egyptian party games", color = Muted)
        partyGames.forEach { (ar, en) ->
            Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp)).padding(16.dp)) {
                Column {
                    Text(ar, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(en, color = Muted, fontSize = 12.sp)
                }
            }
        }
        Text("Party game engines and question packs are planned for a later milestone.", color = Muted, fontSize = 12.sp)
    }
}


@Composable
private fun LandingScreen(onCreateRoom: () -> Unit, onJoinRoom: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF101A2B), Color(0xFF080B14), Color(0xFF090D18)))
        ).padding(horizontal = 28.dp, vertical = 30.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Box(
                Modifier.size(154.dp)
                    .background(Brush.linearGradient(listOf(Color(0xFF18243A), Color(0xFF0C1220))), RoundedCornerShape(38.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("Y", color = GoldLight, fontSize = 112.sp, fontWeight = FontWeight.Black, lineHeight = 112.sp)
            }
            Spacer(Modifier.height(28.dp))
            Text("YALLA", color = GoldLight, fontSize = 38.sp, fontWeight = FontWeight.Black, letterSpacing = 5.sp)
            Spacer(Modifier.height(10.dp))
            Text("PLAY FAIR  •  PLAY FRIENDLY", color = Color(0xFFC6A66B), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
            Text("ENJOY TOGETHER", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp)
            Spacer(Modifier.height(54.dp))
            Button(
                onClick = onCreateRoom,
                modifier = Modifier.fillMaxWidth().height(58.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color(0xFF10131C))
            ) {
                Text("CREATE ROOM", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
            }
            Spacer(Modifier.height(14.dp))
            OutlinedButton(
                onClick = onJoinRoom,
                modifier = Modifier.fillMaxWidth().height(58.dp),
                shape = RoundedCornerShape(18.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = 0.8f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldLight)
            ) {
                Text("JOIN ROOM", fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            }
            Spacer(Modifier.height(38.dp))
            Text("GOOD GAMES. GOOD COMPANY.", color = Color(0xFF667184), fontSize = 10.sp, letterSpacing = 2.sp)
        }
    }
}
