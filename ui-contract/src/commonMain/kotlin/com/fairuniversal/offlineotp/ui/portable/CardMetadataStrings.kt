package com.fairuniversal.offlineotp.ui.portable

/** Card metadata wording a host may translate: the counter segment appended to a HOTP card line. */
object CardMetadataStrings {
    fun counterSegment(counter: Long): String = " · counter $counter"
}
