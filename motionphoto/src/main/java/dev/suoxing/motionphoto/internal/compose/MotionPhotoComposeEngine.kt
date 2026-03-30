package dev.suoxing.motionphoto.internal.compose

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.muxer.MuxerUtil
import dev.suoxing.motionphoto.MotionPhotoComposeException
import dev.suoxing.motionphoto.MotionPhotoComposeResult
import dev.suoxing.motionphoto.internal.io.MotionPhotoTempFiles
import dev.suoxing.motionphoto.internal.parse.MotionPhotoParseEngine
import dev.suoxing.motionphoto.internal.xmp.extractPreferredMotionPhotoXmp
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.channels.WritableByteChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object MotionPhotoComposeEngine {
    suspend fun compose(
        context: Context,
        imageUri: Uri,
        videoUri: Uri,
    ): MotionPhotoComposeResult {
        val outputDir = withContext(Dispatchers.IO) {
            MotionPhotoTempFiles.resetCacheDirectory(context.cacheDir, "motion-photo-compose")
        }
        val preparedImage = withContext(Dispatchers.IO) {
            MotionPhotoStillImagePreparer.prepare(context, imageUri, outputDir)
        }
        val preparedVideo = withContext(Dispatchers.IO) {
            MotionPhotoVideoPreparer.prepare(context, videoUri)
        }

        val displayName = MotionPhotoTempFiles.newMotionPhotoDisplayName()
        val composedFile = File(outputDir, displayName)

        withContext(Dispatchers.IO) {
            createMotionPhoto(
                preparedImage = preparedImage,
                preparedVideo = preparedVideo,
                composedFile = composedFile,
            )
        }

        val xmpPacket = withContext(Dispatchers.IO) {
            extractPreferredMotionPhotoXmp(composedFile.readBytes()).orEmpty()
        }
        val verificationResult = withContext(Dispatchers.IO) {
            MotionPhotoParseEngine.parse(context, Uri.fromFile(composedFile))
        }

        return MotionPhotoComposeResult(
            motionPhotoFile = composedFile,
            displayName = displayName,
            sourceImageMimeType = preparedImage.sourceMimeType,
            imageMimeType = "image/jpeg",
            sourceImageHasGainMap = preparedImage.sourceHasGainMap,
            outputImageHasGainMap = preparedImage.outputHasGainMap,
            imageProcessingDescription = preparedImage.processingDescription,
            sourceVideoMimeType = preparedVideo.sourceMimeType,
            videoMimeType = preparedVideo.outputMimeType,
            videoProcessingDescription = preparedVideo.processingDescription,
            preparedVideoFile = preparedVideo.preparedFile,
            totalBytes = composedFile.length().toInt(),
            xmpPacket = xmpPacket,
            verificationResult = verificationResult,
        )
    }

    @OptIn(UnstableApi::class)
    private fun createMotionPhoto(
        preparedImage: PreparedImage,
        preparedVideo: PreparedVideo,
        composedFile: File,
    ) {
        FileInputStream(preparedImage.preparedFile).use { imageInputStream ->
            FileInputStream(preparedVideo.preparedFile).use { videoInputStream ->
                FileOutputStream(composedFile).channel.use { outputChannel ->
                    createMotionPhotoWithMedia3(
                        imageInputStream = imageInputStream,
                        imagePresentationTimestampUs = preparedVideo.presentationTimestampUs,
                        videoInputStream = videoInputStream,
                        videoContainerMimeType = preparedVideo.outputMimeType,
                        outputChannel = outputChannel,
                    )
                }
            }
        }

        MotionPhotoJpegEditor.alignVendorCompatibleMotionPhotoXmp(
            motionPhotoFile = composedFile,
            videoLengthBytes = preparedVideo.preparedFile.length(),
            videoMimeType = preparedVideo.outputMimeType,
            presentationTimestampUs = preparedVideo.oplusPresentationTimestampUs,
            ultraHdrInfo = preparedImage.ultraHdrInfo,
        )
        MotionPhotoJpegEditor.alignWechatCompatibleJpegHeaders(
            motionPhotoFile = composedFile,
            videoLengthBytes = preparedVideo.preparedFile.length(),
        )
    }

    @OptIn(UnstableApi::class)
    private fun createMotionPhotoWithMedia3(
        imageInputStream: FileInputStream,
        imagePresentationTimestampUs: Long,
        videoInputStream: FileInputStream,
        videoContainerMimeType: String,
        outputChannel: WritableByteChannel,
    ) {
        try {
            MuxerUtil.createMotionPhotoFromJpegImageAndBmffVideo(
                imageInputStream,
                imagePresentationTimestampUs,
                videoInputStream,
                videoContainerMimeType,
                outputChannel,
            )
        } catch (error: Exception) {
            throw MotionPhotoComposeException(
                "Media3 Motion Photo packaging failed: ${error.message ?: "Unknown error"}",
            )
        }
    }
}
