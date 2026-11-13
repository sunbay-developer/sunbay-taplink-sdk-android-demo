package com.sunmi.tapro.taplink.demo.ui.screens.settings

import com.sunmi.tapro.taplink.demo.model.LanEndpoint
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.util.ConnectionPreferences
import com.sunmi.tapro.taplink.demo.util.TipConfigPreferences

/**
 * Sealed class representing all possible user intents/actions on the Settings Screen
 * Following MVI pattern for unidirectional data flow
 */
sealed class SettingsIntent {
    // Connection Mode Selection
    data class SelectMode(val mode: ConnectionMode) : SettingsIntent()
    data class UpdateAppToAppMode(val mode: ConnectionPreferences.AppToAppMode) : SettingsIntent()
    
    // Configuration Updates
    data class UpdateCableProtocol(val protocol: ConnectionPreferences.CableProtocol) : SettingsIntent()
    data class ConnectEndpoint(val endpoint: LanEndpoint) : SettingsIntent()
    data class DisconnectEndpoint(val endpoint: LanEndpoint) : SettingsIntent()
    data class UpdateAdditionalEndpoints(val rows: List<LanEndpoint>) : SettingsIntent()
    data class UpdateIpAddress(val ipAddress: String) : SettingsIntent()
    data class UpdatePort(val port: String) : SettingsIntent()
    data class UpdateLanAutoReconnect(val enabled: Boolean) : SettingsIntent()

    // Cross-Device Configuration (ConnectionMode.CROSS_DEVICE)
    data class UpdateCrossDeviceStrategy(val strategy: ConnectionPreferences.CrossDeviceStrategy) : SettingsIntent()
    data class UpdateCrossDeviceIpAddress(val ipAddress: String) : SettingsIntent()
    data class UpdateCrossDevicePort(val port: String) : SettingsIntent()
    data class UpdateCrossDeviceCableProtocol(val protocol: ConnectionPreferences.CableProtocol) : SettingsIntent()

    data class UpdatePrintReceipt(val printReceipt: PrintReceipt) : SettingsIntent()
    data class UpdateSignatureEnabled(val enabled: Boolean) : SettingsIntent()
    data class UpdateSignatureUseHostConfig(val useHostConfig: Boolean) : SettingsIntent()
    data class UpdateSignatureMode(val mode: SignatureMode) : SettingsIntent()
    data class UpdateSignatureThresholdEnabled(val enabled: Boolean) : SettingsIntent()
    data class UpdateSignatureThreshold(val threshold: String) : SettingsIntent()
    data class UpdateSignatureSkipOption(val option: SignatureSkipOption) : SettingsIntent()
    data class UpdateSecondaryDisplayAdEnabled(val enabled: Boolean) : SettingsIntent()

    // SDK Initialization Parameters
    data class UpdateSdkAppId(val appId: String) : SettingsIntent()
    data class UpdateSdkMerchantId(val merchantId: String) : SettingsIntent()
    data class UpdateSdkSecretKey(val secretKey: String) : SettingsIntent()
    data class UpdateSdkRequestTimeoutMillis(val timeoutMillis: String) : SettingsIntent()
    data class UpdateSdkConfigTimeoutSeconds(val timeoutSeconds: String) : SettingsIntent()
    data class UpdateSdkResultDisplaySkip(val enabled: Boolean) : SettingsIntent()
    data class SwitchSdkEnvironment(val environment: SdkEnvironment) : SettingsIntent()
    object ApplySdkConfig : SettingsIntent()

    // Connected TaPro profile
    data class RefreshProfile(val terminalSn: String?) : SettingsIntent()
    data class RefreshAllProfiles(val terminalSns: List<String>) : SettingsIntent()
    data object NextProfilePage : SettingsIntent()
    data class UseCloudTerminal(val terminalSn: String) : SettingsIntent()

    // Cloud Configuration
    data class UpdateCloudApiKey(val apiKey: String) : SettingsIntent()
    data class UpdateCloudBaseUrl(val baseUrl: String) : SettingsIntent()
    data class UpdateCloudTerminalSn(val terminalSn: String) : SettingsIntent()
    data class UpdateCloudMerchantId(val merchantId: String) : SettingsIntent()
    data class UpdateCloudAppId(val appId: String) : SettingsIntent()
    data class UpdateCloudNotifyUrl(val notifyUrl: String) : SettingsIntent()
    data class UpdateCloudTerminalEventNotifyUrl(val terminalEventNotifyUrl: String) : SettingsIntent()
    data class UpdateCloudAllowTipAdjustment(val enabled: Boolean) : SettingsIntent()
    data class UpdateCloudPushToTerminal(val enabled: Boolean) : SettingsIntent()
    /** Add a custom value to a cloud field's dropdown option list */
    data class AddCloudOption(val field: String, val value: String) : SettingsIntent()

    // Tip Configuration (SALE and POST_AUTH only)
    data class UpdateLocalAllowTipAdjustment(val enabled: Boolean) : SettingsIntent()
    data class UpdateTipConfigEnabled(val enabled: Boolean) : SettingsIntent()
    data class UpdateTipUseHostConfig(val useHostConfig: Boolean) : SettingsIntent()
    data class UpdateTipOnScreenTip(val enabled: Boolean) : SettingsIntent()
    data class UpdateTipMode(val mode: TipConfigPreferences.TipMode) : SettingsIntent()
    data class UpdateTipIncludeModeField(val enabled: Boolean) : SettingsIntent()
    data class UpdateTipWithTax(val enabled: Boolean) : SettingsIntent()
    data class UpdateTipSuggestionsEnabled(val enabled: Boolean) : SettingsIntent()
    data class UpdateTipFeeMode(val mode: TipConfigPreferences.FeeMode) : SettingsIntent()
    data class UpdateTipSuggestionValue(val index: Int, val value: Int) : SettingsIntent()
    data class UpdateTipSuggestionName(val index: Int, val name: String) : SettingsIntent()
    object SaveTipConfig : SettingsIntent()

    // Sale surcharge rate mode (SurchargeConfig)
    data class UpdateSurchargeEnabled(val enabled: Boolean) : SettingsIntent()
    data class UpdateSurchargeUseHostConfig(val useHostConfig: Boolean) : SettingsIntent()
    data class UpdateSurchargeRate(val rate: String) : SettingsIntent()
    data class UpdateSurchargePosConfirmation(val enabled: Boolean) : SettingsIntent()

    // Tax Configuration
    data class UpdateTaxConfigEnabled(val enabled: Boolean) : SettingsIntent()
    data class UpdateTaxRate(val rate: Int) : SettingsIntent()
    data class UpdateStaffOperatorId(val operatorId: String) : SettingsIntent()
    data class UpdateStaffTipRecipientId(val tipRecipientId: String) : SettingsIntent()
    
    // Actions
    object TestConnection : SettingsIntent()
    /** LAN: auto-discover Taplink services via mDNS and connect to the first available */
    object AutoDiscoverAndConnect : SettingsIntent()
    /** LAN: launch the SDK QR scanner and connect using the scanned code */
    object ScanQrAndConnect : SettingsIntent()
    object ExitApplication : SettingsIntent()
    
    // Message Handling
    object DismissMessage : SettingsIntent()
    
    // Navigation event consumed
    object NavigationConsumed : SettingsIntent()
}
