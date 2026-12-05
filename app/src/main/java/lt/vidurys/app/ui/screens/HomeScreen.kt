package lt.vidurys.app.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lt.vidurys.app.data.Member
import lt.vidurys.app.data.Role
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.filled.EmojiEvents
import lt.vidurys.app.data.Seat
import lt.vidurys.app.data.Source
import lt.vidurys.app.ui.AppViewModel
import lt.vidurys.app.ui.Slang
import lt.vidurys.app.ui.UiState
import lt.vidurys.app.ui.theme.Card
import lt.vidurys.app.ui.theme.HotPink
import lt.vidurys.app.ui.theme.HypeGradient
import lt.vidurys.app.ui.theme.KidColors
import lt.vidurys.app.ui.theme.Lime
import lt.vidurys.app.ui.theme.Muted
import lt.vidurys.app.ui.theme.Night
import lt.vidurys.core.QueueMode
import java.time.ZonedDateTime
import lt.vidurys.core.SitRecord
import lt.vidurys.core.SeatStatistics
import lt.vidurys.core.KidSitStats
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatDuration(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

fun formatHm(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    return if (h > 0) "${h}h ${m}min" else "${m}min"
}

@Composable
fun MainScaffold(state: UiState, vm: AppViewModel) {
    var tab by remember { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.toast) {
        state.toast?.let { snackbar.showSnackbar(it); vm.consumeToast() }
    }
    Scaffold(
        containerColor = Night,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar(containerColor = Card) {
                val colors = NavigationBarItemDefaults.colors(selectedIconColor = Night, indicatorColor = Lime)
                NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Default.EventSeat, null) }, label = { Text("Vidurys") }, colors = colors)
                NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.Default.EmojiEvents, null) }, label = { Text("Priekis") }, colors = colors)
                NavigationBarItem(tab == 2, { tab = 2 }, { Icon(Icons.Default.Leaderboard, null) }, label = { Text("Stats") }, colors = colors)
                if (state.isAdmin) {
                    NavigationBarItem(tab == 3, { tab = 3 }, { Icon(Icons.Default.AdminPanelSettings, null) }, label = { Text("Admin") }, colors = colors)
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad)) {
            when (tab) {
                0 -> SeatScreen(state, vm, Seat.MIDDLE)
                1 -> SeatScreen(state, vm, Seat.FRONT)
                2 -> StatsScreen(state)
                else -> AdminScreen(state, vm)
            }
        }
    }
}

@Composable
fun Avatar(member: Member?, index: Int, size: Int = 56) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(KidColors[index.mod(KidColors.size)]),
        contentAlignment = Alignment.Center,
    ) { Text(member?.emoji ?: "❔", fontSize = (size / 2).sp) }
}

@Composable
fun SeatScreen(state: UiState, vm: AppViewModel, seat: Seat = Seat.MIDDLE) {
    val front = seat == Seat.FRONT
    val fam = state.family ?: return
    val active = fam.active(seat)
    val me = state.me
    val sitter = state.member(active?.uid)
    val next = state.nextUp(seat)
    val myTurn = next?.uid == me?.uid
    var confirmNotMyTurn by remember { mutableStateOf(false) }
    var confirmLogout by remember { mutableStateOf(false) }
    var showChangePassword by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(fam.name.uppercase(), color = Muted, fontWeight = FontWeight.Bold)
                    Text("${Slang.greeting(me?.name ?: "bro")} ${me?.emoji ?: ""}", style = MaterialTheme.typography.headlineMedium)
                    if (front) Text("👑 PRIEKIO KARALIUS", color = Lime, fontWeight = FontWeight.Black)
                }
                IconButton(onClick = { showChangePassword = true }) {
                    Icon(Icons.Default.Key, contentDescription = "Keisti slaptažodį", tint = Muted)
                }
                IconButton(onClick = { confirmLogout = true }) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Atsijungti", tint = Muted)
                }
            }
        }

        // --- Didžioji kortelė: kas sėdi / kieno eilė
        item {
            if (active != null) {
                HypeCard {
                    Text(if (front) "DABAR PRIEKYJE 👑" else "DABAR VIDURYJE", color = Night, fontWeight = FontWeight.Black)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(sitter, state.kidIndex(sitter), 72)
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(sitter?.name ?: "?", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Night)
                            Text(if (front) Slang.frontSittingNow(active.startedAtMillis) else Slang.sittingNow(active.startedAtMillis), color = Night)
                        }
                    }
                    Text(
                        formatDuration((state.nowMillis - active.startedAtMillis) / 1000),
                        fontSize = 56.sp, fontWeight = FontWeight.Black, color = Night,
                        modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                    )
                }
            } else {
                PulsingTurnCard(next, state.kidIndex(next), myTurn, me?.role == Role.KID, seat)
            }
        }

        // --- Mygtukai
        item {
            when {
                active != null && (active.uid == me?.uid || state.isAdmin) -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BigButton(if (front) Slang.frontStopCta else Slang.stopCta, enabled = !state.busy) { vm.stop(seat) }
                    TextButton(onClick = { vm.cancel(seat) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Atšaukti (netyčia paspaudžiau)", color = Muted)
                    }
                }
                active == null && me?.role == Role.KID ->
                    BigButton(if (front) Slang.frontStartCta else Slang.startCta, enabled = !state.busy) {
                        if (myTurn) vm.start(me!!.uid, seat = seat) else confirmNotMyTurn = true
                    }
                active == null && state.isAdmin && next != null ->
                    BigButton("PASODINTI ${next.name.uppercase()} ${next.emoji}", enabled = !state.busy) {
                        vm.start(next.uid, Source.ADMIN, seat)
                    }
            }
        }

        // --- Eilė
        item {
            Text(
                if (fam.mode == QueueMode.FAIR_TIME) "EILĖ (pagal išsėdėtą laiką ⏱️)" else "EILĖ (paeiliui 🔁)",
                color = Muted, fontWeight = FontWeight.Bold,
            )
        }
        items(state.queue(seat).filter { it.kid.id != active?.uid }) { entry ->
            val m = state.member(entry.kid.id)
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("#${state.queue(seat).filter { it.kid.id != active?.uid }.indexOf(entry) + 1}", color = Lime, fontWeight = FontWeight.Black, fontSize = 20.sp)
                Spacer(Modifier.width(12.dp))
                Avatar(m, state.kidIndex(m), 40)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(m?.name ?: "?", fontWeight = FontWeight.Bold)
                    Text("Viso: ${formatHm(entry.kid.totalSeconds)}", color = Muted, fontSize = 13.sp)
                }
                if (fam.mode == QueueMode.FAIR_TIME && entry.behindLeaderSeconds > 0) {
                    Text("-${formatHm(entry.behindLeaderSeconds)}", color = HotPink, fontWeight = FontWeight.Bold)
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showChangePassword) {
        ChangePasswordDialog(
            onChange = { cur, new -> showChangePassword = false; vm.changePassword(cur, new) },
            onDismiss = { showChangePassword = false },
        )
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Atsijungti? 👋") },
            text = { Text("Vėl prisijungsi su tuo pačiu el. paštu ir slaptažodžiu – statistika niekur nedings.") },
            confirmButton = { TextButton(onClick = { confirmLogout = false; vm.signOut() }) { Text("Atsijungti", color = HotPink) } },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("Likti") } },
        )
    }

    if (confirmNotMyTurn && me != null) {
        AlertDialog(
            onDismissRequest = { confirmNotMyTurn = false },
            title = { Text("Hmm 🤨") },
            text = { Text(if (front) Slang.frontNotYourTurnWarning else Slang.notYourTurnWarning) },
            confirmButton = { TextButton(onClick = { confirmNotMyTurn = false; vm.start(me.uid, seat = seat) }) { Text("Taip, sėdžiu") } },
            dismissButton = { TextButton(onClick = { confirmNotMyTurn = false }) { Text("Ne, oops") } },
        )
    }
}

@Composable
private fun HypeCard(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(HypeGradient).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { content() }
}

@Composable
private fun PulsingTurnCard(next: Member?, index: Int, myTurn: Boolean, iAmKid: Boolean, seat: Seat) {
    val front = seat == Seat.FRONT
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        1f, 1.06f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "s",
    )
    val headline = remember(myTurn, seat) {
        when {
            !iAmKid -> if (front) "Kitas į priekį 👑:" else "Kitas į vidurį:"
            myTurn -> Slang.random(if (front) Slang.frontYourTurn else Slang.yourTurn)
            else -> Slang.random(if (front) Slang.frontNotYourTurn else Slang.notYourTurn)
        }
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(if (myTurn) HotPink else Card)
            .border(2.dp, if (myTurn) Color.White else Lime, RoundedCornerShape(28.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(headline, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Box(Modifier.scale(if (myTurn) pulse else 1f)) { Avatar(next, index, 96) }
        Text(next?.name ?: "Dar nėra vaikų 🤷", fontSize = 32.sp, fontWeight = FontWeight.Black)
        if (!myTurn && next != null && iAmKid) Text("${if (front) "Kitas į priekį" else "Kitas į vidurį"} – ${next.name}", color = Muted)
    }
}

@Composable
fun StatsScreen(state: UiState) {
    var seat by remember { mutableStateOf(Seat.MIDDLE) }
    val front = seat == Seat.FRONT
    val where = if (front) "priekyje" else "viduryje"
    val queue = state.queue(seat)
    val max = (queue.maxOfOrNull { it.kid.totalSeconds } ?: 0L).coerceAtLeast(1)
    val leaderId = queue.maxByOrNull { it.kid.totalSeconds }?.kid?.id
    val laziestId = queue.minByOrNull { it.kid.totalSeconds }?.kid?.id
    val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    val kidIds = state.kids.map { it.uid }
    val seatSessions = remember(state.sessions, seat) { state.sessions(seat) }
    val sitRecords = remember(seatSessions) { seatSessions.map { SitRecord(it.uid, it.startedAtMillis, it.seconds) } }
    val perKid = remember(sitRecords, kidIds) { SeatStatistics.perKid(sitRecords, kidIds, ZonedDateTime.now()) }
    val records = remember(sitRecords, kidIds) { SeatStatistics.records(sitRecords, kidIds) }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!front, { seat = Seat.MIDDLE }, label = { Text("🥪 Vidurys") })
                FilterChip(front, { seat = Seat.FRONT }, label = { Text("👑 Priekis") })
            }
            Spacer(Modifier.height(8.dp))
            Text(if (front) "PRIEKIO KARALIAI 👑" else "LEADERBOARD 🏆", style = MaterialTheme.typography.headlineMedium)
            Text("Šio sezono suma – pagal ją skaičiuojama eilė", color = Muted, fontSize = 13.sp)
        }
        items(queue.sortedByDescending { it.kid.totalSeconds }) { e ->
            val m = state.member(e.kid.id)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card).padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(m, state.kidIndex(m), 40)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m?.name ?: "?", fontWeight = FontWeight.Bold)
                        val title = when (e.kid.id) {
                            leaderId -> if (front) Slang.frontLeader(e.kid.id) else Slang.leader(e.kid.id)
                            laziestId -> if (front) Slang.frontLaziest(e.kid.id) else Slang.laziest(e.kid.id)
                            else -> null
                        }
                        Text(
                            listOfNotNull(title, "${e.kid.sessions} kart. $where").joinToString(" · "),
                            color = Muted, fontSize = 13.sp,
                        )
                    }
                    Text(formatHm(e.kid.totalSeconds), fontWeight = FontWeight.Black, color = Lime)
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { e.kid.totalSeconds.toFloat() / max },
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                    color = KidColors[state.kidIndex(m).mod(KidColors.size)],
                    trackColor = Night,
                )
            }
        }

        // --- Rekordai
        item {
            Text("REKORDAI 🏅", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 12.dp))
        }
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val longest = records.longest
                StatLine(
                    "⏱️ Ilgiausias sėdėjimas",
                    longest?.let { "${state.member(it.kidId)?.name} · ${formatHm(it.seconds)} (${fmt.format(Date(it.startedAtMillis))})" } ?: "–",
                )
                StatLine(
                    "🔁 Daugiausia kartų",
                    records.mostTimes?.let { (id, n) -> "${state.member(id)?.name} · $n kart." } ?: "lygiosios 🤝",
                )
                StatLine("🚗 Viso sėdėjimų $where", "${records.totalTimes} kart. · ${formatHm(records.totalSeconds)}")
            }
        }

        // --- Kiekvieno statistika
        item {
            Text("KIEKVIENO STATISTIKA 📊", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 12.dp))
            Text("Iš visos istorijos (ir ankstesnių sezonų)", color = Muted, fontSize = 13.sp)
        }
        items(state.kids, key = { it.uid }) { m ->
            val st = perKid[m.uid] ?: KidSitStats(m.uid)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Card).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(m, state.kidIndex(m), 36)
                    Spacer(Modifier.width(10.dp))
                    Text(m.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("${st.times} kart.", fontWeight = FontWeight.Black, color = Lime, fontSize = 20.sp)
                }
                StatLine("Viso $where", formatHm(st.totalSeconds))
                StatLine("Vidutiniškai", if (st.times == 0) "–" else formatHm(st.averageSeconds))
                StatLine("Ilgiausias", if (st.times == 0) "–" else formatHm(st.longestSeconds))
                StatLine("Ši savaitė", "${st.weekTimes} kart. · ${formatHm(st.weekSeconds)}")
                StatLine("Šis mėnuo", "${st.monthTimes} kart. · ${formatHm(st.monthSeconds)}")
                StatLine("Paskutinį kartą", st.lastAtMillis?.let { fmt.format(Date(it)) } ?: "dar niekada 😎")
            }
        }

        item { Text("ISTORIJA 📜", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 12.dp)) }
        items(seatSessions) { s ->
            val m = state.member(s.uid)
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(m?.emoji ?: "👻", fontSize = 20.sp)
                Spacer(Modifier.width(8.dp))
                Text("${m?.name ?: "Buvęs narys"} · ${fmt.format(Date(s.startedAtMillis))}", Modifier.weight(1f))
                Text(
                    (if (s.seconds < 0) "-" else "") + formatHm(kotlin.math.abs(s.seconds)) +
                        when (s.source) { Source.NFC -> " 📲"; Source.AUTO, Source.WEBHOOK -> " 🤖"; Source.ADMIN -> " 🛡️"; else -> "" },
                    color = if (s.seconds < 0) HotPink else Muted,
                )
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Muted, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}
