package com.example

import com.example.engine.NashNativeEngine
import com.example.model.FreeFireEdition
import com.example.model.RefreshRateMode
import com.example.model.TouchCurveType
import com.example.model.TuningProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NashEngineUnitTest {

    @Test
    fun `adaptive smart mode steps down to 60hz when thermal ceiling exceeded`() {
        val coolHz = NashNativeEngine.computeAdaptiveTargetHz(
            mode = RefreshRateMode.ADAPTIVE_SMART,
            currentTempC = 36.0f,
            thermalCeilingC = 41.5f,
            maxHardwareHz = 90f,
            smartAntiLag = true
        )
        assertEquals(90f, coolHz, 0.01f)

        val hotHz = NashNativeEngine.computeAdaptiveTargetHz(
            mode = RefreshRateMode.ADAPTIVE_SMART,
            currentTempC = 42.2f,
            thermalCeilingC = 41.5f,
            maxHardwareHz = 90f,
            smartAntiLag = true
        )
        assertEquals(60f, hotHz, 0.01f)
    }

    @Test
    fun `xy sensitivity scaling respects independent axes and curves`() {
        val xDelta = NashNativeEngine.scaleTouchDelta(12f, 1.8f, TouchCurveType.EXPONENTIAL)
        val yDelta = NashNativeEngine.scaleTouchDelta(12f, 0.9f, TouchCurveType.SNIPER)
        assertTrue(xDelta > yDelta)
    }

    @Test
    fun `free fire editions map to official garena package names`() {
        assertEquals("com.dts.freefireth", FreeFireEdition.FREE_FIRE.packageName)
        assertEquals("com.dts.freefiremax", FreeFireEdition.FREE_FIRE_MAX.packageName)
        assertEquals(FreeFireEdition.FREE_FIRE, TuningProfile().selectedEdition)
    }
}
