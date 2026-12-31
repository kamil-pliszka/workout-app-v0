package com.pl.myworkoutapp.core

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlatformAdaptersTest {

    @Test
    fun platformReportsJvmAsNonMobile() {
        val platform = getPlatform()

        assertTrue(platform.name.startsWith("Java "))
        assertFalse(platform.isMobile())
    }

    @Test
    fun stringComparatorOrdersDistinctAsciiStrings() {
        val comparator = StringComparator()

        assertTrue(comparator.compare("alpha", "beta") < 0)
        assertTrue(comparator.compare("beta", "alpha") > 0)
        assertTrue(comparator.compare("same", "same") == 0)
    }

    @Test
    fun currentTimeMillisecondsIsNonNegativeAndMonotonic() {
        val first = currentTimeMilliseconds()
        val second = currentTimeMilliseconds()

        assertTrue(first >= 0L)
        assertTrue(second >= first)
    }
}
