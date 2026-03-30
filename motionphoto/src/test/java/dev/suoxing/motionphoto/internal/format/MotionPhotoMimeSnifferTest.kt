package dev.suoxing.motionphoto.internal.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MotionPhotoMimeSnifferTest {
    @Test
    fun `inferHeaderImageMime detects jpeg and heic`() {
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x00, 0x00)
        val heic = byteArrayOf(
            0x00,
            0x00,
            0x00,
            0x18,
            'f'.code.toByte(),
            't'.code.toByte(),
            'y'.code.toByte(),
            'p'.code.toByte(),
            'h'.code.toByte(),
            'e'.code.toByte(),
            'i'.code.toByte(),
            'c'.code.toByte(),
        )

        assertEquals("image/jpeg", MotionPhotoMimeSniffer.inferHeaderImageMime(jpeg))
        assertEquals("image/heic", MotionPhotoMimeSniffer.inferHeaderImageMime(heic))
        assertNull(MotionPhotoMimeSniffer.inferHeaderImageMime(byteArrayOf(0x01, 0x02, 0x03)))
    }

    @Test
    fun `inferSecondaryMime detects embedded mp4`() {
        val bytes = byteArrayOf(
            0x00,
            0x00,
            0x00,
            0x00,
            0x00,
            0x00,
            0x00,
            0x0C,
            'f'.code.toByte(),
            't'.code.toByte(),
            'y'.code.toByte(),
            'p'.code.toByte(),
            'm'.code.toByte(),
            'p'.code.toByte(),
            '4'.code.toByte(),
            '2'.code.toByte(),
        )

        assertEquals("video/mp4", MotionPhotoMimeSniffer.inferSecondaryMime(bytes, 4))
    }
}
