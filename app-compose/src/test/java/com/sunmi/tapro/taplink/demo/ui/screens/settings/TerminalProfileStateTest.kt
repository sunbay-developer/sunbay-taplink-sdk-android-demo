package com.sunmi.tapro.taplink.demo.ui.screens.settings

import com.sunmi.tapro.taplink.demo.service.Terminal
import com.sunmi.tapro.taplink.demo.service.TerminalInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TerminalProfileStateTest {
    private fun infoFor(sn: String) = TerminalInfo(
        merchantId = "MCH-$sn",
        dbaName = "Store $sn",
        mcc = "5814",
        country = "US",
        stateName = "CA",
        cityName = "San Jose",
        street = "120 Market St",
        detailAddress = null,
        zipCode = "95113",
        midList = emptyList(),
        terminal = Terminal(sn = sn, vendor = "SUNMI", model = "P3", tidList = emptyList())
    )

    @Test
    fun profileForReturnsCachedProfilePerTerminalWithoutOverwritingPrevious() {
        val infoA = infoFor("SN-A")
        val infoB = infoFor("SN-B")
        val state = SettingsState(
            terminalInfo = infoB,
            terminalProfiles = mapOf("SN-A" to infoA, "SN-B" to infoB)
        )

        assertEquals(infoA, state.profileFor("SN-A"))
        assertEquals(infoB, state.profileFor("SN-B"))
        assertNull(state.profileFor("SN-C"))
    }

    @Test
    fun profileForFallsBackToDefaultTerminalInfoWhenTargetSnIsNullOrMatching() {
        val infoA = infoFor("SN-A")
        val state = SettingsState(terminalInfo = infoA)

        assertEquals(infoA, state.profileFor(null))
        assertEquals(infoA, state.profileFor(""))
        assertEquals(infoA, state.profileFor("SN-A"))
        assertNull(state.profileFor("SN-B"))
    }
}
