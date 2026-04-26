package dev.suoxing.motionphoto.internal.xmp

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionPhotoXmpTest {
    @Test
    fun `isMotionPhotoXmp accepts canonical Google motion photo metadata`() {
        assertTrue(
            isMotionPhotoXmp(
                """
                    <x:xmpmeta xmlns:x="adobe:ns:meta/">
                      <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
                        <rdf:Description
                          xmlns:GCamera="http://ns.google.com/photos/1.0/camera/"
                          GCamera:MotionPhoto="1" />
                      </rdf:RDF>
                    </x:xmpmeta>
                """.trimIndent(),
            ),
        )
    }

    @Test
    fun `isMotionPhotoXmp accepts container directory motion photo metadata`() {
        assertTrue(
            isMotionPhotoXmp(
                """
                    <x:xmpmeta xmlns:x="adobe:ns:meta/">
                      <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
                        <rdf:Description>
                          <Container:Directory
                            xmlns:Container="http://ns.google.com/photos/1.0/container/"
                            xmlns:Item="http://ns.google.com/photos/1.0/container/item/">
                            <rdf:Seq>
                              <rdf:li Item:Semantic="Primary" Item:Mime="image/jpeg" />
                              <rdf:li Item:Semantic="MotionPhoto" Item:Mime="video/mp4" />
                            </rdf:Seq>
                          </Container:Directory>
                        </rdf:Description>
                      </rdf:RDF>
                    </x:xmpmeta>
                """.trimIndent(),
            ),
        )
    }

    @Test
    fun `isMotionPhotoXmp rejects disabled motion photo metadata`() {
        assertFalse(
            isMotionPhotoXmp(
                """
                    <x:xmpmeta xmlns:x="adobe:ns:meta/">
                      <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
                        <rdf:Description
                          xmlns:GCamera="http://ns.google.com/photos/1.0/camera/"
                          GCamera:MotionPhoto="0" />
                      </rdf:RDF>
                    </x:xmpmeta>
                """.trimIndent(),
            ),
        )
    }
}
