package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.network.HttpException
import coil.request.ImageRequest
import com.example.data.SessionPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URI

object PropertyImageResolver {
    const val DEFAULT_WEB_ORIGIN = "https://bamelkdez.ir"
    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private val decodedBitmapCache: LruCache<String, Bitmap> =
        object : LruCache<String, Bitmap>(24 * 1024) { // 24 MB in KB
            override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
        }

    sealed interface ResolvedSource {
        data class Base64Payload(val payload: String, val cacheKey: String) : ResolvedSource
        data class LocalFile(val file: File) : ResolvedSource
        data class ContentUri(val uri: Uri) : ResolvedSource
        data class RemoteUrls(val candidates: List<String>) : ResolvedSource
    }

    fun resolve(
        rawInput: String,
        webOrigin: String = DEFAULT_WEB_ORIGIN,
        apiOrigin: String = SessionPreferences.DEFAULT_CLOUDFLARE_BASE_URL
    ): ResolvedSource? {
        val cleaned = rawInput.trim().trim('"', '\'').replace("\\/", "/")
        if (cleaned.isEmpty() || cleaned.equals("null", ignoreCase = true) || cleaned == "[object Object]") {
            return null
        }

        // 1. Base64 Data URI (e.g. data:image/jpeg;base64,/9j/4AAQ...)
        if (cleaned.startsWith("data:", ignoreCase = true)) {
            val base64Marker = "base64,"
            val idx = cleaned.indexOf(base64Marker, ignoreCase = true)
            if (idx >= 0) {
                val payload = cleaned.substring(idx + base64Marker.length)
                if (payload.isNotBlank()) {
                    return ResolvedSource.Base64Payload(
                        payload = payload,
                        cacheKey = "b64_${cleaned.length}_${cleaned.hashCode()}"
                    )
                }
            }
            return null
        }

        // 2. Raw Base64 without data: prefix (JPEG /9j/, PNG iVBOR, WebP UklGR, GIF R0lGOD)
        if (looksLikeRawBase64Image(cleaned)) {
            return ResolvedSource.Base64Payload(
                payload = cleaned,
                cacheKey = "rawb64_${cleaned.length}_${cleaned.hashCode()}"
            )
        }

        // 3. Android content:// URI
        if (cleaned.startsWith("content://", ignoreCase = true)) {
            return ResolvedSource.ContentUri(Uri.parse(cleaned))
        }

        // 4. Explicit file:// URI
        if (cleaned.startsWith("file://", ignoreCase = true)) {
            val path = Uri.parse(cleaned).path
            if (!path.isNullOrBlank()) {
                val file = File(path)
                if (file.exists() && file.isFile) return ResolvedSource.LocalFile(file)
            }
            return null
        }

        val cleanWeb = webOrigin.trimEnd('/')
        val cleanApi = apiOrigin.trimEnd('/')

        // 5. Existing local Android filesystem file vs relative web URL starting with /
        if (cleaned.startsWith("/") && !cleaned.startsWith("//")) {
            val looksAndroidLocal = cleaned.startsWith("/data/") ||
                cleaned.startsWith("/storage/") ||
                cleaned.startsWith("/sdcard/")
            val localFile = File(cleaned)
            if (localFile.exists() && localFile.isFile) {
                return ResolvedSource.LocalFile(localFile)
            }
            if (looksAndroidLocal) {
                return null
            }
            val encodedPath = encodeUrlSpaces(cleaned)
            val candidates = buildList {
                add("$cleanWeb$encodedPath")
                if (cleanApi != cleanWeb) add("$cleanApi$encodedPath")
            }.distinct()
            return ResolvedSource.RemoteUrls(candidates)
        }

        // 6. Protocol-relative URL (//bamelkdez.ir/...)
        if (cleaned.startsWith("//")) {
            return ResolvedSource.RemoteUrls(listOf(encodeUrlSpaces("https:$cleaned")))
        }

        // 7. Full HTTP/HTTPS URL (upgrade http:// -> https:// since cleartext traffic is disabled)
        if (cleaned.startsWith("https://", ignoreCase = true)) {
            return ResolvedSource.RemoteUrls(listOf(encodeUrlSpaces(cleaned)))
        }
        if (cleaned.startsWith("http://", ignoreCase = true)) {
            return ResolvedSource.RemoteUrls(
                listOf(encodeUrlSpaces("https://" + cleaned.substring(7)))
            )
        }

        // 8. Relative path or bare filename/key (e.g. uploads/photo.jpg or photo123.webp)
        if (!cleaned.contains("://")) {
            val encodedPath = encodeUrlSpaces(cleaned.trimStart('/'))
            val candidates = buildList {
                add("$cleanWeb/$encodedPath")
                if (!encodedPath.contains('/')) {
                    add("$cleanWeb/api/images/$encodedPath")
                    add("$cleanWeb/uploads/$encodedPath")
                    add("$cleanWeb/images/$encodedPath")
                }
                if (cleanApi != cleanWeb) {
                    add("$cleanApi/$encodedPath")
                }
            }.distinct()
            return ResolvedSource.RemoteUrls(candidates)
        }

        return null
    }

    private fun looksLikeRawBase64Image(value: String): Boolean {
        if (value.length < 100 || value.contains("://")) return false
        return value.startsWith("/9j/") ||
            value.startsWith("iVBORw0KGgo") ||
            value.startsWith("UklGR") ||
            value.startsWith("R0lGOD")
    }

    fun getCachedBitmap(cacheKey: String): Bitmap? = decodedBitmapCache.get(cacheKey)

    fun decodeBase64ToBitmap(payload: String, cacheKey: String, maxDimension: Int = 1280): Bitmap? {
        decodedBitmapCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return cached
        }

        var normalized = payload.replace("\\s+".toRegex(), "")
        if (normalized.contains('%')) {
            normalized = runCatching { Uri.decode(normalized) }.getOrDefault(normalized)
        }
        val rem = normalized.length % 4
        if (rem != 0) {
            normalized += "=".repeat(4 - rem)
        }
        if (normalized.isEmpty()) return null

        val bytes = runCatching {
            Base64.decode(normalized, Base64.DEFAULT)
        }.recoverCatching {
            Base64.decode(normalized, Base64.URL_SAFE)
        }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val srcW = bounds.outWidth
        val srcH = bounds.outHeight

        var sampleSize = 1
        if (srcW > 0 && srcH > 0) {
            while ((srcW / sampleSize) > maxDimension * 2 || (srcH / sampleSize) > maxDimension * 2) {
                sampleSize *= 2
            }
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return null
        decodedBitmapCache.put(cacheKey, bitmap)
        return bitmap
    }

    private fun encodeUrlSpaces(url: String): String = url.replace(" ", "%20")

    fun buildRequest(
        context: Context,
        source: ResolvedSource,
        candidateIndex: Int,
        webOrigin: String = DEFAULT_WEB_ORIGIN
    ): ImageRequest? {
        val builder = ImageRequest.Builder(context)
            .crossfade(true)

        return when (source) {
            is ResolvedSource.Base64Payload -> null // Handled directly by BitmapFactory pipeline
            is ResolvedSource.LocalFile -> builder.data(source.file).build()
            is ResolvedSource.ContentUri -> builder.data(source.uri).build()
            is ResolvedSource.RemoteUrls -> {
                val url = source.candidates.getOrNull(candidateIndex) ?: return null
                val host = runCatching { URI(url).host?.lowercase() }.getOrNull().orEmpty()
                val webHost = runCatching { URI(webOrigin).host?.lowercase() }.getOrNull().orEmpty()
                builder
                    .data(url)
                    .addHeader("User-Agent", BROWSER_USER_AGENT)
                    .addHeader("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                if (webHost.isNotBlank() && (host == webHost || host.endsWith(".$webHost"))) {
                    builder.addHeader("Referer", "${webOrigin.trimEnd('/')}/")
                }
                builder.build()
            }
        }
    }

    fun formatShortDiagnostic(rawImage: String?, error: Throwable?): String {
        val prefix = rawImage?.trim()?.take(42).orEmpty()
        val reason = when (error) {
            is HttpException -> "HTTP ${error.response.code}"
            null -> "نامعتبر"
            else -> error.javaClass.simpleName + (error.message?.take(28)?.let { ": $it" } ?: "")
        }
        return if (prefix.isNotBlank()) "$reason\n$prefix" else reason
    }
}

@Composable
fun PropertyImage(
    rawImage: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    placeholderIconSize: Dp = 56.dp,
    showPlaceholderOnEmptyOrError: Boolean = true,
    showErrorDiagnostic: Boolean = false,
    onLoadedStateChange: ((Boolean) -> Unit)? = null
) {
    val context = LocalContext.current
    val resolved = remember(rawImage) {
        if (rawImage.isNullOrBlank()) null else PropertyImageResolver.resolve(rawImage)
    }

    if (resolved is PropertyImageResolver.ResolvedSource.Base64Payload) {
        var bitmap by remember(resolved.cacheKey) {
            mutableStateOf(PropertyImageResolver.getCachedBitmap(resolved.cacheKey))
        }
        var decodeFailed by remember(resolved.cacheKey) { mutableStateOf(false) }

        LaunchedEffect(resolved.cacheKey) {
            if (bitmap == null) {
                val decoded = withContext(Dispatchers.Default) {
                    PropertyImageResolver.decodeBase64ToBitmap(resolved.payload, resolved.cacheKey)
                }
                if (decoded != null) {
                    bitmap = decoded
                    decodeFailed = false
                    onLoadedStateChange?.invoke(true)
                } else {
                    decodeFailed = true
                    onLoadedStateChange?.invoke(false)
                }
            } else {
                onLoadedStateChange?.invoke(true)
            }
        }

        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            val bmp = bitmap
            if (bmp != null && !bmp.isRecycled) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = contentDescription,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize()
                )
            } else if (decodeFailed && showPlaceholderOnEmptyOrError) {
                PlaceholderWithOptionalDiagnostic(
                    iconSize = placeholderIconSize,
                    diagnosticText = if (showErrorDiagnostic) {
                        PropertyImageResolver.formatShortDiagnostic(rawImage, IllegalArgumentException("Base64 decode"))
                    } else null
                )
            }
        }
        return
    }

    var candidateIndex by remember(rawImage) { mutableIntStateOf(0) }
    var hasError by remember(rawImage) { mutableStateOf(false) }
    var lastError by remember(rawImage) { mutableStateOf<Throwable?>(null) }

    val imageRequest = remember(resolved, candidateIndex) {
        if (resolved == null) {
            null
        } else {
            PropertyImageResolver.buildRequest(
                context = context,
                source = resolved,
                candidateIndex = candidateIndex
            )
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (imageRequest != null && !hasError) {
            AsyncImage(
                model = imageRequest,
                contentDescription = contentDescription,
                contentScale = contentScale,
                onSuccess = {
                    hasError = false
                    onLoadedStateChange?.invoke(true)
                },
                onError = { errState ->
                    lastError = errState.result.throwable
                    val totalCandidates = (resolved as? PropertyImageResolver.ResolvedSource.RemoteUrls)?.candidates?.size ?: 1
                    if (candidateIndex + 1 < totalCandidates) {
                        candidateIndex += 1
                    } else {
                        hasError = true
                        onLoadedStateChange?.invoke(false)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else if (showPlaceholderOnEmptyOrError) {
            PlaceholderWithOptionalDiagnostic(
                iconSize = placeholderIconSize,
                diagnosticText = if (showErrorDiagnostic && !rawImage.isNullOrBlank()) {
                    PropertyImageResolver.formatShortDiagnostic(rawImage, lastError)
                } else null
            )
        }
    }
}

@Composable
private fun PlaceholderWithOptionalDiagnostic(
    iconSize: Dp,
    diagnosticText: String?
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(horizontal = 12.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Image,
            contentDescription = "بدون تصویر",
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(iconSize)
        )
        if (!diagnosticText.isNullOrBlank()) {
            Text(
                text = diagnosticText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
