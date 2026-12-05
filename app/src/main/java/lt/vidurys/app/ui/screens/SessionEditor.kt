package lt.vidurys.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import lt.vidurys.app.data.Member
import lt.vidurys.app.data.Seat
import lt.vidurys.app.data.SeatSession
import lt.vidurys.app.ui.theme.HotPink
import lt.vidurys.app.ui.theme.Muted
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm")
private val DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd")
private const val MAX_SECONDS = 24 * 3600L

/**
 * Admin: naujo įrašo kūrimas (original == null) arba esamo taisymas.
 * onSave(uid, pradžia millis, trukmė sekundėmis, pastaba, sėdynė)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionEditorDialog(
    kids: List<Member>,
    original: SeatSession?,
    onSave: (uid: String, startedAtMillis: Long, seconds: Long, note: String?, seat: Seat) -> Unit,
    onDismiss: () -> Unit,
) {
    val zone = ZoneId.systemDefault()
    val initialStart = original?.let { Instant.ofEpochMilli(it.startedAtMillis).atZone(zone).toLocalDateTime() }
        ?: LocalDateTime.now(zone).minusHours(1).withSecond(0).withNano(0)

    var uid by remember { mutableStateOf(original?.uid ?: kids.firstOrNull()?.uid) }
    var seat by remember { mutableStateOf(original?.seat ?: Seat.MIDDLE) }
    var date by remember { mutableStateOf(initialStart.toLocalDate()) }
    var time by remember { mutableStateOf(initialStart.toLocalTime().format(TIME_FMT)) }
    var hours by remember { mutableStateOf(original?.let { (it.seconds / 3600).toString() } ?: "1") }
    var minutes by remember { mutableStateOf(original?.let { ((it.seconds % 3600) / 60).toString() } ?: "0") }
    var note by remember { mutableStateOf(original?.note.orEmpty()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }

    val parsedTime = runCatching { LocalTime.parse(time.trim(), TIME_FMT) }.getOrNull()
    val seconds = (hours.toLongOrNull() ?: -1) * 3600 + (minutes.toLongOrNull() ?: -1) * 60
    val durationValid = (hours.toLongOrNull() ?: -1) >= 0 && (minutes.toLongOrNull() ?: -1) in 0..59 &&
        seconds in 60..MAX_SECONDS
    val startMillis = parsedTime?.let { LocalDateTime.of(date, it).atZone(zone).toInstant().toEpochMilli() }
    val endInFuture = startMillis != null && durationValid &&
        startMillis + seconds * 1000 > System.currentTimeMillis() + 60_000

    val kidError = if (submitted && uid == null) "Pasirink vaiką" else null
    val timeError = if (submitted && parsedTime == null) "Formatas HH:mm, pvz. 14:30" else null
    val durationError = when {
        !submitted -> null
        !durationValid -> "Nuo 1 min iki 24 h"
        endInFuture -> "Pabaiga negali būti ateityje"
        else -> null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (original == null) "Naujas įrašas ➕" else "Taisyti įrašą ✏️") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(seat == Seat.MIDDLE, { seat = Seat.MIDDLE }, label = { Text("🥪 Vidurys") })
                    FilterChip(seat == Seat.FRONT, { seat = Seat.FRONT }, label = { Text("👑 Priekis") })
                }
                Text(if (seat == Seat.FRONT) "Kas sėdėjo priekyje?" else "Kas sėdėjo viduryje?", color = Muted)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    kids.forEach { k ->
                        FilterChip(uid == k.uid, { uid = k.uid }, label = { Text("${k.emoji} ${k.name}") })
                    }
                }
                kidError?.let { Text(it, color = HotPink) }

                OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("📅 ${date.format(DATE_FMT)}")
                }
                OutlinedTextField(
                    time, { time = it }, label = { Text("Pradžia (HH:mm)") }, singleLine = true,
                    isError = timeError != null, supportingText = timeError?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        hours, { hours = it.filter(Char::isDigit).take(2) }, label = { Text("Val.") }, singleLine = true,
                        isError = durationError != null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        minutes, { minutes = it.filter(Char::isDigit).take(2) }, label = { Text("Min.") }, singleLine = true,
                        isError = durationError != null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                durationError?.let { Text(it, color = HotPink) }
                OutlinedTextField(
                    note, { note = it.take(80) }, label = { Text("Pastaba (nebūtina)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                submitted = true
                val u = uid
                if (u != null && startMillis != null && durationValid && !endInFuture) {
                    onSave(u, startMillis, seconds, note.trim().ifBlank { null }, seat)
                }
            }) { Text("Išsaugoti") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Atšaukti") } },
    )

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("Gerai") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Atšaukti") } },
        ) { DatePicker(pickerState) }
    }
}

/** Įrašo laikas sąrašui, pvz. „12-01 14:30“. */
fun formatSessionStart(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))

