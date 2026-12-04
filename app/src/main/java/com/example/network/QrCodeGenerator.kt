package com.example.network

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object QrCodeGenerator {

  suspend fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? =
    withContext(Dispatchers.Default) {
      if (content.isBlank()) return@withContext null
      runCatching {
          val hints =
            mapOf(
              EncodeHintType.CHARACTER_SET to "UTF-8",
              EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
              EncodeHintType.MARGIN to 2,
            )
          val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
          val width = matrix.width
          val height = matrix.height
          val pixels = IntArray(width * height)
          val darkColor = Color.rgb(10, 13, 18)
          val lightColor = Color.WHITE
          for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
              pixels[offset + x] = if (matrix.get(x, y)) darkColor else lightColor
            }
          }
          Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
          }
        }
        .getOrNull()
    }
}
