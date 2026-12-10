/*
 * Copyright (C) 2017-2020 Jakob Nixdorf
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package com.fairuniversal.offlineotp.Activities

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.AboutFlavorLinks
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.applySpecialFeatures
import com.fairuniversal.offlineotp.ui.AndroidAboutStrings
import com.fairuniversal.offlineotp.ui.portable.PortablePageChrome
import com.fairuniversal.offlineotp.ui.vault.SharedNavigationStrings
import com.fairuniversal.offlineotp.ui.host.AboutScreenComposeView
import com.fairuniversal.offlineotp.ui.host.DeleteConfirmationComposeView
import com.fairuniversal.offlineotp.ui.portable.PortableLibraryNotice
import com.fairuniversal.offlineotp.ui.vault.AboutLibraries
import com.fairuniversal.offlineotp.ui.vault.AboutLinkTrust
import com.fairuniversal.offlineotp.ui.vault.SharedFeedback
import org.json.JSONArray
import org.json.JSONObject

/**
 * The About page, drawn over the vault frame instead of in a window of its own.
 *
 * The page body is the shared `AboutScreenComposeView`; what used to live in a second activity is
 * the build metadata this platform reads (the generated version and the AboutLibraries JSON), the
 * external link intents, the version-tap celebration and the special-features confirmation. All of
 * that stays here, and the host only adds the page to the frame's content and takes it down again.
 */
class AboutPageHost(
    private val activity: Activity,
    private val container: ViewGroup
) : VaultPageHost {
    private var closed = false
    private var confirmation: DeleteConfirmationComposeView? = null
    private var taps = 0
    private var lastTap = 0L
    private var page: AboutScreenComposeView? = null
    private val feedbackHandler = Handler(Looper.getMainLooper())
    private var feedbackExpiry: Runnable? = null

    /** Whether the page is on screen; opening it twice must not stack another copy. */
    override val isOpen: Boolean get() = page != null

    /** Builds the page from this build's metadata and puts it over the frame's content. */
    fun open() {
        if (page != null || activity.isFinishing()) return
        val version = try {
            activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).versionName ?: ""
        } catch (_: android.content.pm.PackageManager.NameNotFoundException) { "" }
        val libraries = try {
            activity.resources.openRawResource(R.raw.aboutlibraries).bufferedReader(Charsets.UTF_8).use {
                parseLibraryNotices(it.readText().ifBlank { "{}" }) + AboutLibraries.interFont
            }
        } catch (_: Exception) {
            // Never silently substitute a generic catalog for this build's generated notices.
            listOf(PortableLibraryNotice("Library notices unavailable",
                "Please consult the source distribution for this build."), AboutLibraries.interFont)
        }
        val view = AboutScreenComposeView(activity, version, libraries, AboutFlavorLinks.extras(),
            onOpenLink = ::openLink, onVersionTap = ::versionTap, onClose = { close() },
            strings = AndroidAboutStrings.of(activity),
            navigation = SharedNavigationStrings(
                back = PortablePageChrome.navigationBack(com.fairuniversal.offlineotp.ui.AndroidLocale.of(activity))))
        container.addView(view, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        page = view
    }

    /** Takes the page down: its confirmation, its feedback timer and the view itself. */
    override fun close() {
        if (page == null) return
        closed = true
        confirmation?.dismiss()
        confirmation = null
        clearFeedback()
        page?.close()
        page?.let { container.removeView(it) }
        page = null
    }

    private fun clearFeedback() {
        feedbackExpiry?.let { feedbackHandler.removeCallbacks(it) }
        feedbackExpiry = null
    }

    private fun showFeedback(message: String) {
        if (closed || activity.isFinishing()) return
        val host = page ?: return
        clearFeedback()
        val revision = host.showNotice(message)
        val expiry = Runnable { host.dismissNotice(revision) }
        feedbackExpiry = expiry
        feedbackHandler.postDelayed(expiry, SharedFeedback.DURATION_MS)
    }

    /** Opens a link in whatever handles it, or copies it when this device has nothing that does. */
    private fun openLink(url: String): Boolean {
        if (closed || activity.isFinishing()) return false
        // The catalog is the whole truth about where an About link may lead; a build may also
        // render its own flavor extras (F-Droid donations), which it trusts for the same reason —
        // shipping them is the vetting. Every other URL is refused, exactly as for catalog links.
        if (!AboutLinkTrust.isKnownLink(url)
            && !(AboutLinkTrust.isWebUrl(url) && AboutFlavorLinks.extras().any { it.url == url }))
            return false
        try { activity.startActivity(Intent(Intent.ACTION_VIEW).apply { data = Uri.parse(url) }) }
        catch (_: ActivityNotFoundException) {
            val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return false
            clipboard.setPrimaryClip(ClipData.newPlainText(activity.getString(R.string.app_name), url))
            showFeedback(activity.getString(R.string.about_toast_copied_to_clipboard))
        }
        return true
    }

    private fun versionTap() {
        if (closed || activity.isFinishing()) return
        val now = System.currentTimeMillis()
        taps = if (now - lastTap < 500) taps + 1 else 0
        lastTap = now
        clearFeedback()
        page?.showNotice("")
        if (taps == 7) {
            taps = 0
            if (Settings(activity).getSpecialFeatures()) {
                showFeedback(activity.getString(R.string.about_toast_special_features_enabled))
            } else showSpecialFeatures()
        } else if (taps >= 3) showFeedback(taps.toString())
    }

    private fun showSpecialFeatures() {
        if (confirmation != null) return
        lateinit var prompt: DeleteConfirmationComposeView
        prompt = DeleteConfirmationComposeView(activity,
            activity.getString(R.string.about_title_special_features),
            activity.getString(R.string.about_dialog_special_features),
            activity.getString(R.string.button_ok),
            activity.getString(R.string.button_cancel), onConfirm = {
                if (confirmation === prompt) {
                    confirmation = null
                    prompt.dismiss()
                    if (Settings(activity).applySpecialFeatures(activity, true))
                        showFeedback(activity.getString(R.string.about_toast_special_features))
                }
            }, onDismiss = {
                if (confirmation === prompt) { confirmation = null; prompt.dismiss() }
            })
        confirmation = prompt
        prompt.setOnDismissListener { if (confirmation === prompt) confirmation = null }
        prompt.show()
    }

    companion object {
        /** AboutLibraries JSON is build-generated: retain versions, URLs and full license text. */
        internal fun parseLibraryNotices(json: String): List<PortableLibraryNotice> {
            val root = JSONObject(json)
            val libraries = root.opt("libraries") as? JSONArray ?: return emptyList()
            val licenses = root.opt("licenses") as? JSONObject
            return (0 until libraries.length()).map { index ->
                val lib = libraries.getJSONObject(index)
                val ids = lib.opt("licenses") as? JSONArray
                val notices = if (ids == null) emptyList() else (0 until ids.length()).map { i ->
                    val id = ids.getString(i)
                    val license = licenses?.opt(id) as? JSONObject
                    if (license == null) id else listOf("name", "url", "licenseContent")
                        .mapNotNull { license.optString(it)?.takeIf { value -> value.isNotBlank() } }.joinToString("\n\n")
                }
                PortableLibraryNotice(
                    listOfNotNull(lib.optString("name"), lib.optString("artifactVersion")).joinToString(" "),
                    notices.joinToString("\n\n"),
                    listOfNotNull(lib.optString("uniqueId"), lib.optString("website"), lib.optString("description"))
                        .joinToString("\n"))
            }
        }
    }
}
