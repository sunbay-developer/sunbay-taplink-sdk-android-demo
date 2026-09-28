package com.sunmi.tapro.taplink.saf.ui.screens.detail

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.sunmi.tapro.taplink.saf.di.SafDependencies

class SafTransactionDetailViewModelFactory(
    private val application: Application,
    private val transactionRequestId: String,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SafTransactionDetailViewModel::class.java)) {
            return SafTransactionDetailViewModel(
                application = application,
                transactionRequestId = transactionRequestId,
                paymentService = SafDependencies.paymentService,
                transactionRepository = SafDependencies.transactionRepository,
                restaurantOrderRepository = SafDependencies.restaurantOrderRepository,
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
