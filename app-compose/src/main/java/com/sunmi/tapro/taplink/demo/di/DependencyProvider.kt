package com.sunmi.tapro.taplink.demo.di

import com.sunmi.tapro.taplink.demo.repository.TerminalDirectory
import com.sunmi.tapro.taplink.demo.service.util.TLog
import com.sunmi.tapro.taplink.demo.BuildConfig
import android.app.Application
import android.content.Context
import com.fasterxml.jackson.annotation.JsonInclude
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.registerKotlinModule
import com.sunmi.tapro.taplink.demo.repository.TransactionRepository
import com.sunmi.tapro.taplink.demo.service.cloud.CloudPaymentService
import com.sunmi.tapro.taplink.demo.service.ActiveTransactionCoordinator
import com.sunmi.tapro.taplink.demo.service.ConnectionManager
import com.sunmi.tapro.taplink.demo.service.PaymentService
import com.sunmi.tapro.taplink.demo.service.SafResultCoordinator
import com.sunmi.tapro.taplink.demo.service.TaplinkPaymentService
import com.sunmi.tapro.taplink.demo.service.SecondaryDisplayManager
import com.sunmi.tapro.taplink.demo.ui.secondary.SecondaryTipSelectionController
import com.sunmi.tapro.taplink.demo.util.ConnectionPreferences
import com.sunmi.tapro.taplink.demo.util.PrintReceiptMapping

/**
 * Dependency Provider for manual dependency injection
 * 
 * This object provides centralized access to all application dependencies
 * using lazy initialization. It follows a simple manual DI pattern to keep
 * the architecture straightforward while maintaining testability.
 * 
 * Usage:
 * 1. Initialize in Application.onCreate(): DependencyProvider.init(this)
 * 2. Access dependencies: DependencyProvider.paymentService
 * 
 * All dependencies are lazily initialized on first access to optimize
 * application startup time.
 */
object DependencyProvider {
    val terminalDirectory by lazy {
        TerminalDirectory(
            service = taplinkPaymentService,
            logChange = { change ->
                if (BuildConfig.DEBUG) {
                    TLog.Log("TaplinkConnection", "GET_CONNECTED_TERMINALS $change")
                }
            },
            onTerminalsRemoved = { removedSns, current, endpointForSn ->
                connectionManager.reconcileWithTerminals(removedSns, current, endpointForSn)
            }
        )
    }

    
    fun checkoutTerminalSn(): String? =
        if (paymentService === taplinkPaymentService) terminalDirectory.targetForNewTransaction()
        else cloudPaymentService.getConnectedDeviceId()

    fun validateTransactionConnection(transaction: com.sunmi.tapro.taplink.demo.model.Transaction) {
        val usingCloud = paymentService === cloudPaymentService
        transaction.connectionMode?.let { mode ->
            require((mode == com.sunmi.tapro.taplink.demo.model.ConnectionMode.CLOUD) == usingCloud) {
                "Connect using ${mode.displayName()} to operate on this order."
            }
        }
        if (usingCloud) {
            require((transaction.cloudAppId == null || transaction.cloudAppId == cloudPaymentService.getAppId()) &&
                (transaction.cloudMerchantId == null || transaction.cloudMerchantId == cloudPaymentService.getMerchantId())) {
                "Connect to this order's Cloud merchant and app to continue."
            }
        }
    }

    fun serviceForTransaction(terminalSn: String?, fallback: PaymentService = paymentService): PaymentService =
        if (fallback === cloudPaymentService) cloudPaymentService.forTerminal(terminalSn)
        else if (terminalSn == null) fallback else taplinkPaymentService.forTerminal(terminalSn)

    private lateinit var application: Application
    
    /**
     * Initialize the dependency provider with application context
     * 
     * Must be called once in Application.onCreate() before accessing any dependencies.
     * 
     * @param app Application instance
     * @throws IllegalStateException if called more than once
     */
    fun init(app: Application) {
        if (::application.isInitialized) {
            throw IllegalStateException("DependencyProvider already initialized")
        }
        application = app
    }
    
    /**
     * Check if the provider has been initialized
     * 
     * @return true if init() has been called
     */
    fun isInitialized(): Boolean = ::application.isInitialized
    
    /**
     * Get the application instance
     * 
     * @throws IllegalStateException if not initialized
     */
    private fun requireApplication(): Application {
        if (!::application.isInitialized) {
            throw IllegalStateException("DependencyProvider not initialized. Call init() first.")
        }
        return application
    }
    
    /**
     * Get the application context
     * 
     * Provides public access to the application context for components
     * that need to read preferences or access Android resources.
     * 
     * @return Application context
     * @throws IllegalStateException if not initialized
     */
    fun requireContext(): Context = requireApplication().applicationContext
    
    // ========== Core Dependencies ==========
    
    /**
     * ObjectMapper instance for JSON serialization/deserialization
     * 
     * Configured with KotlinModule for data class support,
     * NON_NULL serialization inclusion, and lenient deserialization
     * (unknown properties are ignored).
     * 
     * Used by TransactionRepository, ProductPreferences, CloudPreferences, etc.
     */
    val objectMapper: ObjectMapper by lazy {
        ObjectMapper()
            .registerKotlinModule()
            .setSerializationInclusion(JsonInclude.Include.NON_NULL)
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
    }
    
    // ========== Utility Dependencies ==========
    
    /**
     * Connection preferences for storing connection configuration
     * 
     * Note: ConnectionPreferences is an object (singleton), so we just return it directly
     */
    val connectionPreferences: ConnectionPreferences
        get() = ConnectionPreferences
    
    // ========== Repository Dependencies ==========
    
    /**
     * Transaction repository for managing transaction data
     * 
     * Uses SharedPreferences for persistent storage across app restarts.
     * Provides StateFlow for reactive UI updates.
     */
    val transactionRepository: TransactionRepository by lazy {
        TransactionRepository.getInstance(requireApplication())
    }

    val safResultCoordinator: SafResultCoordinator by lazy {
        SafResultCoordinator(
            paymentService = taplinkPaymentService,
            transactionRepository = transactionRepository,
        )
    }
    
    // ========== Service Dependencies ==========
    
    /**
     * Taplink payment service for App-to-App, Cable, and LAN modes
     * 
     * Uses TaplinkPaymentService singleton instance which handles all payment operations
     * through the Taplink SDK
     */
    val taplinkPaymentService: PaymentService by lazy {
        TaplinkPaymentService.getInstance().apply {
            initialize(requireApplication())
            setPrintReceipt(PrintReceiptMapping.toSdk(ConnectionPreferences.getPrintReceipt(requireApplication())))
            setSecondaryDisplayEnabled(
                ConnectionPreferences.isSecondaryDisplayAdEnabled(requireApplication())
            )
        }
    }
    
    /**
     * Cloud payment service for Cloud mode
     * 
     * Uses CloudPaymentService which communicates with Sunbay cloud API
     * via Nexus Java SDK. Must be initialized with cloud config before use.
     */
    val cloudPaymentService: CloudPaymentService by lazy {
        CloudPaymentService()
    }
    
    /**
     * Get the appropriate PaymentService based on current connection mode
     * 
     * Returns CloudPaymentService for CLOUD mode, TaplinkPaymentService for all others.
     * This replaces the previous lazy paymentService property to support dynamic mode switching.
     * 
     * @param context Android Context for reading preferences
     * @return PaymentService instance for the current connection mode
     */
    fun getPaymentService(context: Context): PaymentService {
        val mode = ConnectionPreferences.getConnectionMode(context)
        return when (mode) {
            ConnectionPreferences.ConnectionMode.CLOUD -> cloudPaymentService
            else -> taplinkPaymentService
        }
    }
    
    /**
     * Dynamic PaymentService property based on current connection mode
     * 
     * Provides backward compatibility for existing callers that reference
     * DependencyProvider.paymentService. Resolves to the correct service
     * instance on each access based on the current connection mode.
     */
    val paymentService: PaymentService
        get() = getPaymentService(requireApplication())
    
    /**
     * Connection manager for managing payment terminal connections
     *
     * Provides reactive connection state updates through StateFlow.
     * Handles all connection modes: App-to-App, Cable, LAN, Cloud.
     * Uses dynamic paymentService resolution based on current connection mode.
     */
    val connectionManager: ConnectionManager by lazy {
        ConnectionManager(requireApplication(), ::getPaymentService)
    }

    /**
     * Singleton secondary-display controller.
     *
     * Shared across screens (MainScreen → TransactionProgressScreen) so that
     * presentation lifecycle is managed in one place and screens can hand off
     * control without creating conflicting Presentation instances.
     */
    val secondaryTipSelectionController: SecondaryTipSelectionController by lazy {
        SecondaryTipSelectionController(requireApplication())
    }

    /**
     * Secondary display manager for coordinating all secondary display content.
     *
     * Manages the lifecycle of secondary display presentations including
     * tip selection, transaction progress, and idle advertisements.
     */
    val secondaryDisplayManager: SecondaryDisplayManager by lazy {
        SecondaryDisplayManager(requireApplication())
    }

    /**
     * Coordinator for parallel and minimized transactions.
     */
    val activeTransactionCoordinator: ActiveTransactionCoordinator by lazy {
        ActiveTransactionCoordinator(
            context = requireApplication(),
            transactionRepository = transactionRepository,
            paymentServiceProvider = { terminalSn -> serviceForTransaction(terminalSn, paymentService) }
        )
    }
}
