package dev.suoxing.motionphoto

import android.database.Cursor
import java.lang.reflect.Proxy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionPhotoParserTest {
    @Test
    fun `isMotionPhoto reads MediaStore XMP blob`() {
        val cursor = mediaStoreCursor(
            xmp = motionPhotoXmp.toByteArray(Charsets.UTF_8),
        )

        assertTrue(MotionPhotoParser.isMotionPhoto(cursor))
    }

    @Test
    fun `isMotionPhoto reads MediaStore XMP string`() {
        val cursor = mediaStoreCursor(xmp = motionPhotoXmp)

        assertTrue(MotionPhotoParser.isMotionPhoto(cursor))
    }

    @Test
    fun `isMotionPhoto returns false for a still image XMP row`() {
        val cursor = mediaStoreCursor(
            xmp = stillImageXmp.toByteArray(Charsets.UTF_8),
        )

        assertFalse(MotionPhotoParser.isMotionPhoto(cursor))
    }

    @Test
    fun `isMotionPhoto returns false when the XMP column is absent`() {
        val cursor = mediaStoreCursor(
            xmp = motionPhotoXmp.toByteArray(Charsets.UTF_8),
            includeXmpColumn = false,
        )

        assertFalse(MotionPhotoParser.isMotionPhoto(cursor))
    }

    private fun mediaStoreCursor(
        xmp: Any?,
        includeXmpColumn: Boolean = true,
    ): Cursor {
        return Proxy.newProxyInstance(
            Cursor::class.java.classLoader,
            arrayOf(Cursor::class.java),
        ) { _, method, args ->
            when (method.name) {
                "getColumnIndex" -> {
                    val columnName = args?.firstOrNull()
                    if (includeXmpColumn && columnName == "xmp") 0 else -1
                }

                "isNull" -> xmp == null
                "getType" -> when (xmp) {
                    null -> Cursor.FIELD_TYPE_NULL
                    is ByteArray -> Cursor.FIELD_TYPE_BLOB
                    is String -> Cursor.FIELD_TYPE_STRING
                    else -> Cursor.FIELD_TYPE_NULL
                }

                "getBlob" -> xmp as? ByteArray
                "getString" -> xmp as? String
                "toString" -> "MediaStoreCursorProxy"
                else -> error("Unexpected Cursor call: ${method.name}")
            }
        } as Cursor
    }

    private val motionPhotoXmp = """
        <x:xmpmeta xmlns:x="adobe:ns:meta/">
          <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
            <rdf:Description
              xmlns:GCamera="http://ns.google.com/photos/1.0/camera/"
              GCamera:MotionPhoto="1"
              GCamera:MotionPhotoVersion="1"
              GCamera:MicroVideoOffset="2048" />
          </rdf:RDF>
        </x:xmpmeta>
    """.trimIndent()

    private val stillImageXmp = """
        <x:xmpmeta xmlns:x="adobe:ns:meta/">
          <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
            <rdf:Description
              xmlns:GCamera="http://ns.google.com/photos/1.0/camera/"
              GCamera:MotionPhoto="0" />
          </rdf:RDF>
        </x:xmpmeta>
    """.trimIndent()
}
