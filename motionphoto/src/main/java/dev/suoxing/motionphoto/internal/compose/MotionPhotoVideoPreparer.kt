package dev.suoxing.motionphoto.internal.compose

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.media3.common.MimeTypes
import dev.suoxing.motionphoto.MotionPhotoComposeException
import dev.suoxing.motionphoto.internal.format.MotionPhotoMimeSniffer
import dev.suoxing.motionphoto.internal.format.QuickTimeMp4Rewriter
import dev.suoxing.motionphoto.internal.format.VIDEO_QUICKTIME
import dev.suoxing.motionphoto.internal.format.indexOfSubarray
import dev.suoxing.motionphoto.internal.io.MotionPhotoTempFiles
import java.io.File

internal object MotionPhotoVideoPreparer {
    private val appleLivePhotoMarkers = listOf(
        "com.apple.quicktime.live-photo-info".toByteArray(Charsets.US_ASCII),
        "com.apple.quicktime.still-image-time".toByteArray(Charsets.US_ASCII),
        "com.apple.quicktime.live-photo-still-image-transform".toByteArray(Charsets.US_ASCII),
    )

    fun prepare(
        context: Context,
        videoUri: Uri,
    ): PreparedVideo {
        return when (val sourceMimeType = MotionPhotoMimeSniffer.sniffVideoMimeType(context, videoUri)) {
            MimeTypes.VIDEO_MP4 -> {
                val copiedFile = copySourceVideo(context, videoUri, "mp4")
                PreparedVideo(
                    sourceMimeType = sourceMimeType,
                    outputMimeType = MimeTypes.VIDEO_MP4,
                    processingDescription = "Reuse the original MP4 as-is",
                    preparedFile = copiedFile,
                    presentationTimestampUs = resolvePresentationTimestampUs(context, videoUri, copiedFile),
                    oplusPresentationTimestampUs = resolveOplusPresentationTimestampUs(copiedFile),
                )
            }

            VIDEO_QUICKTIME -> {
                val copiedFile = copySourceVideo(context, videoUri, "mov")
                val preparedFile = if (containsAppleLivePhotoMetadata(copiedFile.readBytes())) {
                    rewriteAppleQuickTimeToMp4(context, copiedFile)
                } else {
                    copiedFile
                }
                val outputMimeType = if (preparedFile == copiedFile) {
                    VIDEO_QUICKTIME
                } else {
                    MimeTypes.VIDEO_MP4
                }
                val processingDescription = if (preparedFile == copiedFile) {
                    "Reuse the original MOV as-is"
                } else {
                    "Rewrite to MP4 in a WeChat-style path (preserving the Apple metadata track)"
                }
                PreparedVideo(
                    sourceMimeType = sourceMimeType,
                    outputMimeType = outputMimeType,
                    processingDescription = processingDescription,
                    preparedFile = preparedFile,
                    presentationTimestampUs = resolvePresentationTimestampUs(context, videoUri, preparedFile),
                    oplusPresentationTimestampUs = resolveOplusPresentationTimestampUs(preparedFile),
                )
            }

            else -> {
                throw MotionPhotoComposeException(
                    "Only BMFF video containers are supported right now, meaning MP4 or QuickTime/MOV. Detected video type: $sourceMimeType",
                )
            }
        }
    }

    private fun containsAppleLivePhotoMetadata(bytes: ByteArray): Boolean {
        return appleLivePhotoMarkers.any { marker -> indexOfSubarray(bytes, marker) != -1 }
    }

    private fun copySourceVideo(
        context: Context,
        videoUri: Uri,
        extension: String,
    ): File {
        return MotionPhotoTempFiles.createWorkingFile(
            cacheDir = context.cacheDir,
            directoryName = "motion-photo-work",
            prefix = "motion-photo-video",
            extension = extension,
        ).apply {
            context.contentResolver.openInputStream(videoUri)?.use { input ->
                outputStream().use(input::copyTo)
            } ?: throw MotionPhotoComposeException("Failed to read the video file.")
        }
    }

    private fun rewriteAppleQuickTimeToMp4(
        context: Context,
        sourceFile: File,
    ): File {
        val rewrittenBytes = QuickTimeMp4Rewriter.rebrand(sourceFile.readBytes())
        return MotionPhotoTempFiles.createWorkingFile(
            cacheDir = context.cacheDir,
            directoryName = "motion-photo-work",
            prefix = "motion-photo-video",
            extension = "mp4",
        ).apply {
            writeBytes(rewrittenBytes)
        }
    }

    private fun resolvePresentationTimestampUs(
        context: Context,
        sourceVideoUri: Uri,
        preparedFile: File,
    ): Long {
        return runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(preparedFile.absolutePath)
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
                    ?: run {
                        retriever.setDataSource(context, sourceVideoUri)
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                    }
                    ?: return@runCatching 0L
                durationMs * 1_000 / 2
            } finally {
                retriever.release()
            }
        }.getOrDefault(0L)
    }

    private fun resolveOplusPresentationTimestampUs(preparedFile: File): Long {
        val bytes = preparedFile.readBytes()
        return if (containsAppleLivePhotoMetadata(bytes)) {
            0L
        } else {
            resolveMidpointPresentationTimestampUs(preparedFile)
        }
    }

    private fun resolveMidpointPresentationTimestampUs(preparedFile: File): Long {
        return runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(preparedFile.absolutePath)
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
                    ?: return@runCatching 0L
                durationMs * 1_000 / 2
            } finally {
                retriever.release()
            }
        }.getOrDefault(0L)
    }
}
