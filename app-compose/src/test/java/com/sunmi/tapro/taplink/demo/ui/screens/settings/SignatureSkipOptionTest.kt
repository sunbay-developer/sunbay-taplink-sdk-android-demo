package com.sunmi.tapro.taplink.demo.ui.screens.settings

import com.sunmi.tapro.taplink.sdk.model.common.SignatureConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Demo mapping for SignatureConfig.allowSkip (SPEC-SDK-SIGNATURE-ALLOW-SKIP-001 AC1/AC2).
 */
class SignatureSkipOptionTest {

    @Test
    fun `each option maps to the documented allowSkip value`() {
        assertNull(SignatureSkipOption.TERMINAL_DEFAULT.allowSkip)
        assertEquals(true, SignatureSkipOption.ALLOW.allowSkip)
        assertEquals(false, SignatureSkipOption.REQUIRE_SIGNATURE.allowSkip)
    }

    @Test
    fun `option is applied on host and request signature configurations alike`() {
        for (option in SignatureSkipOption.entries) {
            assertEquals(option.allowSkip, SignatureConfig.useHostConfig().setAllowSkip(option.allowSkip).allowSkip)
            assertEquals(option.allowSkip, SignatureConfig.onScreen().setAllowSkip(option.allowSkip).allowSkip)
        }
    }

    @Test
    fun `labels are distinct and readable`() {
        val labels = SignatureSkipOption.entries.map(::getSignatureSkipOptionLabel)
        assertEquals(labels.size, labels.toSet().size)
        assertEquals("Hide Skip", getSignatureSkipOptionLabel(SignatureSkipOption.REQUIRE_SIGNATURE))
    }
}
