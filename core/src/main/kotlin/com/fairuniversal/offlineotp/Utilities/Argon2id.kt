package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.ArgonLaneExecutor
import com.fairuniversal.offlineotp.domain.PortableArgon2id
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.ForkJoinPool

/** JVM lane-execution adapter for the Native-compatible common RFC 9106 implementation. */
object Argon2id {
    const val VERSION = 0x13
    const val TYPE_ARGON2ID = 2
    const val BLOCK_BYTES = 1024
    const val BLOCK_QWORDS = 128
    const val SYNC_POINTS = 4

    const val MIN_SALT_BYTES = 8
    const val MIN_TAG_BYTES = 4
    const val MAX_TAG_BYTES = 1024
    const val MAX_PARALLELISM = com.fairuniversal.offlineotp.domain.KdfPolicy.MAX_PARALLELISM
    const val MAX_MEMORY_KIB = com.fairuniversal.offlineotp.domain.KdfPolicy.MAX_MEMORY_KIB
    const val MAX_ITERATIONS = com.fairuniversal.offlineotp.domain.KdfPolicy.MAX_ARGON_ITERATIONS
    const val MAX_BLOCK_PASSES = com.fairuniversal.offlineotp.domain.KdfPolicy.MAX_BLOCK_PASSES

    private val engine = PortableArgon2id(ArgonLaneExecutor { lanes, operation ->
        // invokeAll waits for every lane, including when another lane fails, before memory is wiped.
        val futures = ForkJoinPool.commonPool().invokeAll((0 until lanes).map { lane -> Callable { operation(lane) } })
        for (future in futures) {
            try { future.get() } catch (error: ExecutionException) {
                val cause = error.cause
                if (cause is RuntimeException) throw cause
                if (cause is Error) throw cause
                throw IllegalStateException("Argon2id lane execution failed", cause)
            }
        }
    })

    @JvmStatic @JvmOverloads
    fun deriveFromPassword(password: String?, salt: ByteArray?, memoryKiB: Int = Constants.ARGON2_MEMORY_KIB,
        iterations: Int = Constants.ARGON2_ITERATIONS, parallelism: Int = Constants.ARGON2_PARALLELISM,
        tagLength: Int = Constants.ARGON2_HASH_LENGTH): ByteArray =
        engine.deriveFromPassword(password, salt, memoryKiB, iterations, parallelism, tagLength)

    @JvmStatic @JvmOverloads
    fun derive(password: ByteArray?, salt: ByteArray?, memoryKiB: Int, iterations: Int, parallelism: Int,
        tagLength: Int, secret: ByteArray = ByteArray(0), associatedData: ByteArray = ByteArray(0)): ByteArray =
        engine.derive(password, salt, memoryKiB, iterations, parallelism, tagLength, secret, associatedData)

    @JvmStatic
    fun validateParameters(password: ByteArray?, salt: ByteArray?, memoryKiB: Int, iterations: Int,
        parallelism: Int, tagLength: Int) = engine.validateParameters(password, salt, memoryKiB, iterations, parallelism, tagLength)
}
