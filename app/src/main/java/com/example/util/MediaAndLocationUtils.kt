package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.location.Geocoder
import android.location.LocationManager
import android.media.AudioAttributes
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import android.util.Patterns
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import com.example.R
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val TAG = "YesayaMediaLoc"

fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val earthRadiusKm = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
        sin(dLon / 2) * sin(dLon / 2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    return earthRadiusKm * c
}

fun formatDistanceKm(distanceKm: Double?): String {
    if (distanceKm == null) return "Distance unknown"
    return when {
        distanceKm < 1.0 -> "< 1 km away"
        distanceKm < 10.0 -> String.format(Locale.US, "%.1f km away", distanceKm)
        else -> "${distanceKm.roundToInt()} km away"
    }
}

fun formatDuration(durationMs: Long?): String {
    val totalSec = ((durationMs ?: 0L) / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60
    val secs = totalSec % 60
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

fun formatTimestamp(date: Date?): String {
    if (date == null) return ""
    val now = System.currentTimeMillis()
    val diff = now - date.time
    return if (diff < 24 * 60 * 60 * 1000L) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
    } else {
        SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
    }
}

data class DetectedWebLink(
    val displayText: String,
    val normalizedUrl: String,
    val start: Int,
    val end: Int
)

fun normalizeWebUrl(rawUrl: String): String {
    val trimmed = rawUrl.trim()
    return if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    ) {
        trimmed
    } else {
        "https://$trimmed"
    }
}

fun extractWebLinks(text: String): List<DetectedWebLink> {
    if (text.isBlank()) return emptyList()
    val matcher = Patterns.WEB_URL.matcher(text)
    val links = mutableListOf<DetectedWebLink>()
    while (matcher.find()) {
        val raw = matcher.group() ?: continue
        // Trim trailing punctuation like '.', ',', ')', '!' unless balanced
        val trimmed = raw.trimEnd('.', ',', ';', '!', '?')
        if (trimmed.isBlank()) continue
        links += DetectedWebLink(
            displayText = trimmed,
            normalizedUrl = normalizeWebUrl(trimmed),
            start = matcher.start(),
            end = matcher.start() + trimmed.length
        )
    }
    return links
}

suspend fun compressImageUriToBase64(
    context: Context,
    uri: Uri,
    maxDimension: Int = 640,
    maxChars: Int = 420_000
): String? = withContext(Dispatchers.IO) {
    try {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return@withContext null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        var inSample = 1
        while (bounds.outWidth / inSample > maxDimension * 2 ||
            bounds.outHeight / inSample > maxDimension * 2
        ) {
            inSample *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = inSample }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: return@withContext null

        val rotated = applyExifRotationIfNeeded(decoded, rawBytes)
        if (rotated !== decoded) decoded.recycle()

        val encoded = encodeBitmapBounded(rotated, maxDimension = maxDimension, maxChars = maxChars)
        rotated.recycle()
        encoded
    } catch (e: Exception) {
        Log.e(TAG, "Failed to compress image", e)
        null
    }
}

suspend fun compressBitmapToBase64(
    bitmap: Bitmap,
    maxDimension: Int = 640,
    maxChars: Int = 420_000
): String? = withContext(Dispatchers.IO) {
    try {
        encodeBitmapBounded(bitmap, maxDimension = maxDimension, maxChars = maxChars)
    } catch (e: Exception) {
        Log.e(TAG, "Failed to encode bitmap", e)
        null
    }
}

private fun applyExifRotationIfNeeded(bitmap: Bitmap, rawBytes: ByteArray): Bitmap {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return bitmap
    return try {
        val exif = ExifInterface(ByteArrayInputStream(rawBytes))
        val orientation = exif.getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) {
            bitmap
        } else {
            val matrix = Matrix().apply { postRotate(degrees) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }
    } catch (_: Exception) {
        bitmap
    }
}

private fun encodeBitmapBounded(
    source: Bitmap,
    maxDimension: Int,
    maxChars: Int
): String? {
    var currentDim = maxDimension
    repeat(2) {
        val ratio = minOf(
            currentDim.toFloat() / source.width.coerceAtLeast(1),
            currentDim.toFloat() / source.height.coerceAtLeast(1),
            1f
        )
        val w = (source.width * ratio).roundToInt().coerceAtLeast(1)
        val h = (source.height * ratio).roundToInt().coerceAtLeast(1)
        val scaled = if (ratio < 1f) Bitmap.createScaledBitmap(source, w, h, true) else source

        var quality = 80
        var encoded: String
        do {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            quality -= 12
        } while (encoded.length > maxChars && quality >= 28)

        if (scaled !== source) scaled.recycle()
        if (encoded.length <= maxChars) return encoded
        currentDim = (currentDim * 0.65f).roundToInt().coerceAtLeast(200)
    }
    return null
}

suspend fun extractVideoPreviewAndDuration(
    context: Context,
    uri: Uri
): Pair<String?, Long> = withContext(Dispatchers.IO) {
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull() ?: 0L
        val frame = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.getFrameAtTime(-1)
        val encoded = if (frame != null) {
            val res = encodeBitmapBounded(frame, maxDimension = 480, maxChars = 320_000)
            frame.recycle()
            res
        } else {
            null
        }
        Pair(encoded, durationMs)
    } catch (e: Exception) {
        Log.e(TAG, "Failed to read video preview", e)
        Pair(null, 0L)
    } finally {
        try {
            retriever.release()
        } catch (_: Exception) {
        }
    }
}

sealed class AudioImportResult {
    data class Success(val base64: String, val durationMs: Long, val displayName: String) : AudioImportResult()
    data object TooLarge : AudioImportResult()
    data class Failed(val reason: String) : AudioImportResult()
}

suspend fun readAudioUriToBase64(
    context: Context,
    uri: Uri,
    maxChars: Int = 700_000
): AudioImportResult = withContext(Dispatchers.IO) {
    try {
        val displayName = resolveFileName(context, uri) ?: "Audio clip"
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return@withContext AudioImportResult.Failed("Could not open audio file.")
        if (bytes.isEmpty()) {
            return@withContext AudioImportResult.Failed("Audio file is empty.")
        }
        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
        if (encoded.length > maxChars) {
            return@withContext AudioImportResult.TooLarge
        }
        val retriever = MediaMetadataRetriever()
        val durationMs = try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
        AudioImportResult.Success(encoded, durationMs, displayName)
    } catch (e: Exception) {
        Log.e(TAG, "Failed importing audio", e)
        AudioImportResult.Failed("Unsupported or unreadable audio file.")
    }
}

private fun resolveFileName(context: Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else {
                null
            }
        }
    } catch (_: Exception) {
        null
    }
}

fun decodeBase64ImageBitmap(base64: String?): ImageBitmap? {
    if (base64.isNullOrBlank()) return null
    return try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

sealed class VoiceRecordResult {
    data class Success(val base64: String, val durationMs: Long) : VoiceRecordResult()
    data object TooShort : VoiceRecordResult()
    data object TooLarge : VoiceRecordResult()
    data class Failed(val reason: String) : VoiceRecordResult()
}

class VoiceRecorderHelper(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startTimeMs: Long = 0L

    fun startRecording(): Boolean {
        stopAndDiscard()
        return startWithConfig(useExplicitRates = true) || startWithConfig(useExplicitRates = false)
    }

    private fun startWithConfig(useExplicitRates: Boolean): Boolean {
        return try {
            val file = File(context.cacheDir, "yesaya_vn_${System.currentTimeMillis()}.m4a")
            val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            if (useExplicitRates) {
                r.setAudioEncodingBitRate(48_000)
                r.setAudioSamplingRate(44_100)
            }
            r.setMaxDuration(45_000)
            r.setOutputFile(file.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            outputFile = file
            startTimeMs = System.currentTimeMillis()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start voice recording (explicitRates=$useExplicitRates)", e)
            stopAndDiscard()
            false
        }
    }

    fun stopAndEncode(): VoiceRecordResult {
        val file = outputFile
        val elapsed = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(0L)
        if (recorder == null || file == null) {
            return VoiceRecordResult.Failed("Recording was not active.")
        }
        return try {
            recorder?.apply {
                stop()
                release()
            }
            recorder = null
            outputFile = null
            if (elapsed < 450L) {
                file.delete()
                return VoiceRecordResult.TooShort
            }
            if (!file.exists()) {
                return VoiceRecordResult.Failed("Recording file missing.")
            }
            val bytes = file.readBytes()
            file.delete()
            if (bytes.isEmpty()) {
                return VoiceRecordResult.TooShort
            }
            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            if (encoded.length <= 700_000) {
                VoiceRecordResult.Success(encoded, elapsed.coerceAtLeast(500L))
            } else {
                Log.w(TAG, "Voice note exceeded max Firestore payload")
                VoiceRecordResult.TooLarge
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Recording stopped too quickly or invalid state", e)
            stopAndDiscard()
            if (elapsed < 750L) VoiceRecordResult.TooShort
            else VoiceRecordResult.Failed("Could not save voice recording.")
        } catch (e: Exception) {
            Log.e(TAG, "Failed stopping voice recording", e)
            stopAndDiscard()
            VoiceRecordResult.Failed("Could not save voice recording.")
        }
    }

    fun stopAndDiscard() {
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        outputFile?.delete()
        outputFile = null
    }
}

class VoicePlayerHelper(private val context: Context) {
    private var player: MediaPlayer? = null
    private var tempFile: File? = null

    fun playBase64Audio(
        base64: String,
        onCompletion: () -> Unit,
        onError: (String) -> Unit
    ) {
        stop()
        try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val file = File(context.cacheDir, "yesaya_play_${System.currentTimeMillis()}.m4a")
            file.writeBytes(bytes)
            tempFile = file
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stop()
                    onCompletion()
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    onError("Unable to play this audio clip.")
                    true
                }
                prepare()
                start()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed playing audio", e)
            stop()
            onError("Unable to play this audio clip.")
        }
    }

    fun stop() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        tempFile?.delete()
        tempFile = null
    }
}

data class CoarseLocationResult(
    val latitude: Double,
    val longitude: Double,
    val locationName: String
)

@SuppressLint("MissingPermission")
suspend fun fetchCoarseLocation(context: Context): CoarseLocationResult? = withContext(Dispatchers.IO) {
    val hasCoarse = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED
    if (!hasCoarse) return@withContext null

    try {
        val client = LocationServices.getFusedLocationProviderClient(context)
        val cts = CancellationTokenSource()
        val fused = withTimeoutOrNull(7_000L) {
            try {
                client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token).await()
            } catch (_: Exception) {
                null
            }
        } ?: try {
            withTimeoutOrNull(2_000L) { client.lastLocation.await() }
        } catch (_: Exception) {
            null
        }

        val loc = fused ?: getLastKnownPlatformLocation(context)
        if (loc == null) return@withContext null

        // Round to ~1km privacy precision
        val roundedLat = (loc.latitude * 100.0).roundToInt() / 100.0
        val roundedLon = (loc.longitude * 100.0).roundToInt() / 100.0
        val city = resolveCityName(context, loc.latitude, loc.longitude) ?: "Near you"
        CoarseLocationResult(roundedLat, roundedLon, city)
    } catch (e: Exception) {
        Log.w(TAG, "Location lookup failed", e)
        null
    }
}

@SuppressLint("MissingPermission")
private fun getLastKnownPlatformLocation(context: Context): android.location.Location? {
    return try {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
        providers.mapNotNull { provider ->
            try {
                if (lm.isProviderEnabled(provider)) lm.getLastKnownLocation(provider) else null
            } catch (_: Exception) {
                null
            }
        }.maxByOrNull { it.time }
    } catch (_: Exception) {
        null
    }
}

@Suppress("DEPRECATION")
private fun resolveCityName(context: Context, lat: Double, lon: Double): String? {
    return try {
        val geocoder = Geocoder(context, Locale.getDefault())
        val list = geocoder.getFromLocation(lat, lon, 1)
        val addr = list?.firstOrNull()
        addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea
    } catch (_: Exception) {
        null
    }
}

fun buildInviteMessage(context: Context, username: String): String {
    val url = context.getString(R.string.invite_share_url)
    val handleText = if (username.isNotBlank()) " Connect with me on Yesaya (@$username)!" else ""
    return "Join me on Yesaya (from Skumo) — find like-minded people nearby by shared interests, link up, chat privately, and share 24h statuses.$handleText Tap to download Yesaya (.apk) in 1 tap:\n$url"
}

fun shareYesayaInvite(context: Context, username: String) {
    val message = buildInviteMessage(context, username)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Join Yesaya from Skumo")
        putExtra(Intent.EXTRA_TEXT, message)
    }
    context.startActivity(Intent.createChooser(intent, "Invite friends to Yesaya"))
}

fun copyInviteLink(context: Context, @Suppress("UNUSED_PARAMETER") username: String = "") {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val url = context.getString(R.string.invite_share_url)
    clipboard.setPrimaryClip(ClipData.newPlainText("Yesaya Invite Link", url))
}
