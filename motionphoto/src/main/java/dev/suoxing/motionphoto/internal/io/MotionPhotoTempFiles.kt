package dev.suoxing.motionphoto.internal.io

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

internal object MotionPhotoTempFiles {
    fun resetCacheDirectory(
        cacheDir: File,
        name: String,
    ): File {
        return File(cacheDir, name).apply {
            mkdirs()
            listFiles()?.forEach(File::delete)
        }
    }

    fun createWorkingFile(
        cacheDir: File,
        directoryName: String,
        prefix: String,
        extension: String,
    ): File {
        val outputDir = File(cacheDir, directoryName).apply {
            mkdirs()
        }
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return File(
            outputDir,
            "${prefix}_${timestamp}_${UUID.randomUUID().toString().take(8)}.$extension",
        )
    }

    fun newMotionPhotoDisplayName(): String {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "MVIMG_${timestamp}_${UUID.randomUUID().toString().take(8)}_MP.jpg"
    }

    fun newExtractionFileId(): String = UUID.randomUUID().toString()
}
