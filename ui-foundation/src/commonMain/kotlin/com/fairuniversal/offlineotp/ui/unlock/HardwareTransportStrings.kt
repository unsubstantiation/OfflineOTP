package com.fairuniversal.offlineotp.ui.unlock

/**
 * Wording for the shared hardware-key transport handoff.
 *
 * Unlike the vault dialogs this one is not shown on Android: only the Kotlin/Native unlock host opens it
 * (`UnlockViewController`), and Android keeps its own native transport prompt. So the value carries the
 * English defaults and there is no `*Strings` face yet — the parameters exist so that a host which *does*
 * translate can pass its own, and so that the strings do not have to be found again when Android's native
 * prompt is retired.
 *
 * The two availability pairs are separate fields rather than one template. "NFC transport unavailable on
 * this device" and "USB-C smart-card transport unavailable on this device" name different hardware, and a
 * translator needs to be able to decline or accept the compound noun in each.
 */
data class HardwareTransportStrings(
    val title: String = "Unlock with enrolled security key",
    val note: String = "Use the enrolled FIDO2 PRF key and verify with its PIN or built-in user verification. The PIN is not an OATH password. No automatic PIN retry is made. Password unlock remains available.",
    val pinField: String = "FIDO PIN (optional for built-in UV)",

    val nfcAvailable: String = "NFC transport available; requires a compatible PRF key.",
    val nfcUnavailable: String = "NFC transport unavailable on this device.",
    val usbAvailable: String = "USB-C smart-card transport available; key compatibility is checked on connection.",
    val usbUnavailable: String = "USB-C smart-card transport unavailable on this device.",

    val waiting: String = "Waiting for security key…",
    val useNfc: String = "Use NFC",
    val useUsb: String = "Use USB-C",
    val cancel: String = "Cancel / back to password"
)
