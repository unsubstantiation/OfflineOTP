package com.fairuniversal.offlineotp.ui.portable

import com.fairuniversal.offlineotp.domain.PortableInputLimits
import kotlin.test.*

/**
 * The geometry and bound rules every host executes: the reorder step, the input caps and the artwork
 * index.
 *
 * The drag step is the one gesture rule three renderers share, and it moves a neighbour only when the
 * held pointer crosses that neighbour's midpoint — a rule that is easy to state and was previously only
 * observable on a device.
 */
class PortableContractGeometryTest {
    private val order = listOf(1L, 2L, 3L)
    private val visible = listOf(
        PortableEntryDragBounds(1L, top = 0f, height = 100f),
        PortableEntryDragBounds(2L, top = 100f, height = 100f),
        PortableEntryDragBounds(3L, top = 200f, height = 100f)
    )

    @Test fun theHeldEntryStepsUpOnlyOnceThePointerCrossesTheNeighbourMidpoint() {
        // The second entry runs from 100 to 200, so it steps up only above its neighbour's midpoint at
        // 50 and down only below the next neighbour's midpoint at 250.
        assertEquals(-1, portableEntryDragDirection(2L, pointerY = 40f, order = order, visible = visible))
        assertEquals(0, portableEntryDragDirection(2L, pointerY = 120f, order = order, visible = visible))
        assertEquals(0, portableEntryDragDirection(2L, pointerY = 150f, order = order, visible = visible))
        assertEquals(0, portableEntryDragDirection(2L, pointerY = 200f, order = order, visible = visible))
        assertEquals(1, portableEntryDragDirection(2L, pointerY = 260f, order = order, visible = visible))
    }

    @Test fun theFirstAndLastEntryOnlyMoveInwards() {
        assertEquals(0, portableEntryDragDirection(1L, pointerY = 0f, order = order, visible = visible))
        assertEquals(1, portableEntryDragDirection(1L, pointerY = 160f, order = order, visible = visible))
        assertEquals(-1, portableEntryDragDirection(3L, pointerY = 140f, order = order, visible = visible))
        assertEquals(0, portableEntryDragDirection(3L, pointerY = 400f, order = order, visible = visible))
    }

    @Test fun anEntryThatIsNotInThisOrderOrNotVisibleDoesNotMove() {
        assertEquals(0, portableEntryDragDirection(9L, pointerY = 0f, order = order, visible = visible))
        assertEquals(0, portableEntryDragDirection(1L, pointerY = 0f, order = listOf(1L), visible = visible))
        assertEquals(
            0,
            portableEntryDragDirection(1L, pointerY = 500f, order = order, visible = emptyList())
        )
    }

    @Test fun theInputCapsAreTheOnesTheFormsEnforce() {
        assertEquals(PortableInputLimits.MIN_VAULT_PASSWORD_CHARS, PortableInputBounds.MIN_PASSWORD_CHARS)
        assertEquals(PortableInputLimits.MAX_TEXT_CHARS, PortableInputBounds.MAX_TEXT_CHARS)
        assertEquals(PortableInputLimits.MAX_URI_CHARS, PortableInputBounds.MAX_URI_CHARS)
        assertEquals(PortableInputLimits.MAX_PIN_CHARS, PortableInputBounds.MAX_PIN_CHARS)
        assertEquals(PortableInputLimits.MAX_SHORT_TEXT_CHARS, PortableInputBounds.MAX_SHORT_TEXT_CHARS)
        assertEquals(PortableInputLimits.MAX_NOTE_CHARACTERS, PortableInputBounds.MAX_NOTE_CHARACTERS)
        assertEquals(64 * 1024, PortableInputBounds.MAX_PASSWORD_FIELD_CHARS)
        assertEquals(16 * 1024, PortableInputBounds.MAX_EMAIL_CREDENTIAL_CHARS)
        assertEquals(128 * 1024, PortableInputBounds.MAX_EMAIL_BYTES)
        assertEquals(16, PortableInputBounds.MAX_EMAIL_IDENTITIES)
        // Imported accounts may already hold more identities than the editor offers to add.
        assertEquals(128, PortableInputBounds.MAX_EMAIL_PASSWORD_IDENTITIES)
        assertTrue(PortableInputBounds.MAX_EMAIL_PASSWORD_IDENTITIES > PortableInputBounds.MAX_EMAIL_IDENTITIES)
    }

    @Test fun everyBundledBrandNameResolvesToItsOwnVectorFile() {
        assertNull(PortableThumbnailAssets.drawableFile(null))
        assertNull(PortableThumbnailAssets.drawableFile("NoSuchBrand"))
        assertEquals("thumb_github", PortableThumbnailAssets.drawableFile("GitHub"))
        assertEquals("thumb_steam", PortableThumbnailAssets.drawableFile("Steam"))
        assertEquals("thumb_email", PortableThumbnailAssets.drawableFile("Email"))
    }

    @Test fun theArtworkIndexCountsDistinctFilesRatherThanNames() {
        assertTrue(PortableThumbnailAssets.count() > 300)
        assertEquals(PortableThumbnailAssets.files().size, PortableThumbnailAssets.count())
        PortableThumbnailAssets.files().forEach { file ->
            assertTrue(file.startsWith("thumb_"), "$file is not a thumb_* vector stem")
        }
    }
}
