package lt.vidurys.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import lt.vidurys.app.ui.theme.Card
import lt.vidurys.app.ui.theme.HotPink
import lt.vidurys.app.ui.theme.HypeGradient
import lt.vidurys.app.ui.theme.Lime
import lt.vidurys.app.ui.theme.Muted
import lt.vidurys.app.ui.theme.Night

@Composable
fun BigButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().height(64.dp),
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Night),
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}

@Composable
fun Logo() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("🚗💺", fontSize = 64.sp)
        Box(Modifier.clip(RoundedCornerShape(12.dp)).background(HypeGradient).padding(horizontal = 16.dp, vertical = 4.dp)) {
            Text("VIDURYS", style = MaterialTheme.typography.displayLarge, color = Night)
        }
        Text("kas šiandien sėdi per vidurį? 💀", color = Muted)
    }
}

/** Prisijungimo ir registracijos ekranai neturi Scaffold, todėl klaidas rodom per šį apvalkalą. */
@Composable
fun WithMessages(message: String?, onShown: () -> Unit, content: @Composable () -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); onShown() }
    }
    Scaffold(containerColor = Night, snackbarHost = { SnackbarHost(snackbar) }) { pad ->
        Box(Modifier.padding(pad)) { content() }
    }
}

private val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

@Composable
fun LoginScreen(
    busy: Boolean,
    onLogin: (String, String) -> Unit,
    onRegister: (String, String) -> Unit,
    onResetPassword: (String) -> Unit,
) {
    var showReset by remember { mutableStateOf(false) }
    var registering by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var pass2 by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }

    val emailError = when {
        !submitted -> null
        email.isBlank() -> "Įvesk el. paštą"
        !EMAIL_REGEX.matches(email.trim()) -> "Kažkas ne taip su el. paštu 🤔"
        else -> null
    }
    val passError = when {
        !submitted -> null
        pass.length < 6 -> "Slaptažodis – bent 6 simboliai"
        else -> null
    }
    val pass2Error = when {
        !submitted || !registering -> null
        pass2 != pass -> "Slaptažodžiai nesutampa"
        else -> null
    }

    fun submit() {
        submitted = true
        val ok = email.isNotBlank() && EMAIL_REGEX.matches(email.trim()) && pass.length >= 6 &&
            (!registering || pass2 == pass)
        if (!ok) return
        if (registering) onRegister(email.trim(), pass) else onLogin(email.trim(), pass)
    }

    Column(
        Modifier.fillMaxSize().background(Night).verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Logo()
        Spacer(Modifier.height(8.dp))
        Text(
            if (registering) "Nauja paskyra ✨" else "Prisijunk 👋",
            style = MaterialTheme.typography.headlineMedium,
        )
        OutlinedTextField(
            email, { email = it }, label = { Text("El. paštas") }, singleLine = true,
            isError = emailError != null, supportingText = emailError?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            pass, { pass = it }, label = { Text("Slaptažodis (min 6)") }, singleLine = true,
            isError = passError != null, supportingText = passError?.let { { Text(it) } },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth(),
        )
        if (registering) {
            OutlinedTextField(
                pass2, { pass2 = it }, label = { Text("Pakartok slaptažodį") }, singleLine = true,
                isError = pass2Error != null, supportingText = pass2Error?.let { { Text(it) } },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth(),
            )
        }
        BigButton(
            when {
                busy -> "SEKUNDĖLĘ… ⏳"
                registering -> "SUSIKURTI PASKYRĄ 🚀"
                else -> "LET'S GO 🚀"
            },
            enabled = !busy,
        ) { submit() }
        if (!registering) {
            TextButton(onClick = { showReset = true }, enabled = !busy) {
                Text("Pamiršau slaptažodį 🤦", color = Muted)
            }
        }
        TextButton(
            onClick = { registering = !registering; submitted = false; pass2 = "" },
            enabled = !busy,
        ) {
            Text(
                if (registering) "Jau turiu paskyrą – prisijungti" else "Neturiu paskyros – registruotis",
                color = HotPink,
            )
        }
    }

    if (showReset) {
        ResetPasswordDialog(
            initialEmail = email,
            onSend = { showReset = false; onResetPassword(it) },
            onDismiss = { showReset = false },
        )
    }
}

@Composable
fun ResetPasswordDialog(initialEmail: String, onSend: (String) -> Unit, onDismiss: () -> Unit) {
    var email by remember { mutableStateOf(initialEmail) }
    var submitted by remember { mutableStateOf(false) }
    val error = when {
        !submitted -> null
        !EMAIL_REGEX.matches(email.trim()) -> "Įvesk teisingą el. paštą"
        else -> null
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pamiršai slaptažodį? 🔑") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Atsiųsim laišką su nuoroda naujam slaptažodžiui.", color = Muted)
                OutlinedTextField(
                    email, { email = it }, label = { Text("El. paštas") }, singleLine = true,
                    isError = error != null, supportingText = error?.let { { Text(it) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                submitted = true
                if (EMAIL_REGEX.matches(email.trim())) onSend(email.trim())
            }) { Text("Siųsti 📧") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Atšaukti") } },
    )
}

@Composable
fun ChangePasswordDialog(onChange: (current: String, new: String) -> Unit, onDismiss: () -> Unit) {
    var current by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var new2 by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }
    val currentError = if (submitted && current.isEmpty()) "Įvesk dabartinį slaptažodį" else null
    val newError = when {
        !submitted -> null
        new.length < 6 -> "Bent 6 simboliai"
        new == current -> "Naujas turi skirtis nuo dabartinio"
        else -> null
    }
    val new2Error = if (submitted && new2 != new) "Slaptažodžiai nesutampa" else null

    @Composable
    fun field(value: String, onValue: (String) -> Unit, label: String, error: String?) = OutlinedTextField(
        value, onValue, label = { Text(label) }, singleLine = true,
        isError = error != null, supportingText = error?.let { { Text(it) } },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Keisti slaptažodį 🔐") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                field(current, { current = it }, "Dabartinis slaptažodis", currentError)
                field(new, { new = it }, "Naujas slaptažodis (min 6)", newError)
                field(new2, { new2 = it }, "Pakartok naują", new2Error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                submitted = true
                if (current.isNotEmpty() && new.length >= 6 && new != current && new2 == new) onChange(current, new)
            }) { Text("Keisti") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Atšaukti") } },
    )
}

private val emojis = listOf("😎", "🦖", "🐸", "👽", "🤡", "🦄", "🐼", "🔥", "🎮", "⚽", "🎧", "🍕")

@Composable
fun OnboardingScreen(
    busy: Boolean,
    onJoin: (code: String, name: String, emoji: String) -> Unit,
    onCreate: (family: String, adminName: String) -> Unit,
    onLogout: () -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().background(Night).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Logo()
        TabRow(selectedTabIndex = tab, containerColor = Card) {
            Tab(tab == 0, { tab = 0 }, text = { Text("Aš vaikas 🧒") })
            Tab(tab == 1, { tab = 1 }, text = { Text("Aš admin 🛡️") })
        }
        if (tab == 0) JoinForm(busy, onJoin) else CreateForm(busy, onCreate)
        TextButton(onClick = onLogout) { Text("Atsijungti", color = Muted) }
    }
}

@Composable
private fun JoinForm(busy: Boolean, onJoin: (String, String, String) -> Unit) {
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf(emojis.first()) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            code, { code = it.uppercase().take(6) }, label = { Text("Kodas iš tėvų") }, singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters), modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(name, { name = it }, label = { Text("Tavo vardas / nick") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text("Pasirink savo vibe:", color = Muted)
        emojis.chunked(6).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { e ->
                    Box(
                        Modifier.size(48.dp).clip(CircleShape)
                            .background(if (e == emoji) HotPink else Card)
                            .clickable { emoji = e },
                        contentAlignment = Alignment.Center,
                    ) { Text(e, fontSize = 24.sp) }
                }
            }
        }
        BigButton("PRISIJUNGTI PRIE SQUAD'O 🤝", enabled = !busy && code.length == 6 && name.isNotBlank()) {
            onJoin(code, name, emoji)
        }
    }
}

@Composable
private fun CreateForm(busy: Boolean, onCreate: (String, String) -> Unit) {
    var family by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(family, { family = it }, label = { Text("Šeimos / mašinos pavadinimas") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(name, { name = it }, label = { Text("Tavo vardas (pvz. Tėtis)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text(
            "Sukūrus gausi 6 simbolių kodą – duok jį vaikams.",
            color = Muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )
        BigButton("SUKURTI ŠEIMĄ", enabled = !busy && family.isNotBlank() && name.isNotBlank()) { onCreate(family, name) }
    }
}
