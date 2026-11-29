package kotlinx.cinterop
class Pinned<T>(val value: T)
fun <T, R> T.usePinned(block: (Pinned<T>) -> R): R = block(Pinned(this))
fun Pinned<ByteArray>.addressOf(index: Int): Long = index.toLong()
fun Int.convert(): Long = toLong()
