package dev.suoxing.motionphoto

import android.content.Context
import android.net.Uri
import dev.suoxing.motionphoto.internal.parse.MotionPhotoParseEngine

/**
 * Public facade for Motion Photo inspection and extraction.
 */
object MotionPhotoParser {
    fun parse(
        context: Context,
        sourceUri: Uri,
    ): MotionPhotoParseResult {
        return MotionPhotoParseEngine.parse(context, sourceUri)
    }
}
