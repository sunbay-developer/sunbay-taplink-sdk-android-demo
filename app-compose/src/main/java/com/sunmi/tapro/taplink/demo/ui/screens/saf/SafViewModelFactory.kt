package com.sunmi.tapro.taplink.demo.ui.screens.saf

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.sunmi.tapro.taplink.demo.di.DependencyProvider

class SafViewModelFactory(
    private val application: Application
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SafViewModel::class.java)) {
            return SafViewModel(
                application = application,
                paymentService = DependencyProvider.paymentService,
                transactionRepository = DependencyProvider.transactionRepository,
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
