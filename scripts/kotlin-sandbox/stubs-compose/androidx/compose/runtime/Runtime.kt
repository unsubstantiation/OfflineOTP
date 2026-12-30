// Compose Multiplatform dependency stub: androidx.compose.runtime.
//
// These declarations exist so `ui-foundation/src/jvmHostMain` can be type-checked without the Compose
// artifacts, which the sandbox cannot download. The shapes mirror the real API closely enough that
// a call site which compiles here compiles in Gradle, but nothing executes: there is no composer,
// no snapshot state and no recomposition. This is a compile gate, not a runtime.
package androidx.compose.runtime

import kotlin.reflect.KProperty

@Target(AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY_GETTER, AnnotationTarget.TYPE)
@Retention(AnnotationRetention.BINARY)
annotation class Composable

@Target(AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY_GETTER)
@Retention(AnnotationRetention.BINARY)
annotation class ReadOnlyComposable

/** Marks a type as immutable, so the runtime can skip recomposing its consumers. Compile-only. */
@Target(AnnotationTarget.CLASS, AnnotationTarget.PROPERTY_GETTER)
@Retention(AnnotationRetention.BINARY)
annotation class Immutable

interface State<out T> {
    val value: T
}

interface MutableState<T> : State<T> {
    override var value: T
}

fun <T> mutableStateOf(value: T): MutableState<T> = object : MutableState<T> {
    override var value: T = value
}

fun <T> remember(calculation: () -> T): T = calculation()

fun <T> remember(vararg keys: Any?, calculation: () -> T): T = calculation()

fun LaunchedEffect(key1: Any?, block: suspend kotlinx.coroutines.CoroutineScope.() -> Unit) {
    // The real effect starts a coroutine; the stub does nothing.
}

@Composable
fun LaunchedEffect(key1: Any?, key2: Any?, block: suspend kotlinx.coroutines.CoroutineScope.() -> Unit) {
    // The real effect starts a coroutine; the stub does nothing.
}

/** The real API takes `vararg keys`; hosts with more than two dependencies are ordinary. */
@Composable
fun LaunchedEffect(vararg keys: Any?, block: suspend kotlinx.coroutines.CoroutineScope.() -> Unit) {
    // The real effect starts a coroutine; the stub does nothing.
}

fun DisposableEffect(key1: Any?, effect: DisposableEffectScope.() -> DisposableEffectResult) {
    // No-op in the gate.
}

class DisposableEffectScope {
    fun onDispose(onDisposeEffect: () -> Unit): DisposableEffectResult = DisposableEffectResult {}
}

class DisposableEffectResult(private val dispose: () -> Unit)

inline operator fun <T> State<T>.getValue(thisObj: Any?, property: KProperty<*>): T = value

inline operator fun <T> MutableState<T>.setValue(thisObj: Any?, property: KProperty<*>, value: T) {
    this.value = value
}

fun <T> rememberUpdatedState(newValue: T): State<T> = mutableStateOf(newValue)

/** Compile-only composition-local plumbing: `ForestTheme` provides the content colour. */
open class ProvidedValue<T>

open class CompositionLocal<T>(private val default: () -> T) {
    fun defaultValue(): T = default()

    /** The real one reads the nearest provider; there is no composer here, so it is the default. */
    val current: T @Composable @ReadOnlyComposable get() = default()
}

class ProvidableCompositionLocal<T>(default: () -> T) : CompositionLocal<T>(default) {
    infix fun provides(value: T): ProvidedValue<T> = ProvidedValue()
}

@Composable
fun CompositionLocalProvider(vararg values: ProvidedValue<*>, content: @Composable () -> Unit) {
    // The real provider installs the values for `content`; the stub has no composer.
}

fun <T> compositionLocalOf(default: () -> T): ProvidableCompositionLocal<T> = ProvidableCompositionLocal(default)

fun <T> staticCompositionLocalOf(default: () -> T): ProvidableCompositionLocal<T> = ProvidableCompositionLocal(default)
