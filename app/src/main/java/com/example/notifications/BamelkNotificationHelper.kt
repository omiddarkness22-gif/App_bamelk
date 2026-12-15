package com.example.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.MainActivity
import com.example.R
import com.example.data.AppNotification
import com.example.data.SessionPreferences
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit

object BamelkNotificationHelper {
    const val CHANNEL_ID = "bamelk_alerts"
    private const val CHANNEL_NAME = "اعلان‌های باملک"
    private const val CHANNEL_DESC = "اعلان فایل‌ها، پیام‌های تیمی و قرارهای بازدید"
    private const val WORK_NAME = "bamelk_notification_sync"
    private val notifyMutex = Mutex()

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = CHANNEL_DESC
            enableVibration(true)
            enableLights(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun openNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val started = runCatching { context.startActivity(intent) }.isSuccess
        if (!started) {
            openAppDetailsSettings(context)
        }
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val batteryListIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val started = runCatching { context.startActivity(batteryListIntent) }.isSuccess
        if (!started) {
            openAppDetailsSettings(context)
        }
    }

    fun openAppDetailsSettings(context: Context) {
        val packageUri = Uri.fromParts("package", context.packageName, null)
        val appDetailsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(appDetailsIntent) }
    }

    @SuppressLint("MissingPermission")
    suspend fun notifyUnreadIfNew(
        context: Context,
        preferences: SessionPreferences,
        notifications: List<AppNotification>
    ) {
        val appCtx = context.applicationContext
        val unread = notifications.filter { !it.read && it.id.isNotBlank() && it.text.isNotBlank() }
        if (unread.isEmpty()) return

        notifyMutex.withLock {
            val shownIds = preferences.getShownNotificationIds()
            val fresh = unread
                .filter { it.id !in shownIds }
                .sortedBy { it.createdAt }
            if (fresh.isEmpty()) return

            if (!hasNotificationPermission(appCtx)) {
                return
            }

            ensureChannel(appCtx)
            val manager = NotificationManagerCompat.from(appCtx)
            val launchIntent = Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val contentIntent = PendingIntent.getActivity(
                appCtx,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val toShow = fresh.takeLast(4)
            toShow.forEach { item ->
                val notifId = item.id.hashCode().let { if (it == 0) 1 else it }
                val notification = NotificationCompat.Builder(appCtx, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_bamelk)
                    .setContentTitle(appCtx.getString(R.string.app_name))
                    .setContentText(item.text)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(item.text))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                    .setAutoCancel(true)
                    .setContentIntent(contentIntent)
                    .build()
                runCatching { manager.notify(notifId, notification) }
            }

            if (fresh.size > 4) {
                val extraCount = fresh.size - 4
                val summary = NotificationCompat.Builder(appCtx, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_bamelk)
                    .setContentTitle(appCtx.getString(R.string.app_name))
                    .setContentText("$extraCount اعلان جدید دیگر نیز ثبت شده است.")
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setContentIntent(contentIntent)
                    .build()
                runCatching { manager.notify(909091, summary) }
            }

            preferences.markNotificationsShown(fresh.map { it.id })
        }
    }

    fun cancelSystemNotification(context: Context, notificationId: String) {
        val manager = NotificationManagerCompat.from(context.applicationContext)
        val notifId = notificationId.hashCode().let { if (it == 0) 1 else it }
        runCatching { manager.cancel(notifId) }
    }

    fun cancelAllSystemNotifications(context: Context) {
        val manager = NotificationManagerCompat.from(context.applicationContext)
        runCatching { manager.cancelAll() }
    }

    fun schedulePeriodicSync(context: Context) {
        val appCtx = context.applicationContext
        ensureChannel(appCtx)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<NotificationSyncWorker>(
            15, TimeUnit.MINUTES
        )
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(appCtx).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun cancelPeriodicSync(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
    }
}
