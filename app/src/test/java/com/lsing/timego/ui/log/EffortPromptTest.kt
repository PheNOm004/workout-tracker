package com.lsing.timego.ui.log

import com.lsing.timego.data.RpeEntryMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EffortPromptTest {
    @Test fun promptsForUnratedWorkingSetInAfterSetMode() = assertTrue(shouldPromptForEffort(false, null, RpeEntryMode.AFTER_SET))
    @Test fun skipsWarmups() = assertFalse(shouldPromptForEffort(true, null, RpeEntryMode.AFTER_SET))
    @Test fun skipsAlreadyRatedSets() = assertFalse(shouldPromptForEffort(false, 8, RpeEntryMode.AFTER_SET))
    @Test fun skipsOtherModes() {
        assertFalse(shouldPromptForEffort(false, null, RpeEntryMode.SLIDER))
        assertFalse(shouldPromptForEffort(false, null, RpeEntryMode.OFF))
    }

    @Test fun restBarConfirmHoldsAfterImmediateSourceClearThenCollapsesWithSelectionIntact() {
        val opened = EffortPromptPresentation().onPromptSourceChanged(promptSetId = 10L, hasRestTimer = true)
        assertTrue(opened.isVisibleForRestBar(hasRestTimer = true))
        assertNull(opened.displaySelectedRpe)

        val (confirming, accepted) = opened.onRateTapped(rpe = 9, inRestBar = true)
        assertTrue(accepted)
        assertTrue(confirming.isConfirming)
        assertEquals(9, confirming.displaySelectedRpe)

        // ViewModel immediately clears rpePromptSetId on tap; prompt must stay visible during the hold.
        val held = confirming.onPromptSourceChanged(promptSetId = null, hasRestTimer = true)
        assertTrue(held.isVisibleForRestBar(hasRestTimer = true))
        assertEquals(9, held.displaySelectedRpe)

        // Further taps during the hold are ignored.
        val (afterSecondTap, secondAccepted) = held.onRateTapped(rpe = 7, inRestBar = true)
        assertFalse(secondAccepted)
        assertEquals(held, afterSecondTap)

        // Once the hold elapses, visibility flips false while displaySelectedRpe stays set for the collapse.
        val collapsed = held.onConfirmHoldFinished(forSetId = 10L)
        assertFalse(collapsed.isVisibleForRestBar(hasRestTimer = true))
        assertFalse(collapsed.isConfirming)
        assertEquals(9, collapsed.displaySelectedRpe)
    }

    @Test fun restDismissalDuringHoldClearsConfirmationWithoutLeakingToStandaloneCard() {
        val opened = EffortPromptPresentation().onPromptSourceChanged(promptSetId = 10L, hasRestTimer = true)
        val (confirming, _) = opened.onRateTapped(rpe = 10, inRestBar = true)

        // Even before source reconciliation runs, a rest-bar confirmation never renders in the standalone card.
        assertFalse(confirming.isVisibleForStandalone(hasRestTimer = false, onLogTab = true))

        val cleared = confirming.onPromptSourceChanged(promptSetId = null, hasRestTimer = false)
        assertFalse(cleared.isConfirming)
        assertFalse(cleared.isVisibleForRestBar(hasRestTimer = false))
        assertFalse(cleared.isVisibleForStandalone(hasRestTimer = false, onLogTab = true))
    }

    @Test fun newSetDuringHoldCancelsHoldAndResetsPrompt() {
        val opened = EffortPromptPresentation().onPromptSourceChanged(promptSetId = 10L, hasRestTimer = true)
        val (confirming, _) = opened.onRateTapped(rpe = 8, inRestBar = true)

        val resetForNewSet = confirming.onPromptSourceChanged(promptSetId = 11L, hasRestTimer = true)
        assertTrue(resetForNewSet.isVisibleForRestBar(hasRestTimer = true))
        assertFalse(resetForNewSet.isConfirming)
        assertNull(resetForNewSet.displaySelectedRpe)

        // Stale completion callback from set 10 must not affect set 11.
        assertEquals(resetForNewSet, resetForNewSet.onConfirmHoldFinished(forSetId = 10L))
    }

    @Test fun standaloneCardHoldsOnRateAndDismissesImmediatelyOnSkipDuringHold() {
        val opened = EffortPromptPresentation().onPromptSourceChanged(promptSetId = 20L, hasRestTimer = false)
        assertTrue(opened.isVisibleForStandalone(hasRestTimer = false, onLogTab = true))
        assertFalse(opened.isVisibleForStandalone(hasRestTimer = false, onLogTab = false))

        val (confirming, accepted) = opened.onRateTapped(rpe = 7, inRestBar = false)
        assertTrue(accepted)
        val held = confirming.onPromptSourceChanged(promptSetId = null, hasRestTimer = false)
        assertTrue(held.isVisibleForStandalone(hasRestTimer = false, onLogTab = true))
        assertEquals(7, held.displaySelectedRpe)

        val skipped = held.onSkipTapped()
        assertFalse(skipped.isConfirming)
        assertFalse(skipped.isVisibleForStandalone(hasRestTimer = false, onLogTab = true))
    }
}
