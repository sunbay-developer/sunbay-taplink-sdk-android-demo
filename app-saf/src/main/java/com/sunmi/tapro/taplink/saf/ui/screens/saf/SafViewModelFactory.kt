package com.sunmi.tapro.taplink.saf.ui.screens.saf

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.sunmi.tapro.taplink.saf.di.SafDependencies

class SafViewModelFactory(
    private val application: Application
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SafViewModel::class.java)) {
            return SafViewModel(
                application = application,
                paymentService = SafDependencies.paymentService,
                transactionRepository = SafDependencies.transactionRepository,
                restaurantOrderRepository = SafDependencies.restaurantOrderRepository,
                safResultCoordinator = SafDependencies.safResultCoordinator,
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
