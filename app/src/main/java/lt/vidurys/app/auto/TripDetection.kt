package lt.vidurys.app.auto

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionRequest
import com.google.android.gms.location.ActivityTransitionResult
import com.google.android.gms.location.DetectedActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import lt.vidurys.app.MainActivity
import lt.vidurys.app.R
import lt.vidurys.app.data.Source
import lt.vidurys.app.data.ViduryRepository
import lt.vidurys.core.TripNotificationDays

/**
 * Automatinis fiksavimas BE Life360 – naudojam Google Activity Recognition Transition API,
 * kuris telefone (mažai eikvodamas bateriją) praneša "įlipo į transportą" / "išlipo".
 *
 *  - IN_VEHICLE ENTER  → (tik Pn–Št–Sk) notifikacija vaikui, kurio eilė: "Važiuojam! Tu viduryje? [AŠ VIDURYJE]"
 *                        (vienas paspaudimas – nes telefonas nežino, KURIS vaikas sėdi per vidurį)
 *  - IN_VEHICLE EXIT   → jei šiuo metu sėdžiu AŠ – notifikacija „Išlipai? [SUSTABDYTI]“ (automatiškai nestabdom).
 *
 * Ir pradžia, ir pabaiga – vienu paspaudimu notifikacijoje (arba NFC lipduku). Jei kažkas jau sėdi – pradžios nesiūlom.
 */
object TripDetection {
    const val CHANNEL = "trips"
    private const val REQ = 4242

    fun hasPermission(ctx: Context) =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun enable(ctx: Context) {
        if (!hasPermission(ctx)) return
        ensureChannel(ctx)
        val transitions = listOf(ActivityTransition.ACTIVITY_TRANSITION_ENTER, ActivityTransition.ACTIVITY_TRANSITION_EXIT).map {
            ActivityTransition.Builder()
                .setActivityType(DetectedActivity.IN_VEHICLE)
                .setActivityTransition(it)
                .build()
        }
        ActivityRecognition.getClient(ctx)
            .requestActivityTransitionUpdates(ActivityTransitionRequest(transitions), pendingIntent(ctx))
    }

    /** Nebestebėti važiavimo ir nuimti likusias notifikacijas. */
    fun disable(ctx: Context) {
        runCatching { ActivityRecognition.getClient(ctx).removeActivityTransitionUpdates(pendingIntent(ctx)) }
        NotificationManagerCompat.from(ctx).apply {
            cancel(AutoNotifications.ID_START)
            cancel(AutoNotifications.ID_STOP)
        }
    }

    private fun pendingIntent(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx, REQ, Intent(ctx, TripTransitionReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE, // MUTABLE – sistema prideda rezultatą
    )

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Kelionės", NotificationManager.IMPORTANCE_HIGH))
    }
}

/** Gauna IN_VEHICLE ENTER/EXIT įvykius. */
class TripTransitionReceiver : BroadcastReceiver() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(ctx: Context, intent: Intent) {
        val result = ActivityTransitionResult.extractResult(intent) ?: return
        val uid = ViduryRepository.currentUid ?: return
        val pending = goAsync()
        scope.launch {
            try {
                val fid = ViduryRepository.myFamilyId() ?: return@launch
                val (enabled, sitter) = runCatching { ViduryRepository.tripState(fid) }.getOrNull() ?: return@launch
                // Šeimos nustatymas išjungtas – jokių notifikacijų (ir nebestebim)
                if (!enabled) { TripDetection.disable(ctx); return@launch }
                for (e in result.transitionEvents) {
                    if (e.activityType != DetectedActivity.IN_VEHICLE) continue
                    if (e.transitionType == ActivityTransition.ACTIVITY_TRANSITION_ENTER) {
                        // Siūlom pradėti tik savaitgalio kelionėse (Pn–Sk) ir tik jei dar niekas nesėdi
                        if (TripNotificationDays.shouldNotify() && sitter == null) AutoNotifications.askToStart(ctx)
                    } else if (sitter == uid) {
                        // Išlipus nestabdom automatiškai – klausiam sėdinčiojo
                        AutoNotifications.askToStop(ctx)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}

/** Notifikacijų mygtukai „AŠ VIDURYJE“ ir „SUSTABDYTI“. */
class NotificationActionReceiver : BroadcastReceiver() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(ctx: Context, intent: Intent) {
        val uid = ViduryRepository.currentUid ?: return
        val action = intent.action
        val pending = goAsync()
        scope.launch {
            try {
                val fid = ViduryRepository.myFamilyId() ?: return@launch
                val nm = NotificationManagerCompat.from(ctx)
                when (action) {
                    AutoNotifications.ACTION_START -> {
                        nm.cancel(AutoNotifications.ID_START)
                        runCatching { ViduryRepository.startSitting(fid, uid, Source.AUTO) }
                            .onFailure { AutoNotifications.info(ctx, "Nepavyko 😬", it.message ?: "Gal kažkas jau sėdi viduryje?") }
                    }
                    AutoNotifications.ACTION_STOP -> {
                        nm.cancel(AutoNotifications.ID_STOP)
                        // Stabdom tik savo sėdėjimą (gal jau sustabdė app'e ar admin)
                        if (ViduryRepository.activeSitter(fid) == uid) {
                            val secs = runCatching { ViduryRepository.stopSitting(fid) }.getOrNull()
                            if (secs != null) AutoNotifications.stopped(ctx, secs)
                        }
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}

object AutoNotifications {
    const val ID_START = 1
    const val ID_STOP = 2
    private const val ID_INFO = 3
    const val ACTION_START = "lt.vidurys.app.action.START_SITTING"
    const val ACTION_STOP = "lt.vidurys.app.action.STOP_SITTING"

    private fun actionIntent(ctx: Context, action: String, requestCode: Int) = PendingIntent.getBroadcast(
        ctx, requestCode, Intent(ctx, NotificationActionReceiver::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE,
    )

    /** Atidaro app'ą paspaudus ant pačios notifikacijos. */
    private fun openApp(ctx: Context) = PendingIntent.getActivity(
        ctx, 10, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE,
    )

    @SuppressLint("MissingPermission")
    private fun show(ctx: Context, id: Int, n: NotificationCompat.Builder) {
        runCatching { NotificationManagerCompat.from(ctx).notify(id, n.setSmallIcon(R.drawable.ic_notification).build()) }
    }

    fun askToStart(ctx: Context) = show(
        ctx, ID_START,
        NotificationCompat.Builder(ctx, TripDetection.CHANNEL)
            .setContentTitle("Važiuojam! 🚗")
            .setContentText("Sėdi per vidurį? Spausk, kad laikas skaičiuotųsi ⏱️")
            .setContentIntent(openApp(ctx))
            .addAction(0, "AŠ VIDURYJE 🫠", actionIntent(ctx, ACTION_START, 1))
            .setAutoCancel(true),
    )

    fun askToStop(ctx: Context) = show(
        ctx, ID_STOP,
        NotificationCompat.Builder(ctx, TripDetection.CHANNEL)
            .setContentTitle("Išlipai? 🚪")
            .setContentText("Tavo laikas viduryje vis dar skaičiuojasi. Sustabdyti?")
            .setContentIntent(openApp(ctx))
            .addAction(0, "SUSTABDYTI ⏹️", actionIntent(ctx, ACTION_STOP, 2))
            .setAutoCancel(true),
    )

    fun stopped(ctx: Context, seconds: Long) = info(
        ctx,
        "Laisvas 🕊️",
        if (seconds > 0) "Įskaityta ${seconds / 60} min. Respect 🫡" else "Per trumpai, neįskaityta",
    )

    fun info(ctx: Context, title: String, text: String) = show(
        ctx, ID_INFO,
        NotificationCompat.Builder(ctx, TripDetection.CHANNEL)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openApp(ctx))
            .setAutoCancel(true),
    )
}
