package com.fairuniversal.offlineotp.ui

import android.content.Context
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.VaultSession
import com.fairuniversal.offlineotp.Utilities.applyCardDisplaySelection
import com.fairuniversal.offlineotp.Utilities.currentCardDisplaySelection
import com.fairuniversal.offlineotp.ui.portable.CardDisplayFlow
import com.fairuniversal.offlineotp.ui.portable.CardDisplayPort
import com.fairuniversal.offlineotp.ui.portable.PortableCardDisplaySelection
import com.fairuniversal.offlineotp.ui.portable.VaultHostWording

/** Native storage/resource conversion and session/window admission only. */
object AndroidCardDisplaySettings {
    fun flow(context: Context, settings: Settings, isAuthorized: () -> Boolean): CardDisplayFlow {
        val epoch = VaultSession.generation()
        return CardDisplayFlow(object : CardDisplayPort {
            override fun generation() = VaultSession.generation()
            override fun authorized() = isAuthorized() && VaultSession.isCurrent(epoch) && VaultSession.getKey() != null
            override fun persist(selection: PortableCardDisplaySelection): Boolean = synchronized(VaultSession.MutationLock) {
                authorized() && settings.applyCardDisplaySelection(context, selection)
            }
        }, settings.currentCardDisplaySelection(context), minimizeOnCopySupported = true,
            strings = VaultHostWording.controller.copy(cardDisplaySaveFailed = AndroidSharedCardLayoutStrings.of(context).saveFailed))
    }
}
