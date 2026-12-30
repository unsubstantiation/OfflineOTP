package com.fairuniversal.offlineotp.ui.vault

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.fairuniversal.offlineotp.ui.portable.PortableInputBounds
import com.fairuniversal.offlineotp.ui.vault.ForestText
import com.fairuniversal.offlineotp.ui.vault.ForestTextField

/** URI text contains seeds; never save it or echo parser details into the result text. */
@Composable
fun UriImportDialog(inputKey: Any, message: String?, collecting: Boolean,
                    onSubmit: (String, Boolean) -> Unit, onDismiss: () -> Unit,
                    imageBusy: Boolean = false, imageReady: Boolean = false, imageFailed: Boolean = false,
                    allowAdditionalInitially: Boolean = false,
                    onChooseImage: ((Boolean) -> Unit)? = null, onDiscardImage: () -> Unit = {},
                    onImportImage: (Boolean) -> Unit = {},
                    onScanCamera: ((Boolean) -> Unit)? = null,
                    onScanRegion: ((Boolean) -> Unit)? = null,
                    cameraInput: Boolean = false,
                    regionFailure: ImportSurface.RegionFailureKind? = null,
                    strings: UriImportStrings = UriImportWording.of()) {
    var uri by remember(inputKey) { mutableStateOf("") }
    var allowAdditional by remember(inputKey) { mutableStateOf(allowAdditionalInitially) }
    fun dismiss() { uri = ""; onDismiss() }
    SharedDialogFrame(
        title = strings.title,
        onDismiss = { dismiss() },
        confirmLabel = strings.importAction,
        onConfirm = {
            if (imageReady) { uri = ""; onImportImage(allowAdditional) }
            else { val submitted = uri; uri = ""; onSubmit(submitted, allowAdditional) }
        },
        confirmEnabled = !imageBusy && (imageReady || uri.isNotBlank()),
        dismissLabel = strings.closeCancelBatch,
        message = if (imageFailed) (when (regionFailure) {
            ImportSurface.RegionFailureKind.CAPTURE -> strings.regionCaptureFailed
            ImportSurface.RegionFailureKind.SCAN -> strings.regionScanFailed
            null -> if (cameraInput) strings.cameraFailed else strings.imageFailed
        }) else null,
        content = {
            ForestText(text = strings.note)
            onScanRegion?.let { scan -> ForestTextAction(text = strings.scanRegion, enabled = !imageBusy,
                onClick = { uri = ""; scan(allowAdditional) }) }
            onScanCamera?.let { scan -> ForestTextAction(text = strings.scanCamera, enabled = !imageBusy,
                onClick = { uri = ""; scan(allowAdditional) }) }
            onChooseImage?.let { choose -> ForestTextAction(text = strings.chooseImage, enabled = !imageBusy,
                onClick = { uri = ""; choose(allowAdditional) }) }
            if (imageBusy) ForestText(text = if (cameraInput) strings.cameraBusy else strings.readingImage)
            if (imageReady) {
                ForestText(text = strings.imageReadyNote)
                ForestTextAction(text = strings.discardImage, onClick = onDiscardImage)
            }
            ForestTextField(value = uri, enabled = !imageBusy && !imageReady, onValueChange = { if (it.length <= PortableInputBounds.MAX_URI_CHARS) uri = it },
                label = { ForestText(text = strings.uriField) }, visualTransformation = PasswordVisualTransformation())
            ForestTextAction(text = if (allowAdditional) strings.allowAdditional else strings.excludeAdditional,
                enabled = !collecting, onClick = { allowAdditional = !allowAdditional })
            if (collecting) ForestText(text = strings.collectingNote)
            if (message != null) ForestText(text = message)
        }
    )
}
