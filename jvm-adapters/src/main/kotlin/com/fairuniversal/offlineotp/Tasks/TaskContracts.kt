package com.fairuniversal.offlineotp.Tasks

import com.fairuniversal.offlineotp.Utilities.JvmOperationLock

/** JVM synchronization adapter. Shared code owns task/session/cancellation/delivery decisions. */
class TaskController(val generation: Long) {
    private val lifecycle = TaskLifecycleController(generation, JvmOperationLock())
    fun snapshot(): TaskState = lifecycle.snapshot()
    fun start(): TaskStart = lifecycle.start()
    fun complete(completion: TaskCompletion): Boolean = lifecycle.complete(completion)
    fun cancel(reason: TaskCancellation): Boolean = lifecycle.cancel(reason)
    fun observeGeneration(current: Long) = lifecycle.observeGeneration(current)
    fun deliveryConsumed(): Boolean = lifecycle.deliveryConsumed()
    fun claimDelivery(): Boolean = lifecycle.claimDelivery()
}
