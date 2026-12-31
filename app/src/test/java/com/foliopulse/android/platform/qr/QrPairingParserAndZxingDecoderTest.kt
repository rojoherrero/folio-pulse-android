package com.foliopulse.android.platform.qr

import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrPairingParserAndZxingDecoderTest {

    private val validFingerprint = "a".repeat(64)
    private val validToken = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789abcdef0"
    private val validUri =
        "foliopulse://pair?v=1&id=550e8400-e29b-41d4-a716-446655440000" +
            "&fp=$validFingerprint&tok=$validToken&port=47832" +
            "&ips=192.168.1.42%2C10.0.0.8&name=Linux%20Desktop"

    @Test
    fun parsesValidPairingUriAndRejectsInvalidOrNonLanUris() {
        val result = QrPairingParser.parse(validUri)
        assertTrue(result is QrPairingParseResult.Valid)
        val preview = (result as QrPairingParseResult.Valid).preview
        assertEquals("550e8400-e29b-41d4-a716-446655440000", preview.deviceId)
        assertEquals("Linux Desktop", preview.deviceName)
        assertEquals(47832, preview.port)
        assertEquals(listOf("192.168.1.42", "10.0.0.8"), preview.lanIps)

        val invalidCases = listOf(
            "https://example.com",
            validUri.replace("v=1", "v=2"),
            validUri.replace("fp=$validFingerprint", "fp=1234"),
            validUri.replace("tok=$validToken", "tok=short"),
            validUri.replace("port=47832", "port=0"),
            validUri.replace("192.168.1.42%2C10.0.0.8", "8.8.8.8"),
            validUri.replace("192.168.1.42%2C10.0.0.8", "127.0.0.1"),
            "foliopulse://pair?v=1&name=%ZZ",
        )
        for (bad in invalidCases) {
            assertTrue("Expected invalid QR for: $bad", QrPairingParser.parse(bad) is QrPairingParseResult.Invalid)
        }
    }

    @Test
    fun zxingDecoderDecodesGeneratedQrLuminanceWithPaddedRowStride() {
        val size = 256
        val matrix = QRCodeWriter().encode(validUri, BarcodeFormat.QR_CODE, size, size)
        val rowStride = size + 16
        val yBytes = ByteArray(rowStride * size) { 0xFF.toByte() }
        for (y in 0 until size) {
            for (x in 0 until size) {
                yBytes[y * rowStride + x] = if (matrix[x, y]) 0x00 else 0xFF.toByte()
            }
        }

        val decoder = ZxingQrDecoder()
        val decoded = decoder.decodeLuminance(yBytes, size, size, rowStride)
        assertEquals(validUri, decoded)
        assertTrue(QrPairingParser.parse(decoded!!) is QrPairingParseResult.Valid)

        // Blank white frame must return null cleanly.
        val blank = ByteArray(64 * 64) { 0xFF.toByte() }
        assertNull(decoder.decodeLuminance(blank, 64, 64, 64))
    }
}
