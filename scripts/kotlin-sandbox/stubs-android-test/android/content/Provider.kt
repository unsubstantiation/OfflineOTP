// Compile-only Android provider API. Never executes Binder, provider I/O or instrumentation.
package android.content

import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.database.Cursor

open class ContextWrapper(private val base: Context) : Context() {
    override fun getApplicationContext(): Context = base.getApplicationContext()
    override fun getSharedPreferences(name: String, mode: Int) = base.getSharedPreferences(name, mode)
    override fun getCacheDir() = base.getCacheDir()
}
class ContentValues
abstract class ContentProvider {
    fun getContext(): Context? = throw UnsupportedOperationException("provider compile stub")
    abstract fun onCreate(): Boolean
    open fun call(method: String, arg: String?, extras: Bundle?): Bundle? = null
    open fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? = null
    abstract fun getType(uri: Uri): String?
    abstract fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor?
    abstract fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int
    abstract fun insert(uri: Uri, values: ContentValues?): Uri?
    abstract fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int
}
