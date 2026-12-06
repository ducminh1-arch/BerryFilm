package com.berryfilm.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Saves captured JPEG photos (Pictures/BerryFilm) and recorded MP4 videos (Movies/BerryFilm)
 * cleanly into MediaStore using IS_PENDING on Android 10+ (API 29+).
 */
object MediaStoreSaver {

    private const val TAG = "MediaStoreSaver"
    private const val ALBUM_FOLDER = "BerryFilm"

    fun saveJpegPhoto(
        context: Context,
        jpegBytes: ByteArray,
        fileName: String
    ): Uri? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                savePhotoMediaStoreQPlus(context, jpegBytes, fileName)
            } else {
                savePhotoLegacy(context, jpegBytes, fileName)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save JPEG photo to MediaStore", e)
            null
        }
    }

    fun saveMp4Video(
        context: Context,
        sourceFile: File,
        fileName: String
    ): Uri? {
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            Log.e(TAG, "Video source file missing or empty: ${sourceFile.absolutePath}")
            return null
        }
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveVideoMediaStoreQPlus(context, sourceFile, fileName)
            } else {
                saveVideoLegacy(context, sourceFile, fileName)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save MP4 video to MediaStore", e)
            null
        }
    }

    private fun savePhotoMediaStoreQPlus(
        context: Context,
        jpegBytes: ByteArray,
        fileName: String
    ): Uri? {
        val resolver = context.contentResolver
        val relativePath = "${Environment.DIRECTORY_PICTURES}/$ALBUM_FOLDER"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, relativePath)
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values) ?: return null

        return try {
            val outStream = resolver.openOutputStream(uri)
            if (outStream == null) {
                resolver.delete(uri, null, null)
                return null
            }
            outStream.use { out ->
                out.write(jpegBytes)
                out.flush()
            }

            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            Log.i(TAG, "Saved JPEG photo to MediaStore ($relativePath/$fileName): $uri")
            uri
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    private fun saveVideoMediaStoreQPlus(
        context: Context,
        sourceFile: File,
        fileName: String
    ): Uri? {
        val resolver = context.contentResolver
        val relativePath = "${Environment.DIRECTORY_MOVIES}/$ALBUM_FOLDER"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, relativePath)
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }

        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values) ?: return null

        return try {
            val outStream = resolver.openOutputStream(uri)
            if (outStream == null) {
                resolver.delete(uri, null, null)
                return null
            }
            FileInputStream(sourceFile).use { input ->
                outStream.use { out ->
                    input.copyTo(out)
                    out.flush()
                }
            }

            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            Log.i(TAG, "Saved MP4 video to MediaStore ($relativePath/$fileName): $uri")
            uri
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    @Suppress("DEPRECATION")
    private fun savePhotoLegacy(
        context: Context,
        jpegBytes: ByteArray,
        fileName: String
    ): Uri? {
        val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val albumDir = File(picturesDir, ALBUM_FOLDER)
        if (!albumDir.exists() && !albumDir.mkdirs()) {
            Log.e(TAG, "Could not create album directory: ${albumDir.absolutePath}")
            return null
        }

        val outFile = File(albumDir, fileName)
        FileOutputStream(outFile).use { out ->
            out.write(jpegBytes)
            out.flush()
        }

        MediaScannerConnection.scanFile(
            context,
            arrayOf(outFile.absolutePath),
            arrayOf("image/jpeg"),
            null
        )
        Log.i(TAG, "Saved JPEG photo (legacy API < 29): ${outFile.absolutePath}")
        return Uri.fromFile(outFile)
    }

    @Suppress("DEPRECATION")
    private fun saveVideoLegacy(
        context: Context,
        sourceFile: File,
        fileName: String
    ): Uri? {
        val moviesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        val albumDir = File(moviesDir, ALBUM_FOLDER)
        if (!albumDir.exists() && !albumDir.mkdirs()) {
            Log.e(TAG, "Could not create Movies album directory: ${albumDir.absolutePath}")
            return null
        }

        val outFile = File(albumDir, fileName)
        FileInputStream(sourceFile).use { input ->
            FileOutputStream(outFile).use { out ->
                input.copyTo(out)
                out.flush()
            }
        }

        MediaScannerConnection.scanFile(
            context,
            arrayOf(outFile.absolutePath),
            arrayOf("video/mp4"),
            null
        )
        Log.i(TAG, "Saved MP4 video (legacy API < 29): ${outFile.absolutePath}")
        return Uri.fromFile(outFile)
    }
}
