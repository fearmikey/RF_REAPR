package com.fearmikey.rf_reapr.ui.web

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fearmikey.rf_reapr.domain.repository.FindingRepository
import com.fearmikey.rf_reapr.domain.repository.LogRepository
import com.fearmikey.rf_reapr.domain.repository.SettingsRepository
import com.fearmikey.rf_reapr.domain.repository.TlsCipherScannerRepository
import com.fearmikey.rf_reapr.domain.repository.TlsCipherScannerRepository.TlsScanResult
import com.fearmikey.rf_reapr.domain.service.ActiveTaskMonitor
import com.fearmikey.rf_reapr.domain.service.ScopeGate
import com.fearmikey.rf_reapr.domain.service.FindingAdapters
import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TlsCipherScannerViewModel(
    private val repository: TlsCipherScannerRepository,
    private val logRepository: LogRepository,
    private val settingsRepository: SettingsRepository,
    private val findingRepository: FindingRepository? = null
) : ViewModel() {

    private val gson = Gson()

    val isPassiveMode: StateFlow<Boolean> = settingsRepository.isPassiveMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _uiState = MutableStateFlow(TlsScanResult())
    val uiState: StateFlow<TlsScanResult> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            ActiveTaskMonitor.stopAllSignal.collect {
                _uiState.value = TlsScanResult(isFinished = true)
            }
        }
    }

    fun startScan(url: String) {
        // Strict scope: the ScopeWarning banner on the screen explains the refusal.
        if (url.isBlank() || isPassiveMode.value || ScopeGate.isBlocked(url)) return
        
        val taskName = "TLS Audit ($url)"
        ActiveTaskMonitor.addTask(taskName)

        viewModelScope.launch {
            try {
                _uiState.value = TlsScanResult(progress = 0f)
                repository.scanCiphers(url).collect { result ->
                    _uiState.value = result
                    
                    if (result.isFinished) {
                        findingRepository?.record(FindingAdapters.tls(result))
                        val weak = result.supportedCiphers.count { it.riskLevel >= com.fearmikey.rf_reapr.domain.model.RiskLevel.HIGH }
                        logRepository.saveLog(
                            type = "WEB",
                            summary = "TLS audit ${result.host}: grade ${result.grade ?: "?"}" +
                                (if (weak > 0) ", $weak weak ciphers" else "") +
                                (result.certificate?.let { c -> if (c.issues.isNotEmpty()) ", cert issues" else "" } ?: ""),
                            detailJson = gson.toJson(mapOf(
                                "tool" to "TLS Cipher Scanner",
                                "host" to result.host,
                                "grade" to result.grade,
                                "protocols" to result.protocols,
                                "certificate" to result.certificate,
                                "ciphers" to result.supportedCiphers
                            ))
                        )
                    }
                }
            } finally {
                ActiveTaskMonitor.removeTask(taskName)
            }
        }
    }
}
