package com.sunmi.tapro.taplink.saf.di

import android.app.Application
import com.sunmi.tapro.taplink.demo.di.DependencyProvider
import com.sunmi.tapro.taplink.demo.service.PaymentService
import com.sunmi.tapro.taplink.saf.repository.RestaurantOrderRepository
import com.sunmi.tapro.taplink.saf.repository.TransactionRepository
import com.sunmi.tapro.taplink.saf.service.SafResultCoordinator

/**
 * Minimal manual dependency provider for the standalone SAF demo.
 *
 * Unlike the main demo's DependencyProvider (which wires Cloud, secondary display and a
 * connection manager), the SAF demo only needs the Taplink payment service (which exposes
 * all SAF + connection APIs) and a lightweight in-memory transaction store.
 */
object SafDependencies {

    private lateinit var application: Application

    fun init(app: Application) {
        if (::application.isInitialized) return
        application = app
    }

    val paymentService: PaymentService
        get() = DependencyProvider.paymentService

    val transactionRepository: TransactionRepository by lazy {
        TransactionRepository.getInstance(application)
    }

    val restaurantOrderRepository: RestaurantOrderRepository by lazy {
        RestaurantOrderRepository.getInstance(application)
    }

    val safResultCoordinator: SafResultCoordinator by lazy {
        SafResultCoordinator(
            paymentService = paymentService,
            transactionRepository = transactionRepository,
            restaurantOrderRepository = restaurantOrderRepository,
        )
    }

}
