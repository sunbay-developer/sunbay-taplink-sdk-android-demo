package com.sunmi.tapro.taplink.demo.ui.screens.settings

import com.sunmi.tapro.taplink.demo.model.LanEndpoint
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.model.ConnectionMode
import com.sunmi.tapro.taplink.demo.model.Message
import com.sunmi.tapro.taplink.demo.model.MessageAction
import com.sunmi.tapro.taplink.demo.model.MessageType
import com.sunmi.tapro.taplink.demo.service.ConnectionManager
import com.sunmi.tapro.taplink.demo.service.ConnectionState
import com.sunmi.tapro.taplink.demo.repository.lanStatus
import com.sunmi.tapro.taplink.demo.service.LocalSurchargePreferences
import com.sunmi.tapro.taplink.demo.service.LocalSaleTipPreferences
import com.sunmi.tapro.taplink.demo.service.TaplinkPaymentService
import com.sunmi.tapro.taplink.demo.service.TerminalInfo
import com.sunmi.tapro.taplink.demo.service.TerminalInfoCallback
import com.sunmi.tapro.taplink.demo.service.cloud.CloudBusinessException
import com.sunmi.tapro.taplink.demo.service.cloud.queryMerchantTerminalProfiles
import com.sunmi.tapro.taplink.demo.util.CloudPreferences
import com.sunmi.tapro.taplink.demo.util.ConnectionPreferences
import com.sunmi.tapro.taplink.demo.util.EnvironmentDefaults
import com.sunmi.tapro.taplink.demo.util.PrintReceiptMapping
import com.sunmi.tapro.taplink.demo.util.TaplinkSdkInitializer
import com.sunmi.tapro.taplink.demo.util.TaplinkSdkPreferences
import com.sunmi.tapro.taplink.demo.util.TaxConfigPreferences
import com.sunmi.tapro.taplink.demo.util.TipConfigPreferences
import com.sunmi.tapro.taplink.demo.util.StaffInfoPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Settings Screen ViewModel
 * 
 * Implements MVI (Model-View-Intent) architecture pattern for the Settings Screen.
 * Manages connection configuration, validates input, and handles connection testing.
 * 
 * Key Responsibilities:
 * - Connection mode selection
 * - Configuration input management
 * - Input validation (IP address, port)
 * - Settings persistence to SharedPreferences
 * - Connection testing
 * - Error handling with Message model
 * 
 * MVI Pattern:
 * - Intent: User actions (SettingsIntent sealed class)
 * - Model: UI state (SettingsState data class)
 * - View: Composable UI that observes state
 * 
 * State Management:
 * - Immutable state updates using copy()
 * - Single source of truth (StateFlow)
 * - Unidirectional data flow
 */
class SettingsViewModel(
    application: Application,
    private val connectionManager: ConnectionManager = DependencyProvider.connectionManager
) : AndroidViewModel(application) {
    
    companion object {
        private const val TAG = "SettingsViewModel"

        @Volatile
        private var cachedTerminalInfo: TerminalInfo? = null

        @Volatile
        private var cachedTerminalProfiles: Map<String, TerminalInfo> = emptyMap()
        
        // Default values
        private const val DEFAULT_IP_ADDRESS = ""
    }
    
    // MVI State
    private val _state = MutableStateFlow(
        SettingsState(
            terminalInfo = cachedTerminalInfo,
            terminalProfiles = cachedTerminalProfiles
        )
    )
    val state: StateFlow<SettingsState> = _state.asStateFlow()
    
    private var profileGeneration = 0
    private var profileJob: Job? = null

    init {
        loadSettings()
    }
    
    /**
     * Handle user intents
     * 
     * Central intent handler following MVI pattern.
     * All user actions are routed through this method.
     * 
     * @param intent User intent to handle
     */
    fun handleIntent(intent: SettingsIntent) {
        val before = _state.value
        when (intent) {
            is SettingsIntent.SelectMode -> selectMode(intent.mode)
            is SettingsIntent.UpdateAppToAppMode -> updateAppToAppMode(intent.mode)
            is SettingsIntent.UpdateCableProtocol -> updateCableProtocol(intent.protocol)
            is SettingsIntent.UpdateAdditionalEndpoints -> _state.update { it.copy(additionalEndpoints = intent.rows, lanBatchStatus = "") }
            is SettingsIntent.UpdateIpAddress -> updateIpAddress(intent.ipAddress)
            is SettingsIntent.UpdatePort -> updatePort(intent.port)
            is SettingsIntent.UpdateLanAutoReconnect ->
                updateLanAutoReconnect(intent.enabled)
            is SettingsIntent.UpdateCrossDeviceStrategy -> updateCrossDeviceStrategy(intent.strategy)
            is SettingsIntent.UpdateCrossDeviceIpAddress -> updateCrossDeviceIpAddress(intent.ipAddress)
            is SettingsIntent.UpdateCrossDevicePort -> updateCrossDevicePort(intent.port)
            is SettingsIntent.UpdateCrossDeviceCableProtocol -> updateCrossDeviceCableProtocol(intent.protocol)
            is SettingsIntent.UpdatePrintReceipt -> updatePrintReceipt(intent.printReceipt)
            is SettingsIntent.UpdateSignatureEnabled -> updateSignatureEnabled(intent.enabled)
            is SettingsIntent.UpdateSignatureUseHostConfig ->
                updateSignatureUseHostConfig(intent.useHostConfig)
            is SettingsIntent.UpdateSignatureMode -> updateSignatureMode(intent.mode)
            is SettingsIntent.UpdateSignatureThresholdEnabled ->
                updateSignatureThresholdEnabled(intent.enabled)
            is SettingsIntent.UpdateSignatureThreshold ->
                updateSignatureThreshold(intent.threshold)
            is SettingsIntent.UpdateSignatureSkipOption ->
                updateSignatureSkipOption(intent.option)
            is SettingsIntent.UpdateSecondaryDisplayAdEnabled ->
                updateSecondaryDisplayAdEnabled(intent.enabled)
            is SettingsIntent.UpdateSdkAppId -> updateSdkAppId(intent.appId)
            is SettingsIntent.UpdateSdkMerchantId -> updateSdkMerchantId(intent.merchantId)
            is SettingsIntent.UpdateSdkSecretKey -> updateSdkSecretKey(intent.secretKey)
            is SettingsIntent.UpdateSdkRequestTimeoutMillis ->
                updateSdkRequestTimeoutMillis(intent.timeoutMillis)
            is SettingsIntent.UpdateSdkConfigTimeoutSeconds ->
                updateSdkConfigTimeoutSeconds(intent.timeoutSeconds)
            is SettingsIntent.UpdateSdkResultDisplaySkip ->
                updateSdkResultDisplaySkip(intent.enabled)
            is SettingsIntent.SwitchSdkEnvironment -> switchSdkEnvironment(intent.environment)
            is SettingsIntent.ApplySdkConfig -> applySdkConfig()
            is SettingsIntent.UseCloudTerminal -> {
                updateCloudTerminalSn(intent.terminalSn)
                testConnection()
            }
            is SettingsIntent.RefreshProfile -> refreshProfile(intent.terminalSn)
            is SettingsIntent.RefreshAllProfiles -> refreshAllProfiles(intent.terminalSns)
            SettingsIntent.NextProfilePage -> before.cloudProfilePage?.nextToken?.let { refreshProfile(null, it) }
            is SettingsIntent.UpdateCloudApiKey -> updateCloudApiKey(intent.apiKey)
            is SettingsIntent.UpdateCloudBaseUrl -> updateCloudBaseUrl(intent.baseUrl)
            is SettingsIntent.UpdateCloudTerminalSn -> updateCloudTerminalSn(intent.terminalSn)
            is SettingsIntent.UpdateCloudMerchantId -> updateCloudMerchantId(intent.merchantId)
            is SettingsIntent.UpdateCloudAppId -> updateCloudAppId(intent.appId)
            is SettingsIntent.UpdateCloudNotifyUrl -> updateCloudNotifyUrl(intent.notifyUrl)
            is SettingsIntent.UpdateCloudTerminalEventNotifyUrl ->
                updateCloudTerminalEventNotifyUrl(intent.terminalEventNotifyUrl)
            is SettingsIntent.UpdateCloudAllowTipAdjustment -> {
                _state.update { it.copy(cloudAllowTipAdjustment = intent.enabled) }
                val context = getApplication<Application>()
                CloudPreferences.saveConfig(context, CloudPreferences.getConfig(context).copy(allowTipAdjustment = intent.enabled))
                DependencyProvider.cloudPaymentService.setAllowTipAdjustment(intent.enabled)
            }
            is SettingsIntent.UpdateCloudPushToTerminal -> updateCloudPushToTerminal(intent.enabled)
            is SettingsIntent.AddCloudOption -> addCloudOption(intent.field, intent.value)
            is SettingsIntent.UpdateLocalAllowTipAdjustment -> {
                LocalSaleTipPreferences.setAdjustmentAllowed(getApplication(), intent.enabled)
                _state.update { it.copy(localAllowTipAdjustment = intent.enabled) }
            }
            is SettingsIntent.UpdateTipConfigEnabled -> updateTipConfigEnabled(intent.enabled)
            is SettingsIntent.UpdateTipUseHostConfig -> updateTipUseHostConfig(intent.useHostConfig)
            is SettingsIntent.UpdateTipOnScreenTip -> updateTipOnScreenTip(intent.enabled)
            is SettingsIntent.UpdateTipMode -> updateTipMode(intent.mode)
            is SettingsIntent.UpdateTipIncludeModeField -> updateTipIncludeModeField(intent.enabled)
            is SettingsIntent.UpdateTipWithTax -> updateTipWithTax(intent.enabled)
            is SettingsIntent.UpdateTipSuggestionsEnabled -> updateTipSuggestionsEnabled(intent.enabled)
            is SettingsIntent.UpdateTipFeeMode -> updateTipFeeMode(intent.mode)
            is SettingsIntent.UpdateTipSuggestionValue -> updateTipSuggestionValue(intent.index, intent.value)
            is SettingsIntent.UpdateTipSuggestionName -> updateTipSuggestionName(intent.index, intent.name)
            is SettingsIntent.SaveTipConfig -> saveTipConfig()
            is SettingsIntent.UpdateSurchargeEnabled -> updateSurcharge { it.copy(enabled = intent.enabled) }
            is SettingsIntent.UpdateSurchargeUseHostConfig ->
                updateSurcharge { it.copy(useHostConfig = intent.useHostConfig) }
            is SettingsIntent.UpdateSurchargeRate -> updateSurcharge { it.copy(rate = sanitizeSurchargeRate(intent.rate)) }
            is SettingsIntent.UpdateSurchargePosConfirmation ->
                updateSurcharge { it.copy(posConfirmation = intent.enabled) }
            is SettingsIntent.UpdateTaxConfigEnabled -> updateTaxConfigEnabled(intent.enabled)
            is SettingsIntent.UpdateTaxRate -> updateTaxRate(intent.rate)
            is SettingsIntent.UpdateStaffOperatorId -> updateStaffOperatorId(intent.operatorId)
            is SettingsIntent.UpdateStaffTipRecipientId ->
                updateStaffTipRecipientId(intent.tipRecipientId)
            is SettingsIntent.TestConnection -> testConnection()
            is SettingsIntent.ConnectEndpoint -> testConnection(intent.endpoint)
            is SettingsIntent.DisconnectEndpoint -> {
                val key = intent.endpoint.normalized()
                try {
                    val directory = DependencyProvider.terminalDirectory
                    if (directory.state.value.lanStatus(key, connectionManager.connectionState.value).connectedWithoutDetails) {
                        // The public SDK can release an unidentified legacy connection through disconnect-all.
                        connectionManager.disconnect()
                    } else {
                        directory.disconnectEndpoint(key)
                    }
                    _state.update { it.copy(endpointErrors = it.endpointErrors - key) }
                } catch (e: Exception) {
                    _state.update { it.copy(endpointErrors = it.endpointErrors + (key to (e.message ?: "Disconnect failed"))) }
                }
            }
            is SettingsIntent.AutoDiscoverAndConnect -> autoDiscoverAndConnect()
            is SettingsIntent.ScanQrAndConnect -> scanQrAndConnect()
            is SettingsIntent.ExitApplication -> exitApplication()
            is SettingsIntent.DismissMessage -> dismissMessage()
            is SettingsIntent.NavigationConsumed -> navigationConsumed()
        }
        val after = _state.value
        if (before.selectedMode != after.selectedMode || before.cloudApiKey != after.cloudApiKey ||
            before.cloudBaseUrl != after.cloudBaseUrl || before.cloudAppId != after.cloudAppId ||
            before.cloudMerchantId != after.cloudMerchantId || before.sdkMerchantId != after.sdkMerchantId) {
            profileGeneration++
            profileJob?.cancel()
            _state.update {
                it.copy(
                    cloudProfilePage = null,
                    isProfileLoading = false,
                    isLoadingMoreCloudProfiles = false,
                    loadingProfileSn = null
                )
            }
        }
    }
    
    /**
     * Load settings from SharedPreferences
     * 
     * Loads saved connection configuration and populates the state.
     * Called during initialization.
     */
    private fun loadSettings() {
        viewModelScope.launch {
            try {
                val context = getApplication<Application>()
                
                // Load connection mode
                val savedMode = ConnectionPreferences.getConnectionMode(context)
                val mode = when (savedMode) {
                    ConnectionPreferences.ConnectionMode.ON_DEVICE -> ConnectionMode.ON_DEVICE
                    ConnectionPreferences.ConnectionMode.CROSS_DEVICE -> ConnectionMode.CROSS_DEVICE
                    ConnectionPreferences.ConnectionMode.APP_TO_APP -> ConnectionMode.APP_TO_APP
                    ConnectionPreferences.ConnectionMode.CABLE -> ConnectionMode.CABLE
                    ConnectionPreferences.ConnectionMode.LAN -> ConnectionMode.LAN
                    ConnectionPreferences.ConnectionMode.CLOUD -> ConnectionMode.CLOUD
                    ConnectionPreferences.ConnectionMode.SUB_SCREEN -> ConnectionMode.SUB_SCREEN
                }
                
                // Load Cable protocol
                val savedCableProtocol = ConnectionPreferences.getCableProtocol(context)
                val savedAppToAppMode = ConnectionPreferences.getAppToAppMode(context)
                
                // Load LAN configuration
                val (savedIp, savedPort) = ConnectionPreferences.getLanConfig(context)
                val savedLanAutoReconnect =
                    ConnectionPreferences.isLanAutoReconnectEnabled(context)

                // Load Cross-Device configuration
                val savedCrossDeviceStrategy = ConnectionPreferences.getCrossDeviceStrategy(context)
                val (savedCrossDeviceIp, savedCrossDevicePort) = ConnectionPreferences.getCrossDeviceLanConfig(context)
                val savedCrossDeviceCableProtocol =
                    ConnectionPreferences.getCrossDeviceCableProtocol(context)
                
                // Load print receipt configuration
                val savedPrintReceipt = ConnectionPreferences.getPrintReceipt(context)
                val savedSignatureEnabled = ConnectionPreferences.isSignatureEnabled(context)
                val savedSignatureUseHostConfig =
                    ConnectionPreferences.isSignatureUseHostConfig(context)
                val savedSignatureMode = ConnectionPreferences.getSignatureMode(context)
                val savedSignatureThresholdEnabled =
                    ConnectionPreferences.isSignatureThresholdEnabled(context)
                val savedSignatureThreshold = ConnectionPreferences.getSignatureThreshold(context)
                val savedSignatureSkipOption = ConnectionPreferences.getSignatureSkipOption(context)
                val savedSecondaryDisplayAdEnabled =
                    ConnectionPreferences.isSecondaryDisplayAdEnabled(context)
                // Sync to payment service (from :service module)
                TaplinkPaymentService.getInstance().setPrintReceipt(PrintReceiptMapping.toSdk(savedPrintReceipt))
                // Sync to cloud payment service (uses string name directly)
                com.sunmi.tapro.taplink.demo.di.DependencyProvider.cloudPaymentService.setPrintReceipt(savedPrintReceipt.name)

                // Load SDK credentials (TaplinkSDK.init params)
                val sdkConfig = TaplinkSdkPreferences.getConfig(context, TaplinkSdkInitializer.DEFAULT_CONFIG)
                val requestTimeoutValue = sdkConfig.requestTimeoutMillis?.toString() ?: ""

                // Load Cloud configuration
                val cloudConfig = CloudPreferences.getConfig(context)
                
                // Sync callback URLs and pushToTerminal to cloud payment service
                com.sunmi.tapro.taplink.demo.di.DependencyProvider.cloudPaymentService.setNotifyUrl(cloudConfig.notifyUrl)
                com.sunmi.tapro.taplink.demo.di.DependencyProvider.cloudPaymentService
                    .setTerminalEventNotifyUrl(cloudConfig.terminalEventNotifyUrl)
                com.sunmi.tapro.taplink.demo.di.DependencyProvider.cloudPaymentService.setAllowTipAdjustment(cloudConfig.allowTipAdjustment)
                com.sunmi.tapro.taplink.demo.di.DependencyProvider.cloudPaymentService.setPushToTerminal(cloudConfig.pushToTerminal)
                val surchargeSettings = LocalSurchargePreferences.get(context)
                syncCloudSurcharge(surchargeSettings)

                // Load dropdown options for Cloud fields
                val apiKeyOptions = CloudPreferences.getFieldOptions(context, CloudPreferences.CloudField.API_KEY)
                val baseUrlOptions = CloudPreferences.getBaseUrlOptions(context)
                val terminalSnOptions = CloudPreferences.getFieldOptions(context, CloudPreferences.CloudField.TERMINAL_SN)
                val merchantIdOptions = CloudPreferences.getFieldOptions(context, CloudPreferences.CloudField.MERCHANT_ID)
                val appIdOptions = CloudPreferences.getFieldOptions(context, CloudPreferences.CloudField.APP_ID)
                val notifyUrlOptions = CloudPreferences.getNotifyUrlOptions(context)
                val terminalEventNotifyUrlOptions =
                    CloudPreferences.getTerminalEventNotifyUrlOptions(context)

                // Load Tip Configuration
                val tipConfig = TipConfigPreferences.getConfig(context)
                com.sunmi.tapro.taplink.demo.di.DependencyProvider.cloudPaymentService
                    .setTipModeFieldEnabled(tipConfig.includeTipMode)

                // Load Tax Configuration
                val taxConfig = TaxConfigPreferences.getConfig(context)
                val staffConfig = StaffInfoPreferences.getConfig(context)
                
                // Update state with loaded values
                // For security: don't show existing secret key, only track its existence
                    val sdkEnvironment = when (sdkConfig.appId) {
                        EnvironmentDefaults.Uat.SDK_APP_ID -> SdkEnvironment.UAT
                        EnvironmentDefaults.Prod.SDK_APP_ID -> SdkEnvironment.PROD
                        else -> SdkEnvironment.UAT
                    }
                _state.update {
                    it.copy(
                        selectedMode = mode,
                        appToAppMode = savedAppToAppMode,
                        cableProtocol = savedCableProtocol,
                        additionalEndpoints = ConnectionPreferences.additionalEndpoints(context,
                            if (mode == ConnectionMode.LAN) savedPort else savedCrossDevicePort),
                        ipAddress = savedIp ?: DEFAULT_IP_ADDRESS,
                        port = savedPort.toString(),
                        crossDeviceStrategy = savedCrossDeviceStrategy,
                        crossDeviceIpAddress = savedCrossDeviceIp ?: DEFAULT_IP_ADDRESS,
                        crossDevicePort = savedCrossDevicePort.toString(),
                        crossDeviceCableProtocol = savedCrossDeviceCableProtocol,
                        printReceipt = savedPrintReceipt,
                        signatureEnabled = savedSignatureEnabled,
                        signatureUseHostConfig = savedSignatureUseHostConfig,
                        signatureMode = savedSignatureMode,
                        signatureThresholdEnabled = savedSignatureThresholdEnabled,
                        signatureThreshold = savedSignatureThreshold,
                        signatureSkipOption = savedSignatureSkipOption,
                        secondaryDisplayAdEnabled = savedSecondaryDisplayAdEnabled,
                        cloudApiKey = cloudConfig.apiKey,
                        cloudBaseUrl = cloudConfig.baseUrl,
                        cloudTerminalSn = cloudConfig.terminalSn,
                        cloudMerchantId = cloudConfig.merchantId,
                        cloudAppId = cloudConfig.appId,
                        cloudNotifyUrl = cloudConfig.notifyUrl,
                        cloudTerminalEventNotifyUrl = cloudConfig.terminalEventNotifyUrl,
                        cloudPushToTerminal = cloudConfig.pushToTerminal,
                        cloudAllowTipAdjustment = cloudConfig.allowTipAdjustment,
                        cloudApiKeyOptions = apiKeyOptions,
                        cloudBaseUrlOptions = baseUrlOptions,
                        cloudTerminalSnOptions = terminalSnOptions,
                        cloudMerchantIdOptions = merchantIdOptions,
                        cloudAppIdOptions = appIdOptions,
                        cloudNotifyUrlOptions = notifyUrlOptions,
                        cloudTerminalEventNotifyUrlOptions = terminalEventNotifyUrlOptions,
                        sdkEnvironment = sdkEnvironment,
                        lanAutoReconnect = savedLanAutoReconnect,
                        sdkAppId = sdkConfig.appId,
                        sdkMerchantId = sdkConfig.merchantId,
                        sdkSecretKey = "", // Don't load existing secret key for security
                        sdkRequestTimeoutMillis = requestTimeoutValue,
                        sdkConfigTimeoutSeconds = sdkConfig.configTimeoutSeconds?.toString() ?: "",
                        sdkResultDisplaySkip = sdkConfig.resultDisplaySkip,
                        sdkSecretKeyChanged = false,
                        hasExistingSecretKey = sdkConfig.secretKey.isNotBlank(), // Track if secret key exists
                        localAllowTipAdjustment = LocalSaleTipPreferences.isAdjustmentAllowed(context),
                        surcharge = surchargeSettings,
                        tipConfigEnabled = tipConfig.enabled,
                        tipUseHostConfig = tipConfig.useHostConfig,
                        tipOnScreenTip = tipConfig.onScreenTip,
                        tipMode = tipConfig.tipMode,
                        tipIncludeModeField = tipConfig.includeTipMode,
                        tipWithTax = tipConfig.tipWithTax,
                        tipSuggestionsEnabled = tipConfig.suggestionsEnabled,
                        tipFeeMode = tipConfig.feeMode,
                        tipSuggestionValue1 = tipConfig.suggestionValue1,
                        tipSuggestionValue2 = tipConfig.suggestionValue2,
                        tipSuggestionValue3 = tipConfig.suggestionValue3,
                        tipSuggestionName1 = tipConfig.suggestionName1,
                        tipSuggestionName2 = tipConfig.suggestionName2,
                        tipSuggestionName3 = tipConfig.suggestionName3,
                        taxConfigEnabled = taxConfig.enabled,
                        taxRate = taxConfig.taxRate,
                        staffOperatorId = staffConfig.operatorId,
                        staffTipRecipientId = staffConfig.tipRecipientId,
                        isLoading = false
                    )
                }
                
            } catch (e: Exception) {
                android.util.Log.e(TAG, "Failed to load settings", e)
                _state.update {
                    it.copy(
                        isLoading = false,
                        message = Message(
                            type = MessageType.ERROR,
                            title = "Load Error",
                            content = "Failed to load settings: ${e.message}",
                            actions = listOf(MessageAction.DISMISS)
                        )
                    )
                }
            }
        }
    }
    
    // Intent Handlers
    
    /**
     * Select connection mode
     * 
     * Updates the selected connection mode in the state.
     * 
     * @param mode Connection mode to select
     */
    private fun selectMode(mode: ConnectionMode) {
        _state.update { it.copy(selectedMode = mode) }
    }
    
    /**
     * Update Cable connection mode (protocol) for Cable mode
     * 
     * @param protocol SDK Cable protocol: USB_AOA, USB_VSP, RS232
     */
    private fun updateCableProtocol(protocol: ConnectionPreferences.CableProtocol) {
        _state.update { it.copy(cableProtocol = protocol) }
    }

    /**
     * Update App-to-App mode (CUSTOM / HEADLESS).
     */
    private fun updateAppToAppMode(mode: ConnectionPreferences.AppToAppMode) {
        _state.update { it.copy(appToAppMode = mode) }
    }
    
    /**
     * Update IP address for LAN mode
     * 
     * @param ipAddress IP address of payment terminal
     */
    private fun updateIpAddress(ipAddress: String) {
        _state.update { it.copy(ipAddress = ipAddress) }
    }
    
    /**
     * Update port for LAN mode
     * 
     * @param port Port number for LAN connection
     */
    private fun updatePort(port: String) {
        _state.update { it.copy(port = port) }
    }

    private fun updateLanAutoReconnect(enabled: Boolean) {
        _state.update { it.copy(lanAutoReconnect = enabled) }
        ConnectionPreferences.saveLanAutoReconnect(
            getApplication<Application>(),
            enabled
        )
    }

    /** Update Cross-Device connection strategy (LAN / CABLE). */
    private fun updateCrossDeviceStrategy(strategy: ConnectionPreferences.CrossDeviceStrategy) {
        _state.update { it.copy(crossDeviceStrategy = strategy) }
    }

    /** Update LAN host used by CROSS_DEVICE's LAN strategy. */
    private fun updateCrossDeviceIpAddress(ipAddress: String) {
        _state.update { it.copy(crossDeviceIpAddress = ipAddress) }
    }

    /** Update LAN port used by CROSS_DEVICE's LAN strategy. */
    private fun updateCrossDevicePort(port: String) {
        _state.update { it.copy(crossDevicePort = port) }
    }

    /** Update cable protocol used by CROSS_DEVICE's CABLE strategy. */
    private fun updateCrossDeviceCableProtocol(protocol: ConnectionPreferences.CableProtocol) {
        _state.update { it.copy(crossDeviceCableProtocol = protocol) }
    }

    /**
     * Update print receipt option
     * 
     * @param printReceipt Print receipt option
     */
    private fun updatePrintReceipt(printReceipt: PrintReceipt) {
        viewModelScope.launch {
            _state.update { it.copy(printReceipt = printReceipt) }
            val context = getApplication<Application>()
            ConnectionPreferences.savePrintReceipt(context, printReceipt)
            // Sync to payment service (from :service module)
            TaplinkPaymentService.getInstance().setPrintReceipt(PrintReceiptMapping.toSdk(printReceipt))
            // Sync to cloud payment service (uses string name directly)
            com.sunmi.tapro.taplink.demo.di.DependencyProvider.cloudPaymentService.setPrintReceipt(printReceipt.name)
        }
    }

    private fun updateSignatureEnabled(enabled: Boolean) {
        _state.update { it.copy(signatureEnabled = enabled) }
        val context = getApplication<Application>()
        ConnectionPreferences.saveSignatureEnabled(context, enabled)
    }

    private fun updateSignatureUseHostConfig(useHostConfig: Boolean) {
        _state.update { it.copy(signatureUseHostConfig = useHostConfig) }
        val context = getApplication<Application>()
        ConnectionPreferences.saveSignatureUseHostConfig(context, useHostConfig)
    }

    private fun updateSignatureMode(mode: SignatureMode) {
        _state.update {
            it.copy(
                signatureMode = mode,
                signatureThresholdEnabled = if (mode == SignatureMode.NONE) {
                    false
                } else {
                    it.signatureThresholdEnabled
                }
            )
        }
        val context = getApplication<Application>()
        ConnectionPreferences.saveSignatureMode(context, mode)
        if (mode == SignatureMode.NONE) {
            ConnectionPreferences.saveSignatureThresholdEnabled(context, false)
        }
    }

    private fun updateSignatureThresholdEnabled(enabled: Boolean) {
        _state.update { it.copy(signatureThresholdEnabled = enabled) }
        ConnectionPreferences.saveSignatureThresholdEnabled(
            getApplication<Application>(),
            enabled
        )
    }

    private fun updateSignatureSkipOption(option: SignatureSkipOption) {
        _state.update { it.copy(signatureSkipOption = option) }
        ConnectionPreferences.saveSignatureSkipOption(getApplication<Application>(), option)
    }

    private fun updateSignatureThreshold(threshold: String) {
        val normalized = threshold.filter { it.isDigit() }
        _state.update { it.copy(signatureThreshold = normalized) }
        ConnectionPreferences.saveSignatureThreshold(
            getApplication<Application>(),
            normalized
        )
    }

    private fun updateSecondaryDisplayAdEnabled(enabled: Boolean) {
        _state.update { it.copy(secondaryDisplayAdEnabled = enabled) }
        ConnectionPreferences.saveSecondaryDisplayAdEnabled(getApplication<Application>(), enabled)
        DependencyProvider.taplinkPaymentService.setSecondaryDisplayEnabled(enabled)
    }

    private fun updateSdkAppId(appId: String) {
        _state.update { it.copy(sdkAppId = appId) }
    }

    private fun updateSdkMerchantId(merchantId: String) {
        _state.update { it.copy(sdkMerchantId = merchantId) }
    }

    private fun updateSdkSecretKey(secretKey: String) {
        _state.update { 
            it.copy(
                sdkSecretKey = secretKey,
                sdkSecretKeyChanged = true // Mark that user has entered a new secret key
            ) 
        }
    }

    private fun updateSdkRequestTimeoutMillis(timeoutMillis: String) {
        _state.update {
            it.copy(
                sdkRequestTimeoutMillis = timeoutMillis.filter(Char::isDigit)
            )
        }
    }

    private fun updateSdkConfigTimeoutSeconds(timeoutSeconds: String) {
        _state.update {
            it.copy(
                sdkConfigTimeoutSeconds = timeoutSeconds.filter(Char::isDigit)
            )
        }
    }

    private fun updateSdkResultDisplaySkip(enabled: Boolean) {
        _state.update { it.copy(sdkResultDisplaySkip = enabled) }
    }

    private fun switchSdkEnvironment(environment: SdkEnvironment) {
        val appId = if (environment == SdkEnvironment.UAT) {
            EnvironmentDefaults.Uat.SDK_APP_ID
        } else {
            EnvironmentDefaults.Prod.SDK_APP_ID
        }
        val merchantId = if (environment == SdkEnvironment.UAT) {
            EnvironmentDefaults.Uat.SDK_MERCHANT_ID
        } else {
            EnvironmentDefaults.Prod.SDK_MERCHANT_ID
        }
        val secret = if (environment == SdkEnvironment.UAT) {
            EnvironmentDefaults.Uat.SDK_AUTH_KEY
        } else {
            EnvironmentDefaults.Prod.SDK_AUTH_KEY
        }
        val cloudAppId = if (environment == SdkEnvironment.UAT) {
            EnvironmentDefaults.Uat.CLOUD_APP_ID
        } else {
            EnvironmentDefaults.Prod.CLOUD_APP_ID
        }
        val cloudApiKey = if (environment == SdkEnvironment.UAT) {
            EnvironmentDefaults.Uat.CLOUD_API_KEY
        } else {
            EnvironmentDefaults.Prod.CLOUD_API_KEY
        }
        val cloudBaseUrl = if (environment == SdkEnvironment.UAT) {
            EnvironmentDefaults.Uat.CLOUD_BASE_URL
        } else {
            EnvironmentDefaults.Prod.CLOUD_BASE_URL
        }
        val cloudMerchantId = if (environment == SdkEnvironment.UAT) {
            EnvironmentDefaults.Uat.SDK_MERCHANT_ID
        } else {
            EnvironmentDefaults.Prod.SDK_MERCHANT_ID
        }
        val cloudTerminalSn = if (environment == SdkEnvironment.UAT) {
            EnvironmentDefaults.Uat.CLOUD_TERMINAL_SN
        } else {
            EnvironmentDefaults.Prod.CLOUD_TERMINAL_SN
        }
        val cloudNotifyUrl = if (environment == SdkEnvironment.UAT) {
            EnvironmentDefaults.Uat.CLOUD_NOTIFY_URL
        } else {
            EnvironmentDefaults.Prod.CLOUD_NOTIFY_URL
        }
        val cloudTerminalEventNotifyUrl = if (environment == SdkEnvironment.UAT) {
            EnvironmentDefaults.Uat.CLOUD_TERMINAL_EVENT_NOTIFY_URL
        } else {
            EnvironmentDefaults.Prod.CLOUD_TERMINAL_EVENT_NOTIFY_URL
        }
        _state.update {
            it.copy(
                sdkEnvironment = environment,
                sdkAppId = appId,
                sdkMerchantId = merchantId,
                sdkSecretKey = secret,
                sdkSecretKeyChanged = true,
                cloudAppId = cloudAppId,
                cloudApiKey = cloudApiKey,
                cloudBaseUrl = cloudBaseUrl,
                cloudMerchantId = cloudMerchantId,
                cloudTerminalSn = cloudTerminalSn,
                cloudNotifyUrl = cloudNotifyUrl,
                cloudTerminalEventNotifyUrl = cloudTerminalEventNotifyUrl
            )
        }

        // Persist cloud parameters immediately even when current mode is not CLOUD.
        // This ensures SDK environment switching keeps Cloud config in sync.
        viewModelScope.launch {
            val context = getApplication<Application>()
            val current = _state.value
            CloudPreferences.saveConfig(
                context,
                CloudPreferences.CloudConfig(
                    apiKey = current.cloudApiKey.trim(),
                    baseUrl = current.cloudBaseUrl.trim(),
                    terminalSn = current.cloudTerminalSn.trim(),
                    merchantId = current.cloudMerchantId.trim(),
                    appId = current.cloudAppId.trim(),
                    notifyUrl = current.cloudNotifyUrl.trim(),
                    terminalEventNotifyUrl = current.cloudTerminalEventNotifyUrl.trim(),
                    pushToTerminal = current.cloudPushToTerminal,
                    allowTipAdjustment = current.cloudAllowTipAdjustment
                )
            )
            com.sunmi.tapro.taplink.demo.di.DependencyProvider.cloudPaymentService
                .setNotifyUrl(current.cloudNotifyUrl.trim())
            com.sunmi.tapro.taplink.demo.di.DependencyProvider.cloudPaymentService
                .setTerminalEventNotifyUrl(current.cloudTerminalEventNotifyUrl.trim())
            com.sunmi.tapro.taplink.demo.di.DependencyProvider.cloudPaymentService
                .setPushToTerminal(current.cloudPushToTerminal)
            com.sunmi.tapro.taplink.demo.di.DependencyProvider.cloudPaymentService
                .setAllowTipAdjustment(current.cloudAllowTipAdjustment)
        }
    }

    private fun updateCloudApiKey(apiKey: String) {
        _state.update { it.copy(cloudApiKey = apiKey) }
    }

    private fun updateCloudBaseUrl(baseUrl: String) {
        _state.update { it.copy(cloudBaseUrl = baseUrl) }
    }

    private fun updateCloudTerminalSn(terminalSn: String) {
        _state.update { it.copy(cloudTerminalSn = terminalSn) }
    }

    private fun updateCloudMerchantId(merchantId: String) {
        _state.update { it.copy(cloudMerchantId = merchantId) }
    }

    private fun updateCloudAppId(appId: String) {
        _state.update { it.copy(cloudAppId = appId) }
    }

    private fun updateCloudNotifyUrl(notifyUrl: String) {
        _state.update { it.copy(cloudNotifyUrl = notifyUrl) }
    }

    private fun updateCloudTerminalEventNotifyUrl(terminalEventNotifyUrl: String) {
        _state.update { it.copy(cloudTerminalEventNotifyUrl = terminalEventNotifyUrl) }
    }

    private fun updateCloudPushToTerminal(enabled: Boolean) {
        _state.update { it.copy(cloudPushToTerminal = enabled) }
    }

    /**
     * Add a custom value to a cloud field's dropdown option list and refresh options.
     * [field] is one of: "apiKey", "baseUrl", "terminalSn", "merchantId", "appId",
     * "notifyUrl", "terminalEventNotifyUrl"
     */
    private fun addCloudOption(field: String, value: String) {
        if (value.isBlank()) return
        viewModelScope.launch {
            val context = getApplication<Application>()
            when (field) {
                "apiKey" -> {
                    CloudPreferences.addOption(context, CloudPreferences.CloudField.API_KEY, value)
                    _state.update { it.copy(
                        cloudApiKey = value,
                        cloudApiKeyOptions = CloudPreferences.getFieldOptions(context, CloudPreferences.CloudField.API_KEY)
                    ) }
                }
                "baseUrl" -> {
                    CloudPreferences.addBaseUrlOption(context, value)
                    _state.update { it.copy(
                        cloudBaseUrl = value,
                        cloudBaseUrlOptions = CloudPreferences.getBaseUrlOptions(context)
                    ) }
                }
                "terminalSn" -> {
                    CloudPreferences.addOption(context, CloudPreferences.CloudField.TERMINAL_SN, value)
                    _state.update { it.copy(
                        cloudTerminalSn = value,
                        cloudTerminalSnOptions = CloudPreferences.getFieldOptions(context, CloudPreferences.CloudField.TERMINAL_SN)
                    ) }
                }
                "merchantId" -> {
                    CloudPreferences.addOption(context, CloudPreferences.CloudField.MERCHANT_ID, value)
                    _state.update { it.copy(
                        cloudMerchantId = value,
                        cloudMerchantIdOptions = CloudPreferences.getFieldOptions(context, CloudPreferences.CloudField.MERCHANT_ID)
                    ) }
                }
                "appId" -> {
                    CloudPreferences.addOption(context, CloudPreferences.CloudField.APP_ID, value)
                    _state.update { it.copy(
                        cloudAppId = value,
                        cloudAppIdOptions = CloudPreferences.getFieldOptions(context, CloudPreferences.CloudField.APP_ID)
                    ) }
                }
                "notifyUrl" -> {
                    CloudPreferences.addNotifyUrlOption(context, value)
                    _state.update { it.copy(
                        cloudNotifyUrl = value,
                        cloudNotifyUrlOptions = CloudPreferences.getNotifyUrlOptions(context)
                    ) }
                }
                "terminalEventNotifyUrl" -> {
                    CloudPreferences.addTerminalEventNotifyUrlOption(context, value)
                    _state.update { it.copy(
                        cloudTerminalEventNotifyUrl = value,
                        cloudTerminalEventNotifyUrlOptions =
                            CloudPreferences.getTerminalEventNotifyUrlOptions(context)
                    ) }
                }
            }
        }
    }

    // ── Tip Configuration handlers ──────────────────────────────────────────────

    /**
     * Persist current tip config state to SharedPreferences immediately.
     * Called after every tip config field change so the setting takes effect
     * in real-time without requiring a separate "Save" action.
     */
    private fun persistTipConfig() {
        val currentState = _state.value
        val config = TipConfigPreferences.TipConfigData(
            enabled = currentState.tipConfigEnabled,
            useHostConfig = currentState.tipUseHostConfig,
            onScreenTip = currentState.tipOnScreenTip,
            tipMode = currentState.tipMode,
            includeTipMode = currentState.tipIncludeModeField,
            tipWithTax = currentState.tipWithTax,
            suggestionsEnabled = currentState.tipSuggestionsEnabled,
            feeMode = currentState.tipFeeMode,
            suggestionValue1 = currentState.tipSuggestionValue1,
            suggestionValue2 = currentState.tipSuggestionValue2,
            suggestionValue3 = currentState.tipSuggestionValue3,
            suggestionName1 = currentState.tipSuggestionName1,
            suggestionName2 = currentState.tipSuggestionName2,
            suggestionName3 = currentState.tipSuggestionName3
        )
        val context = getApplication<Application>()
        TipConfigPreferences.saveConfig(context, config)
        android.util.Log.d(TAG, "TipConfig persisted: enabled=${config.enabled}, onScreenTip=${config.onScreenTip}, " +
                "tipMode=${config.tipMode}, tipWithTax=${config.tipWithTax}, " +
                "suggestions=${if (config.suggestionsEnabled) "${config.feeMode}:[${config.suggestionValue1},${config.suggestionValue2},${config.suggestionValue3}]" else "disabled"}")
    }

    /** Persists every change; only a valid configuration is pushed to the Cloud service. */
    private fun updateSurcharge(
        change: (LocalSurchargePreferences.SurchargeSettings) -> LocalSurchargePreferences.SurchargeSettings
    ) {
        val updated = change(_state.value.surcharge)
        _state.update { it.copy(surcharge = updated) }
        LocalSurchargePreferences.save(getApplication(), updated)
        syncCloudSurcharge(updated)
    }

    private fun syncCloudSurcharge(settings: LocalSurchargePreferences.SurchargeSettings) {
        val config = if (settings.isValid) settings.toSdkConfig() else null
        DependencyProvider.cloudPaymentService.setSurchargeConfig(config)
    }

    /** Keeps digits and one decimal point, at most three decimals, e.g. `3.5`. */
    private fun sanitizeSurchargeRate(text: String): String {
        val filtered = text.filter { it.isDigit() || it == '.' }
        val dot = filtered.indexOf('.')
        val normalized = if (dot < 0) filtered else filtered.substring(0, dot + 1) + filtered.substring(dot + 1).replace(".", "")
        val parts = normalized.split('.')
        return if (parts.size == 2) parts[0].take(3) + "." + parts[1].take(3) else normalized.take(3)
    }

    private fun updateTipConfigEnabled(enabled: Boolean) {
        _state.update { it.copy(tipConfigEnabled = enabled) }
        persistTipConfig()
    }

    private fun updateTipUseHostConfig(useHostConfig: Boolean) {
        _state.update { it.copy(tipUseHostConfig = useHostConfig) }
        persistTipConfig()
    }

    private fun updateTipOnScreenTip(enabled: Boolean) {
        _state.update { it.copy(tipOnScreenTip = enabled) }
        persistTipConfig()
    }

    private fun updateTipMode(mode: TipConfigPreferences.TipMode) {
        _state.update { it.copy(tipMode = mode) }
        persistTipConfig()
    }

    private fun updateTipIncludeModeField(enabled: Boolean) {
        _state.update { it.copy(tipIncludeModeField = enabled) }
        com.sunmi.tapro.taplink.demo.di.DependencyProvider.cloudPaymentService
            .setTipModeFieldEnabled(enabled)
        persistTipConfig()
    }

    private fun updateTipWithTax(enabled: Boolean) {
        _state.update { it.copy(tipWithTax = enabled) }
        persistTipConfig()
    }

    private fun updateTipSuggestionsEnabled(enabled: Boolean) {
        _state.update { it.copy(tipSuggestionsEnabled = enabled) }
        persistTipConfig()
    }

    private fun updateTipFeeMode(mode: TipConfigPreferences.FeeMode) {
        _state.update { it.copy(tipFeeMode = mode) }
        persistTipConfig()
    }

    private fun updateTipSuggestionValue(index: Int, value: Int) {
        _state.update {
            when (index) {
                0 -> it.copy(tipSuggestionValue1 = value)
                1 -> it.copy(tipSuggestionValue2 = value)
                2 -> it.copy(tipSuggestionValue3 = value)
                else -> it
            }
        }
        persistTipConfig()
    }

    private fun updateTipSuggestionName(index: Int, name: String) {
        _state.update {
            when (index) {
                0 -> it.copy(tipSuggestionName1 = name)
                1 -> it.copy(tipSuggestionName2 = name)
                2 -> it.copy(tipSuggestionName3 = name)
                else -> it
            }
        }
        persistTipConfig()
    }

    /**
     * Explicit save action for tip config.
     * Validates suggestion values and shows confirmation message.
     * All fields are already persisted on each change; this provides
     * user feedback and an extra validation gate for suggestion values.
     */
    private fun saveTipConfig() {
        viewModelScope.launch {
            val currentState = _state.value
            val config = TipConfigPreferences.TipConfigData(
                enabled = currentState.tipConfigEnabled,
                onScreenTip = currentState.tipOnScreenTip,
                tipMode = currentState.tipMode,
                includeTipMode = currentState.tipIncludeModeField,
                tipWithTax = currentState.tipWithTax,
                suggestionsEnabled = currentState.tipSuggestionsEnabled,
                feeMode = currentState.tipFeeMode,
                suggestionValue1 = currentState.tipSuggestionValue1,
                suggestionValue2 = currentState.tipSuggestionValue2,
                suggestionValue3 = currentState.tipSuggestionValue3,
                suggestionName1 = currentState.tipSuggestionName1,
                suggestionName2 = currentState.tipSuggestionName2,
                suggestionName3 = currentState.tipSuggestionName3
            )

            if (currentState.tipSuggestionsEnabled && !config.areSuggestionsValid()) {
                _state.update {
                    it.copy(
                        message = Message(
                            type = MessageType.ERROR,
                            title = "Invalid Tip Suggestions",
                            content = "Suggestion values must be non-negative numbers.",
                            actions = listOf(MessageAction.DISMISS)
                        )
                    )
                }
                return@launch
            }

            val context = getApplication<Application>()
            TipConfigPreferences.saveConfig(context, config)
            _state.update {
                it.copy(
                    message = Message(
                        type = MessageType.SUCCESS,
                        title = "Tip Config Saved",
                        content = "Tip configuration has been saved and will be applied to SALE and POST_AUTH transactions.",
                        actions = listOf(MessageAction.DISMISS)
                    )
                )
            }
        }
    }

    // ── Tax Configuration handlers ──────────────────────────────────────────────

    private fun persistTaxConfig() {
        val context = getApplication<Application>()
        val currentState = _state.value
        TaxConfigPreferences.saveConfig(
            context,
            TaxConfigPreferences.TaxConfigData(
                enabled = currentState.taxConfigEnabled,
                taxRate = currentState.taxRate
            )
        )
    }

    private fun updateTaxConfigEnabled(enabled: Boolean) {
        _state.update { it.copy(taxConfigEnabled = enabled) }
        persistTaxConfig()
    }

    private fun updateTaxRate(rate: Int) {
        _state.update { it.copy(taxRate = rate) }
        persistTaxConfig()
    }

    private fun updateStaffOperatorId(operatorId: String) {
        _state.update { it.copy(staffOperatorId = operatorId) }
        persistStaffInfo()
    }

    private fun updateStaffTipRecipientId(tipRecipientId: String) {
        _state.update { it.copy(staffTipRecipientId = tipRecipientId) }
        persistStaffInfo()
    }

    private fun persistStaffInfo() {
        val current = _state.value
        StaffInfoPreferences.saveConfig(
            getApplication(),
            StaffInfoPreferences.StaffInfoConfig(
                operatorId = current.staffOperatorId,
                tipRecipientId = current.staffTipRecipientId
            )
        )
    }

    /**
     * Save SDK config and re-initialize TaplinkSDK immediately.
     *
     * Also triggers a reconnect so subsequent operations use the updated credentials.
     */
    private fun applySdkConfig() {
        viewModelScope.launch {
            val currentState = _state.value
            val appId = currentState.sdkAppId.trim()
            val merchantId = currentState.sdkMerchantId.trim()
            val requestTimeoutMillis = currentState.sdkRequestTimeoutMillis
                .takeIf { it.isNotBlank() }
                ?.toIntOrNull()
                ?.takeIf { it > 0 }
            val configTimeoutSeconds = currentState.sdkConfigTimeoutSeconds
                .takeIf { it.isNotBlank() }
                ?.toIntOrNull()
                ?.takeIf { it > 0 }

            // Determine which secret key to use:
            // - If user entered a new key, use it
            // - Otherwise, keep the existing key from storage
            val secretKey = if (currentState.sdkSecretKeyChanged) {
                currentState.sdkSecretKey.trim()
            } else {
                // Keep existing secret key from storage
                val existingConfig = TaplinkSdkPreferences.getConfig(getApplication(), TaplinkSdkInitializer.DEFAULT_CONFIG)
                existingConfig.secretKey
            }

            if (appId.isBlank()) {
                _state.update {
                    it.copy(
                        message = Message(
                            type = MessageType.ERROR,
                            title = "Invalid SDK Configuration",
                            content = "App ID is required. Merchant ID is optional and will be validated only when provided.",
                            actions = listOf(MessageAction.DISMISS)
                        )
                    )
                }
                return@launch
            }

            if (currentState.sdkConfigTimeoutSeconds.isNotBlank() && configTimeoutSeconds == null) {
                _state.update {
                    it.copy(
                        message = Message(
                            type = MessageType.ERROR,
                            title = "Invalid TaplinkConfig Timeout",
                            content = "TaplinkConfig timeout must be a positive number of seconds when provided.",
                            actions = listOf(MessageAction.DISMISS)
                        )
                    )
                }
                return@launch
            }

            if (currentState.sdkRequestTimeoutMillis.isNotBlank() && requestTimeoutMillis == null) {
                _state.update {
                    it.copy(
                        message = Message(
                            type = MessageType.ERROR,
                            title = "Invalid Request Timeout",
                            content = "Per-request timeout must be a positive number of milliseconds when provided.",
                            actions = listOf(MessageAction.DISMISS)
                        )
                    )
                }
                return@launch
            }

            _state.update { it.copy(isApplyingSdkConfig = true, message = null) }

            try {
                val context = getApplication<Application>()
                val config = TaplinkSdkPreferences.SdkConfig(
                    appId = appId,
                    merchantId = merchantId,
                    secretKey = secretKey,
                    requestTimeoutMillis = requestTimeoutMillis,
                    configTimeoutSeconds = configTimeoutSeconds,
                    resultDisplaySkip = currentState.sdkResultDisplaySkip
                )

                TaplinkSdkPreferences.saveConfig(context, config)

                val initOk = TaplinkSdkInitializer.init(context, config)
                if (initOk) {
                    // Reconnect so the connection uses the updated SDK config
                    connectionManager.reconnect()
                }

                _state.update {
                    it.copy(
                        isApplyingSdkConfig = false,
                        sdkSecretKey = "", // Clear the secret key field after saving
                        sdkSecretKeyChanged = false,
                        hasExistingSecretKey = secretKey.isNotBlank(),
                        message = Message(
                            type = if (initOk) MessageType.SUCCESS else MessageType.ERROR,
                            title = if (initOk) "SDK Updated" else "SDK Update Failed",
                            content = if (initOk) {
                                "SDK initialized with TaplinkConfig timeout " +
                                    "${configTimeoutSeconds?.let { "${it}s" } ?: "unset (SDK default)"} " +
                                    "and per-request timeout " +
                                    "${requestTimeoutMillis?.let { "${it}ms" } ?: "unset"}; " +
                                    "result display ${if (currentState.sdkResultDisplaySkip) "SKIP" else "AUTO"}; " +
                                    "the connection is being refreshed."
                            } else {
                                "Failed to initialize SDK with updated parameters. Please verify values and try again."
                            },
                            actions = listOf(MessageAction.DISMISS)
                        )
                    )
                }
            } catch (e: Exception) {
                android.util.Log.e(TAG, "Failed to apply SDK config", e)
                _state.update {
                    it.copy(
                        isApplyingSdkConfig = false,
                        message = Message(
                            type = MessageType.ERROR,
                            title = "SDK Update Error",
                            content = "Failed to apply SDK config: ${e.message}",
                            actions = listOf(MessageAction.DISMISS)
                        )
                    )
                }
            }
        }
    }
    
    /**
     * Connect with current configuration.
     *
     * Behaviour differs by mode:
     *
     * - CLOUD: No persistent connection is needed. Cloud uses per-transaction HTTP calls.
     *   We simply save the configuration, disconnect any previous SDK connection, and
     *   initialise the CloudPaymentService — then navigate back immediately.
     *
     * - SDK modes (App-to-App, Cable, LAN): A real connection must be established.
     *   We kick off reconnect() and observe the connectionState Flow until we see a
     *   definitive Connected or Error result, with a 20-second timeout.
     */
    private fun testConnection(row: LanEndpoint? = null) {
        viewModelScope.launch {
            try {
                if (_state.value.isTesting) return@launch
                _state.update { it.copy(isTesting = true, testResult = null, message = null, lanBatchStatus = "") }

                val currentState = _state.value

                if (row == null && !validateConfiguration(currentState)) {
                    _state.update { it.copy(isTesting = false) }
                    return@launch
                }

                val rows = row?.let { listOf(it) } ?: currentState.lanEndpoints()
                val invalid = rows.indexOfFirst { !currentState.isValidIpAddress(it.ip) || !it.isValidPort() }
                if (invalid >= 0) {
                    _state.update { it.copy(isTesting = false,
                        lanBatchStatus = "Terminal ${invalid + 1}: enter an IPv4 address and a port from 1 to 65535.") }
                    return@launch
                }
                val endpoints = row?.let { listOf(it) } ?: currentState.uniqueLanEndpoints()
                // Save settings (mode + mode-specific config) before connecting
                saveSettingsInternal()

                // ── Cloud mode ──────────────────────────────────────────────────────
                // Cloud uses per-transaction HTTP calls — no persistent connection needed.
                // switchToCloud() disconnects the old SDK service and initialises
                // CloudPaymentService without emitting a transient Disconnected state,
                // so the Main screen never shows a spurious "Disconnected" notification.
                if (currentState.selectedMode == ConnectionMode.CLOUD) {
                    connectionManager.switchToCloud()
                    _state.update {
                        it.copy(
                            isTesting = false,
                            testSuccess = true,
                            shouldNavigateBack = true
                        )
                    }
                    return@launch
                }

                if (endpoints.isNotEmpty()) {
                    val directory = DependencyProvider.terminalDirectory
                    try {
                        for (item in endpoints) {
                            val endpoint = item.normalized()
                            if (directory.state.value.lanStatus(endpoint, connectionManager.connectionState.value).isConnected &&
                                directory.state.value.error == null) continue
                            _state.update { it.copy(connectingEndpoint = endpoint, endpointErrors = it.endpointErrors - endpoint) }
                            val result = connectionManager.connectLanHost(endpoint.ip, endpoint.port.toInt())
                            val failure = when (result) {
                                is ConnectionState.Connected -> null
                                is ConnectionState.Error -> "${result.code}: ${result.message}"
                                else -> "Connection timed out"
                            }
                            if (failure != null) _state.update { it.copy(endpointErrors = it.endpointErrors + (endpoint to failure)) }
                        }
                    } finally {
                        _state.update { it.copy(connectingEndpoint = null, isTesting = false) }
                        directory.refresh()
                    }
                    return@launch
                }
                // ── SDK modes (App-to-App, Cable, LAN) ─────────────────────────────
                connectionManager.reconnect()
                val finalState = withTimeoutOrNull(20_000L) {
                    connectionManager.connectionState.first { state ->
                        state is ConnectionState.Connected || state is ConnectionState.Error
                    }
                }

                when (finalState) {
                    is ConnectionState.Connected -> {
                        _state.update {
                            it.copy(
                                isTesting = false,
                                testSuccess = true,
                                shouldNavigateBack = true
                            )
                        }
                    }
                    is ConnectionState.Error -> {
                        _state.update {
                            it.copy(
                                isTesting = false,
                                testSuccess = false,
                                message = Message(
                                    type = MessageType.ERROR,
                                    title = "Connection Failed",
                                    content = finalState.message,
                                    actions = listOf(MessageAction.DISMISS)
                                )
                            )
                        }
                    }
                    null -> {
                        _state.update {
                            it.copy(
                                isTesting = false,
                                testSuccess = false,
                                message = Message(
                                    type = MessageType.WARNING,
                                    title = "Connection Timeout",
                                    content = "Connection attempt timed out. Please check your configuration and try again.",
                                    actions = listOf(MessageAction.DISMISS)
                                )
                            )
                        }
                    }
                    else -> {
                        _state.update { it.copy(isTesting = false) }
                    }
                }

            } catch (e: Exception) {
                android.util.Log.e(TAG, "Connection test failed", e)
                _state.update {
                    it.copy(
                        isTesting = false,
                        testSuccess = false,
                        message = Message(
                            type = MessageType.ERROR,
                            title = "Test Error",
                            content = "Failed to test connection: ${e.message}",
                            actions = listOf(MessageAction.DISMISS)
                        )
                    )
                }
            }
        }
    }

    /**
     * LAN: auto-discover Taplink services via mDNS, back-fill the discovered address,
     * then connect.
     *
     * The SDK performs discovery only and returns the resolved host/port list. The
     * first service is written into the IP/Port fields and persisted, then a normal
     * LAN connection is established — so the user sees exactly which terminal was found.
     */
    private fun autoDiscoverAndConnect() {
        viewModelScope.launch {
            try {
                _state.update { it.copy(isAutoDiscovering = true, message = null) }

                // Step 1: discover (no connection yet)
                val services = connectionManager.discoverLanServices()

                if (services.isEmpty()) {
                    _state.update {
                        it.copy(
                            isAutoDiscovering = false,
                            message = Message(
                                type = MessageType.WARNING,
                                title = "No Service Found",
                                content = "No Taplink service was found on the local network. Ensure the terminal is on the same network with LAN mode enabled, then try again.",
                                actions = listOf(MessageAction.DISMISS)
                            )
                        )
                    }
                    return@launch
                }

                // Step 2: back-fill the first discovered service into the LAN fields
                val service = services.first()
                android.util.Log.d(TAG, "Auto-discovered ${services.size} service(s); using ${service.host}:${service.port}")
                _state.update {
                    it.copy(
                        selectedMode = ConnectionMode.LAN,
                        ipAddress = service.host,
                        port = service.port.toString()
                    )
                }

                // Step 3: persist the back-filled config, then connect normally
                saveSettingsInternal()
                connectionManager.reconnect()

                val finalState = withTimeoutOrNull(15_000L) {
                    connectionManager.connectionState.first { state ->
                        state is ConnectionState.Connected || state is ConnectionState.Error
                    }
                }
                handleLanActionResult(
                    finalState = finalState,
                    isDiscovering = true,
                    failureTitle = "Auto-Connect Failed",
                    timeoutContent = "Discovered ${service.host}:${service.port} but the connection attempt timed out. Please try again."
                )
            } catch (e: Exception) {
                android.util.Log.e(TAG, "Auto-discovery failed", e)
                _state.update {
                    it.copy(
                        isAutoDiscovering = false,
                        message = Message(
                            type = MessageType.ERROR,
                            title = "Auto-Discovery Error",
                            content = "Failed to auto-discover: ${e.message}",
                            actions = listOf(MessageAction.DISMISS)
                        )
                    )
                }
            }
        }
    }

    /**
     * LAN: launch the SDK QR scanner, back-fill the scanned address, then connect.
     *
     * The SDK scans only and returns the parsed host/port. The scanned values are
     * written into the IP/Port fields and persisted, then a normal LAN connection is
     * established — so the user sees exactly which terminal was scanned.
     */
    private fun scanQrAndConnect() {
        viewModelScope.launch {
            try {
                _state.update { it.copy(isQrScanning = true, message = null) }

                // Step 1: scan (no connection yet)
                val result = connectionManager.scanLanQrCode()

                if (result is ConnectionManager.ScanResult.Failure) {
                    // User cancelled (back button) — reset quietly, no misleading dialog.
                    // Any other failure (no camera, permission denied, etc.) surfaces the
                    // real SDK message so the user is not misdirected.
                    val isUserCancel = result.code == "E504"
                    _state.update {
                        it.copy(
                            isQrScanning = false,
                            message = if (isUserCancel) {
                                null
                            } else {
                                Message(
                                    type = MessageType.ERROR,
                                    title = "QR Scan Failed",
                                    content = result.message,
                                    actions = listOf(MessageAction.DISMISS)
                                )
                            }
                        )
                    }
                    return@launch
                }

                val services = (result as ConnectionManager.ScanResult.Success).services
                if (services.isEmpty()) {
                    _state.update {
                        it.copy(
                            isQrScanning = false,
                            message = Message(
                                type = MessageType.WARNING,
                                title = "No QR Scanned",
                                content = "No valid lan://ip/port Taplink QR code was scanned. Please try again.",
                                actions = listOf(MessageAction.DISMISS)
                            )
                        )
                    }
                    return@launch
                }

                // Step 2: back-fill the scanned service into the LAN fields
                val service = services.first()
                android.util.Log.d(TAG, "Scanned service ${service.host}:${service.port}")
                _state.update {
                    it.copy(
                        selectedMode = ConnectionMode.LAN,
                        ipAddress = service.host,
                        port = service.port.toString()
                    )
                }

                // Step 3: persist the back-filled config, then connect normally
                saveSettingsInternal()
                connectionManager.reconnect()

                val finalState = withTimeoutOrNull(15_000L) {
                    connectionManager.connectionState.first { state ->
                        state is ConnectionState.Connected || state is ConnectionState.Error
                    }
                }
                handleLanActionResult(
                    finalState = finalState,
                    isDiscovering = false,
                    failureTitle = "QR Connect Failed",
                    timeoutContent = "Scanned ${service.host}:${service.port} but the connection attempt timed out. Please try again."
                )
            } catch (e: Exception) {
                android.util.Log.e(TAG, "QR scan connect failed", e)
                _state.update {
                    it.copy(
                        isQrScanning = false,
                        message = Message(
                            type = MessageType.ERROR,
                            title = "QR Scan Error",
                            content = "Failed to scan and connect: ${e.message}",
                            actions = listOf(MessageAction.DISMISS)
                        )
                    )
                }
            }
        }
    }

    /**
     * Apply the result of a LAN auto-discovery / QR scan connect action to the state.
     */
    private fun handleLanActionResult(
        finalState: ConnectionState?,
        isDiscovering: Boolean,
        failureTitle: String,
        timeoutContent: String
    ) {
        fun clearBusy(state: SettingsState): SettingsState =
            if (isDiscovering) state.copy(isAutoDiscovering = false)
            else state.copy(isQrScanning = false)

        when (finalState) {
            is ConnectionState.Connected -> {
                _state.update {
                    clearBusy(it).copy(testSuccess = true, shouldNavigateBack = true)
                }
            }
            is ConnectionState.Error -> {
                _state.update {
                    clearBusy(it).copy(
                        testSuccess = false,
                        message = Message(
                            type = MessageType.ERROR,
                            title = failureTitle,
                            content = finalState.message,
                            actions = listOf(MessageAction.DISMISS)
                        )
                    )
                }
            }
            null -> {
                _state.update {
                    clearBusy(it).copy(
                        testSuccess = false,
                        message = Message(
                            type = MessageType.WARNING,
                            title = "Connection Timeout",
                            content = timeoutContent,
                            actions = listOf(MessageAction.DISMISS)
                        )
                    )
                }
            }
            else -> {
                _state.update { clearBusy(it) }
            }
        }
    }

    /**
     * Dismiss current message
     */
    private fun dismissMessage() {
        _state.update { it.copy(message = null) }
    }

    /**
     * Reset navigation flag after navigation has been performed
     */
    private fun navigationConsumed() {
        _state.update { it.copy(shouldNavigateBack = false) }
    }
    
    /**
     * Exit application
     * 
     * Terminates the application process.
     */
    private fun exitApplication() {
        viewModelScope.launch {
            try {
                android.util.Log.d(TAG, "Exiting application")
                // Clean up resources if needed
                connectionManager.disconnect()
                
                // Exit the application
                android.os.Process.killProcess(android.os.Process.myPid())
                kotlin.system.exitProcess(0)
            } catch (e: Exception) {
                android.util.Log.e(TAG, "Error during application exit", e)
            }
        }
    }

    private fun refreshProfile(terminalSn: String?, nextToken: String? = null) {
        val current = _state.value
        val isPagination = current.selectedMode == ConnectionMode.CLOUD && nextToken != null
        if (current.isProfileLoading && (isPagination || current.loadingProfileSn == terminalSn)) {
            return
        }
        if (current.isLoadingMoreCloudProfiles && isPagination) {
            return
        }
        profileJob?.cancel()
        val generation = ++profileGeneration
        profileJob = viewModelScope.launch {
            _state.update {
                if (isPagination) {
                    it.copy(isLoadingMoreCloudProfiles = true, message = null)
                } else {
                    it.copy(
                        isProfileLoading = true,
                        loadingProfileSn = terminalSn,
                        profileErrors = if (terminalSn != null) it.profileErrors - terminalSn else it.profileErrors,
                        message = null
                    )
                }
            }

            val currentState = _state.value
            if (!validateConfiguration(currentState)) {
                _state.update {
                    it.copy(isProfileLoading = false, isLoadingMoreCloudProfiles = false, loadingProfileSn = null)
                }
                return@launch
            }

            if (currentState.selectedMode == ConnectionMode.CLOUD) {
                try {
                    val page = queryMerchantTerminalProfiles(
                        currentState.cloudApiKey, currentState.cloudBaseUrl, currentState.cloudAppId,
                        currentState.cloudMerchantId.ifBlank { currentState.sdkMerchantId }, nextToken
                    )
                    if (generation != profileGeneration) return@launch
                    _state.update { state ->
                        val mergedPage = if (isPagination) {
                            val existing = state.cloudProfilePage?.records.orEmpty()
                            page.copy(records = (existing + page.records).distinctBy { it.sn })
                        } else {
                            page
                        }
                        state.copy(
                            cloudProfilePage = mergedPage,
                            isProfileLoading = false,
                            isLoadingMoreCloudProfiles = false,
                            loadingProfileSn = null
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (generation == profileGeneration) {
                        showProfileQueryError(
                            (e as? CloudBusinessException)?.code ?: "CLOUD_ERROR",
                            e.localizedMessage ?: "Terminal list query failed."
                        )
                    }
                }
                return@launch
            }

            if (!ensureConnectedForProfile(generation)) return@launch

            when (val result = awaitTerminalInfo(terminalSn)) {
                is TerminalInfoResult.Success -> {
                    if (generation != profileGeneration) return@launch
                    recordTerminalInfo(terminalSn, result.info, keepLoading = false)
                }
                is TerminalInfoResult.Failure -> {
                    if (generation != profileGeneration) return@launch
                    if (terminalSn.isNullOrBlank()) {
                        showProfileQueryError(result.code, result.message)
                    } else {
                        recordProfileError(terminalSn, "[${result.code}] ${result.message}", keepLoading = false)
                    }
                }
            }
        }
    }

    private fun refreshAllProfiles(terminalSns: List<String>) {
        val targets = terminalSns.filter { it.isNotBlank() }.distinct()
        if (targets.isEmpty()) {
            refreshProfile(null)
            return
        }
        profileJob?.cancel()
        val generation = ++profileGeneration
        profileJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    isProfileLoading = true,
                    loadingProfileSn = targets.first(),
                    profileErrors = it.profileErrors - targets.toSet(),
                    message = null
                )
            }

            val currentState = _state.value
            if (!validateConfiguration(currentState)) {
                _state.update { it.copy(isProfileLoading = false, loadingProfileSn = null) }
                return@launch
            }

            if (!ensureConnectedForProfile(generation)) return@launch

            targets.forEachIndexed { index, sn ->
                if (generation != profileGeneration) return@launch
                _state.update { it.copy(loadingProfileSn = sn) }
                val keepLoading = index < targets.lastIndex
                when (val result = awaitTerminalInfo(sn)) {
                    is TerminalInfoResult.Success -> {
                        if (generation != profileGeneration) return@launch
                        recordTerminalInfo(sn, result.info, keepLoading = keepLoading)
                    }
                    is TerminalInfoResult.Failure -> {
                        if (generation != profileGeneration) return@launch
                        recordProfileError(sn, "[${result.code}] ${result.message}", keepLoading = keepLoading)
                    }
                }
            }

            if (generation == profileGeneration) {
                _state.update { it.copy(isProfileLoading = false, loadingProfileSn = null) }
            }
        }
    }

    private suspend fun ensureConnectedForProfile(generation: Int): Boolean {
        if (connectionManager.isConnected()) return true
        saveSettingsInternal()
        connectionManager.connect()

        val connectionResult = withTimeoutOrNull(20_000L) {
            connectionManager.connectionState.first {
                it is ConnectionState.Connected || it is ConnectionState.Error
            }
        }

        if (generation != profileGeneration) return false
        return when (connectionResult) {
            is ConnectionState.Connected -> true
            is ConnectionState.Error -> {
                showProfileQueryError(
                    code = connectionResult.code,
                    detail = connectionResult.message
                )
                false
            }
            else -> {
                showProfileQueryError(
                    code = "CONNECTION_TIMEOUT",
                    detail = "Connection attempt timed out. Check the connection configuration and try again."
                )
                false
            }
        }
    }

    private sealed interface TerminalInfoResult {
        data class Success(val info: TerminalInfo) : TerminalInfoResult
        data class Failure(val code: String, val message: String) : TerminalInfoResult
    }

    private suspend fun awaitTerminalInfo(terminalSn: String?): TerminalInfoResult {
        val result = withTimeoutOrNull(15_000L) {
            suspendCancellableCoroutine { continuation ->
                DependencyProvider.paymentService.forTerminal(terminalSn).getTerminalInfo(object : TerminalInfoCallback {
                    override fun onSuccess(info: TerminalInfo) {
                        if (continuation.isActive) {
                            continuation.resume(TerminalInfoResult.Success(info))
                        }
                    }

                    override fun onFailure(code: String, message: String) {
                        if (continuation.isActive) {
                            continuation.resume(TerminalInfoResult.Failure(code, message))
                        }
                    }
                })
            }
        }
        return result ?: TerminalInfoResult.Failure(
            code = "PROFILE_TIMEOUT",
            message = "Terminal profile query timed out."
        )
    }

    private fun recordTerminalInfo(requestedSn: String?, info: TerminalInfo, keepLoading: Boolean) {
        val resolvedSn = info.terminal.sn.takeIf { it.isNotBlank() } ?: requestedSn
        cachedTerminalInfo = info
        if (!resolvedSn.isNullOrBlank()) {
            cachedTerminalProfiles = cachedTerminalProfiles + (resolvedSn to info)
        }
        if (!requestedSn.isNullOrBlank() && requestedSn != resolvedSn) {
            cachedTerminalProfiles = cachedTerminalProfiles + (requestedSn to info)
        }
        _state.update { state ->
            val updatedErrors = buildSet {
                requestedSn?.let { add(it) }
                resolvedSn?.let { add(it) }
            }
            state.copy(
                terminalInfo = info,
                terminalProfiles = cachedTerminalProfiles,
                profileErrors = state.profileErrors - updatedErrors,
                isProfileLoading = keepLoading,
                loadingProfileSn = if (keepLoading) state.loadingProfileSn else null
            )
        }
    }

    private fun recordProfileError(terminalSn: String, errorDetail: String, keepLoading: Boolean) {
        _state.update { state ->
            state.copy(
                profileErrors = state.profileErrors + (terminalSn to errorDetail),
                isProfileLoading = keepLoading,
                loadingProfileSn = if (keepLoading) state.loadingProfileSn else null
            )
        }
    }

    private fun showProfileQueryError(code: String, detail: String) {
        _state.update {
            it.copy(
                isProfileLoading = false,
                isLoadingMoreCloudProfiles = false,
                loadingProfileSn = null,
                message = Message(
                    type = MessageType.ERROR,
                    title = "Profile Query Failed",
                    content = "[$code] $detail",
                    actions = listOf(MessageAction.DISMISS)
                )
            )
        }
    }
    
    // Helper Methods
    
    /**
     * Validate configuration for current mode
     * 
     * Checks if the configuration is valid for the selected connection mode.
     * Shows error message if validation fails.
     * 
     * @param state Current state to validate
     * @return true if valid, false otherwise
     */
    private fun validateConfiguration(state: SettingsState): Boolean {
        when (state.selectedMode) {
            ConnectionMode.ON_DEVICE -> {
                // No additional configuration needed for On-Device mode
                return true
            }
            ConnectionMode.CROSS_DEVICE -> {
                // CABLE strategy needs an explicit cable protocol; LAN requires a valid host + port.
                if (state.crossDeviceStrategy == ConnectionPreferences.CrossDeviceStrategy.CABLE) {
                    return true
                }
                if (!state.isValidCrossDeviceIpAddress()) {
                    _state.update {
                        it.copy(
                            message = Message(
                                type = MessageType.ERROR,
                                title = "Invalid IP Address",
                                content = "Please enter a valid IP address (e.g., 192.168.1.100)",
                                actions = listOf(MessageAction.DISMISS)
                            )
                        )
                    }
                    return false
                }
                if (state.crossDevicePort.isBlank()) {
                    _state.update {
                        it.copy(
                            message = Message(
                                type = MessageType.ERROR,
                                title = "Invalid Port",
                                content = "Port number is required for Cross-Device LAN strategy",
                                actions = listOf(MessageAction.DISMISS)
                            )
                        )
                    }
                    return false
                }
                val portNum = state.crossDevicePort.toIntOrNull()
                if (portNum == null || portNum !in 1..65535) {
                    _state.update {
                        it.copy(
                            message = Message(
                                type = MessageType.ERROR,
                                title = "Invalid Port",
                                content = "Port must be a number between 1 and 65535",
                                actions = listOf(MessageAction.DISMISS)
                            )
                        )
                    }
                    return false
                }
            }
            ConnectionMode.APP_TO_APP -> {
                // No additional configuration needed for App-to-App mode
                return true
            }
            ConnectionMode.CABLE -> {
                // Cable mode only requires protocol selection (no device path)
                return true
            }
            ConnectionMode.LAN -> {
                // Validate IP address
                if (!state.isValidIpAddress()) {
                    _state.update {
                        it.copy(
                            message = Message(
                                type = MessageType.ERROR,
                                title = "Invalid IP Address",
                                content = "Please enter a valid IP address (e.g., 192.168.1.100)",
                                actions = listOf(MessageAction.DISMISS)
                            )
                        )
                    }
                    return false
                }
                
                // Validate port
                if (state.port.isBlank()) {
                    _state.update {
                        it.copy(
                            message = Message(
                                type = MessageType.ERROR,
                                title = "Invalid Port",
                                content = "Port number is required for LAN mode",
                                actions = listOf(MessageAction.DISMISS)
                            )
                        )
                    }
                    return false
                }
                
                val portNum = state.port.toIntOrNull()
                if (portNum == null || portNum !in 1..65535) {
                    _state.update {
                        it.copy(
                            message = Message(
                                type = MessageType.ERROR,
                                title = "Invalid Port",
                                content = "Port must be a number between 1 and 65535",
                                actions = listOf(MessageAction.DISMISS)
                            )
                        )
                    }
                    return false
                }
            }
            ConnectionMode.CLOUD -> {
                if (state.cloudApiKey.isBlank()) {
                    _state.update {
                        it.copy(
                            message = Message(
                                type = MessageType.ERROR,
                                title = "Invalid Configuration",
                                content = "API Key is required for Cloud mode",
                                actions = listOf(MessageAction.DISMISS)
                            )
                        )
                    }
                    return false
                }
                if (state.cloudBaseUrl.isBlank()) {
                    _state.update {
                        it.copy(
                            message = Message(
                                type = MessageType.ERROR,
                                title = "Invalid Configuration",
                                content = "Base URL is required for Cloud mode",
                                actions = listOf(MessageAction.DISMISS)
                            )
                        )
                    }
                    return false
                }
            }
            ConnectionMode.SUB_SCREEN -> {
                // No additional configuration needed for Sub-Screen mode
                return true
            }
        }
        
        return true
    }
    
    /**
     * Save settings internally without showing success message
     * 
     * Used by testConnection to save settings before testing.
     */
    private suspend fun saveSettingsInternal() {
        try {
            val currentState = _state.value
            val context = getApplication<Application>()
            StaffInfoPreferences.saveConfig(
                context,
                StaffInfoPreferences.StaffInfoConfig(
                    operatorId = currentState.staffOperatorId,
                    tipRecipientId = currentState.staffTipRecipientId
                )
            )
            
            // Save connection mode
            val prefMode = when (currentState.selectedMode) {
                ConnectionMode.ON_DEVICE -> ConnectionPreferences.ConnectionMode.ON_DEVICE
                ConnectionMode.CROSS_DEVICE -> ConnectionPreferences.ConnectionMode.CROSS_DEVICE
                ConnectionMode.APP_TO_APP -> ConnectionPreferences.ConnectionMode.APP_TO_APP
                ConnectionMode.CABLE -> ConnectionPreferences.ConnectionMode.CABLE
                ConnectionMode.LAN -> ConnectionPreferences.ConnectionMode.LAN
                ConnectionMode.CLOUD -> ConnectionPreferences.ConnectionMode.CLOUD
                ConnectionMode.SUB_SCREEN -> ConnectionPreferences.ConnectionMode.SUB_SCREEN
            }
            
            ConnectionPreferences.saveConnectionMode(context, prefMode)
            if (currentState.usesLan) ConnectionPreferences.saveAdditionalEndpoints(context, currentState.additionalEndpoints)
            
            // Save mode-specific configuration
            when (currentState.selectedMode) {
                ConnectionMode.ON_DEVICE -> {
                    ConnectionPreferences.saveAppToAppMode(context, currentState.appToAppMode)
                }
                ConnectionMode.CROSS_DEVICE -> {
                    ConnectionPreferences.saveCrossDeviceStrategy(context, currentState.crossDeviceStrategy)
                    ConnectionPreferences.saveCrossDeviceCableProtocol(context, currentState.crossDeviceCableProtocol)
                    if (currentState.crossDeviceStrategy != ConnectionPreferences.CrossDeviceStrategy.CABLE) {
                        val port = currentState.crossDevicePort.toIntOrNull() ?: return
                        ConnectionPreferences.saveCrossDeviceLanConfig(context, currentState.crossDeviceIpAddress, port)
                    }
                }
                ConnectionMode.APP_TO_APP -> {
                    ConnectionPreferences.saveAppToAppMode(context, currentState.appToAppMode)
                }
                ConnectionMode.CABLE -> {
                    ConnectionPreferences.saveCableProtocol(context, currentState.cableProtocol)
                }
                ConnectionMode.LAN -> {
                    val port = currentState.port.toIntOrNull() ?: return
                    ConnectionPreferences.saveLanConfig(context, currentState.ipAddress, port)
                }
                ConnectionMode.CLOUD -> {
                    CloudPreferences.saveConfig(
                        context,
                        CloudPreferences.CloudConfig(
                            apiKey = currentState.cloudApiKey.trim(),
                            baseUrl = currentState.cloudBaseUrl.trim(),
                            terminalSn = currentState.cloudTerminalSn.trim(),
                            merchantId = currentState.cloudMerchantId.trim(),
                            appId = currentState.cloudAppId.trim(),
                            notifyUrl = currentState.cloudNotifyUrl.trim(),
                            terminalEventNotifyUrl = currentState.cloudTerminalEventNotifyUrl.trim(),
                            pushToTerminal = currentState.cloudPushToTerminal,
                            allowTipAdjustment = currentState.cloudAllowTipAdjustment
                        )
                    )
                    // Sync callback URLs and pushToTerminal to cloud payment service
                    com.sunmi.tapro.taplink.demo.di.DependencyProvider.cloudPaymentService.setNotifyUrl(currentState.cloudNotifyUrl.trim())
                    com.sunmi.tapro.taplink.demo.di.DependencyProvider.cloudPaymentService
                        .setTerminalEventNotifyUrl(currentState.cloudTerminalEventNotifyUrl.trim())
                    com.sunmi.tapro.taplink.demo.di.DependencyProvider.cloudPaymentService.setAllowTipAdjustment(currentState.cloudAllowTipAdjustment)
                    com.sunmi.tapro.taplink.demo.di.DependencyProvider.cloudPaymentService.setPushToTerminal(currentState.cloudPushToTerminal)
                    com.sunmi.tapro.taplink.demo.di.DependencyProvider.cloudPaymentService.setTipModeFieldEnabled(currentState.tipIncludeModeField)
                }
                else -> { /* App-to-App: no extra config */ }
            }
            
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Failed to save settings internally", e)
        }
    }
}
