package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** Camera configuration is app presentation; capture/permission/decoding remain native effects. */
class CameraCaptureRequest(
    val defaultDevice: String,
    private val active: () -> Boolean,
    private val onCapture: (String) -> Unit,
    val strings: CameraCaptureStrings = CameraCaptureStrings()
) {
    fun available(): Boolean = active()
    fun capture(device: String) { if (CameraCapturePolicy.validDevice(device) && available()) onCapture(device) }
    override fun toString(): String = "CameraCaptureRequest(redacted)"
}

object CameraCapturePolicy {
    fun validDevice(device: String): Boolean = device.isNotBlank() && device.length <= 256 && device.none(Char::isISOControl)
}

/** Credential-free camera/URI navigation. Each transition revokes callbacks from the old form. */
class UriImportNavigation {
    var showingCamera by mutableStateOf(false)
        private set
    var epoch by mutableStateOf(0L)
        private set
    private var active = true
    fun openCamera(expected: Long, available: Boolean): Boolean {
        if (!active || expected != epoch || showingCamera || !available) return false
        showingCamera = true; epoch++; return true
    }
    fun cancelCamera(expected: Long): Boolean {
        if (!active || expected != epoch || !showingCamera) return false
        showingCamera = false; epoch++; return true
    }
    fun capture(expected: Long, admitted: Boolean, effect: () -> Unit): Boolean {
        if (!admitted || !cancelCamera(expected)) return false
        effect(); return true
    }
    fun close() { if (active) { active = false; showingCamera = false; epoch++ } }
}

/** Common URI/camera-config handoff. Mobile hosts with a native live scanner pass no config request;
 * their existing scanner callback is forwarded unchanged, not replaced with desktop device fields.
 *
 * [initialCamera] is the direct-tool entry (the backups page's scan row): the camera form opens
 * with the import dialog instead of waiting for its scan action, once per [surface] identity.
 */
@Composable
fun UriImportFlowContent(surface: ImportSurface.Uri, camera: CameraCaptureRequest? = null,
                         initialCamera: Boolean = false) {
    val navigation = remember(surface.inputKey) { UriImportNavigation() }
    DisposableEffect(navigation) { onDispose { navigation.close() } }
    LaunchedEffect(surface.inputKey) {
        if (initialCamera && camera != null) navigation.openCamera(navigation.epoch, camera.available())
    }
    val epoch = navigation.epoch
    if (camera != null && navigation.showingCamera) {
        CameraCaptureDialog(
            inputKey = surface.inputKey, defaultDevice = camera.defaultDevice, strings = camera.strings,
            onCapture = { device ->
                navigation.capture(epoch, CameraCapturePolicy.validDevice(device) && camera.available()) { camera.capture(device) }
            },
            onDismiss = { navigation.cancelCamera(epoch) }
        )
    } else {
        ImportSurfaceContent(if (camera == null) surface else surface.withCameraAction { _ ->
            navigation.openCamera(epoch, camera.available())
        })
    }
}
