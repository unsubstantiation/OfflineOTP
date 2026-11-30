// Compile-only Android metadata cursor. No rows or provider behavior are simulated here.
package android.database

class MatrixCursor(columns: Array<out String>) : Cursor {
    fun addRow(values: Iterable<*>) { throw UnsupportedOperationException("cursor compile stub") }
    override fun moveToFirst() = false
    override fun moveToNext() = false
    override fun getColumnIndex(columnName: String?) = -1
    override fun getColumnIndexOrThrow(columnName: String?) = -1
    override fun getString(columnIndex: Int): String? = null
    override fun getInt(columnIndex: Int) = 0
    override fun isNull(columnIndex: Int) = true
    override fun close() {}
}
