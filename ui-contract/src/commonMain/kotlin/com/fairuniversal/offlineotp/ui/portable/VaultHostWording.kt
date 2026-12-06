package com.fairuniversal.offlineotp.ui.portable

/**
 * The words a host hands to the contract, in one place.
 *
 * The catalogues default to English, so a host that forgets to assign one renders English without
 * anything failing: the phone did exactly that for every dialog `PortableVaultController` builds. This
 * object is the assignment a host makes instead — one call per surface it builds — so the list of
 * catalogues is written once and a host cannot assign half of them.
 *
 * It is also the file a translation starts in: [surface] and [controller] are the values every
 * assignment reads, so replacing them here changes every host that assigns through this object, and a
 * host with its own translated catalogue passes it to `VaultSurfaceStrings.copy(..)` and assigns that.
 *
 * What is deliberately absent: codes, keys and operation names. Those select behaviour, and a
 * translated one would stop matching what a surface sends back.
 */
object VaultHostWording {
    /** Every catalogue the controller's surfaces read. */
    val surface: VaultSurfaceStrings = VaultSurfaceStrings()

    /** The controller's own words: titles, notices and result text. */
    val controller: VaultControllerStrings = VaultControllerStrings()

    /** Assigns both catalogues the controller reads, and the module-scoped card labels with them. */
    fun assignController(to: PortableVaultController): PortableVaultController {
        to.strings = controller
        to.surfaceStrings = surface
        PortableCardStrings.current = surface.card
        return to
    }

    fun assignPreferences(to: VaultPreferenceSurfaces): VaultPreferenceSurfaces {
        to.strings = surface.preferences
        return to
    }

    fun assignOperations(to: VaultOperationSurfaces): VaultOperationSurfaces {
        to.strings = surface.operations
        return to
    }

    fun assignSettings(to: VaultSettingsSurfaces): VaultSettingsSurfaces {
        to.strings = surface.settings
        return to
    }
}
