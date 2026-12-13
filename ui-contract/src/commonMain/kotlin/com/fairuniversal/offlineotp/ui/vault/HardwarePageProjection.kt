package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.PortableToolGroup
import com.fairuniversal.offlineotp.ui.portable.PortableToolItem

/** Already-expiry-filtered display data. Device/account resolution remains with the effect host. */
class HardwarePageAccount(val label: String, val code: String?, val counterBased: Boolean) {
    override fun toString(): String = "HardwarePageAccount(redacted)"
}

/** Resource/locale adapters supply words and formatting, not action order or capability rules. */
class HardwarePageStrings(
    val listAccounts: String,
    val copy: String,
    val enroll: String,
    val remove: String,
    val calculate: String,
    val deleteAccount: (String) -> String,
    val renameAccount: (String) -> String,
    val nextHotp: String
)

/** Shared overview projection. All action keys retain their native list-revision binding.
 * This overview and the reader dialog are distinct navigation surfaces, not host-owned layouts.
 */
object HardwarePageProjection {
    fun groups(revision: Int, accounts: List<HardwarePageAccount>, busy: Boolean,
               strings: HardwarePageStrings): List<PortableToolGroup> {
        val enabled = !busy
        val accountActions = accounts.flatMapIndexed { index, account ->
            buildList {
                add(PortableToolItem(HardwarePageAction.accountKey(revision, index),
                    "${account.label}\n${account.code ?: strings.calculate}", enabled = enabled))
                add(PortableToolItem(HardwarePageAction.accountKey(revision, index, HardwarePageAction.Account.DELETE),
                    strings.deleteAccount(account.label), enabled = enabled))
                add(PortableToolItem(HardwarePageAction.accountKey(revision, index, HardwarePageAction.Account.RENAME),
                    strings.renameAccount(account.label), enabled = enabled))
                if (account.code != null && account.counterBased)
                    add(PortableToolItem(HardwarePageAction.accountKey(revision, index, HardwarePageAction.Account.NEXT),
                        strings.nextHotp, enabled = enabled))
            }
        }
        return listOf(PortableToolGroup("", listOf(
            PortableToolItem(HardwarePageAction.LIST, strings.listAccounts, enabled = enabled),
            PortableToolItem(HardwarePageAction.COPY, strings.copy, enabled = enabled),
            PortableToolItem(HardwarePageAction.ENROLL, strings.enroll, enabled = enabled),
            PortableToolItem(HardwarePageAction.REMOVE, strings.remove, enabled = enabled)
        )), PortableToolGroup(strings.listAccounts, accountActions))
    }
}
