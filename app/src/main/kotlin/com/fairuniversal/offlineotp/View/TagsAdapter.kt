/*
 * Copyright (C) 2017-2020 Jakob Nixdorf
 * Copyright (C) 2017-2020 Richy HBM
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

package com.fairuniversal.offlineotp.View

import com.fairuniversal.offlineotp.Database.Entry
import com.fairuniversal.offlineotp.Database.EntryTagFilter
import com.fairuniversal.offlineotp.Utilities.Settings
import java.util.ArrayList
import java.util.HashMap

/** Names of a tag map in the one sorted order every client draws. */
private fun sortedTagNames(tags: Map<String, Boolean?>): ArrayList<String> =
    EntryTagFilter.sortedNames(tags.keys)

/**
 * The tag state for the shared surfaces: an ordered, duplicate-free holder that the Compose
 * chips and the shared tags dialog read. It renders nothing — the native list it used to back
 * is retired, and the other builds hold the same state as plain values.
 */
open class TagsAdapter(tags: HashMap<String, Boolean?>) {

    private var tagsState = tags
    private var tagsOrder: MutableList<String> = sortedTagNames(tags)
    private var tagCounts: Map<String, Int> = emptyMap()

    open fun getTags(): MutableList<String> = tagsOrder

    open fun getTagState(tag: String?): Boolean? = if (tagsState.containsKey(tag)) tagsState[tag] else false

    /** Updates the checked state for [tag] if present. */
    open fun setTagState(tag: String?, state: Boolean?) {
        if (tagsState.containsKey(tag)) {
            @Suppress("UNCHECKED_CAST")
            (tagsState as HashMap<String?, Boolean?>)[tag] = state
        }
    }

    open fun getActiveTags(): MutableList<String> {
        val active = ArrayList<String>()
        for (tag in tagsOrder) {
            if (tagsState[tag]!!) active.add(tag)
        }
        return active
    }

    /** True if all known tags are checked (vacuously true when empty). */
    open fun allTagsActive(): Boolean {
        for (state in tagsState.values) {
            if (!state!!) return false
        }
        return true
    }

    open fun getTagsWithState(): HashMap<String, Boolean?> = HashMap(tagsState)

    /** Replaces (rather than merges) the backing map, and re-sorts the displayed names. */
    open fun setTags(tags: HashMap<String, Boolean?>) {
        tagsState = tags
        tagsOrder = sortedTagNames(tags)
    }

    /** Updates per-tag entry counts shown alongside the tag name (see #994). */
    open fun setTagCounts(counts: Map<String, Int>) {
        tagCounts = counts
    }

    open fun getTagCounts(): Map<String, Int> = tagCounts

    companion object {
        /** Restores remembered states and de-duplicates tags across entries. */
        @JvmStatic
        fun createTagsMap(entries: ArrayList<Entry>, settings: Settings): HashMap<String, Boolean?> {
            val tags = HashMap<String, Boolean?>()
            for (entry in entries) {
                for (tag in entry.getTags()) tags[tag] = settings.getTagToggle(tag)
            }
            return tags
        }
    }
}
