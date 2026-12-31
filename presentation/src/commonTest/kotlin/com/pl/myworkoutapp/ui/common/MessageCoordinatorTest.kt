package com.pl.myworkoutapp.ui.common

import kotlin.test.Test
import kotlin.test.assertTrue

class MessageCoordinatorTest {

    @Test
    fun send_doesNotReplayMessageToLaterSubscribers() {
        val coordinator = MessageCoordinator()

        coordinator.success(UiText.DynamicString("Saved"))

        assertTrue(coordinator.messages.replayCache.isEmpty())
    }
}
