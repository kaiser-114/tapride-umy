package id.ac.umy.tapride.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.util.Base64
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.ByteArrayOutputStream

object QrBitmapUtil {
    private const val UMY_DEEP_GREEN = 0xFF014028.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap {
        val hints = mapOf(
            EncodeHintType.MARGIN to 1,
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(sizePx * sizePx)
        for (y in 0 until sizePx) {
            val offset = y * sizePx
            for (x in 0 until sizePx) {
                pixels[offset + x] = if (matrix[x, y]) UMY_DEEP_GREEN else WHITE
            }
        }
        return Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
    }

    fun decodeYuvQr(
        yData: ByteArray,
        width: Int,
        height: Int,
    ): String? {
        if (width <= 0 || height <= 0 || yData.size < width * height) {
            return null
        }
        return try {
            val source = PlanarYUVLuminanceSource(
                yData,
                width,
                height,
                0,
                0,
                width,
                height,
                false,
            )
            val bitmap = BinaryBitmap(HybridBinarizer(source))
            val reader = MultiFormatReader().apply {
                setHints(
                    mapOf(
                        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                        DecodeHintType.TRY_HARDER to true,
                    ),
                )
            }
            reader.decode(bitmap).text
        } catch (_: Exception) {
            null
        }
    }

    fun applyWatermark(source: Bitmap, watermarkText: String): Bitmap {
        val result = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(result)
        val barHeight = (result.height * 0.14f).coerceAtLeast(64f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCC014028.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, result.height - barHeight, result.width.toFloat(), result.height.toFloat(), bgPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = (barHeight * 0.30f).coerceIn(18f, 34f)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val bounds = Rect()
        textPaint.getTextBounds(watermarkText, 0, watermarkText.length, bounds)
        val maxWidth = result.width - 32f
        val drawText = if (textPaint.measureText(watermarkText) > maxWidth) {
            var trimmed = watermarkText
            while (trimmed.length > 8 && textPaint.measureText("$trimmed...") > maxWidth) {
                trimmed = trimmed.dropLast(1)
            }
            "$trimmed..."
        } else {
            watermarkText
        }
        val yPos = result.height - (barHeight - bounds.height()) / 2f
        canvas.drawText(drawText, 16f, yPos, textPaint)
        return result
    }

    fun bitmapToDataUrl(bitmap: Bitmap, maxWidth: Int = 720, quality: Int = 78): String {
        val scaled = if (bitmap.width > maxWidth) {
            val ratio = maxWidth.toFloat() / bitmap.width.toFloat()
            Bitmap.createScaledBitmap(
                bitmap,
                maxWidth,
                (bitmap.height * ratio).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            bitmap
        }
        val output = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, output)
        val encoded = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
        return "data:image/jpeg;base64,$encoded"
    }
}
