// Scripted camera effect only. No actual preview, permissions, decoder thread or device behavior.
package com.journeyapps.barcodescanner

import android.content.Context
import android.view.View
import com.google.zxing.BarcodeFormat
import com.google.zxing.ResultPoint

interface BarcodeCallback {
    fun barcodeResult(result: BarcodeResult)
    fun possibleResultPoints(resultPoints: MutableList<ResultPoint>?)
}
class BarcodeResult(val text: String?)
class DefaultDecoderFactory(val formats: Collection<BarcodeFormat>)
open class CameraPreview(context: Context) : View(context) {
    interface StateListener {
        fun previewSized()
        fun previewStarted()
        fun previewStopped()
        fun cameraError(error: Exception)
        fun cameraClosed()
    }
}
class BarcodeView(context: Context) : CameraPreview(context) {
    init { latest = this }
    var factory: DefaultDecoderFactory? = null
    var callback: BarcodeCallback? = null
    var listener: StateListener? = null
    var resumes = 0
    var pauses = 0
    fun setDecoderFactory(factory: DefaultDecoderFactory) { this.factory = factory }
    fun addStateListener(listener: StateListener) { this.listener = listener }
    fun decodeSingle(callback: BarcodeCallback) { this.callback = callback }
    fun stopDecoding() { callback = null }
    fun resume() { resumes++ }
    fun pause() { pauses++ }
    fun pauseAndWait() { pause() }
    companion object { var latest: BarcodeView? = null }
}
