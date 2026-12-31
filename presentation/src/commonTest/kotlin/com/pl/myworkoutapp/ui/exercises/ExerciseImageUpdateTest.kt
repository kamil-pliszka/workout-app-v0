package com.pl.myworkoutapp.ui.exercises

import com.pl.myworkoutapp.domain.StorageSupport
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class ExerciseImageUpdateTest {
    private class RecordingStorageSupport : StorageSupport {
        val operations = mutableListOf<String>()

        override suspend fun logStorage() = Unit
        override suspend fun cleanupTemporary() = Unit

        override suspend fun copyTmpToFinal(fromPath: String, toFilename: String): String {
            operations += "copy:$fromPath"
            return "/images/$toFilename"
        }

        override suspend fun exists(path: String): Boolean = true

        override suspend fun delete(path: String) {
            operations += "delete:$path"
        }
    }

    @Test
    fun replacementSavesRecordBeforeDeletingPreviousImage() = runBlocking {
        val storage = RecordingStorageSupport()

        val result = persistExerciseImageUpdate(
            storageSupport = storage,
            originalImagePath = "/images/old.jpg",
            selectedImagePath = "/tmp/new.jpg",
            imageChanged = true,
            newFileName = "new.jpg",
            persist = { imagePath ->
                storage.operations += "save:$imagePath"
                "saved"
            },
        )

        assertEquals("/images/new.jpg", result.imagePath)
        assertEquals("saved", result.savedValue)
        assertEquals(
            listOf("copy:/tmp/new.jpg", "save:/images/new.jpg", "delete:/images/old.jpg"),
            storage.operations,
        )
    }

    @Test
    fun failedReplacementSaveKeepsPreviousImageAndDeletesNewImage() = runBlocking {
        val storage = RecordingStorageSupport()
        val failure = IllegalStateException("record save failed")
        val thrown = try {
            persistExerciseImageUpdate(
                storageSupport = storage,
                originalImagePath = "/images/old.jpg",
                selectedImagePath = "/tmp/new.jpg",
                imageChanged = true,
                newFileName = "new.jpg",
                persist = { imagePath ->
                    storage.operations += "save:$imagePath"
                    throw failure
                },
            )
            null
        } catch (e: IllegalStateException) {
            e
        }

        assertSame(failure, thrown)
        assertEquals(
            listOf("copy:/tmp/new.jpg", "save:/images/new.jpg", "delete:/images/new.jpg"),
            storage.operations,
        )
    }

    @Test
    fun failedImageRemovalSaveKeepsPreviousImage() = runBlocking {
        val storage = RecordingStorageSupport()
        val failure = IllegalStateException("record save failed")
        val thrown = try {
            persistExerciseImageUpdate(
                storageSupport = storage,
                originalImagePath = "/images/old.jpg",
                selectedImagePath = null,
                imageChanged = true,
                newFileName = "unused.jpg",
                persist = { imagePath ->
                    storage.operations += "save:$imagePath"
                    throw failure
                },
            )
            null
        } catch (e: IllegalStateException) {
            e
        }

        assertSame(failure, thrown)
        assertEquals(listOf("save:null"), storage.operations)
    }
}
