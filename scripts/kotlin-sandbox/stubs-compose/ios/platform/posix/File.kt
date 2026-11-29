package platform.posix
const val EINTR = 4
const val O_RDONLY = 0
val errno = 0
fun open(path: String, flags: Int): Int = -1
fun close(fd: Int): Int = 0
fun read(fd: Int, address: Long, size: Long): Long = -1
