package dev.suoxing.motionphoto.internal.parse

import dev.suoxing.motionphoto.ContainerItem
import dev.suoxing.motionphoto.MetadataSource
import dev.suoxing.motionphoto.XmpSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MotionPhotoSegmentExtractorTest {
    @Test
    fun `extract reads container directory segments with gain map`() {
        val image = jpegBytes()
        val gainMap = jpegBytes()
        val video = mp4Bytes()
        val source = image + gainMap + video
        val xmp = XmpSummary(
            motionPhotoFlag = 1,
            motionPhotoVersion = 1,
            presentationTimestampUs = 123L,
            microVideoOffset = null,
            items = listOf(
                ContainerItem("Primary", "image/jpeg", 0, 0),
                ContainerItem("GainMap", "image/jpeg", gainMap.size, null),
                ContainerItem("MotionPhoto", "video/mp4", video.size, 0),
            ),
        )

        val extraction = MotionPhotoSegmentExtractor.extract(source, xmp)

        assertEquals(MetadataSource.CONTAINER_DIRECTORY, extraction.metadataSource)
        assertEquals(image.size, extraction.image.bytes.size)
        assertEquals(video.size, extraction.video.bytes.size)
        assertEquals(image.size + gainMap.size, extraction.video.startOffset)
        assertNotNull(extraction.gainMap)
    }

    @Test
    fun `extract reads legacy micro video offset`() {
        val image = jpegBytes()
        val video = mp4Bytes()
        val source = image + video
        val xmp = XmpSummary(
            motionPhotoFlag = 1,
            motionPhotoVersion = 1,
            presentationTimestampUs = 123L,
            microVideoOffset = video.size,
            items = emptyList(),
        )

        val extraction = MotionPhotoSegmentExtractor.extract(source, xmp)

        assertEquals(MetadataSource.LEGACY_MICRO_VIDEO_OFFSET, extraction.metadataSource)
        assertEquals(image.size, extraction.video.startOffset)
        assertNull(extraction.gainMap)
    }

    private fun jpegBytes(): ByteArray {
        return byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte())
    }

    private fun mp4Bytes(): ByteArray {
        return byteArrayOf(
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
    }
}
