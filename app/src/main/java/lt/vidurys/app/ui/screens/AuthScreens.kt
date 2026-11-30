package lt.vidurys.app.ui.screens

import androidx.compose.foundation.background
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

@Composable
fun LoginScreen(busy: Boolean, onLogin: (String, String) -> Unit, onRegister: (String, String) -> Unit) {
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().background(Night).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Logo()
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            email, { email = it }, label = { Text("El. paštas") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            pass, { pass = it }, label = { Text("Slaptažodis (min 6)") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth(),
        )
        BigButton("LET'S GO 🚀", enabled = !busy && email.isNotBlank() && pass.length >= 6) { onLogin(email, pass) }
        TextButton(onClick = { onRegister(email, pass) }, enabled = !busy && email.isNotBlank() && pass.length >= 6) {
            Text("Neturiu paskyros – registruotis", color = HotPink)
        }
    }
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
