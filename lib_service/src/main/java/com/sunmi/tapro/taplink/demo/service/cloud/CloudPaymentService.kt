package com.sunmi.tapro.taplink.demo.service.cloud

import com.sunmi.tapro.taplink.sdk.enums.PrintReceipt
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.ObjectNode
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import com.sunmi.tapro.taplink.demo.service.util.AmountConverter
import com.sunmi.tapro.taplink.demo.service.ConnectionListener
import com.sunmi.tapro.taplink.demo.service.OfflineAcceptanceDecision
import com.sunmi.tapro.taplink.demo.service.OfflineAcceptanceInfo
import com.sunmi.tapro.taplink.demo.service.PaymentCallback
import com.sunmi.tapro.taplink.demo.service.PaymentService
import com.sunmi.tapro.taplink.demo.service.SafModeOption
import com.sunmi.tapro.taplink.sdk.config.ConnectionConfig
import com.sunmi.tapro.taplink.sdk.model.common.PaymentCategory
import com.sunmi.tapro.taplink.sdk.model.common.SignatureConfig
import com.sunmi.tapro.taplink.sdk.model.common.StaffInfo
import com.sunmi.tapro.taplink.sdk.model.common.TipConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Cloud Payment Service implementation using OkHttp-based CloudHttpClient.
 *
 * Builds request JSON manually using Jackson ObjectNode instead of Nexus SDK Lombok POJOs,
 * which cannot be properly serialized on Android.
 */
class CloudPaymentService(
    private val onMain: (() -> Unit) -> Unit = { action -> Handler(Looper.getMainLooper()).post { action() } }
) : PaymentService {

    companion object {
        private const val TAG = "CloudPaymentService"

        // API paths (previously from ApiConstants)
        private const val PATH_SALE = "/v1/semi-integration/transaction/sale"
        private const val PATH_AUTH = "/v1/semi-integration/transaction/auth"
        private const val PATH_FORCED_AUTH = "/v1/semi-integration/transaction/forced-auth"
        private const val PATH_INCREMENTAL_AUTH = "/v1/semi-integration/transaction/incremental-auth"
        private const val PATH_POST_AUTH = "/v1/semi-integration/transaction/post-auth"
        private const val PATH_REFUND = "/v1/semi-integration/transaction/refund"
        private const val PATH_VOID = "/v1/semi-integration/transaction/void"
        private const val PATH_ABORT = "/v1/semi-integration/transaction/abort"
        private const val PATH_TIP_ADJUST = "/v1/semi-integration/transaction/tip-adjust"
        private const val PATH_QUERY = "/v1/transaction/query"
        private const val PATH_BATCH_QUERY = "/v1/settlement/batch-query"
        private const val PATH_BATCH_CLOSE = "/v1/settlement/batch-close"
    }

    private var httpClient: CloudHttpClient? = null
    private var sharedClient = false
    private var apiKey: String = ""
    private var baseUrl: String = ""
    private var appId: String = ""
    private var merchantId: String = ""
    private var terminalSn: String = ""
    private var connectionListener: ConnectionListener? = null
    private var configured: Boolean = false

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val objectMapper = ObjectMapper().registerKotlinModule()

    fun initialize(apiKey: String, baseUrl: String, appId: String, merchantId: String, terminalSn: String) {
        Log.d(TAG, "Configuring: baseUrl=$baseUrl, appId=$appId, merchantId=$merchantId, terminalSn=$terminalSn")
        this.apiKey = apiKey
        this.baseUrl = baseUrl
        this.appId = appId
        this.merchantId = merchantId
        this.terminalSn = terminalSn
        this.configured = true
        // Reset the existing client so ensureClient() recreates it with the new config.
        // Without this, ensureClient() would keep returning the old client even after
        // apiKey / baseUrl / terminalSn change.
        try { if (!sharedClient) httpClient?.close() } catch (e: Exception) { Log.w(TAG, "Error closing old client on re-init", e) }
        httpClient = null
        sharedClient = false
    }

    @Synchronized
    private fun ensureClient(): CloudHttpClient {
        httpClient?.let { return it }
        if (!configured) throw IllegalStateException("CloudPaymentService not configured")
        Log.d(TAG, "Creating CloudHttpClient: baseUrl=$baseUrl")
        val client = CloudHttpClient(apiKey = apiKey, baseUrl = baseUrl)
        httpClient = client
        Log.d(TAG, "CloudHttpClient created successfully")
        return client
    }

    fun shutdown() {
        Log.d(TAG, "Shutting down CloudPaymentService")
        try { if (!sharedClient) httpClient?.close() } catch (e: Exception) { Log.e(TAG, "Error closing client", e) }
        httpClient = null
        sharedClient = false
        configured = false
    }

    override fun connect(connectionConfig: ConnectionConfig, listener: ConnectionListener) {
        this.connectionListener = listener
        if (!configured) {
            onMain { listener.onError("CLOUD_NOT_INITIALIZED", "Cloud service not configured") }
            return
        }
        onMain { listener.onConnected(terminalSn, "Cloud") }
    }

    override fun disconnect() {
        try { if (!sharedClient) httpClient?.close() } catch (e: Exception) { Log.e(TAG, "Error during disconnect", e) }
        httpClient = null
        sharedClient = false
        onMain { connectionListener?.onDisconnected("User initiated disconnection") }
    }

    /** Keep an original order's terminal without changing the active checkout terminal. */
    override fun forTerminal(terminalSn: String?): PaymentService {
        if (terminalSn.isNullOrBlank() || terminalSn == this.terminalSn) return this
        return CloudPaymentService(onMain).also { scoped ->
            scoped.apiKey = apiKey
            scoped.baseUrl = baseUrl
            scoped.appId = appId
            scoped.merchantId = merchantId
            scoped.terminalSn = terminalSn
            scoped.configured = configured
            scoped.httpClient = ensureClient()
            scoped.sharedClient = true
            scoped.printReceipt = printReceipt
            scoped.notifyUrl = notifyUrl
            scoped.terminalEventNotifyUrl = terminalEventNotifyUrl
            scoped.pushToTerminal = pushToTerminal
            scoped.includeTipModeField = includeTipModeField
            scoped.saleTipAdjustment = saleTipAdjustment
            scoped.saleSurchargeConfig = saleSurchargeConfig
        }
    }

    override fun getConnectedDeviceId(): String? = terminalSn.takeIf { it.isNotEmpty() }
    fun getAppId(): String = appId
    fun getMerchantId(): String = merchantId
    override fun getTaproVersion(): String = "Cloud"

    /**
     * Cloud 模式没有本地 tapro 进程，不支持副屏播放器拉起控制指令。
     */
    override fun ensureUsbScreenPlayerReady() {
        Log.w(TAG, "ensureUsbScreenPlayerReady is ignored in Cloud mode")
    }

    // --- Helper: build base JSON with common fields ---

    private fun merchantJson(): ObjectNode = objectMapper.createObjectNode().apply {
        put("appId", appId)
        put("merchantId", merchantId)
    }

    private fun baseJson(): ObjectNode = merchantJson().apply {
        put("terminalSn", terminalSn)
    }

    private fun amountJson(orderAmount: Int, currency: String): ObjectNode = objectMapper.createObjectNode().apply {
        put("orderAmount", orderAmount)
        put("priceCurrency", currency)
    }

    private fun paymentMethodJson(
        category: PaymentCategory,
        id: String? = null,
        subId: String? = null
    ): ObjectNode = objectMapper.createObjectNode().apply {
        put("category", category.name)
        id?.let { put("id", it) }
        subId?.let { put("subId", it) }
    }

    /** Build tipConfig JSON object from SDK TipConfig for cloud requests */
    private fun buildTipConfigJson(tipConfig: TipConfig): ObjectNode = objectMapper.createObjectNode().apply {
        put("useHostConfig", tipConfig.useHostConfig)
        if (tipConfig.useHostConfig) {
            return@apply
        }

        put("onScreenTip", tipConfig.onScreenTip)
        if (includeTipModeField) {
            put("tipMode", tipConfig.tipMode.name)
        }
        put("tipWithTax", tipConfig.tipWithTax)
        tipConfig.suggestions?.let { suggestions ->
            set<ObjectNode>("suggestions", objectMapper.createObjectNode().apply {
                put("feeMode", suggestions.feeMode.name)
                val valuesArray: ArrayNode = objectMapper.createArrayNode()
                suggestions.values.forEach { valuesArray.add(it) }
                set<ObjectNode>("values", valuesArray)
                suggestions.names?.let { names ->
                    val namesArray: ArrayNode = objectMapper.createArrayNode()
                    names.forEach { namesArray.add(it) }
                    set<ObjectNode>("names", namesArray)
                }
            })
        }
    }

    private fun buildStaffInfoJson(staffInfo: StaffInfo): ObjectNode = objectMapper.createObjectNode().apply {
        put("operatorId", staffInfo.operatorId)
        put("tipRecipientId", staffInfo.tipRecipientId)
    }

    /** Print receipt mode for cloud transactions. Set from app layer when loading preferences. */
    private var printReceipt: String = "BOTH"

    /** Notify URL for transaction result callbacks. Set from app layer when loading preferences. */
    private var notifyUrl: String = ""

    /** Notify URL for terminal event callbacks. Set from app layer when loading preferences. */
    private var terminalEventNotifyUrl: String = ""

    /** Whether to push transaction to terminal device. Set from app layer settings toggle. */
    private var pushToTerminal: Boolean = true
    /** Whether to include tipMode field under tipConfig in Cloud requests. */
    private var includeTipModeField: Boolean = true

    // The Compose demo configures this flag. Other callers may omit it.
    private var saleTipAdjustment: Boolean? = null

    fun setAllowTipAdjustment(enabled: Boolean) {
        saleTipAdjustment = enabled
    }

    // Sale surcharge rate mode; the Compose demo pushes it from settings. Null omits the field.
    private var saleSurchargeConfig: com.sunmi.tapro.taplink.sdk.model.common.SurchargeConfig? = null

    fun setSurchargeConfig(config: com.sunmi.tapro.taplink.sdk.model.common.SurchargeConfig?) {
        saleSurchargeConfig = config
    }

    fun setPrintReceipt(receipt: String) {
        this.printReceipt = receipt
        Log.d(TAG, "Print receipt mode set to: $receipt")
    }

    fun setNotifyUrl(url: String) {
        this.notifyUrl = url
        Log.d(TAG, "Notify URL set to: $url")
    }

    fun setTerminalEventNotifyUrl(url: String) {
        this.terminalEventNotifyUrl = url
        Log.d(TAG, "Terminal event notify URL set to: $url")
    }

    fun setPushToTerminal(enabled: Boolean) {
        this.pushToTerminal = enabled
        Log.d(TAG, "Push to terminal set to: $enabled")
    }

    fun setTipModeFieldEnabled(enabled: Boolean) {
        this.includeTipModeField = enabled
        Log.d(TAG, "tipConfig.tipMode field enabled: $enabled")
    }

    /**
     * Apply transaction-result and terminal-event callback URLs when configured.
     * Supported by: SALE, AUTH, FORCED_AUTH, REFUND, VOID, POST_AUTH, INCREMENTAL_AUTH
     */
    private fun ObjectNode.applyNotifyUrl() {
        if (notifyUrl.isNotBlank()) {
            put("notifyUrl", notifyUrl)
        }
        if (terminalEventNotifyUrl.isNotBlank()) {
            put("terminalEventNotifyUrl", terminalEventNotifyUrl)
        }
    }

    private fun executeRoutedCloud(
        action: String, path: String, body: ObjectNode, callback: PaymentCallback
    ) {
        val push = pushToTerminal
        val sn = terminalSn
        if (push && sn.isBlank()) {
            onMain { callback.onFailure("CLOUD_CONFIG_ERROR", "Terminal SN is required when Push to Terminal is on.") }
            return
        }
        body.put("pushToTerminal", push)
        if (push) body.put("terminalSn", sn)
        executeCloud(action, callback) { it.post(path, body) }
    }

    suspend fun queryList(request: CloudQueryRequest, nextToken: String?): CloudQueryPage<String> =
        queryList(request, nextToken) { it.toPrettyString() }

    suspend fun <T> queryList(
        request: CloudQueryRequest,
        nextToken: String?,
        readRecord: (com.fasterxml.jackson.databind.JsonNode) -> T
    ): CloudQueryPage<T> {
        val params = request.parameters(merchantJson(), nextToken)
        val client = ensureClient()
        return withContext(Dispatchers.IO) {
            val response = client.get(request.type.path, params)
            request.type.readPage(response, readRecord)
        }
    }

    // --- Execute cloud transaction with error handling ---

    private fun executeCloud(action: String, callback: PaymentCallback, block: (CloudHttpClient) -> CloudResponse) {
        if (!configured) {
            onMain { callback.onFailure("CLOUD_NOT_INITIALIZED", "Cloud service not configured") }
            return
        }
        scope.launch {
            try {
                val client = ensureClient()
                val response = block(client)
                Log.d(TAG, "SDK_RESULT [$action]: $response")
                val result = CloudResponseMapper.mapToPaymentResult(response, action)
                onMain { callback.onSuccess(result) }
            } catch (e: CloudNetworkException) {
                Log.e(TAG, "Network error during $action", e)
                onMain { callback.onFailure("NETWORK_ERROR", e.message ?: "Network error") }
            } catch (e: CloudBusinessException) {
                Log.e(TAG, "Business error during $action: code=${e.code}, message=${e.message}", e)
                onMain { callback.onFailure(e.code, e.message ?: "Business error") }
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error during $action", e)
                onMain { callback.onFailure("CLOUD_ERROR", e.message ?: "Unknown error") }
            }
        }
    }

    // --- Transaction implementations ---

    override fun executeSale(
        referenceOrderId: String, transactionRequestId: String,
        amount: BigDecimal, currency: String, description: String,
        paymentCategory: PaymentCategory,
        paymentMethodId: String?,
        subPaymentMethodId: String?,
        cardNetworkType: String?,
        tipAmount: BigDecimal?, taxAmount: BigDecimal?,
        cashbackAmount: BigDecimal?, serviceFee: BigDecimal?,
        surchargeAmount: BigDecimal?,
        staffInfo: StaffInfo?, tipConfig: TipConfig?, attach: String?, callback: PaymentCallback
    ) {
        executeSale(
            referenceOrderId = referenceOrderId,
            transactionRequestId = transactionRequestId,
            amount = amount,
            currency = currency,
            description = description,
            paymentCategory = paymentCategory,
            paymentMethodId = paymentMethodId,
            subPaymentMethodId = subPaymentMethodId,
            cardNetworkType = cardNetworkType,
            tipAmount = tipAmount,
            taxAmount = taxAmount,
            cashbackAmount = cashbackAmount,
            serviceFee = serviceFee,
            surchargeAmount = surchargeAmount,
            staffInfo = staffInfo,
            tipConfig = tipConfig,
            attach = attach,
            callback = callback,
            signatureConfig = null
        )
    }

    override fun executeSale(
        referenceOrderId: String, transactionRequestId: String,
        amount: BigDecimal, currency: String, description: String,
        paymentCategory: PaymentCategory,
        paymentMethodId: String?,
        subPaymentMethodId: String?,
        cardNetworkType: String?,
        tipAmount: BigDecimal?, taxAmount: BigDecimal?,
        cashbackAmount: BigDecimal?, serviceFee: BigDecimal?,
        surchargeAmount: BigDecimal?,
        staffInfo: StaffInfo?, tipConfig: TipConfig?, attach: String?, callback: PaymentCallback,
        signatureConfig: SignatureConfig?
    ) {
        val body = baseJson().apply {
            put("referenceOrderId", referenceOrderId)
            put("transactionRequestId", transactionRequestId)
            put("description", description)
            put("printReceipt", printReceipt)
//            put(
//                "timeExpire",
//                SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).format(
//                    Calendar.getInstance().apply { add(Calendar.MINUTE, 3) }.time
//                )
//            )
            applyNotifyUrl()
            set<ObjectNode>("paymentMethod", paymentMethodJson(paymentCategory, paymentMethodId, subPaymentMethodId))
            cardNetworkType?.let { put("cardNetworkType", it) }
            staffInfo?.let { set<ObjectNode>("staffInfo", buildStaffInfoJson(it)) }
            attach?.let { put("attach", it) }
            signatureConfig?.let { config ->
                set<ObjectNode>("signatureConfig", buildSignatureConfigJson(config))
            }
            set<ObjectNode>("amount", amountJson(AmountConverter.toCents(amount), currency).apply {
                tipAmount?.let { put("tipAmount", AmountConverter.toCents(it)) }
                taxAmount?.let { put("taxAmount", AmountConverter.toCents(it)) }
                cashbackAmount?.let { put("cashbackAmount", AmountConverter.toCents(it)) }
                serviceFee?.let { put("serviceFee", AmountConverter.toCents(it)) }
                surchargeAmount?.let { put("surchargeAmount", AmountConverter.toCents(it)) }
            })
            val tips = tipConfig?.let(::buildTipConfigJson) ?: objectMapper.createObjectNode()
            saleTipAdjustment?.let { tips.put("allowTipAdjustment", it) }
            if (!tips.isEmpty) set<ObjectNode>("tipConfig", tips)
            // Same wire shape as the SDK: the rate is a decimal string, omitted with useHostConfig.
            saleSurchargeConfig?.let { config ->
                set<ObjectNode>("surchargeConfig", objectMapper.createObjectNode().apply {
                    put("useHostConfig", config.useHostConfig)
                    if (!config.useHostConfig) config.surchargeRate?.let { put("surchargeRate", it.toPlainString()) }
                })
            }
        }
        Log.d(TAG, "SDK_REQ [SALE]: $body")
        executeCloud("SALE", callback) { it.post(PATH_SALE, body) }
    }

    override fun executeSaleWithSaf(
        referenceOrderId: String,
        transactionRequestId: String,
        amount: BigDecimal,
        currency: String,
        description: String,
        paymentCategory: PaymentCategory,
        paymentMethodId: String?,
        subPaymentMethodId: String?,
        cardNetworkType: String?,
        tipAmount: BigDecimal?,
        taxAmount: BigDecimal?,
        cashbackAmount: BigDecimal?,
        serviceFee: BigDecimal?,
        surchargeAmount: BigDecimal?,
        staffInfo: StaffInfo?,
        tipConfig: TipConfig?,
        attach: String?,
        signatureConfig: SignatureConfig?,
        safMode: SafModeOption?,
        onOfflineAcceptanceRequired: ((OfflineAcceptanceInfo, OfflineAcceptanceDecision) -> Unit)?,
        callback: PaymentCallback
    ) {
        // Cloud 模式下直接执行普通云端 Sale，忽略终端本地 SAF 参数
        executeSale(
            referenceOrderId = referenceOrderId,
            transactionRequestId = transactionRequestId,
            amount = amount,
            currency = currency,
            description = description,
            paymentCategory = paymentCategory,
            paymentMethodId = paymentMethodId,
            subPaymentMethodId = subPaymentMethodId,
            cardNetworkType = cardNetworkType,
            tipAmount = tipAmount,
            taxAmount = taxAmount,
            cashbackAmount = cashbackAmount,
            serviceFee = serviceFee,
            surchargeAmount = surchargeAmount,
            staffInfo = staffInfo,
            tipConfig = tipConfig,
            attach = attach,
            callback = callback,
            signatureConfig = signatureConfig
        )
    }

    override fun executeAuth(
        referenceOrderId: String, transactionRequestId: String,
        amount: BigDecimal, currency: String, description: String,
        staffInfo: StaffInfo?, attach: String?,
        callback: PaymentCallback
    ) {
        executeAuth(
            referenceOrderId = referenceOrderId,
            transactionRequestId = transactionRequestId,
            amount = amount,
            currency = currency,
            description = description,
            staffInfo = staffInfo,
            attach = attach,
            callback = callback,
            signatureConfig = null
        )
    }

    override fun executeAuth(
        referenceOrderId: String, transactionRequestId: String,
        amount: BigDecimal, currency: String, description: String,
        staffInfo: StaffInfo?, attach: String?,
        callback: PaymentCallback,
        signatureConfig: SignatureConfig?
    ) {
        val body = baseJson().apply {
            put("referenceOrderId", referenceOrderId)
            put("transactionRequestId", transactionRequestId)
            put("description", description)
            staffInfo?.let { set<ObjectNode>("staffInfo", buildStaffInfoJson(it)) }
            attach?.let { put("attach", it) }
            put("printReceipt", printReceipt)
            signatureConfig?.let { config ->
                set<ObjectNode>("signatureConfig", buildSignatureConfigJson(config))
            }
            applyNotifyUrl()
            set<ObjectNode>("amount", amountJson(AmountConverter.toCents(amount), currency))
        }
        Log.d(TAG, "SDK_REQ [AUTH]: $body")
        executeCloud("AUTH", callback) { it.post(PATH_AUTH, body) }
    }

    private fun buildSignatureConfigJson(config: SignatureConfig): ObjectNode {
        return objectMapper.createObjectNode().apply {
            put("useHostConfig", config.useHostConfig)
            config.entryLocation?.let { put("entryLocation", it.name) }
            config.threshold?.let { put("threshold", it) }
            // Only an explicit JSON boolean is honoured by Tapro; null omits the key.
            config.allowSkip?.let { put("allowSkip", it) }
        }
    }

    override fun executeForcedAuth(
        referenceOrderId: String, transactionRequestId: String,
        amount: BigDecimal, currency: String, description: String,
        tipAmount: BigDecimal?, taxAmount: BigDecimal?,
        staffInfo: StaffInfo?, attach: String?,
        callback: PaymentCallback
    ) {
        val body = baseJson().apply {
            put("referenceOrderId", referenceOrderId)
            put("transactionRequestId", transactionRequestId)
            put("description", description)
            staffInfo?.let { set<ObjectNode>("staffInfo", buildStaffInfoJson(it)) }
            attach?.let { put("attach", it) }
            put("printReceipt", printReceipt)
            applyNotifyUrl()
            set<ObjectNode>("amount", amountJson(AmountConverter.toCents(amount), currency))
        }
        Log.d(TAG, "SDK_REQ [FORCED_AUTH]: $body")
        executeCloud("FORCED_AUTH", callback) { it.post(PATH_FORCED_AUTH, body) }
    }

    override fun executeRefund(
        referenceOrderId: String, transactionRequestId: String,
        originalTransactionId: String, originalTransactionRequestId: String,
        amount: BigDecimal, currency: String,
        description: String, reason: String?,
        paymentCategory: PaymentCategory?,
        cardNetworkType: String?,
        staffInfo: StaffInfo?,
        signatureConfig: SignatureConfig?,
        callback: PaymentCallback
    ) {
        // Referenced refund: provide originalTransactionId or originalTransactionRequestId.
        //   referenceOrderId is NOT passed — server auto-associates the original order.
        // Unreferenced refund: both original IDs empty, referenceOrderId is REQUIRED.
        val isReferenced = originalTransactionId.isNotBlank() || originalTransactionRequestId.isNotBlank()
        val body = merchantJson().apply {
            put("transactionRequestId", transactionRequestId)
            if (originalTransactionId.isNotBlank()) {
                put("originalTransactionId", originalTransactionId)
            } else if (originalTransactionRequestId.isNotBlank()) {
                put("originalTransactionRequestId", originalTransactionRequestId)
            }
            if (!isReferenced && referenceOrderId.isNotBlank()) {
                put("referenceOrderId", referenceOrderId)
            }
            put("description", description)
            put("printReceipt", printReceipt)
            applyNotifyUrl()
            paymentCategory?.let { category ->
                set<ObjectNode>("paymentMethod", objectMapper.createObjectNode().apply {
                    put("category", category.name)
                    if (category == PaymentCategory.EBT) {
                        put("id", "EBT")
                        put("subId", "SNAP")
                    } else {
                        putNull("id")
                        putNull("subId")
                    }
                })
            }
            cardNetworkType?.let { put("cardNetworkType", it) }
            staffInfo?.let { set<ObjectNode>("staffInfo", buildStaffInfoJson(it)) }
            // Only an unreferenced refund can capture a signature.
            if (!isReferenced) {
                signatureConfig?.let { config ->
                    set<ObjectNode>("signatureConfig", buildSignatureConfigJson(config))
                }
            }
            set<ObjectNode>("amount", amountJson(AmountConverter.toCents(amount), currency))
        }
        executeRoutedCloud("REFUND", PATH_REFUND, body, callback)
    }

    override fun executeVoid(
        referenceOrderId: String, transactionRequestId: String,
        originalTransactionId: String, originalTransactionRequestId: String,
        description: String,
        reason: String?, callback: PaymentCallback
    ) {
        val body = merchantJson().apply {
            put("transactionRequestId", transactionRequestId)
            originalTransactionId.takeIf { it.isNotBlank() }
                ?.let { put("originalTransactionId", it) }
            originalTransactionRequestId.takeIf { it.isNotBlank() }
                ?.let { put("originalTransactionRequestId", it) }
            put("description", description)
            put("printReceipt", printReceipt)
            applyNotifyUrl()
        }
        executeRoutedCloud("VOID", PATH_VOID, body, callback)
    }

    override fun executePostAuth(
        referenceOrderId: String, transactionRequestId: String,
        originalTransactionId: String, amount: BigDecimal, currency: String,
        description: String, tipAmount: BigDecimal?, taxAmount: BigDecimal?,
        cashbackAmount: BigDecimal?, serviceFee: BigDecimal?,
        staffInfo: StaffInfo?,
        tipConfig: TipConfig?,
        surchargeAmount: BigDecimal?,
        callback: PaymentCallback
    ) {
        val body = merchantJson().apply {
            put("transactionRequestId", transactionRequestId)
            put("originalTransactionId", originalTransactionId)
            put("description", description)
            staffInfo?.let { set<ObjectNode>("staffInfo", buildStaffInfoJson(it)) }
            put("printReceipt", printReceipt)
            applyNotifyUrl()
            set<ObjectNode>("amount", amountJson(AmountConverter.toCents(amount), currency).apply {
                tipAmount?.let { put("tipAmount", AmountConverter.toCents(it)) }
                taxAmount?.let { put("taxAmount", AmountConverter.toCents(it)) }
                serviceFee?.let { put("serviceFee", AmountConverter.toCents(it)) }
                surchargeAmount?.let { put("surchargeAmount", AmountConverter.toCents(it)) }
            })
            tipConfig?.let { tc -> set<ObjectNode>("tipConfig", buildTipConfigJson(tc)) }
        }
        if (tipConfig != null) {
            Log.d(TAG, "TIP_CONFIG [POST_AUTH]: applied tipConfig=${buildTipConfigJson(tipConfig)}")
        } else {
            Log.d(TAG, "TIP_CONFIG [POST_AUTH]: tipConfig disabled, not included in request")
        }
        executeRoutedCloud("POST_AUTH", PATH_POST_AUTH, body, callback)
    }

    override fun executeIncrementalAuth(
        referenceOrderId: String, transactionRequestId: String,
        originalTransactionId: String, amount: BigDecimal, currency: String,
        description: String, staffInfo: StaffInfo?, callback: PaymentCallback
    ) {
        val body = merchantJson().apply {
            put("transactionRequestId", transactionRequestId)
            put("originalTransactionId", originalTransactionId)
            put("description", description)
            staffInfo?.let { set<ObjectNode>("staffInfo", buildStaffInfoJson(it)) }
            put("printReceipt", printReceipt)
            applyNotifyUrl()
            set<ObjectNode>("amount", amountJson(AmountConverter.toCents(amount), currency))
        }
        executeRoutedCloud("INCREMENTAL_AUTH", PATH_INCREMENTAL_AUTH, body, callback)
    }

    override fun executeTipAdjust(
        referenceOrderId: String, transactionRequestId: String,
        originalTransactionId: String, originalTransactionRequestId: String,
        tipAmount: BigDecimal, description: String, callback: PaymentCallback
    ) {
        val body = merchantJson().apply {
            if (originalTransactionId.isNotBlank()) {
                put("originalTransactionId", originalTransactionId)
            } else {
                put("originalTransactionRequestId", originalTransactionRequestId)
            }
            put("tipAmount", AmountConverter.toCents(tipAmount))
        }
        Log.d(TAG, "SDK_REQ [TIP_ADJUST]: $body")
        executeCloud("TIP_ADJUST", callback) { it.post(PATH_TIP_ADJUST, body) }
    }

    override fun executeQuery(transactionRequestId: String, callback: PaymentCallback) {
        executeQueryWithIds(transactionRequestId, null, callback)
    }

    override fun executeQueryWithIds(transactionRequestId: String, transactionId: String?, callback: PaymentCallback) {
        val params = objectMapper.createObjectNode().apply {
            put("appId", appId)
            put("merchantId", merchantId)
            put("transactionRequestId", transactionRequestId)
            transactionId?.let { put("transactionId", it) }
        }
        Log.d(TAG, "SDK_REQ [QUERY]: $params")
        executeCloud("QUERY", callback) { it.get(PATH_QUERY, params) }
    }

    override fun executeQueryByTransactionId(transactionId: String, callback: PaymentCallback) {
        val params = objectMapper.createObjectNode().apply {
            put("appId", appId)
            put("merchantId", merchantId)
            put("transactionId", transactionId)
        }
        Log.d(TAG, "SDK_REQ [QUERY_BY_TXN_ID]: $params")
        executeCloud("QUERY", callback) { it.get(PATH_QUERY, params) }
    }

    override fun executeBatchClose(
        transactionRequestId: String,
        description: String,
        printReceipt: PrintReceipt,
        callback: PaymentCallback
    ) {
        if (!configured) {
            onMain { callback.onFailure("CLOUD_NOT_INITIALIZED", "Cloud service not configured") }
            return
        }
        scope.launch {
            try {
                val client = ensureClient()

                // Step 1: Query batch summary to get channelCode list
                val queryParams = objectMapper.createObjectNode().apply {
                    put("appId", appId)
                    put("merchantId", merchantId)
                    put("terminalSn", terminalSn)
                }
                Log.d(TAG, "SDK_REQ [BATCH_QUERY]: $queryParams")
                onMain { callback.onProgress("PROCESSING", "Querying batch summary...") }

                val queryResponse = client.get(PATH_BATCH_QUERY, queryParams)
                Log.d(TAG, "SDK_RESULT [BATCH_QUERY]: $queryResponse")

                val data = queryResponse.data
                val channelList = data?.get("batchList")
                if (channelList == null || channelList.size() == 0) {
                    Log.w(TAG, "Batch query returned empty list, no channels to close")
                    onMain { callback.onFailure("BATCH_EMPTY", "No batch data found. There may be no transactions to settle.") }
                    return@launch
                }

                // Extract unique channelCodes from batch query result
                val channelCodes = mutableListOf<String>()
                for (i in 0 until channelList.size()) {
                    val item = channelList.get(i)
                    val code = item.get("channelCode")?.asText()
                    if (code != null && code !in channelCodes) {
                        channelCodes.add(code)
                    }
                }
                Log.d(TAG, "Batch query found ${channelCodes.size} channel(s): $channelCodes")

                if (channelCodes.isEmpty()) {
                    onMain { callback.onFailure("BATCH_NO_CHANNEL", "No channel codes found in batch query result.") }
                    return@launch
                }

                // Step 2: Execute batch-close for each channelCode
                var lastSuccessResponse: CloudResponse? = null
                val failedChannels = mutableListOf<String>()

                for ((index, channelCode) in channelCodes.withIndex()) {
                    // Each batch-close needs a unique transactionRequestId
                    val closeRequestId = if (channelCodes.size == 1) {
                        transactionRequestId
                    } else {
                        "${transactionRequestId}_${channelCode}"
                    }

                    val body = baseJson().apply {
                        put("transactionRequestId", closeRequestId)
                        put("channelCode", channelCode)
                        put("description", description)
                        put("printReceipt", printReceipt.name)
                    }
                    Log.d(TAG, "SDK_REQ [BATCH_CLOSE ${index + 1}/${channelCodes.size}] channelCode=$channelCode: $body")
                    onMain {
                        callback.onProgress("PROCESSING", "Closing batch for channel $channelCode (${index + 1}/${channelCodes.size})...")
                    }

                    try {
                        val closeResponse = client.post(PATH_BATCH_CLOSE, body)
                        Log.d(TAG, "SDK_RESULT [BATCH_CLOSE] channelCode=$channelCode: $closeResponse")
                        lastSuccessResponse = closeResponse
                    } catch (e: CloudBusinessException) {
                        Log.e(TAG, "Batch close failed for channelCode=$channelCode: ${e.code} - ${e.message}")
                        failedChannels.add("$channelCode(${e.code}:${e.message})")
                    }
                }

                // Step 3: Report result
                if (lastSuccessResponse != null && failedChannels.isEmpty()) {
                    // All channels closed successfully — return last response as result
                    val result = CloudResponseMapper.mapToPaymentResult(lastSuccessResponse, "BATCH_CLOSE")
                    onMain { callback.onSuccess(result) }
                } else if (lastSuccessResponse != null && failedChannels.isNotEmpty()) {
                    // Partial success
                    val result = CloudResponseMapper.mapToPaymentResult(lastSuccessResponse, "BATCH_CLOSE")
                    onMain { callback.onSuccess(result) }
                    Log.w(TAG, "Batch close partially failed. Failed channels: $failedChannels")
                } else {
                    // All failed
                    onMain {
                        callback.onFailure("BATCH_CLOSE_FAILED", "All batch close requests failed: $failedChannels")
                    }
                }
            } catch (e: CloudNetworkException) {
                Log.e(TAG, "Network error during BATCH_CLOSE", e)
                onMain { callback.onFailure("NETWORK_ERROR", e.message ?: "Network error") }
            } catch (e: CloudBusinessException) {
                Log.e(TAG, "Business error during BATCH_CLOSE: code=${e.code}, message=${e.message}", e)
                onMain { callback.onFailure(e.code, e.message ?: "Business error") }
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error during BATCH_CLOSE", e)
                onMain { callback.onFailure("CLOUD_ERROR", e.message ?: "Unknown error") }
            }
        }
    }

    override fun executeAbort(
        originalTransactionId: String?, originalTransactionRequestId: String?,
        description: String?, callback: PaymentCallback
    ) {
        val body = baseJson().apply {
            originalTransactionId?.let { put("originalTransactionId", it) }
            originalTransactionRequestId?.let { put("originalTransactionRequestId", it) }
            description?.let { put("description", it) }
        }
        Log.d(TAG, "SDK_REQ [ABORT]: $body")
        executeCloud("ABORT", callback) { it.post(PATH_ABORT, body) }
    }

    /**
     * Cloud 模式暂不支持 Headless 手输切换控制指令。
     *
     * 该能力仅用于本地 Headless 交易流程，因此这里直接返回明确错误，避免“静默成功”。
     */
    override fun executeSwitchToManualEntry(
        originalTransactionRequestId: String?,
        callback: PaymentCallback
    ) {
        Log.w(
            TAG,
            "executeSwitchToManualEntry is not supported in Cloud mode, transactionRequestId=$originalTransactionRequestId"
        )
        callback.onFailure(
            "UNSUPPORTED_IN_CLOUD_MODE",
            "Switch to manual entry is only supported in local Headless mode"
        )
    }
}
