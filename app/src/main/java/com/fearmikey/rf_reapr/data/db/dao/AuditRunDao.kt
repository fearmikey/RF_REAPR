package com.fearmikey.rf_reapr.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.fearmikey.rf_reapr.data.db.entity.AuditRunEntity
import kotlinx.coroutines.flow.Flow

/**
 * Runs with a non-null deletedAt are in the Recycle Bin: the "live" queries skip them, and
 * they stay restorable until purged (manually, or by RecycleBinWorker after 30 days).
 */
@Dao
interface AuditRunDao {
    @Insert
    suspend fun insert(run: AuditRunEntity): Long

    @Query("SELECT * FROM audit_runs WHERE projectId = :projectId AND deletedAt IS NULL ORDER BY finishedAt DESC")
    fun observeForProject(projectId: String): Flow<List<AuditRunEntity>>

    @Query("SELECT * FROM audit_runs WHERE projectId = :projectId AND deletedAt IS NULL ORDER BY finishedAt DESC")
    suspend fun getForProject(projectId: String): List<AuditRunEntity>

    @Query("SELECT * FROM audit_runs WHERE id = :id")
    suspend fun getById(id: Long): AuditRunEntity?

    @Query("UPDATE audit_runs SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun softDelete(id: Long, deletedAt: Long)

    @Query("UPDATE audit_runs SET deletedAt = NULL WHERE id = :id")
    suspend fun restore(id: Long)

    /** Recycle Bin contents across all projects, most recently deleted first. */
    @Query("SELECT * FROM audit_runs WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeDeleted(): Flow<List<AuditRunEntity>>

    /** Permanent delete of one run (live or binned). */
    @Query("DELETE FROM audit_runs WHERE id = :id")
    suspend fun delete(id: Long)

    /** Permanently removes binned runs deleted at or before [threshold] (pass Long.MAX_VALUE for all). */
    @Query("DELETE FROM audit_runs WHERE deletedAt IS NOT NULL AND deletedAt <= :threshold")
    suspend fun purgeDeletedBefore(threshold: Long)

    /** Permanent delete of every run of a project, binned or not (project purge). */
    @Query("DELETE FROM audit_runs WHERE projectId = :projectId")
    suspend fun deleteForProject(projectId: String)
}
