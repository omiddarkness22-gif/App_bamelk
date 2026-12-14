package com.example.notifications

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.R
import com.example.data.BackendMode
import com.example.data.CloudflareApiClient
import com.example.data.FirestoreNotification
import com.example.data.SessionPreferences
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class NotificationSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val ctx = applicationContext
            if (!BamelkNotificationHelper.hasNotificationPermission(ctx)) {
                return Result.success()
            }

            val preferences = SessionPreferences(ctx)
            val mode = BackendMode.fromKey(preferences.getBackendModeNow())

            if (mode == BackendMode.CLOUDFLARE) {
                val cfSession = preferences.getCloudflareSessionNow()
                if (!cfSession.isAuthenticated) {
                    return Result.success()
                }
                val unread = CloudflareApiClient.fetchUnreadNotifications(
                    baseUrl = cfSession.baseUrl,
                    token = cfSession.token
                ).getOrThrow()

                if (unread.isNotEmpty()) {
                    BamelkNotificationHelper.notifyUnreadIfNew(
                        context = ctx,
                        preferences = preferences,
                        notifications = unread
                    )
                }
                return Result.success()
            }

            // Firebase mode
            if (FirebaseApp.getApps(ctx).isEmpty()) {
                FirebaseApp.initializeApp(ctx)
            }
            if (FirebaseApp.getApps(ctx).isEmpty()) {
                return Result.success()
            }
            val uid = Firebase.auth.currentUser?.uid?.takeIf { it.isNotBlank() }
                ?: return Result.success()

            val db = FirebaseFirestore.getInstance(ctx.getString(R.string.firestore_database_id))
            val snapshot = db.collection("users")
                .document(uid)
                .collection("notifications")
                .whereEqualTo("read", false)
                .get(Source.SERVER)
                .await()

            val unread = snapshot.toObjects(
                FirestoreNotification::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).map { it.toDomain() }

            if (unread.isNotEmpty()) {
                BamelkNotificationHelper.notifyUnreadIfNew(
                    context = ctx,
                    preferences = preferences,
                    notifications = unread
                )
            }
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("NotificationSyncWorker", "Background notification sync failed: ${e.message}")
            Result.retry()
        }
    }
}
