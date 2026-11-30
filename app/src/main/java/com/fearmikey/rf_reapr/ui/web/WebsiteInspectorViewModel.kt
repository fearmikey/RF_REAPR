package com.fearmikey.rf_reapr.ui.web

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fearmikey.rf_reapr.domain.repository.WebsiteInspectorRepository
import com.fearmikey.rf_reapr.domain.repository.WebsiteInspectorRepository.WebsiteInspectorStatus
import com.fearmikey.rf_reapr.domain.repository.WebsiteInspectorRepository.InspectorStatus
import com.fearmikey.rf_reapr.domain.repository.LogRepository
import com.fearmikey.rf_reapr.domain.repository.SettingsRepository
import com.fearmikey.rf_reapr.domain.service.ActiveTaskMonitor
import com.fearmikey.rf_reapr.domain.service.ScopeGate
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class WebsiteInspectorViewModel(
    private val repository: WebsiteInspectorRepository,
    private val logRepository: LogRepository,
    private val settingsRepository: SettingsRepository,
    private val findingRepository: com.fearmikey.rf_reapr.domain.repository.FindingRepository? = null
) : ViewModel() {

    val isPassiveMode: StateFlow<Boolean> = settingsRepository.isPassiveMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _uiState = MutableStateFlow(WebsiteInspectorStatus())
    val uiState: StateFlow<WebsiteInspectorStatus> = _uiState.asStateFlow()
    private val gson = Gson()

    init {
        viewModelScope.launch {
            ActiveTaskMonitor.stopAllSignal.collect {
                reset()
            }
        }
    }

    fun inspectWebsite(url: String) {
        // Strict scope: the ScopeWarning banner on the screen explains the refusal.
        if (url.isBlank() || isPassiveMode.value || ScopeGate.isBlocked(url)) return
        
        val taskName = "Website Audit ($url)"
        ActiveTaskMonitor.addTask(taskName)

        viewModelScope.launch {
            try {
                var headersRecorded = false
                repository.inspectWebsite(url).collect { status ->
                    _uiState.value = status

                    // Header issues go to the shared findings store once per inspection.
                    val http = (status.httpStatus as? InspectorStatus.Success)?.data
                    if (http != null && !headersRecorded) {
                        headersRecorded = true
                        findingRepository?.record(com.fearmikey.rf_reapr.domain.service.SecurityHeaderAnalyzer.toDrafts(http))
                    }
                    
                    // Log when all sections are finished
                    if (status.httpStatus is InspectorStatus.Success &&
                        status.tlsStatus is InspectorStatus.Success &&
                        status.dnsStatus is InspectorStatus.Success &&
                        status.rdapStatus is InspectorStatus.Success) {
                        
                        logRepository.saveLog(
                            type = "WEB",
                            summary = "Inspected $url",
                            detailJson = gson.toJson(status)
                        )
                    }
                }
            } finally {
                ActiveTaskMonitor.removeTask(taskName)
            }
        }
    }

    fun reset() {
        _uiState.value = WebsiteInspectorStatus()
    }
}
