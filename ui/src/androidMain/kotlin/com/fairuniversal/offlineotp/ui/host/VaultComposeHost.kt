package com.fairuniversal.offlineotp.ui.host

import android.content.Context
import android.graphics.Bitmap

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy

import com.fairuniversal.offlineotp.ui.vault.VaultViewHost

/**
 * The vault's Compose mount, in the module that compiles Compose.
 *
 * `:app` deliberately applies no Compose compiler plugin: it builds host views and hands them to
 * `setContentView`, and every composable lives in `:ui`, `:ui-foundation` or `:jvm-adapters`. A
 * `@Composable` parameter is only a Kotlin *metadata* annotation, so code in the app module still
 * compiles against `ComposeView.setContent { }` — but the plugin is what rewrites that lambda and
 * passes a `Composer`, so without it the call site is emitted as `setContent(Function0)` while the
 * runtime class declares `setContent(Function2)`. That mismatch is not a compile error; it is a
 * `NoSuchMethodError` at the first frame, which is exactly what the vault hit when it started
 * mounting its own `ComposeView` from the app module (2026-12-17, both unlock paths, no vault
 * drawn).
 *
 * So the mount lives here, and the app calls it like any other view factory: no composable lambda
 * crosses the module boundary.
 */
fun vaultComposeView(context: Context, host: VaultViewHost): ComposeView =
    ComposeView(context).apply {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        setContent { host.Content() }
    }

/**
 * Adapts a host's bundled-mark loader to the shared artwork contract.
 *
 * The same boundary as [vaultComposeView]: turning a `Bitmap` into an `ImageBitmap` is Compose API,
 * and the app module hands over the platform bitmap instead of the adapted one.
 */
fun vaultArtworkLoader(load: (String) -> Bitmap?): (String) -> ImageBitmap? =
    { name -> load(name)?.asImageBitmap() }
