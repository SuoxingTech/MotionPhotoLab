package dev.suoxing.motionphoto.internal.xmp

import org.junit.Assert.assertTrue
import org.junit.Test

class MotionPhotoVendorXmpBuilderTest {
    @Test
    fun `buildAlignedXmp injects canonical motion photo metadata`() {
        val result = MotionPhotoVendorXmpBuilder.buildAlignedXmp(
            currentXmp = """
                <x:xmpmeta xmlns:x="adobe:ns:meta/" x:xmptk="test">
                  <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
                    <rdf:Description xmlns:GCamera="http://ns.google.com/photos/1.0/camera/" />
                  </rdf:RDF>
                </x:xmpmeta>
            """.trimIndent(),
            videoLengthBytes = 12L,
            videoMimeType = "video/mp4",
            presentationTimestampUs = 456L,
            gainMapLengthBytes = 4,
            hdrgmVersion = "1.0",
        )

        assertTrue(result.contains("GCamera:MicroVideoOffset=\"12\""))
        assertTrue(result.contains("GCamera:MotionPhotoPresentationTimestampUs=\"456\""))
        assertTrue(result.contains("Item:Semantic=\"Primary\""))
        assertTrue(result.contains("Item:Semantic=\"GainMap\""))
        assertTrue(result.contains("Item:Semantic=\"MotionPhoto\""))
        assertTrue(result.contains("hdrgm:Version=\"1.0\""))
    }
}
