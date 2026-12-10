package com.fairuniversal.offlineotp.View

/** Android card commands; every surface positions itself, nothing here anchors to a View. */
interface EntryCardEvents {
    fun onMoveEventStart()
    fun onMoveEventStop()

    fun onPrivacyClicked(position: Int)
    fun onCopyButtonClicked(text: String, position: Int)

    fun onCardSingleClicked(position: Int, text: String)
    fun onCardDoubleClicked(position: Int, text: String)

    fun onCounterClicked(position: Int)
    fun onCounterLongPressed(position: Int)
}
