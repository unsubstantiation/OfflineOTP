package com.fairuniversal.offlineotp.Utilities

import com.fairuniversal.offlineotp.domain.ArgonLaneExecutor
import com.fairuniversal.offlineotp.domain.PortableArgon2id
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.ForkJoinPool

/** JVM lane-execution adapter for the Native-compatible common RFC 9106 implementation. */
object Argon2id {
    const val VERSION = PortableArgon2id.VERSION
    const val TYPE_ARGON2ID = PortableArgon2id.TYPE_ARGON2ID
    const val BLOCK_BYTES = PortableArgon2id.BLOCK_BYTES
    const val BLOCK_QWORDS = PortableArgon2id.BLOCK_QWORDS
    const val SYNC_POINTS = PortableArgon2id.SYNC_POINTS

    const val MIN_SALT_BYTES = PortableArgon2id.MIN_SALT_BYTES
    const val MIN_TAG_BYTES = PortableArgon2id.MIN_TAG_BYTES
    const val MAX_TAG_BYTES = PortableArgon2id.MAX_TAG_BYTES
    const val MAX_PARALLELISM = PortableArgon2id.MAX_PARALLELISM
    const val MAX_MEMORY_KIB = PortableArgon2id.MAX_MEMORY_KIB
    const val MAX_ITERATIONS = PortableArgon2id.MAX_ITERATIONS
    const val MAX_BLOCK_PASSES = PortableArgon2id.MAX_BLOCK_PASSES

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
