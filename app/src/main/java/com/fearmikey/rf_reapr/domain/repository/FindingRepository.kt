package com.fearmikey.rf_reapr.domain.repository

import com.fearmikey.rf_reapr.domain.model.Finding
import com.fearmikey.rf_reapr.domain.model.FindingDraft
import com.fearmikey.rf_reapr.domain.model.FindingStatus
import com.fearmikey.rf_reapr.domain.service.FindingMerger
import kotlinx.coroutines.flow.Flow

/**
 * What one [FindingRepository.record] call added: shown app-wide as a "N new findings"
 * snackbar so tools don't file findings silently.
 */
data class FindingsRecorded(
    /** Tools that produced the new or re-opened findings (FindingTools names). */
    val tools: Set<String>,
    val newCount: Int,
    /** Previously FIXED findings that showed up again. */
    val reopenedCount: Int,
    /** Project the findings were filed under; null = no active project. */
    val projectId: String?
)

/**
 * Persistent, de-duplicated security findings. Tools call [record]; findings are tagged
 * with the project that is active at that moment.
 */
interface FindingRepository {
    /** Findings of [projectId]; null = findings recorded with no active project. */
    fun observe(projectId: String?): Flow<List<Finding>>

    /** Findings of whichever project is currently active (follows project switches). */
    fun observeActive(): Flow<List<Finding>>

    /**
     * One event per announced [record] call that added or re-opened findings (re-seen
     * findings alone are not announced). Hot: only collectors present at the time see it.
     */
    val recorded: Flow<FindingsRecorded>

    suspend fun getForProject(projectId: String?): List<Finding>

    /**
     * Merge tool output into the store (see [FindingMerger]). Safe to call repeatedly.
     * [announce] = false for callers that show their own results (Audit Mode, Nmap import).
     */
    suspend fun record(drafts: List<FindingDraft>, announce: Boolean = true): FindingMerger.Plan

    suspend fun setStatus(id: Long, status: FindingStatus)
    suspend fun setNotes(id: Long, notes: String?)

    /** Sets or clears (null) the CVSS 3.x base vector and CWE id; an invalid vector is stored as none. */
    suspend fun setClassification(id: Long, cvssVector: String?, cwe: Int?)
    suspend fun delete(id: Long)

    /** Removes every finding of [projectId]; null = findings recorded with no active project. */
    suspend fun deleteAll(projectId: String?)
}
