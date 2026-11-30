package com.fearmikey.rf_reapr.ui.compliance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fearmikey.rf_reapr.domain.model.AuditRun
import com.fearmikey.rf_reapr.domain.model.Evidence
import com.fearmikey.rf_reapr.domain.model.EvidenceFolder
import com.fearmikey.rf_reapr.domain.model.EvidenceProject
import com.fearmikey.rf_reapr.domain.repository.AuditRunRepository
import com.fearmikey.rf_reapr.domain.repository.EvidenceRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/** A binned audit run with the project it belongs to, for display. */
data class DeletedAuditRun(
    val run: AuditRun,
    /** Null when the run was recorded without a project. */
    val projectName: String?,
    /** True when the owning project is itself in the bin, so a restored run stays hidden until the project is restored. */
    val projectDeleted: Boolean
)

class RecycleBinViewModel(
    private val evidenceRepository: EvidenceRepository,
    private val auditRunRepository: AuditRunRepository
) : ViewModel() {

    private val _deletedProjects = MutableStateFlow<List<EvidenceProject>>(emptyList())
    val deletedProjects: StateFlow<List<EvidenceProject>> = _deletedProjects.asStateFlow()

    private val _deletedFolders = MutableStateFlow<List<EvidenceFolder>>(emptyList())
    val deletedFolders: StateFlow<List<EvidenceFolder>> = _deletedFolders.asStateFlow()

    private val _deletedEvidence = MutableStateFlow<List<Evidence>>(emptyList())
    val deletedEvidence: StateFlow<List<Evidence>> = _deletedEvidence.asStateFlow()

    private val _deletedAuditRuns = MutableStateFlow<List<DeletedAuditRun>>(emptyList())
    val deletedAuditRuns: StateFlow<List<DeletedAuditRun>> = _deletedAuditRuns.asStateFlow()

    val isEmpty: StateFlow<Boolean> = combine(_deletedProjects, _deletedFolders, _deletedEvidence, _deletedAuditRuns) { p, f, e, a ->
        p.isEmpty() && f.isEmpty() && e.isEmpty() && a.isEmpty()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    init {
        viewModelScope.launch {
            evidenceRepository.getDeletedProjects().collect { _deletedProjects.value = it }
        }
        viewModelScope.launch {
            evidenceRepository.getDeletedFolders().collect { _deletedFolders.value = it }
        }
        viewModelScope.launch {
            evidenceRepository.getDeletedEvidence().collect { _deletedEvidence.value = it }
        }
        viewModelScope.launch {
            combine(
                auditRunRepository.observeDeleted(),
                evidenceRepository.getAllProjects(),
                evidenceRepository.getDeletedProjects()
            ) { runs, liveProjects, binnedProjects ->
                val live = liveProjects.associate { it.id to it.name }
                val binned = binnedProjects.associate { it.id to it.name }
                runs.map { run ->
                    DeletedAuditRun(
                        run = run,
                        projectName = run.projectId?.let { live[it] ?: binned[it] },
                        projectDeleted = run.projectId != null && run.projectId !in live
                    )
                }
            }.collect { _deletedAuditRuns.value = it }
        }
    }

    fun restoreProject(project: EvidenceProject) {
        viewModelScope.launch { evidenceRepository.restoreProject(project) }
    }

    fun restoreFolder(folder: EvidenceFolder) {
        viewModelScope.launch { evidenceRepository.restoreFolder(folder) }
    }

    fun restoreEvidence(evidence: Evidence) {
        viewModelScope.launch { evidenceRepository.restoreEvidence(evidence) }
    }

    fun restoreAuditRun(run: AuditRun) {
        viewModelScope.launch { auditRunRepository.restore(run.id) }
    }

    fun purgeProject(project: EvidenceProject) {
        viewModelScope.launch { evidenceRepository.purgeProject(project) }
    }

    fun purgeFolder(folder: EvidenceFolder) {
        viewModelScope.launch { evidenceRepository.purgeFolder(folder) }
    }

    fun purgeEvidence(evidence: Evidence) {
        viewModelScope.launch { evidenceRepository.purgeEvidence(evidence) }
    }

    fun purgeAuditRun(run: AuditRun) {
        viewModelScope.launch { auditRunRepository.purge(run.id) }
    }

    fun emptyRecycleBin() {
        viewModelScope.launch { evidenceRepository.emptyRecycleBin() }
    }
}
