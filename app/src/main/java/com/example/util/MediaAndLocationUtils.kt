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
import android.location.Geocoder
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.Log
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
    if (distanceKm == null) return "Nearby"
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

suspend fun compressImageUriToBase64(
    context: Context,
    uri: Uri,
    maxDimension: Int = 480,
    maxChars: Int = 260_000
): String? = withContext(Dispatchers.IO) {
    try {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return@withContext null
        val original = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
            ?: return@withContext null

        val ratio = minOf(
            maxDimension.toFloat() / original.width.coerceAtLeast(1),
            maxDimension.toFloat() / original.height.coerceAtLeast(1),
            1f
        )
        val scaledWidth = (original.width * ratio).roundToInt().coerceAtLeast(1)
        val scaledHeight = (original.height * ratio).roundToInt().coerceAtLeast(1)
        val scaled = if (ratio < 1f) {
            Bitmap.createScaledBitmap(original, scaledWidth, scaledHeight, true)
        } else {
            original
        }

        var quality = 78
        var encoded: String
        do {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            val bytes = out.toByteArray()
            encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            quality -= 12
        } while (encoded.length > maxChars && quality >= 25)

        if (scaled !== original) scaled.recycle()
        original.recycle()

        if (encoded.length > maxChars) null else encoded
    } catch (e: Exception) {
        Log.e(TAG, "Failed to compress image", e)
        null
    }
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
        val encoded = if (frame != null) {
            val ratio = minOf(400f / frame.width.coerceAtLeast(1), 400f / frame.height.coerceAtLeast(1), 1f)
            val w = (frame.width * ratio).roundToInt().coerceAtLeast(1)
            val h = (frame.height * ratio).roundToInt().coerceAtLeast(1)
            val scaled = if (ratio < 1f) Bitmap.createScaledBitmap(frame, w, h, true) else frame
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 70, out)
            if (scaled !== frame) scaled.recycle()
            frame.recycle()
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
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

fun decodeBase64ImageBitmap(base64: String?): ImageBitmap? {
    if (base64.isNullOrBlank()) return null
    return try {
        val bytes = Base64.decode(base64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

class VoiceRecorderHelper(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startTimeMs: Long = 0L

    fun startRecording(): Boolean {
        return try {
            stopAndDiscard()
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
            r.setAudioEncodingBitRate(32000)
            r.setAudioSamplingRate(22050)
            r.setMaxDuration(45_000)
            r.setOutputFile(file.absolutePath)
            r.prepare()
            r.start()
            recorder = r
            outputFile = file
            startTimeMs = System.currentTimeMillis()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start voice recording", e)
            stopAndDiscard()
            false
        }
    }

    fun stopAndEncode(): Pair<String, Long>? {
        val file = outputFile
        val duration = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(500L)
        return try {
            recorder?.apply {
                stop()
                release()
            }
            recorder = null
            outputFile = null
            if (file != null && file.exists()) {
                val bytes = file.readBytes()
                file.delete()
                val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                if (encoded.length <= 700_000) {
                    Pair(encoded, duration)
                } else {
                    Log.w(TAG, "Voice note exceeded max Firestore payload")
                    null
                }
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed stopping voice recording", e)
            stopAndDiscard()
            null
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
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stop()
                    onCompletion()
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    onError("Unable to play voice note.")
                    true
                }
                prepare()
                start()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed playing audio", e)
            stop()
            onError("Unable to play voice note.")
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
        val loc = try {
            client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token).await()
        } catch (_: Exception) {
            null
        } ?: client.lastLocation.await()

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
    return "Join me on Yesaya (from Skumo) — find like-minded people nearby by shared interests, link up, chat privately, and share 24h statuses.$handleText\n$url"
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

fun copyInviteLink(context: Context, username: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val message = buildInviteMessage(context, username)
    clipboard.setPrimaryClip(ClipData.newPlainText("Yesaya Invite", message))
}
