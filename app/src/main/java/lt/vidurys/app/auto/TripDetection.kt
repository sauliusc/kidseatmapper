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
 *  - IN_VEHICLE EXIT   → jei šiuo metu sėdžiu AŠ – sėdėjimas sustabdomas automatiškai.
 *
 * Stop'as yra pilnai automatinis, start'as – pusiau (1 tap iš notifikacijos arba NFC lipdukas).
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
                for (e in result.transitionEvents) {
                    if (e.activityType != DetectedActivity.IN_VEHICLE) continue
                    if (e.transitionType == ActivityTransition.ACTIVITY_TRANSITION_ENTER) {
                        // Siūlom pradėti tik savaitgalio kelionėse (Pn–Sk); kitomis dienomis – tyliai
                        if (TripNotificationDays.shouldNotify()) AutoNotifications.askToStart(ctx)
                    } else {
                        // Automatinis sustabdymas – visas dienas (jei sėdėjimas pradėtas ranka)
                        // Sustabdom tik jei sėdžiu AŠ (kiti vaikai irgi išlipa, bet stop'as idempotentiškas)
                        if (ViduryRepository.activeSitter(fid) == uid) {
                            val secs = ViduryRepository.stopSitting(fid)
                            AutoNotifications.stopped(ctx, secs)
                        }
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}

/** Notifikacijos mygtukas "AŠ VIDURYJE". */
class NotificationActionReceiver : BroadcastReceiver() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(ctx: Context, intent: Intent) {
        val uid = ViduryRepository.currentUid ?: return
        val pending = goAsync()
        scope.launch {
            try {
                val fid = ViduryRepository.myFamilyId() ?: return@launch
                runCatching { ViduryRepository.startSitting(fid, uid, Source.AUTO) }
                NotificationManagerCompat.from(ctx).cancel(AutoNotifications.ID_START)
            } finally {
                pending.finish()
            }
        }
    }
}

object AutoNotifications {
    const val ID_START = 1
    private const val ID_STOP = 2

    @SuppressLint("MissingPermission")
    fun askToStart(ctx: Context) {
        val action = PendingIntent.getBroadcast(
            ctx, 1, Intent(ctx, NotificationActionReceiver::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(ctx, TripDetection.CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Važiuojam! 🚗")
            .setContentText("Sėdi per vidurį? Spausk, kad laikas skaičiuotųsi ⏱️")
            .addAction(0, "AŠ VIDURYJE 🫠", action)
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(ID_START, n) }
    }

    @SuppressLint("MissingPermission")
    fun stopped(ctx: Context, seconds: Long) {
        val n = NotificationCompat.Builder(ctx, TripDetection.CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Išlipai – laisvas 🕊️")
            .setContentText(if (seconds > 0) "Įskaityta ${seconds / 60} min. Respect 🫡" else "Per trumpai, neįskaityta")
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(ID_STOP, n) }
    }
}
