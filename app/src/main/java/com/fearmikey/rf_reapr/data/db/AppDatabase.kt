package com.fearmikey.rf_reapr.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.fearmikey.rf_reapr.data.db.converter.RoomConverters
import com.fearmikey.rf_reapr.data.db.dao.AuditRunDao
import com.fearmikey.rf_reapr.data.db.dao.KnownDeviceDao
import com.fearmikey.rf_reapr.data.db.dao.SurveyDao
import com.fearmikey.rf_reapr.data.db.entity.AuditRunEntity
import com.fearmikey.rf_reapr.data.db.entity.KnownDeviceEntity
import com.fearmikey.rf_reapr.data.db.entity.SiteSurveyEntity
import com.fearmikey.rf_reapr.data.db.entity.SiteSurveySampleEntity
import com.fearmikey.rf_reapr.data.db.entity.SurveyObservationEntity
import com.fearmikey.rf_reapr.data.db.entity.SurveySessionEntity
import com.fearmikey.rf_reapr.data.db.dao.ComplianceDao
import com.fearmikey.rf_reapr.data.db.dao.EvidenceDao
import com.fearmikey.rf_reapr.data.db.dao.EventLogDao
import com.fearmikey.rf_reapr.data.db.dao.FindingDao
import com.fearmikey.rf_reapr.data.db.dao.HidAssetDao
import com.fearmikey.rf_reapr.data.db.dao.HidScriptDao
import com.fearmikey.rf_reapr.data.db.dao.NetworkDao
import com.fearmikey.rf_reapr.data.db.dao.ScanSessionDao
import com.fearmikey.rf_reapr.data.db.dao.UsbDriveDao
import com.fearmikey.rf_reapr.data.db.dao.VulnerabilityDao
import com.fearmikey.rf_reapr.data.db.entity.VulnerabilityEntity
import com.fearmikey.rf_reapr.data.db.entity.ComplianceFindingEntity
import com.fearmikey.rf_reapr.data.db.entity.EvidenceEntity
import com.fearmikey.rf_reapr.data.db.entity.EvidenceFolderEntity
import com.fearmikey.rf_reapr.data.db.entity.EvidenceProjectEntity
import com.fearmikey.rf_reapr.data.db.entity.EventLogEntity
import com.fearmikey.rf_reapr.data.db.entity.FindingEntity
import com.fearmikey.rf_reapr.data.db.entity.HidAssetEntity
import com.fearmikey.rf_reapr.data.db.entity.HidScriptEntity
import com.fearmikey.rf_reapr.data.db.entity.NetworkNodeEntity
import com.fearmikey.rf_reapr.data.db.entity.ScanSessionEntity
import com.fearmikey.rf_reapr.data.db.entity.SessionNodeCrossRef
import com.fearmikey.rf_reapr.data.db.entity.UsbDriveEntity

@Database(
    entities = [
        ScanSessionEntity::class,
        NetworkNodeEntity::class,
        SessionNodeCrossRef::class,
        EventLogEntity::class,
        ComplianceFindingEntity::class,
        EvidenceEntity::class,
        EvidenceProjectEntity::class,
        EvidenceFolderEntity::class,
        VulnerabilityEntity::class,
        HidScriptEntity::class,
        HidAssetEntity::class,
        UsbDriveEntity::class,
        FindingEntity::class,
        AuditRunEntity::class,
        KnownDeviceEntity::class,
        SurveySessionEntity::class,
        SurveyObservationEntity::class,
        SiteSurveyEntity::class,
        SiteSurveySampleEntity::class,
    ],
    version = AppDatabase.VERSION,
    exportSchema = true,
    autoMigrations = [
        // v17: findings table; projectId on event_logs/scan_sessions; scope on evidence_projects.
        AutoMigration(from = 16, to = 17),
        // v18: evidence.sha256/findingId; audit_runs, known_devices, survey_* and site_survey_* tables.
        AutoMigration(from = 17, to = 18),
        // v19: audit_runs.deletedAt (Recycle Bin for audit runs).
        AutoMigration(from = 18, to = 19),
        // v20: findings.cvssVector / findings.cwe (classification for exports).
        AutoMigration(from = 19, to = 20),
    ]
)
@TypeConverters(RoomConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun networkDao(): NetworkDao
    abstract fun scanSessionDao(): ScanSessionDao
    abstract fun eventLogDao(): EventLogDao
    abstract fun complianceDao(): ComplianceDao
    abstract fun evidenceDao(): EvidenceDao
    abstract fun vulnerabilityDao(): VulnerabilityDao
    abstract fun hidScriptDao(): HidScriptDao
    abstract fun hidAssetDao(): HidAssetDao
    abstract fun usbDriveDao(): UsbDriveDao
    abstract fun findingDao(): FindingDao
    abstract fun auditRunDao(): AuditRunDao
    abstract fun knownDeviceDao(): KnownDeviceDao
    abstract fun surveyDao(): SurveyDao

    companion object {
        /**
         * Current schema version. Every version from 16 on is exported to app/schemas/ and
         * MUST ship with a migration (prefer AutoMigration) - user data is local-only, so a
         * destructive migration would silently wipe evidence, checklists and findings.
         */
        const val VERSION = 20
        const val NAME = "reapr_database"

        /** Versions released before schemas were exported; these cannot be migrated. */
        private val UNMIGRATABLE_LEGACY_VERSIONS = (1..15).toList().toIntArray()

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: build(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun build(appContext: Context): AppDatabase {
            // Finish or roll back an encryption switch that was interrupted mid-way.
            DatabaseEncryption.recover(appContext)
            val builder = Room.databaseBuilder(appContext, AppDatabase::class.java, NAME)
                // Only pre-v16 databases (no exported schema) are reset. Any other missing
                // migration is a bug and must crash in testing rather than wipe user data.
                .fallbackToDestructiveMigrationFrom(dropAllTables = true, *UNMIGRATABLE_LEGACY_VERSIONS)
            // Null unless the user turned on database encryption (SQLCipher).
            DatabaseEncryption.openHelperFactory(appContext)?.let { builder.openHelperFactory(it) }
            return builder.build()
        }

        /** Closes and forgets the singleton (used by backup restore before swapping files). */
        fun closeInstance() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
            }
        }

        /**
         * Closes the database and runs [block] while holding the lock [getDatabase] needs,
         * so nothing can reopen the file while it is being rewritten. The process must be
         * restarted afterwards: repositories still hold DAOs of the closed instance.
         */
        fun <T> withDatabaseClosed(block: () -> T): T = synchronized(this) {
            INSTANCE?.close()
            INSTANCE = null
            block()
        }
    }
}
