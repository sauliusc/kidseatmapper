package lt.vidurys.app.ui.screens

import androidx.compose.foundation.background
import lt.vidurys.app.data.Seat
import lt.vidurys.app.data.SeatSession
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lt.vidurys.app.data.Member
import lt.vidurys.app.ui.AppViewModel
import lt.vidurys.app.ui.UiState
import lt.vidurys.app.ui.theme.Card
import lt.vidurys.app.ui.theme.HotPink
import lt.vidurys.app.ui.theme.Lime
import lt.vidurys.app.ui.theme.Muted
import lt.vidurys.core.QueueMode

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        content()
    }
}

@Composable
fun AdminScreen(state: UiState, vm: AppViewModel) {
    val fam = state.family ?: return
    var confirmReset by remember { mutableStateOf(false) }
    var confirmNewCode by remember { mutableStateOf(false) }
    var kickCandidate by remember { mutableStateOf<Member?>(null) }
    var editing by remember { mutableStateOf<EditTarget?>(null) }
    var deleteCandidate by remember { mutableStateOf<SeatSession?>(null) }
    val ordered = fam.order.mapNotNull { state.member(it) }.filter { it in state.kids } +
        state.kids.filter { it.uid !in fam.order }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Spacer(Modifier.height(12.dp))
            Text("ADMIN PANEL 🛡️", style = MaterialTheme.typography.headlineMedium)
        }
        item {
            Section("Kvietimo kodas") {
                Text(fam.inviteCode, fontSize = 40.sp, fontWeight = FontWeight.Black, color = Lime)
                Text("Vaikai įveda šį kodą užsiregistravę.", color = Muted)
                OutlinedButton(onClick = { confirmNewCode = true }) { Text("🔄 Naujas kodas") }
            }
        }
        item {
            Section("Šeimos nariai") {
                if (state.kids.isEmpty()) Text("Vaikų dar nėra – duok jiems kodą 👆", color = Muted)
                state.kids.forEach { m ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${m.emoji} ${m.name}", Modifier.weight(1f))
                        TextButton(onClick = { kickCandidate = m }) { Text("Išmesti", color = HotPink) }
                    }
                }
            }
        }
        item {
            Section("Eilės režimas") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(fam.mode == QueueMode.ROTATION, { vm.setMode(QueueMode.ROTATION) }, label = { Text("🔁 Paeiliui") })
                    FilterChip(fam.mode == QueueMode.FAIR_TIME, { vm.setMode(QueueMode.FAIR_TIME) }, label = { Text("⏱️ Pagal laiką") })
                }
                Text(
                    if (fam.mode == QueueMode.ROTATION) "Paprasta seka: A → B → C → A."
                    else "Sėdasi tas, kurio suminis laikas viduryje mažiausias.",
                    color = Muted,
                )
                if (fam.mode == QueueMode.FAIR_TIME) {
                    var tol by remember(fam.toleranceMin) { mutableFloatStateOf(fam.toleranceMin.toFloat()) }
                    Text("Tolerancija: ${tol.toInt()} min (mažesnis skirtumas = lygiosios → sėdasi tas, kas seniau sėdėjo)", color = Muted)
                    Slider(tol, { tol = it }, valueRange = 0f..60f, steps = 11, onValueChangeFinished = { vm.setTolerance(tol.toInt()) })
                }
            }
        }
        item {
            Section("Notifikacijos") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Važiavimo notifikacijos", fontWeight = FontWeight.Bold)
                        Text(
                            "Aptikus važiavimą (Pn–Sk): „Važiuojam! Tu viduryje?“, išlipus – „Sustabdyti?“. " +
                                "Galioja visai šeimai.",
                            color = Muted, fontSize = 13.sp,
                        )
                    }
                    Switch(checked = fam.tripNotifications, onCheckedChange = { vm.setTripNotifications(it) })
                }
            }
        }
        item {
            Section("Seka (tie-break)") {
                ordered.forEachIndexed { i, m ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}.", color = Lime, fontWeight = FontWeight.Black)
                        Spacer(Modifier.width(8.dp))
                        Text("${m.emoji} ${m.name}", Modifier.weight(1f))
                        IconButton(onClick = { vm.moveInOrder(m.uid, -1) }) { Icon(Icons.Default.KeyboardArrowUp, "Aukštyn") }
                        IconButton(onClick = { vm.moveInOrder(m.uid, +1) }) { Icon(Icons.Default.KeyboardArrowDown, "Žemyn") }
                    }
                }
            }
        }
        item {
            Section("Greitos korekcijos – vidurys (bonusas / bauda)") {
                state.kids.forEach { m ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${m.emoji} ${m.name}", Modifier.weight(1f))
                        OutlinedButton(onClick = { vm.adjust(m.uid, -15, "Admin -15 min") }) { Text("-15") }
                        OutlinedButton(onClick = { vm.adjust(m.uid, 15, "Admin +15 min") }) { Text("+15") }
                        OutlinedButton(onClick = { vm.adjust(m.uid, 60, "Admin +1 h") }) { Text("+1h") }
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Įrašai", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { editing = EditTarget.New }, enabled = state.kids.isNotEmpty()) {
                    Text("➕ Pridėti įrašą")
                }
            }
            Text("Paspausk įrašą, kad pataisytum.", color = Muted, fontSize = 13.sp)
        }
        items(state.sessions, key = { it.id }) { s ->
            val m = state.member(s.uid)
            // Neigiamos korekcijos (-15) ir išmestų narių įrašai – tik trinami
            val editable = s.seconds > 0 && m != null
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = editable) { editing = EditTarget.Existing(s) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        (if (s.seat == Seat.FRONT) "👑 " else "🥪 ") +
                            "${m?.emoji ?: "👻"} ${m?.name ?: "Buvęs narys"} · " +
                            (if (s.seconds < 0) "-" else "") + formatHm(kotlin.math.abs(s.seconds)),
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        formatSessionStart(s.startedAtMillis) + (s.note?.let { " · $it" } ?: ""),
                        color = Muted, fontSize = 13.sp,
                    )
                }
                IconButton(onClick = { deleteCandidate = s }) { Icon(Icons.Default.Delete, "Trinti", tint = HotPink) }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) { Text("🔄 Naujas sezonas (nunulinti)") }
                TextButton(onClick = { vm.signOut() }, modifier = Modifier.fillMaxWidth()) { Text("Atsijungti", color = Muted) }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    editing?.let { target ->
        SessionEditorDialog(
            kids = state.kids,
            original = (target as? EditTarget.Existing)?.session,
            onSave = { uid, start, secs, note, seat ->
                vm.saveSession((target as? EditTarget.Existing)?.session, uid, start, secs, note, seat)
                editing = null
            },
            onDismiss = { editing = null },
        )
    }

    deleteCandidate?.let { s ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Ištrinti įrašą? 🗑️") },
            text = { Text("${state.member(s.uid)?.name ?: "Buvęs narys"} · ${formatSessionStart(s.startedAtMillis)} · ${formatHm(kotlin.math.abs(s.seconds))}. Laikas bus atimtas iš sumos.") },
            confirmButton = { TextButton(onClick = { vm.deleteSession(s); deleteCandidate = null }) { Text("Ištrinti", color = HotPink) } },
            dismissButton = { TextButton(onClick = { deleteCandidate = null }) { Text("Ne") } },
        )
    }

    kickCandidate?.let { m ->
        AlertDialog(
            onDismissRequest = { kickCandidate = null },
            title = { Text("Išmesti ${m.name}? 🚪") },
            text = {
                Text(
                    "${m.name} dings iš eilės ir statistikos, istorija liks. " +
                        "Kad negalėtų grįžti su senu kodu – po to paspausk „Naujas kodas“."
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.removeMember(m.uid); kickCandidate = null }) { Text("Išmesti", color = HotPink) }
            },
            dismissButton = { TextButton(onClick = { kickCandidate = null }) { Text("Ne") } },
        )
    }

    if (confirmNewCode) {
        AlertDialog(
            onDismissRequest = { confirmNewCode = false },
            title = { Text("Naujas kodas?") },
            text = { Text("Senas kodas nebegalios. Jau prisijungę nariai liks šeimoje.") },
            confirmButton = { TextButton(onClick = { confirmNewCode = false; vm.newInviteCode() }) { Text("Generuoti") } },
            dismissButton = { TextButton(onClick = { confirmNewCode = false }) { Text("Ne") } },
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Tikrai?") },
            text = { Text("Visų vaikų suminis laikas – ir viduryje, ir priekyje – bus nunulintas. Istorija liks.") },
            confirmButton = { TextButton(onClick = { confirmReset = false; vm.resetTotals() }) { Text("Nunulinti", color = HotPink) } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Ne") } },
        )
    }
}

/** Ką redaguojam: naują įrašą ar esamą. */
private sealed interface EditTarget {
    data object New : EditTarget
    data class Existing(val session: SeatSession) : EditTarget
}
