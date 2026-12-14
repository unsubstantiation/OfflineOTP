/**
 * The slice of `kotlin.test` a contract test may use, for the sandbox only.
 *
 * `ui-contract`'s `commonTest` is real Kotlin multiplatform test code: Gradle compiles it against
 * `kotlin-test` for the JVM, Android and both iOS targets. The sandbox has no Gradle and no JUnit, so it
 * compiles those same files against this instead — the annotations and the assertions, with the same
 * semantics and the same failure messages where it matters.
 *
 * Keep it a *subset*: a test that needs something absent here fails to compile in the sandbox, which is
 * the right outcome (add it here deliberately, and know what it means on four targets). Compiled with
 * `-Xallow-kotlin-package`, which is what lets a source outside the standard library declare a `kotlin.*`
 * package at all.
 */
package kotlin.test

import kotlin.contracts.ExperimentalContracts
import kotlin.contracts.contract
import kotlin.reflect.KClass

@Target(AnnotationTarget.FUNCTION)
annotation class Test

@Target(AnnotationTarget.FUNCTION)
annotation class Ignore

fun <T> assertEquals(expected: T, actual: T, message: String? = null) {
    if (expected != actual) {
        throw AssertionError((message?.plus("; ") ?: "") + "expected <$expected> but was <$actual>")
    }
}

fun <T> assertNotEquals(unexpected: T, actual: T, message: String? = null) {
    if (unexpected == actual) {
        throw AssertionError((message?.plus("; ") ?: "") + "did not expect <$actual>")
    }
}

fun assertEquals(expected: Double, actual: Double, absoluteTolerance: Double, message: String? = null) {
    if (kotlin.math.abs(expected - actual) > absoluteTolerance) {
        throw AssertionError(
            (message?.plus("; ") ?: "") + "expected <$expected> +/- $absoluteTolerance but was <$actual>"
        )
    }
}

fun assertEquals(expected: Float, actual: Float, absoluteTolerance: Float, message: String? = null) {
    if (kotlin.math.abs(expected - actual) > absoluteTolerance) {
        throw AssertionError(
            (message?.plus("; ") ?: "") + "expected <$expected> +/- $absoluteTolerance but was <$actual>"
        )
    }
}

fun assertTrue(actual: Boolean, message: String? = null) {
    if (!actual) throw AssertionError(message ?: "expected true")
}

fun assertFalse(actual: Boolean, message: String? = null) {
    if (actual) throw AssertionError(message ?: "expected false")
}

fun assertNull(actual: Any?, message: String? = null) {
    if (actual != null) throw AssertionError((message?.plus("; ") ?: "") + "expected null but was <$actual>")
}

@OptIn(ExperimentalContracts::class)
fun <T : Any> assertNotNull(actual: T?, message: String? = null): T {
    contract { returns() implies (actual != null) }
    if (actual == null) throw AssertionError(message ?: "expected a value")
    return actual
}

fun <T> assertSame(expected: T, actual: T, message: String? = null) {
    if (expected !== actual) throw AssertionError(message ?: "expected the same instance")
}

fun <T> assertNotSame(unexpected: T, actual: T, message: String? = null) {
    if (unexpected === actual) throw AssertionError(message ?: "expected a different instance")
}

fun <T> assertContentEquals(expected: Iterable<T>?, actual: Iterable<T>?, message: String? = null) {
    if (expected?.toList() != actual?.toList()) {
        throw AssertionError((message?.plus("; ") ?: "") + "expected <$expected> but was <$actual>")
    }
}

inline fun <reified T : Throwable> assertFailsWith(message: String? = null, block: () -> Unit): T {
    try {
        block()
    } catch (thrown: Throwable) {
        if (thrown is T) return thrown
        throw AssertionError((message?.plus("; ") ?: "") + "expected ${T::class.simpleName} but was $thrown")
    }
    throw AssertionError((message?.plus("; ") ?: "") + "expected ${T::class.simpleName} to be thrown")
}

fun fail(message: String? = null): Nothing = throw AssertionError(message ?: "failed")

/** Unused but present so a test naming the class type can resolve it, exactly as `kotlin.test` allows. */
typealias TestKClass = KClass<*>
