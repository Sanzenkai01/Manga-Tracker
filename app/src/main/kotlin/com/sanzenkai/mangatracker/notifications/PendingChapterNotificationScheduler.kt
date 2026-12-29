package com.sanzenkai.mangatracker.notifications

fun interface PendingChapterNotificationScheduler {
    fun schedulePendingDelivery(delayMillis: Long)
}

object NoOpPendingChapterNotificationScheduler : PendingChapterNotificationScheduler {
    override fun schedulePendingDelivery(delayMillis: Long) = Unit
}
