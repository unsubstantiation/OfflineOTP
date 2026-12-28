/*
 * Copyright (C) 2019-2021 Jakob Nixdorf
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package com.fairuniversal.offlineotp.Activities

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import com.google.zxing.BarcodeFormat
import com.google.zxing.DecodeHintType
import com.google.zxing.ResultPoint
import com.journeyapps.barcodescanner.BarcodeCallback
import com.journeyapps.barcodescanner.BarcodeResult
import com.journeyapps.barcodescanner.BarcodeView
import com.journeyapps.barcodescanner.CameraPreview
import com.journeyapps.barcodescanner.DefaultDecoderFactory
import com.fairuniversal.offlineotp.R
import com.fairuniversal.offlineotp.Utilities.LocaleContextHelper
import com.fairuniversal.offlineotp.Utilities.Settings
import com.fairuniversal.offlineotp.Utilities.Tools
import com.fairuniversal.offlineotp.ui.host.ScannerComposeView
import com.fairuniversal.offlineotp.ui.portable.QrCaptureLifecycle

/** Raw camera/decoder effect. All application controls and layout belong to common Compose.
 * Never save the preview, decoded payload or a pending result in instance state.
 */
open class SecureCaptureActivity : AppCompatActivity() {
    private var scanner: BarcodeView? = null
    private var content: ScannerComposeView? = null
    private var foreground = false

    /**
     * The scanner's own capture state machine. Not named `lifecycle`: that member belongs to
     * `ComponentActivity` (as `getLifecycle()`), and a private property of the same name hides it,
     * which is a compile error on the real AndroidX base classes.
     */
    private val captureLifecycle = QrCaptureLifecycle()
    private var epoch = 0L

    override fun attachBaseContext(newBase: Context) {
        val locale = Settings(newBase).getLocale()
        super.attachBaseContext(LocaleContextHelper.createLocalizedContext(newBase, locale))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val settings = Settings(this)
        setTheme(settings.getTheme())
        settings.selectComposeAppearance()
        com.fairuniversal.offlineotp.ui.vault.SharedWordingLocale.publish(
            com.fairuniversal.offlineotp.ui.AndroidLocale.of(this))
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED)
        Tools.setSecure(getWindow(), true)
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        captureLifecycle.begin()
        val preview = BarcodeView(this)
        val decodeHints = mapOf(
            DecodeHintType.TRY_HARDER to java.lang.Boolean.TRUE,
            DecodeHintType.CHARACTER_SET to "UTF-8"
        )
        // scanType = 2 (mixed mode) alternates normal and inverted luminance frames so both
        // dark-on-light and light-on-dark QR codes decode reliably.
        preview.setDecoderFactory(DefaultDecoderFactory(listOf(BarcodeFormat.QR_CODE), decodeHints, null, 2))
        preview.addStateListener(object : CameraPreview.StateListener {
            override fun previewSized() {}
            override fun previewStarted() {}
            override fun previewStopped() {}
            override fun cameraClosed() {}
            override fun cameraError(error: Exception) {
                if (foreground && !captureLifecycle.closed && !isFinishing()) failCapture()
            }
        })
        scanner = preview
        val host = ScannerComposeView(this, preview,
            cancelLabel = getString(R.string.button_cancel),
            failureMessage = getString(R.string.msg_camera_unavailable),
            onCancel = ::cancelCapture)
        content = host
        setContentView(host)
        hideSystemBars()
    }

    /**
     * Hides both system bars over the camera surface.
     *
     * Asks the *decor view* for the insets controller, not the window. `Window.getInsetsController()`
     * dereferences the decor view (`PhoneWindow.getInsetsController()` ->
     * `DecorView.getWindowInsetsController()`), and on Android 15+ that call threw
     * `NullPointerException` until `setContentView` had installed the decor — which crashed this
     * activity on launch when the hiding ran before the content existed. The view-level call is
     * documented to return null instead, and it stays null until the decor is attached to the window,
     * so [onWindowFocusChanged] re-applies it; the bars also come back after a permission dialog or
     * the notification shade, and regaining focus is exactly when that has happened.
     */
    private fun hideSystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getWindow().decorView.windowInsetsController?.let {
                it.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                it.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE)
            }
        } else {
            getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    public override fun onResume() {
        super.onResume()
        Tools.setSecure(getWindow(), true)
        val locale = Settings(this).getLocale()
        if (!LocaleContextHelper.isLocaleApplied(this, locale)) {
            recreate()
            return
        }
        foreground = true
        if (captureLifecycle.closed) return
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCapture()
        } else {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), CAMERA_PERMISSION)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != CAMERA_PERMISSION || captureLifecycle.closed || isFinishing()) return
        if (grantResults.firstOrNull() != PackageManager.PERMISSION_GRANTED) failCapture()
        // Permission callbacks may arrive before onResume. That hook starts the camera in that case.
        else if (foreground) startCapture()
    }

    private fun startCapture() {
        if (!foreground || captureLifecycle.closed || isFinishing()) return
        val preview = scanner ?: return
        if (!captureLifecycle.beginScanning()) return
        val ticket = ++epoch
        // Use decodeContinuous so a transient null/empty result cannot permanently stop decoding;
        // the callback stops decoding and pauses the camera once a valid payload is accepted.
        preview.decodeContinuous(object : BarcodeCallback {
            override fun barcodeResult(result: BarcodeResult) {
                if (!foreground || captureLifecycle.closed || ticket != epoch || isFinishing()) return
                val payload = result.text ?: return
                if (payload.isEmpty()) return
                if (!captureLifecycle.finish()) return
                epoch++
                preview.stopDecoding()
                preview.pause()
                // Preserve IntentIntegrator's public result contract. No image or metadata is saved.
                setResult(RESULT_OK, Intent().putExtra("SCAN_RESULT", payload)
                    .putExtra("SCAN_RESULT_FORMAT", BarcodeFormat.QR_CODE.name))
                finish()
            }
            override fun possibleResultPoints(resultPoints: MutableList<ResultPoint>?) {}
        })
        try {
            preview.resume()
        } catch (_: Exception) {
            failCapture()
        }
    }

    private fun failCapture() {
        if (isFinishing() || !captureLifecycle.finish()) return
        epoch++
        scanner?.stopDecoding()
        scanner?.pause()
        content?.showFailure()
    }

    private fun cancelCapture() {
        if (isFinishing()) return
        captureLifecycle.cancel()
        epoch++
        scanner?.stopDecoding()
        scanner?.pause()
        setResult(RESULT_CANCELED)
        finish()
    }

    public override fun onPause() {
        foreground = false
        captureLifecycle.pauseScanning()
        epoch++
        Tools.setSecure(getWindow(), true)
        scanner?.stopDecoding()
        scanner?.pauseAndWait()
        super.onPause()
    }

    override fun onDestroy() {
        captureLifecycle.cancel()
        epoch++
        scanner?.stopDecoding()
        scanner?.pause()
        scanner = null
        content = null
        super.onDestroy()
    }

    private companion object { const val CAMERA_PERMISSION = 6420 }
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (dismissComposeDialogOnBack()) return
        super.onBackPressed()
    }

}
