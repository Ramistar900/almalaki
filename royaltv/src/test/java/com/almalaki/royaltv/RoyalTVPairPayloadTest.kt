package com.almalaki.royaltv

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoyalTVPairPayloadTest {

    private val sample = RoyalTVPairPayload(
        deviceId = "abc-123",
        deviceName = "شاشة الصالة",
        host = "192.168.1.20",
        port = 39875
    )

    @Test
    fun encodeThenDecodeKeepsEveryField() {
        val decoded = RoyalTVPairPayload.decode(sample.encode())
        assertEquals(sample, decoded)
    }

    @Test
    fun rejectsTextThatIsNotAPairingCode() {
        assertNull(RoyalTVPairPayload.decode("https://example.com"))
        assertNull(RoyalTVPairPayload.decode("royaltv://pair?id=x&name=y"))
        assertNull(RoyalTVPairPayload.decode("royaltv://pair?host=10.0.0.1&port=99999"))
        assertNull(RoyalTVPairPayload.decode("royaltv://pair?host=10.0.0.1&port=abc"))
    }

    @Test
    fun qrCodeCarriesThePayloadThroughZxing() {
        val payload = sample.encode()
        val size = 480
        val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, size, size)
        // نحوّل المصفوفة إلى إطار سطوع كما تفعل الكاميرا، ثم نقرأه بنفس منطق التطبيق.
        val luminance = ByteArray(size * size)
        for (y in 0 until size) for (x in 0 until size) {
            luminance[y * size + x] = if (matrix.get(x, y)) 0 else 0xFF.toByte()
        }
        val source = PlanarYUVLuminanceSource(luminance, size, size, 0, 0, size, size, false)
        val reader = MultiFormatReader().apply {
            setHints(mapOf(DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)))
        }
        val text = reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
        assertEquals(sample, RoyalTVPairPayload.decode(text))
    }
}
