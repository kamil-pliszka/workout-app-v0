package com.pl.myworkoutapp.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CollectionExtensionsTest {

    @Test
    fun associateByUnique_preservesEncounterOrder() {
        val result = listOf("a", "bb", "ccc").associateByUnique { it.length }

        assertEquals(listOf(1, 2, 3), result.keys.toList())
        assertEquals("a", result[1])
        assertEquals("ccc", result[3])
    }

    @Test
    fun associateByUnique_rejectsDuplicateKeys() {
        assertFailsWith<IllegalArgumentException> {
            listOf("first", "other").associateByUnique { it.length }
        }
    }

    @Test
    fun safeCollectToMap_rejectsDuplicateKeys() {
        assertFailsWith<IllegalStateException> {
            listOf("first", "other").safeCollectToMap { it.length }
        }
    }
}
