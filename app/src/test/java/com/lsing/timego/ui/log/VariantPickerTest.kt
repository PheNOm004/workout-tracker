package com.lsing.timego.ui.log

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VariantPickerTest {
    @Test
    fun dismissingEquipmentPickerDoesNotCollapseCard() {
        val (nextPicker, shouldCollapse) = dismissPickerOrCollapseCard(VariantPicker.EQUIPMENT)
        assertEquals(VariantPicker.NONE, nextPicker)
        assertFalse(shouldCollapse)
    }

    @Test
    fun dismissingGripPickerDoesNotCollapseCard() {
        val (nextPicker, shouldCollapse) = dismissPickerOrCollapseCard(VariantPicker.GRIP)
        assertEquals(VariantPicker.NONE, nextPicker)
        assertFalse(shouldCollapse)
    }

    @Test
    fun togglingHeaderWithNoOpenPickerCollapsesCard() {
        val (nextPicker, shouldCollapse) = dismissPickerOrCollapseCard(VariantPicker.NONE)
        assertEquals(VariantPicker.NONE, nextPicker)
        assertTrue(shouldCollapse)
    }
}
