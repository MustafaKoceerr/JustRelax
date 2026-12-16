package com.mustafakoceerr.justrelax.feature.settings.consent

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mustafakoceerr.justrelax.core.data.repository.ConsentRepository
import com.mustafakoceerr.justrelax.core.data.repository.LegalRepository
import com.mustafakoceerr.justrelax.core.presentation.system.SystemLauncher
import kotlinx.coroutines.flow.MutableStateFlow
import com.mustafakoceerr.justrelax.core.model.ConsentStatus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Asks once whether usage analytics and crash reports may be sent; either answer opens the app. */
class ConsentViewModel(
    private val consentRepository: ConsentRepository,
    private val legalRepository: LegalRepository,
    private val systemLauncher: SystemLauncher,
) : ViewModel() {

    private val done = MutableStateFlow(false)
    val isDone: StateFlow<Boolean> = done.asStateFlow()

    /** Whether an answer is stored; null until it is read, so the card never flashes while loading. */
    val isAnswered: StateFlow<Boolean?> = consentRepository.consent
        .map { it != ConsentStatus.UNKNOWN }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun answer(granted: Boolean) {
        viewModelScope.launch {
            consentRepository.setConsent(granted)
            done.value = true
        }
    }

    fun openPrivacyPolicy() {
        viewModelScope.launch { systemLauncher.openUrl(legalRepository.getPrivacyPolicyUrl()) }
    }
}
