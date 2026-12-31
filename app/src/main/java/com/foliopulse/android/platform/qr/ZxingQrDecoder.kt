package com.foliopulse.android.platform.qr

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader

/**
 * 100% offline ZXing `core` QR code decoder (zero Google Play Services / ML Kit).
 */
class ZxingQrDecoder {

    private val reader = QRCodeReader()
    private val hints: Map<DecodeHintType, Any> = mapOf(
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.CHARACTER_SET to "UTF-8",
    )

    fun decodeLuminance(
        yBytes: ByteArray,
        width: Int,
        height: Int,
        rowStride: Int = width,
    ): String? {
        if (width <= 0 || height <= 0 || rowStride < width) return null
        val compact = compactLuminanceRows(yBytes, width, height, rowStride) ?: return null
        val source = PlanarYUVLuminanceSource(
            compact,
            width,
            height,
            0,
            0,
            width,
            height,
            false,
        )
        return decodeSource(source)
    }

    fun decodeSource(source: LuminanceSource): String? = try {
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        reader.decode(bitmap, hints).text
    } catch (_: NotFoundException) {
        null
    } catch (_: Exception) {
        null
    } finally {
        reader.reset()
    }

    private fun compactLuminanceRows(
        yBytes: ByteArray,
        width: Int,
        height: Int,
        rowStride: Int,
    ): ByteArray? {
        val required = (height - 1) * rowStride + width
        if (yBytes.size < required) return null
        if (rowStride == width) return yBytes

        val compact = ByteArray(width * height)
        for (row in 0 until height) {
            System.arraycopy(yBytes, row * rowStride, compact, row * width, width)
        }
        return compact
    }
}

/**
 * CameraX [ImageAnalysis.Analyzer] extracting the Y luminance plane for [ZxingQrDecoder].
 */
class QrImageAnalyzer(
    private val decoder: ZxingQrDecoder = ZxingQrDecoder(),
    private val onQrDecoded: (String) -> Unit,
) : ImageAnalysis.Analyzer {

    override fun analyze(imageProxy: ImageProxy) {
        try {
            val plane = imageProxy.planes.firstOrNull() ?: return
            val buffer = plane.buffer
            val bytes = ByteArray(buffer.remaining())
            buffer.get(bytes)

            val text = decoder.decodeLuminance(
                yBytes = bytes,
                width = imageProxy.width,
                height = imageProxy.height,
                rowStride = plane.rowStride,
            )
            if (!text.isNullOrBlank()) {
                onQrDecoded(text)
            }
        } finally {
            imageProxy.close()
        }
    }
}
