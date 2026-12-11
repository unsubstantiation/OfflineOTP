package com.fairuniversal.offlineotp.desktop.control

import java.util.concurrent.Executor

/**
 * Deterministic worker for desktop tests: captures submitted tasks so a test can drain them
 * one at a time. Shared by the control tests that used to declare their own private copy.
 */
internal class ManualExecutor : Executor {
    val tasks = arrayListOf<Runnable>()
    override fun execute(command: Runnable) { tasks.add(command) }
    fun run() = tasks.removeAt(0).run()
    /** Same as [run]; reads better where the test drains a worker step. */
    fun runNext() = run()
}
