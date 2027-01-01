package com.ubykasir.pos.print

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import com.ubykasir.pos.data.ReceiptResponse
import org.jetbrains.compose.resources.decodeToImageBitmap

/** Kertas 58 mm = 384 titik; tinggi dibatasi agar logo tidak memakan kertas. */
const val LOGO_MAX_WIDTH = 384
const val LOGO_MAX_HEIGHT = 160

/**
 * Logo sebagai perintah ESC/POS: rata tengah, raster `GS v 0`, diperkecil muat kotak [maxWidth] x [maxHeight],
 * transparan dianggap putih, dan dithering Floyd-Steinberg. [argb] baris demi baris (0xAARRGGBB).
 */
fun logoEscPos(argb: IntArray, width: Int, height: Int, maxWidth: Int = LOGO_MAX_WIDTH, maxHeight: Int = LOGO_MAX_HEIGHT): ByteArray? {
    if (width <= 0 || height <= 0 || argb.size < width * height) return null
    val scale = minOf(maxWidth.toDouble() / width, maxHeight.toDouble() / height)
    val outW = ((width * scale).toInt().coerceAtLeast(1) + 7) / 8 * 8 // kelipatan 8 titik = 1 byte per baris
    val outH = (height * scale).toInt().coerceAtLeast(1)
    // Rata-rata kotak sumber per titik keluaran (lebih halus dari titik terdekat); 0 = hitam, 255 = putih.
    val gray = DoubleArray(outW * outH)
    for (y in 0 until outH) {
        val y0 = (y * height / outH).coerceAtMost(height - 1)
        val y1 = ((y + 1) * height / outH).coerceIn(y0 + 1, height)
        for (x in 0 until outW) {
            val contentW = (width * scale).toInt().coerceAtLeast(1)
            if (x >= contentW) { gray[y * outW + x] = 255.0; continue } // sisa lebar pembulatan: putih
            val x0 = (x * width / contentW).coerceAtMost(width - 1)
            val x1 = ((x + 1) * width / contentW).coerceIn(x0 + 1, width)
            var sum = 0.0
            for (sy in y0 until y1) for (sx in x0 until x1) {
                val p = argb[sy * width + sx]
                val a = (p ushr 24 and 0xFF) / 255.0
                val lum = 0.299 * (p shr 16 and 0xFF) + 0.587 * (p shr 8 and 0xFF) + 0.114 * (p and 0xFF)
                sum += lum * a + 255.0 * (1 - a)
            }
            gray[y * outW + x] = sum / ((y1 - y0) * (x1 - x0))
        }
    }
    val rowBytes = outW / 8
    val bits = ByteArray(rowBytes * outH)
    for (y in 0 until outH) for (x in 0 until outW) {
        val old = gray[y * outW + x]
        val black = old < 128
        val err = old - if (black) 0.0 else 255.0
        if (x + 1 < outW) gray[y * outW + x + 1] += err * 7 / 16
        if (y + 1 < outH) {
            if (x > 0) gray[(y + 1) * outW + x - 1] += err * 3 / 16
            gray[(y + 1) * outW + x] += err * 5 / 16
            if (x + 1 < outW) gray[(y + 1) * outW + x + 1] += err * 1 / 16
        }
        if (black) bits[y * rowBytes + x / 8] = (bits[y * rowBytes + x / 8].toInt() or (0x80 shr (x % 8))).toByte()
    }
    val head = byteArrayOf(
        0x1B, 0x61, 1, // rata tengah
        0x1D, 0x76, 0x30, 0, (rowBytes and 0xFF).toByte(), (rowBytes shr 8).toByte(), (outH and 0xFF).toByte(), (outH shr 8).toByte(),
    )
    return head + bits + byteArrayOf(0x0A, 0x1B, 0x61, 0) // LF lalu kembali rata kiri
}

/** Decode PNG/JPEG/WebP lalu [logoEscPos]; gambar tak terbaca: null (struk tetap dicetak tanpa logo). */
fun logoEscPos(image: ByteArray): ByteArray? = try {
    val bitmap: ImageBitmap = image.decodeToImageBitmap()
    val pixels = bitmap.toPixelMap()
    val argb = IntArray(bitmap.width * bitmap.height) { pixels[it % bitmap.width, it / bitmap.width].let { c -> c.toArgbInt() } }
    logoEscPos(argb, bitmap.width, bitmap.height)
} catch (_: Exception) {
    null
}

private fun androidx.compose.ui.graphics.Color.toArgbInt(): Int =
    ((alpha * 255 + 0.5f).toInt() shl 24) or ((red * 255 + 0.5f).toInt() shl 16) or ((green * 255 + 0.5f).toInt() shl 8) or (blue * 255 + 0.5f).toInt()

/** Logo dicetak bila pemilik menyalakan "Tampilkan logo" dan toko punya logo; gagal unduh/baca: tanpa logo. */
suspend fun receiptLogo(data: ReceiptResponse, fetch: suspend (String) -> ByteArray): ByteArray? {
    val url = data.store.logoUrl?.takeIf { it.isNotEmpty() && data.receipt?.showLogo == true } ?: return null
    return try { logoEscPos(fetch(url)) } catch (_: Exception) { null }
}
