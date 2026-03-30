package dev.suoxing.motionphoto.internal.format

import org.junit.Assert.assertEquals
import org.junit.Test

class QuickTimeMp4RewriterTest {
    @Test
    fun `rebrand rewrites ftyp and patches stco offsets`() {
        val stco = box(
            "stco",
            byteArrayOf(
                0x00,
                0x00,
                0x00,
                0x00,
                0x00,
                0x00,
                0x00,
                0x01,
                0x00,
                0x00,
                0x00,
                0x64,
            ),
        )
        val source = box("ftyp", ascii("qt  ") + byteArrayOf(0x00, 0x00, 0x00, 0x00)) +
            box("moov", stco)

        val rewritten = QuickTimeMp4Rewriter.rebrand(source)

        assertEquals("ftyp", String(rewritten, 4, 4, Charsets.US_ASCII))
        assertEquals("mp42", String(rewritten, 8, 4, Charsets.US_ASCII))
        assertEquals(0x70, readInt(rewritten, 52))
    }

    private fun box(
        type: String,
        payload: ByteArray,
    ): ByteArray {
        val size = payload.size + 8
        return byteArrayOf(
            ((size ushr 24) and 0xFF).toByte(),
            ((size ushr 16) and 0xFF).toByte(),
            ((size ushr 8) and 0xFF).toByte(),
            (size and 0xFF).toByte(),
        ) + ascii(type) + payload
    }

    private fun ascii(value: String): ByteArray = value.toByteArray(Charsets.US_ASCII)

    private fun readInt(
        bytes: ByteArray,
        offset: Int,
    ): Int {
        return ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)
    }
}
