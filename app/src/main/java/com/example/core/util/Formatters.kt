package com.example.core.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {
    private val indonesiaLocale = Locale("in", "ID")

    fun formatIdr(amount: Long): String {
        val formatter = NumberFormat.getNumberInstance(indonesiaLocale).apply {
            maximumFractionDigits = 0
            minimumFractionDigits = 0
        }
        val sign = if (amount < 0) "-" else ""
        return "${sign}Rp ${formatter.format(kotlin.math.abs(amount))}"
    }

    fun formatDate(date: Date = Date()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)

    fun formatDateTime(date: Date = Date()): String =
        SimpleDateFormat("dd MMM yyyy, HH:mm", indonesiaLocale).format(date)

    fun currentYearMonth(): String =
        SimpleDateFormat("yyyyMM", Locale.US).format(Date())

    fun currentPeriod(): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    fun parsePositiveAmount(raw: String): Long? {
        val digitsOnly = raw.filter { it.isDigit() }
        if (digitsOnly.isEmpty()) return null
        return digitsOnly.toLongOrNull()?.takeIf { it > 0L }
    }

    /**
     * Compresses an image selected via Android Photo Picker so it fits comfortably
     * inside Firestore's 1MB document limit (target <= 140KB Base64).
     */
    fun compressReceiptToBase64(context: Context, uri: Uri): Pair<String, String>? {
        return try {
            val resolver = context.contentResolver
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOptions) }
            val maxDim = 960
            var sampleSize = 1
            while ((boundsOptions.outWidth / sampleSize) > maxDim || (boundsOptions.outHeight / sampleSize) > maxDim) {
                sampleSize *= 2
            }
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOptions)
            } ?: return null

            val out = ByteArrayOutputStream()
            var quality = 72
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            while (out.size() > 140_000 && quality > 30) {
                out.reset()
                quality -= 12
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            }
            bitmap.recycle()
            val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            val fileName = "receipt_${System.currentTimeMillis()}.jpg"
            encoded to fileName
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64Bitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}

class NetworkMonitor(context: Context) {
    private val connectivityManager =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val _isOnline = MutableStateFlow(checkCurrentConnectivity())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _isOnline.value = checkCurrentConnectivity()
        }

        override fun onLost(network: Network) {
            _isOnline.value = checkCurrentConnectivity()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            _isOnline.value = checkCurrentConnectivity()
        }
    }

    init {
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivityManager.registerNetworkCallback(request, callback)
        } catch (_: Exception) {
            _isOnline.value = true
        }
    }

    fun checkCurrentConnectivity(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun release() {
        try {
            connectivityManager.unregisterNetworkCallback(callback)
        } catch (_: Exception) {
        }
    }
}
