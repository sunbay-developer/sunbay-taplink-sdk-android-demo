package com.sunmi.tapro.taplink.demo.ui.screens.settings

import com.sunmi.tapro.taplink.demo.model.LanEndpoint
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.model.Message
import com.sunmi.tapro.taplink.demo.util.CloudPreferences
import com.sunmi.tapro.taplink.demo.util.ConnectionPreferences
import com.sunmi.tapro.taplink.demo.util.EnvironmentDefaults
import com.sunmi.tapro.taplink.demo.util.TipConfigPreferences
import com.sunmi.tapro.taplink.demo.service.TerminalInfo
import com.sunmi.tapro.taplink.demo.service.cloud.CloudTerminalProfile
import com.sunmi.tapro.taplink.demo.service.cloud.CloudQueryPage

/**
 * Print receipt option enumeration
 */
enum class PrintReceipt {
    NONE,      // No receipt printing
    MERCHANT,  // Print merchant copy only
    CUSTOMER,  // Print customer copy only
    BOTH       // Print both copies
}

enum class SignatureMode {
    ON_SCREEN,
    ON_RECEIPT,
    NONE
}

/**
 * Demo choice for `SignatureConfig.allowSkip`, which only controls the Skip button on the
 * Tapro on-screen signature page (effective from Tapro 1.0.6).
 */
enum class SignatureSkipOption(val allowSkip: Boolean?) {
    /** Field omitted; Tapro keeps its default and shows Skip. */
    TERMINAL_DEFAULT(null),
    /** Explicit true; Skip is shown. */
    ALLOW(true),
    /** Explicit false; Skip is hidden and the cardholder must sign. */
    REQUIRE_SIGNATURE(false)
}

enum class SdkEnvironment {
    UAT,
    PROD
}

/**
 * Settings Screen State
 * 
 * Immutable data class representing the complete UI state of the Settings Screen.
 * Following MVI pattern for predictable state management.
 * 
 * All state changes create a new instance (copy) to ensure immutability.
 */
data class SettingsState(
    // Connection Mode
    val selectedMode: ConnectionMode = ConnectionMode.ON_DEVICE,
    
    // App-to-App / On-Device Configuration
    val packageName: String = "",
    val appToAppMode: ConnectionPreferences.AppToAppMode = ConnectionPreferences.AppToAppMode.CUSTOM,
    
    // Cable Configuration (SDK connection mode: USB_AOA, USB_VSP, RS232)
    val cableProtocol: ConnectionPreferences.CableProtocol = ConnectionPreferences.CableProtocol.USB_VSP,
    
    // LAN Configuration
    val ipAddress: String = "",
    val port: String = LanEndpoint().port,
    val lanAutoReconnect: Boolean = false,

    // Cross-Device Configuration (ConnectionMode.CROSS_DEVICE)
    val crossDeviceStrategy: ConnectionPreferences.CrossDeviceStrategy = ConnectionPreferences.CrossDeviceStrategy.LAN,
    val crossDeviceIpAddress: String = "",
    val additionalEndpoints: List<LanEndpoint> = emptyList(),
    val connectingEndpoint: LanEndpoint? = null,
    val endpointErrors: Map<LanEndpoint, String> = emptyMap(),
    val lanBatchStatus: String = "",
    val crossDevicePort: String = LanEndpoint().port,
    val crossDeviceCableProtocol: ConnectionPreferences.CableProtocol = ConnectionPreferences.CableProtocol.USB_VSP,
    
    // Print Receipt Configuration
    val printReceipt: PrintReceipt = PrintReceipt.NONE,
    val signatureEnabled: Boolean = false,
    /** When true the terminal (host) signature configuration is used for the transaction. */
    val signatureUseHostConfig: Boolean = true,
    val signatureMode: SignatureMode = SignatureMode.ON_SCREEN,
    val signatureThresholdEnabled: Boolean = false,
    val signatureThreshold: String = "5000",
    val signatureSkipOption: SignatureSkipOption = SignatureSkipOption.TERMINAL_DEFAULT,

    // Secondary Display Configuration
    val secondaryDisplayAdEnabled: Boolean = false,

    // Cloud Configuration
    val cloudApiKey: String = EnvironmentDefaults.Prod.CLOUD_API_KEY,
    val cloudBaseUrl: String = EnvironmentDefaults.Prod.CLOUD_BASE_URL,
    val cloudTerminalSn: String = "",
    val cloudMerchantId: String = "",
    val cloudAppId: String = EnvironmentDefaults.Prod.CLOUD_APP_ID,
    val cloudNotifyUrl: String = EnvironmentDefaults.Prod.CLOUD_NOTIFY_URL,
    val cloudTerminalEventNotifyUrl: String = EnvironmentDefaults.Prod.CLOUD_TERMINAL_EVENT_NOTIFY_URL,
    val cloudPushToTerminal: Boolean = true,
    val cloudAllowTipAdjustment: Boolean = true,

    // Cloud dropdown options (loaded from CloudPreferences)
    val cloudApiKeyOptions: List<CloudPreferences.LabeledOption> = emptyList(),
    val cloudBaseUrlOptions: List<CloudPreferences.LabeledOption> = emptyList(),
    val cloudTerminalSnOptions: List<CloudPreferences.LabeledOption> = emptyList(),
    val cloudMerchantIdOptions: List<CloudPreferences.LabeledOption> = emptyList(),
    val cloudAppIdOptions: List<CloudPreferences.LabeledOption> = emptyList(),
    val cloudNotifyUrlOptions: List<CloudPreferences.LabeledOption> = emptyList(),
    val cloudTerminalEventNotifyUrlOptions: List<CloudPreferences.LabeledOption> = emptyList(),

    // Tax Configuration
    val taxConfigEnabled: Boolean = false,
    /** Tax rate as integer percentage (e.g. 8 = 8%) */
    val taxRate: Int = 0,

    // Staff information included in SALE requests
    val staffOperatorId: String = "",
    val staffTipRecipientId: String = "",

    // Tip Configuration (only for SALE and POST_AUTH)
    val localAllowTipAdjustment: Boolean = false,
    val tipConfigEnabled: Boolean = false,
    /** When true the terminal (host) tip configuration is used for the transaction. */
    val tipUseHostConfig: Boolean = false,
    val tipOnScreenTip: Boolean = true,
    val tipMode: TipConfigPreferences.TipMode = TipConfigPreferences.TipMode.ON_SALE,
    val tipIncludeModeField: Boolean = true,
    val tipWithTax: Boolean = false,
    val tipSuggestionsEnabled: Boolean = false,
    val tipFeeMode: TipConfigPreferences.FeeMode = TipConfigPreferences.FeeMode.RATE,
    val tipSuggestionValue1: Int = 15,
    val tipSuggestionValue2: Int = 18,
    val tipSuggestionValue3: Int = 20,
    val tipSuggestionName1: String = "",
    val tipSuggestionName2: String = "",
    val tipSuggestionName3: String = "",

    // Sale surcharge rate mode (SurchargeConfig) and Debit removal confirmation on this POS
    val surcharge: com.sunmi.tapro.taplink.demo.service.LocalSurchargePreferences.SurchargeSettings =
        com.sunmi.tapro.taplink.demo.service.LocalSurchargePreferences.SurchargeSettings(),
    // SDK Init Configuration (TaplinkSDK.init)
    val sdkEnvironment: SdkEnvironment = SdkEnvironment.UAT,
    val sdkAppId: String = "",
    val sdkMerchantId: String = "",
    val sdkSecretKey: String = "",
    val sdkRequestTimeoutMillis: String = "",
    val sdkConfigTimeoutSeconds: String = "",
    val sdkResultDisplaySkip: Boolean = false, // When on, TaplinkConfig.resultDisplay = SKIP (host skips result page)
    val sdkSecretKeyChanged: Boolean = false, // Track if user has entered a new secret key
    val hasExistingSecretKey: Boolean = false, // Track if there's a saved secret key
    val isApplyingSdkConfig: Boolean = false,

    // Profile data loaded from the currently connected TaPro terminal.
    val terminalInfo: TerminalInfo? = null,
    val terminalProfiles: Map<String, TerminalInfo> = emptyMap(),
    val isProfileLoading: Boolean = false,
    val loadingProfileSn: String? = null,
    val profileErrors: Map<String, String> = emptyMap(),
    val cloudProfilePage: CloudQueryPage<CloudTerminalProfile>? = null,
    val isLoadingMoreCloudProfiles: Boolean = false,
    
    // UI State
    val isLoading: Boolean = false,
    val isTesting: Boolean = false,
    // LAN new-feature demo actions in progress
    val isAutoDiscovering: Boolean = false,
    val isQrScanning: Boolean = false,
    
    // Connection Test Result
    val testResult: String? = null,
    val testSuccess: Boolean = false,
    
    // Message display (errors, warnings, info, success)
    val message: Message? = null,
    
    // Navigation event: set to true when connection succeeds to navigate back
    val shouldNavigateBack: Boolean = false
) {
    fun profileFor(sn: String?): TerminalInfo? =
        if (sn.isNullOrBlank()) terminalInfo
        else terminalProfiles[sn] ?: terminalInfo?.takeIf { it.terminal.sn == sn }

    /**
     * Check if current configuration is valid for the selected mode
     */
    fun isConfigurationValid(): Boolean {
        return when (selectedMode) {
            ConnectionMode.ON_DEVICE -> true // No additional configuration needed
            ConnectionMode.CROSS_DEVICE -> when (crossDeviceStrategy) {
                ConnectionPreferences.CrossDeviceStrategy.CABLE -> true
                ConnectionPreferences.CrossDeviceStrategy.LAN ->
                    crossDeviceIpAddress.isNotBlank() && crossDevicePort.isNotBlank() && isValidCrossDevicePort()
            }
            ConnectionMode.APP_TO_APP -> true // No additional configuration needed
            ConnectionMode.CABLE -> true // Cable mode only requires protocol selection
            ConnectionMode.LAN -> ipAddress.isNotBlank() && port.isNotBlank() && isValidPort()
            ConnectionMode.CLOUD -> cloudApiKey.isNotBlank() && cloudBaseUrl.isNotBlank() && cloudAppId.isNotBlank()
            ConnectionMode.SUB_SCREEN -> true // No additional configuration needed
        }
    }
    
    /**
     * Validate port number is in valid range (1-65535)
     */
    private fun isValidPort(): Boolean {
        return try {
            val portNum = port.toInt()
            portNum in 1..65535
        } catch (e: NumberFormatException) {
            false
        }
    }

    private fun isValidCrossDevicePort(): Boolean {
        return try {
            val portNum = crossDevicePort.toInt()
            portNum in 1..65535
        } catch (e: NumberFormatException) {
            false
        }
    }
    
    /**
     * Check if IP address format is valid (basic validation)
     */
    val usesLan: Boolean get() = selectedMode == ConnectionMode.LAN ||
        (selectedMode == ConnectionMode.CROSS_DEVICE && crossDeviceStrategy == ConnectionPreferences.CrossDeviceStrategy.LAN)

    fun lanEndpoints(): List<LanEndpoint> {
        if (!usesLan) return emptyList()
        val first = if (selectedMode == ConnectionMode.LAN) LanEndpoint(ipAddress, port)
            else LanEndpoint(crossDeviceIpAddress, crossDevicePort)
        return listOf(first) + additionalEndpoints
    }

    fun uniqueLanEndpoints() = lanEndpoints().distinctBy { it.ip to it.port.toIntOrNull() }

    fun isValidIpAddress(): Boolean = isValidIpAddress(ipAddress)

    fun isValidCrossDeviceIpAddress(): Boolean = isValidIpAddress(crossDeviceIpAddress)

    internal fun isValidIpAddress(value: String): Boolean {
        if (value.isBlank()) return false
        val parts = value.split(".")
        if (parts.size != 4) return false
        return parts.all { part ->
            try {
                val num = part.toInt()
                num in 0..255
            } catch (e: NumberFormatException) {
                false
            }
        }
    }

    /**
     * Get configuration value for current mode
     */
    fun getCurrentConfiguration(): String {
        return when (selectedMode) {
            ConnectionMode.ON_DEVICE -> "Direct connection ($appToAppMode)"
            ConnectionMode.CROSS_DEVICE -> when (crossDeviceStrategy) {
                ConnectionPreferences.CrossDeviceStrategy.CABLE -> "Cross-Device · Cable ($crossDeviceCableProtocol)"
                ConnectionPreferences.CrossDeviceStrategy.LAN -> "Cross-Device · LAN $crossDeviceIpAddress:$crossDevicePort"
            }
            ConnectionMode.APP_TO_APP -> "Direct connection"
            ConnectionMode.CABLE -> cableProtocol.name
            ConnectionMode.LAN -> "$ipAddress:$port"
            ConnectionMode.CLOUD -> cloudBaseUrl
            ConnectionMode.SUB_SCREEN -> "VSP + Sub-Screen"
        }
    }

    /**
     * Basic validation for Taplink SDK credentials.
     *
     * Note: secretKey is allowed to be empty in some environments and merchantId is optional.
     */
    fun isSdkConfigValid(): Boolean {
        return sdkAppId.isNotBlank()
    }
}
