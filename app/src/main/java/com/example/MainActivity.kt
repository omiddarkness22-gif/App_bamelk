package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AuthHelper
import com.example.data.FirestoreBamelkRepository
import com.example.data.SessionPreferences
import com.example.ui.BamelkRootApp
import com.example.ui.theme.BamelkTheme
import com.google.firebase.FirebaseApp

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val initResult = runCatching {
            val appCtx = applicationContext
            if (FirebaseApp.getApps(appCtx).isEmpty()) {
                FirebaseApp.initializeApp(appCtx)
            }
            check(FirebaseApp.getApps(appCtx).isNotEmpty()) {
                "پیکربندی Firebase (google-services.json) در فایل نصب برنامه یافت نشد یا نامعتبر است."
            }
            val preferences = SessionPreferences(appCtx)
            FirestoreBamelkRepository(
                context = appCtx,
                preferences = preferences
            )
        }

        val diagnostics = buildDiagnostics(initResult.exceptionOrNull())

        setContent {
            BamelkTheme {
                val repository = initResult.getOrNull()
                if (repository != null) {
                    BamelkRootApp(repository = repository)
                } else {
                    StartupErrorScreen(
                        details = diagnostics,
                        onRetry = { recreate() }
                    )
                }
            }
        }
    }

    private fun buildDiagnostics(error: Throwable?): String {
        val sha1 = AuthHelper.getSigningSha1(this) ?: "نامشخص"
        val hasGoogleAppId = hasStringRes("google_app_id")
        val hasWebClientId = hasStringRes("default_web_client_id")
        val hasDbId = hasStringRes("firestore_database_id")
        return buildString {
            appendLine("Package: $packageName")
            appendLine("SHA-1: $sha1")
            appendLine("google_app_id: $hasGoogleAppId | web_client_id: $hasWebClientId | db_id: $hasDbId")
            if (error != null) {
                appendLine("Error: ${error::class.java.simpleName}: ${error.message}")
                error.cause?.let { cause ->
                    appendLine("Cause: ${cause::class.java.simpleName}: ${cause.message}")
                }
            }
        }.trim()
    }

    private fun hasStringRes(name: String): Boolean {
        val resId = resources.getIdentifier(name, "string", packageName)
        if (resId == 0) return false
        return runCatching { getString(resId).isNotBlank() }.getOrDefault(false)
    }
}

@Composable
private fun StartupErrorScreen(
    details: String,
    onRetry: () -> Unit
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "خطا در راه‌اندازی برنامه",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "تنظیمات اتصال به فایربیس یا ساخت برنامه کامل نیست. لطفاً جزئیات زیر را بررسی یا کپی کنید:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = details,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("bamelk-error", details))
                                copied = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(if (copied) " کپی شد" else " کپی خطا")
                        }
                        Button(
                            onClick = onRetry,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(" تلاش مجدد")
                        }
                    }
                }
            }
        }
    }
}

