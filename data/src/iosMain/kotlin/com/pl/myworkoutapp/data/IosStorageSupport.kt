@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package com.pl.myworkoutapp.data

import com.pl.myworkoutapp.core.Log
import com.pl.myworkoutapp.domain.StorageSupport
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.coroutines.*
import platform.Foundation.*


class IosStorageSupport : StorageSupport {

    companion object {
        private val TAG = "IosStorageSupport"
    }

    private fun getDocumentsDir(): String {
        val paths = NSSearchPathForDirectoriesInDomains(
            NSDocumentDirectory,
            NSUserDomainMask,
            true
        )
        return paths.first() as String
    }

    private fun getCachesDir(): String {
        val paths = NSSearchPathForDirectoriesInDomains(
            NSCachesDirectory,
            NSUserDomainMask,
            true
        )
        return paths.first() as String
    }

    override suspend fun exists(path: String): Boolean = withContext(Dispatchers.IO) {
        NSFileManager.defaultManager.fileExistsAtPath(path)
    }

    override suspend fun logStorage() = withContext(Dispatchers.IO) {
        val fm = NSFileManager.defaultManager

        fun logDir(dir: String, name: String) {
            val contents = fm.contentsOfDirectoryAtPath(dir, null) ?: emptyList<Any>()

            contents.forEach { fileName ->
                val fullPath = "$dir/$fileName"
                val attributes = fm.attributesOfItemAtPath(fullPath, null)

                val size = (attributes?.get(NSFileSize) as? NSNumber)?.longValue ?: 0L
                val exists = fm.fileExistsAtPath(fullPath)

                println("File[$name]: $fileName, size: $size, exists: $exists")
            }
        }

        logDir(getDocumentsDir(), "Documents")
        logDir(getCachesDir(), "Caches")
    }

    override suspend fun cleanupTemporary() = withContext(Dispatchers.IO) {
        val cacheDir = getCachesDir()
        val fm = NSFileManager.defaultManager

        val contents = fm.contentsOfDirectoryAtPath(cacheDir, null) ?: return@withContext

        contents.forEach { fileName ->
            val fullPath = "$cacheDir/$fileName"
            fm.removeItemAtPath(fullPath, null)
        }
    }

    private fun standardizePath(path: String): String {
        val url = NSURL.fileURLWithPath(path)
        return url.URLByResolvingSymlinksInPath?.standardizedURL?.path
            ?: url.standardizedURL?.path
            ?: path
    }

    //flow już gwarantuje, że fromPath to realny lokalny tmp file
    override suspend fun copyTmpToFinal(fromPath: String, toFilename: String): String =
        withContext(Dispatchers.IO) {
            val documentsDir = getDocumentsDir()
            val finalPath = "$documentsDir/$toFilename"
            val finalUrl = NSURL.fileURLWithPath(finalPath)

            if (standardizePath(fromPath) == standardizePath(finalPath)) {
                Log.d(TAG, "Source and destination are identical, skipping copy: $finalPath")
                return@withContext finalPath
            }

            val fm = NSFileManager.defaultManager

            memScoped {
                val errorPtr = alloc<ObjCObjectVar<NSError?>>()

                if (!fm.fileExistsAtPath(finalPath)) {
                    errorPtr.value = null
                    val copied = fm.copyItemAtPath(fromPath, finalPath, errorPtr.ptr)
                    if (!copied) {
                        val reason = errorPtr.value?.localizedDescription ?: "unknown error"
                        Log.e(TAG, "Failed to copy file from $fromPath to $finalPath: $reason")
                        throw IllegalStateException(
                            "Failed to copy file from $fromPath to $finalPath: $reason"
                        )
                    }
                    Log.d(TAG, "Copied tmp file to: $finalPath")
                    return@withContext finalPath
                }

                // Atomowa podmiana istniejącego pliku: kopiujemy do pliku tymczasowego
                // w tym samym katalogu (aby nie modyfikować źródła i nie stracić starego pliku przy błędzie).
                val targetDirUrl = finalUrl.URLByDeletingLastPathComponent
                    ?: throw IllegalStateException("Cannot resolve parent directory for $finalPath")
                val targetName = finalUrl.lastPathComponent ?: toFilename
                val stagedUrl = targetDirUrl.URLByAppendingPathComponent(
                    ".$targetName.${NSUUID().UUIDString}.tmp"
                ) ?: throw IllegalStateException("Cannot build temporary file URL for $finalPath")
                val stagedPath = stagedUrl.path
                    ?: throw IllegalStateException("Cannot resolve temporary file path for $finalPath")

                errorPtr.value = null
                val staged = fm.copyItemAtPath(fromPath, stagedPath, errorPtr.ptr)
                if (!staged) {
                    val reason = errorPtr.value?.localizedDescription ?: "unknown error"
                    Log.e(TAG, "Failed to stage file from $fromPath to $stagedPath: $reason")
                    throw IllegalStateException(
                        "Failed to copy file from $fromPath to $finalPath: $reason"
                    )
                }

                errorPtr.value = null
                val replaced = fm.replaceItemAtURL(
                    originalItemURL = finalUrl,
                    withItemAtURL = stagedUrl,
                    backupItemName = null,
                    options = 0uL,
                    resultingItemURL = null,
                    error = errorPtr.ptr,
                )
                if (!replaced) {
                    val reason = errorPtr.value?.localizedDescription ?: "unknown error"
                    if (fm.fileExistsAtPath(stagedPath)) {
                        fm.removeItemAtPath(stagedPath, null)
                    }
                    Log.e(TAG, "Failed to replace file $finalPath with $fromPath: $reason")
                    throw IllegalStateException(
                        "Failed to replace file $finalPath with $fromPath: $reason"
                    )
                }
            }

            Log.d(TAG, "Replaced file at: $finalPath")
            finalPath
        }

    override suspend fun delete(path: String) = withContext(Dispatchers.IO) {
        val documentsDir = getDocumentsDir()
        val fm = NSFileManager.defaultManager

        if (!fm.fileExistsAtPath(path)) {
            Log.d(TAG, "File does not exist, skipping delete: $path")
            return@withContext
        }

        if (!fm.isDeletableFileAtPath(path)) {
            Log.e(TAG, "Cannot delete file: $path")
            return@withContext
        }

        val success = fm.removeItemAtPath(path, null)

        if (!success) {
            Log.e(TAG, "Failed to delete file: $path")
        } else {
            Log.d(TAG, "Deleted file: $path")
        }
    }
}