package com.example

import com.example.engine.NashNativeEngine
import com.example.engine.TouchScannerEngine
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
    fun `xy sensitivity scaling respects independent axes up to 5_00x`() {
        val maxDelta = NashNativeEngine.scaleTouchDelta(12f, 5.00f, TouchCurveType.EXPONENTIAL)
        val sniperDelta = NashNativeEngine.scaleTouchDelta(12f, 0.90f, TouchCurveType.SNIPER)
        assertTrue(maxDelta > sniperDelta)
    }

    @Test
    fun `touch scanner maps 0_50x to -2 and 5_00x to 7 pointer speed`() {
        assertEquals(-2, TouchScannerEngine.mapSensitivityToPointerSpeed(0.50f, 0.50f))
        assertEquals(7, TouchScannerEngine.mapSensitivityToPointerSpeed(5.00f, 5.00f))
        assertEquals(7, TouchScannerEngine.mapSensitivityToPointerSpeed(9.99f, 9.99f))
    }

    @Test
    fun `free fire editions map to official garena package names`() {
        assertEquals("com.dts.freefireth", FreeFireEdition.FREE_FIRE.packageName)
        assertEquals("com.dts.freefiremax", FreeFireEdition.FREE_FIRE_MAX.packageName)
        assertEquals(FreeFireEdition.FREE_FIRE, TuningProfile().selectedEdition)
    }
}
