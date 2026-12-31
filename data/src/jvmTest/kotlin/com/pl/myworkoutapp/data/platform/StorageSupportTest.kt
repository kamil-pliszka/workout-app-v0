package com.pl.myworkoutapp.data.platform

import com.pl.myworkoutapp.data.JvmStorageSupport
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StorageSupportTest {

    @Test
    fun existsAndDeleteOperateOnRequestedFile() = runBlocking {
        val directory = Files.createTempDirectory("workout-storage-test")
        val file = Files.createTempFile(directory, "image", ".jpg")
        val storage = JvmStorageSupport()

        try {
            assertTrue(storage.exists(file.toString()))

            storage.delete(file.toString())

            assertFalse(storage.exists(file.toString()))
        } finally {
            Files.deleteIfExists(file)
            Files.deleteIfExists(directory)
        }
    }
}
