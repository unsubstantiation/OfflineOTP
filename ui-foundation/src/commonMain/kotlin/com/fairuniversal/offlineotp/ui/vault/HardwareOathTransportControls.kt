package com.fairuniversal.offlineotp.ui.vault

import com.fairuniversal.offlineotp.ui.portable.HardwareInteractionPolicy
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds

/** Native capability and account metadata only; no device/session authority or secret values. */
class HardwareOathReadAction(val id: String, val label: String, val enabled: Boolean)
class HardwareOathAccountAction(
    val index: Int, val label: String, val counterBased: Boolean,
    val calculateLabel: String, val calculateDetail: String, val enabled: Boolean,
    val renameLabel: String, val canRename: Boolean, val deleteLabel: String, val canDelete: Boolean,
    val renameDetail: String = ""
)

/** Transport-specific capabilities for the same OATH form used by single-transport hosts.
 * PINs are handed over once, never retained or converted by this request. Native effects must
 * independently validate generation/device/account identity and code expiry.
 */
class HardwareOathTransportControls(
    val busy: Boolean,
    reads: List<HardwareOathReadAction>,
    accounts: List<HardwareOathAccountAction>,
    val counterConsentLabel: String,
    val code: String?,
    val copyLabel: String,
    val copyEnabled: Boolean,
    val onRead: (String, CharArray, Boolean) -> Unit,
    val onCalculate: (Int, CharArray, Boolean) -> Unit,
    val onSelectRename: (Int) -> Unit,
    val onSelectDelete: (Int) -> Unit,
    val onCopy: () -> Unit,
    val onDismiss: () -> Unit,
    val codeLabel: String = ""
) {
    val reads = reads.toList()
    val accounts = accounts.toList()
    private var active = true

    fun canCalculate(position: Int, consent: Boolean): Boolean {
        val account = accounts.getOrNull(position) ?: return false
        return active && account.enabled && account.index >= 0 && accounts.count { it.index == account.index } == 1 &&
            HardwareInteractionPolicy.canCalculate(busy, account.counterBased, consent)
    }

    fun read(id: String, pin: CharArray, consent: Boolean) {
        if (active && !busy && pin.size <= PortableInputBounds.MAX_TEXT_CHARS &&
            reads.count { it.id == id } == 1 && reads.any { it.id == id && it.enabled }) {
            active = false; onRead(id, pin, consent)
        } else pin.fill('\u0000')
    }

    fun calculate(position: Int, pin: CharArray, consent: Boolean) {
        if (pin.size <= PortableInputBounds.MAX_TEXT_CHARS && canCalculate(position, consent)) {
            val account = accounts[position]
            // Ambiguous native indices are not actionable, even in a malformed projection.
            if (accounts.count { it.index == account.index } == 1 && account.index >= 0) {
                active = false; onCalculate(account.index, pin, consent); return
            }
        }
        pin.fill('\u0000')
    }

    fun selectRename(position: Int) = select(position, true)
    fun selectDelete(position: Int) = select(position, false)
    private fun select(position: Int, rename: Boolean) {
        val account = accounts.getOrNull(position) ?: return
        if (active && !busy && account.index >= 0 && accounts.count { it.index == account.index } == 1 &&
            (if (rename) account.canRename else account.canDelete)) {
            active = false
            if (rename) onSelectRename(account.index) else onSelectDelete(account.index)
        }
    }

    fun copy() { if (active && !busy && copyEnabled && !code.isNullOrEmpty()) onCopy() }
    fun dismiss() { active = false; onDismiss() }
}
