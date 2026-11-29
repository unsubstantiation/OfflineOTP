@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.fairuniversal.offlineotp.domain

import kotlinx.cinterop.*
import platform.CoreFoundation.*
import platform.Foundation.*
import platform.LocalAuthentication.*
import platform.Security.*
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/** Direct Apple service implementation. No passcode fallback, synchronization, password storage or
 * credential derivation. The caller still checks its session ticket before adopting a delivered key.
 */
class IosBiometricKeyStore {
    fun availability(): BiometricDevice = memScoped {
        val context = LAContext()
        val error = alloc<ObjCObjectVar<NSError?>>(); error.value = null
        val allowed = context.canEvaluatePolicy(LAPolicyDeviceOwnerAuthenticationWithBiometrics, error.ptr)
        val sensor = when (context.biometryType) {
            LABiometryTypeFaceID -> BiometricSensor.FACE
            LABiometryTypeTouchID -> BiometricSensor.TOUCH
            LABiometryTypeOpticID -> BiometricSensor.OPTIC
            else -> BiometricSensor.OTHER
        }
        BiometricDevice(sensor, when {
            allowed -> BiometricDeviceState.AVAILABLE
            error.value?.code == -7L -> BiometricDeviceState.NOT_ENROLLED
            else -> BiometricDeviceState.UNAVAILABLE
        })
    }
    /** Nonthrowing failure boundary: no native exception may escape into Swift. */
    fun save(key: ByteArray, account: String): BiometricFailure? {
        if (!BiometricKeyPolicy.validAccount(account) || !BiometricKeyPolicy.validKey(key.size)) return BiometricFailure.FAILED
        return try {
            if (availability().state != BiometricDeviceState.AVAILABLE) return BiometricFailure.UNAVAILABLE
            val access = SecAccessControlCreateWithFlags(null, kSecAttrAccessibleWhenUnlockedThisDeviceOnly,
                kSecAccessControlBiometryCurrentSet, null) ?: return BiometricFailure.FAILED
            try {
                query(account) { dictionary ->
                    val data = key.usePinned { CFDataCreate(null, it.addressOf(0).reinterpret(), key.size.convert()) }
                        ?: return@query BiometricFailure.FAILED
                    try {
                        CFDictionarySetValue(dictionary, kSecValueData, data)
                        CFDictionarySetValue(dictionary, kSecAttrAccessControl, access)
                        CFDictionarySetValue(dictionary, kSecAttrSynchronizable, kCFBooleanFalse)
                        // Replace only after access-control/data construction succeeded.
                        val removed = removeChecked(account)
                        if (removed != null) removed
                        else if (SecItemAdd(dictionary, null) == errSecSuccess) null else BiometricFailure.FAILED
                    } finally { CFRelease(data) }
                }
            } finally { CFRelease(access) }
        } catch (_: Exception) { BiometricFailure.FAILED }
    }
    fun remove(account: String) { removeChecked(account) }
    private fun removeChecked(account: String): BiometricFailure? {
        if (!BiometricKeyPolicy.validAccount(account)) return BiometricFailure.FAILED
        return try {
            query(account) { dictionary ->
                val status = SecItemDelete(dictionary)
                if (status == errSecSuccess || status == errSecItemNotFound) null else BiometricFailure.FAILED
            }
        } catch (_: Exception) { BiometricFailure.FAILED }
    }
    fun load(account: String, reason: String, completion: (BiometricKeyDelivery) -> Unit) {
        fun deliver(key: ByteArray?, failure: BiometricFailure?) {
            val result = BiometricKeyPolicy.delivery(key, failure)
            key?.fill(0)
            dispatch_async(dispatch_get_main_queue()) { completion(result) }
        }
        if (!BiometricKeyPolicy.validAccount(account) || reason.isBlank() || reason.length > 4096) {
            deliver(null, BiometricFailure.FAILED); return
        }
        val context = LAContext()
        context.localizedCancelTitle = "Use password"
        val failure = memScoped {
            val error = alloc<ObjCObjectVar<NSError?>>(); error.value = null
            if (context.canEvaluatePolicy(LAPolicyDeviceOwnerAuthenticationWithBiometrics, error.ptr)) null
            else BiometricKeyPolicy.authenticationError(error.value?.code)
        }
        if (failure != null) { context.invalidate(); deliver(null, failure); return }
        context.evaluatePolicy(LAPolicyDeviceOwnerAuthenticationWithBiometrics, reason) { success, error ->
            if (!success) { context.invalidate(); deliver(null, BiometricKeyPolicy.authenticationError(error?.code)); return@evaluatePolicy }
            try {
                // The very same authenticated context is supplied to the access-controlled read.
                val retainedContext = checkNotNull(CFBridgingRetain(context))
                try {
                    query(account) { dictionary ->
                        CFDictionarySetValue(dictionary, kSecReturnData, kCFBooleanTrue)
                        CFDictionarySetValue(dictionary, kSecMatchLimit, kSecMatchLimitOne)
                        CFDictionarySetValue(dictionary, kSecUseAuthenticationContext, retainedContext)
                        memScoped {
                            val result = alloc<CFTypeRefVar>(); result.value = null
                            val status = SecItemCopyMatching(dictionary, result.ptr)
                            val value = result.value
                            try {
                                val statusFailure = BiometricKeyPolicy.readStatus(status)
                                if (statusFailure != null) deliver(null, statusFailure)
                                else if (value == null || CFGetTypeID(value) != CFDataGetTypeID()) deliver(null, BiometricFailure.MISSING)
                                else {
                                    val data: CFDataRef = value.reinterpret()
                                    val count = CFDataGetLength(data).toInt()
                                    if (!BiometricKeyPolicy.validKey(count)) deliver(null, BiometricFailure.MISSING)
                                    else deliver(checkNotNull(CFDataGetBytePtr(data)).readBytes(count), null)
                                }
                            } finally { if (value != null) CFRelease(value) }
                        }
                    }
                } finally { CFRelease(retainedContext) }
            } catch (_: Exception) { deliver(null, BiometricFailure.FAILED) }
            finally { context.invalidate() }
        }
    }
    private fun <T> query(account: String, action: (CFMutableDictionaryRef) -> T): T = memScoped {
        val dictionary = checkNotNull(CFDictionaryCreateMutable(null, 0, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr))
        try {
            val service = checkNotNull(CFStringCreateWithCString(null, BiometricKeyPolicy.SERVICE, kCFStringEncodingUTF8))
            try {
                val identity = checkNotNull(CFStringCreateWithCString(null, account, kCFStringEncodingUTF8))
                try {
                    CFDictionarySetValue(dictionary, kSecClass, kSecClassGenericPassword)
                    CFDictionarySetValue(dictionary, kSecAttrService, service)
                    CFDictionarySetValue(dictionary, kSecAttrAccount, identity)
                    action(dictionary)
                } finally { CFRelease(identity) }
            } finally { CFRelease(service) }
        } finally { CFRelease(dictionary) }
    }
    override fun toString() = "IosBiometricKeyStore(redacted)"
}
