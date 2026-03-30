package dev.suoxing.motionphoto.internal.io

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import dev.suoxing.motionphoto.MotionPhotoComposeException
import dev.suoxing.motionphoto.MotionPhotoComposeResult

internal object MotionPhotoGalleryWriter {
    fun saveToGallery(
        context: Context,
        composeResult: MotionPhotoComposeResult,
    ): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, composeResult.displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_DCIM}/Camera",
            )
            put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis())
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val itemUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw MotionPhotoComposeException(
                "Failed to create the destination item in the system gallery.",
            )

        return try {
            resolver.openOutputStream(itemUri)?.use { output ->
                composeResult.motionPhotoFile.inputStream().use { input ->
                    input.copyTo(output)
                }
            } ?: throw MotionPhotoComposeException("Failed to write to the system gallery.")

            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(itemUri, values, null, null)
            itemUri
        } catch (error: Throwable) {
            resolver.delete(itemUri, null, null)
            throw error
        }
    }
}
