package lt.vidurys.app.ui

import androidx.lifecycle.ViewModel
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import lt.vidurys.app.data.Family
import lt.vidurys.app.data.Member
import lt.vidurys.app.data.Role
import lt.vidurys.app.data.Seat
import lt.vidurys.app.data.SeatSession
import lt.vidurys.app.data.Source
import lt.vidurys.app.data.ViduryRepository
import lt.vidurys.core.MiddleSeatQueue
import lt.vidurys.core.QueueEntry
import lt.vidurys.core.QueueMode

sealed interface Screen {
    data object Loading : Screen
    data object Login : Screen
    data object Onboarding : Screen
    data object Home : Screen
}

data class UiState(
    val screen: Screen = Screen.Loading,
    val familyId: String? = null,
    val family: Family? = null,
    val members: List<Member> = emptyList(),
    val sessions: List<SeatSession> = emptyList(),
    val nowMillis: Long = System.currentTimeMillis(),
    val toast: String? = null,
    val busy: Boolean = false,
) {
    val me: Member? get() = members.firstOrNull { it.uid == ViduryRepository.currentUid }
    val isAdmin: Boolean get() = family?.adminUids?.contains(ViduryRepository.currentUid) == true
    val kids: List<Member> get() = members.filter { it.role == Role.KID }
    fun member(uid: String?) = members.firstOrNull { it.uid == uid }
    fun kidIndex(m: Member?) = kids.indexOfFirst { it.uid == m?.uid }.coerceAtLeast(0)

    /** Eilė su "gyvu" einamo sėdėjimo laiku (kiekvienai sėdynei atskira statistika). */
    fun queue(seat: Seat): List<QueueEntry> {
        val fam = family ?: return emptyList()
        val active = fam.active(seat)
        val stats = MiddleSeatQueue.withActiveSession(
            kids.map { it.toStats(seat) }, active?.uid, active?.startedAtMillis, nowMillis
        )
        return MiddleSeatQueue.ranking(stats, fam.order, fam.mode, fam.toleranceMin * 60L)
    }

    /** Kieno eilė KITĄ kartą (jei kažkas dabar sėdi – jis neskaičiuojamas kaip "kitas"). */
    fun nextUp(seat: Seat): Member? =
        queue(seat).firstOrNull { it.kid.id != family?.active(seat)?.uid }?.let { member(it.kid.id) }

    val queue: List<QueueEntry> get() = queue(Seat.MIDDLE)
    val nextUp: Member? get() = nextUp(Seat.MIDDLE)

    fun sessions(seat: Seat) = sessions.filter { it.seat == seat }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel : ViewModel() {

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()
    private var observeJob: Job? = null

    init {
        refreshSession()
        // Tik-tak laikmatis UI
        viewModelScope.launch {
            while (true) {
                _state.update { it.copy(nowMillis = System.currentTimeMillis()) }
                delay(1000)
            }
        }
    }

    fun refreshSession() = viewModelScope.launch {
        if (ViduryRepository.currentUid == null) {
            _state.update { it.copy(screen = Screen.Login) }
            return@launch
        }
        val fid = runCatching { ViduryRepository.myFamilyId() }.getOrNull()
        if (fid == null) _state.update { it.copy(screen = Screen.Onboarding) } else observe(fid)
    }

    private fun observe(familyId: String) {
        _state.update { it.copy(familyId = familyId, screen = Screen.Home) }
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            combine(
                ViduryRepository.observeFamily(familyId),
                ViduryRepository.observeMembers(familyId),
                ViduryRepository.observeSessions(familyId),
            ) { f, m, s -> Triple(f, m, s) }
                // PERMISSION_DENIED ir pan. – greičiausiai mane išmetė iš šeimos
                .catch { checkMembership(familyId) }
                .collect { (f, m, s) ->
                    val uid = ViduryRepository.currentUid
                    if (f == null || (m.isNotEmpty() && m.none { it.uid == uid })) {
                        checkMembership(familyId)
                        return@collect
                    }
                    _state.update { it.copy(family = f, members = m, sessions = s) }
                }
        }
    }

    /** Jei serveris patvirtina, kad nebesu narys – grąžinam į onboarding'ą. */
    private suspend fun checkMembership(familyId: String) {
        if (ViduryRepository.membershipOnServer(familyId) != false) return
        runCatching { ViduryRepository.forgetFamily() }
        _state.value = UiState(screen = Screen.Onboarding, toast = "Tave išmetė iš šeimos 😢 Paprašyk naujo kodo.")
        observeJob?.cancel()
    }

    // --------------------------------------------------------------- veiksmai

    private fun act(block: suspend () -> String?) = viewModelScope.launch {
        _state.update { it.copy(busy = true) }
        val msg = runCatching { block() }.getOrElse { humanError(it) }
        _state.update { it.copy(busy = false, toast = msg) }
    }

    /** Firebase klaidos – žmonių (ir paauglių) kalba. */
    private fun humanError(e: Throwable): String = when (e) {
        is FirebaseAuthException -> when (e.errorCode) {
            "ERROR_INVALID_EMAIL" -> "Kažkas ne taip su el. paštu 🤔"
            "ERROR_WEAK_PASSWORD" -> "Per silpnas slaptažodis – bent 6 simboliai 💪"
            "ERROR_EMAIL_ALREADY_IN_USE" -> "Tokia paskyra jau yra – prisijunk 👋"
            "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND" ->
                "Neteisingas el. paštas arba slaptažodis 🙅"
            "ERROR_USER_DISABLED" -> "Paskyra užblokuota 🚫"
            "ERROR_OPERATION_NOT_ALLOWED" -> "Registracija el. paštu neįjungta Firebase (žr. docs/FIREBASE_SETUP.md)"
            else -> e.message ?: "Prisijungti nepavyko 💥"
        }
        is FirebaseNetworkException -> "Nėra interneto 📵"
        is FirebaseTooManyRequestsException -> "Per daug bandymų – palauk kelias minutes ⏳"
        else -> e.message ?: "Kažkas sulūžo 💥"
    }

    fun consumeToast() = _state.update { it.copy(toast = null) }

    fun signIn(email: String, pass: String) = act { ViduryRepository.signIn(email, pass); refreshSession(); null }
    fun signUp(email: String, pass: String) = act { ViduryRepository.signUp(email, pass); refreshSession(); null }
    fun changePassword(current: String, new: String) = act {
        ViduryRepository.changePassword(current, new)
        "Slaptažodis pakeistas 🔐"
    }
    fun sendPasswordReset(email: String) = act {
        ViduryRepository.sendPasswordReset(email)
        "Jei tokia paskyra yra – laiškas išsiųstas į ${email.trim()} 📧 Patikrink ir Spam."
    }
    fun signOut() {
        observeJob?.cancel()
        ViduryRepository.signOut()
        _state.value = UiState(screen = Screen.Login)
    }

    fun createFamily(familyName: String, adminName: String) = act {
        observe(ViduryRepository.createFamily(familyName, adminName)); "Šeima sukurta 🎉"
    }

    fun joinFamily(code: String, name: String, emoji: String) = act {
        observe(ViduryRepository.joinFamily(code, name, emoji)); "Welcome to the squad 🤝"
    }

    /** Pradėti sėdėjimą (vaikas – save, admin – bet kurį vaiką). */
    fun start(uid: String, source: Source = Source.MANUAL, seat: Seat = Seat.MIDDLE) = act {
        ViduryRepository.startSitting(requireNotNull(_state.value.familyId), uid, source, seat)
        null
    }

    fun stop(seat: Seat = Seat.MIDDLE) = act {
        val secs = ViduryRepository.stopSitting(requireNotNull(_state.value.familyId), seat)
        when {
            secs == 0L -> Slang.tooShort
            seat == Seat.FRONT -> Slang.savedFront(secs / 60)
            else -> Slang.saved(secs / 60)
        }
    }

    fun cancel(seat: Seat = Seat.MIDDLE) = act {
        ViduryRepository.cancelSitting(requireNotNull(_state.value.familyId), seat); "Atšaukta 🫥"
    }

    /** NFC / deep link: jei niekas nesėdi – pradeda mane, jei sėdžiu aš – sustabdo. */
    fun toggleFromTag(source: Source) {
        val s = _state.value
        val fam = s.family ?: return
        val me = ViduryRepository.currentUid ?: return
        when (val sitter = fam.active?.uid) {
            null -> start(me, source)
            me -> stop()
            else -> _state.update { it.copy(toast = "${s.member(sitter)?.name} jau sėdi viduryje 👀") }
        }
    }

    // --------------------------------------------------------------- admin

    private val fid get() = requireNotNull(_state.value.familyId)

    fun setMode(mode: QueueMode) = act { ViduryRepository.setMode(fid, mode); null }
    fun setTripNotifications(enabled: Boolean) = act {
        ViduryRepository.setTripNotifications(fid, enabled)
        if (enabled) "Važiavimo notifikacijos įjungtos 🔔" else "Notifikacijos išjungtos – ramybė 🔕"
    }
    fun setTolerance(min: Int) = act { ViduryRepository.setTolerance(fid, min); null }
    fun moveInOrder(uid: String, delta: Int) = act {
        val s = _state.value
        val current = (s.family!!.order.filter { o -> s.kids.any { it.uid == o } } +
            s.kids.map { it.uid }.filter { it !in s.family.order }).toMutableList()
        val i = current.indexOf(uid)
        val j = (i + delta).coerceIn(0, current.lastIndex)
        if (i != j) { current.removeAt(i); current.add(j, uid) }
        ViduryRepository.setOrder(fid, current); null
    }
    fun adjust(uid: String, minutes: Int, note: String) = act {
        ViduryRepository.addManualSession(fid, uid, minutes * 60L, note); "Pakoreguota ✅"
    }
    fun saveSession(original: SeatSession?, uid: String, startedAtMillis: Long, seconds: Long, note: String?, seat: Seat) = act {
        ViduryRepository.saveSession(fid, original, uid, startedAtMillis, seconds, note, seat)
        if (original == null) "Įrašas pridėtas ✅" else "Įrašas pataisytas ✏️"
    }
    fun deleteSession(session: SeatSession) = act { ViduryRepository.deleteSession(fid, session); "Ištrinta 🗑️" }
    fun removeMember(uid: String) = act {
        val name = _state.value.member(uid)?.name ?: "Narys"
        ViduryRepository.removeMember(fid, uid)
        "$name išmestas iš šeimos 👋"
    }
    fun newInviteCode() = act { "Naujas kodas: ${ViduryRepository.regenerateInviteCode(fid)} 🔑" }
    fun resetTotals() = act { ViduryRepository.resetTotals(fid, _state.value.kids.map { it.uid }); "Naujas sezonas 🔄" }
}
