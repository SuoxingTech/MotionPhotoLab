package dev.suoxing.motionphoto

import android.content.Context
import android.net.Uri
import dev.suoxing.motionphoto.internal.compose.MotionPhotoComposeEngine
import dev.suoxing.motionphoto.internal.io.MotionPhotoGalleryWriter

/**
 * Public facade for Motion Photo creation.
 *
 * The public API stays intentionally small while the implementation is split into
 * internal preparation, packaging, metadata, and persistence components.
 */
object MotionPhotoComposer {
    suspend fun compose(
        context: Context,
        imageUri: Uri,
        videoUri: Uri,
    ): MotionPhotoComposeResult {
        return MotionPhotoComposeEngine.compose(context, imageUri, videoUri)
    }

    fun saveToGallery(
        context: Context,
        composeResult: MotionPhotoComposeResult,
    ): Uri {
        return MotionPhotoGalleryWriter.saveToGallery(context, composeResult)
    }
}
