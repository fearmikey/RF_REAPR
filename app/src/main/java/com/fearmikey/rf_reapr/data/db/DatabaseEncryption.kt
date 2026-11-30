package com.fearmikey.rf_reapr.data.db

import android.content.Context
import android.content.SharedPreferences
import androidx.sqlite.db.SupportSQLiteOpenHelper
import com.fearmikey.rf_reapr.data.local.KeystoreSecretKey
import com.fearmikey.rf_reapr.data.local.SecretCodec
import net.zetetic.database.DatabaseErrorHandler
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File
import java.io.IOException
import java.security.SecureRandom

/**
 * Optional at-rest encryption of the Room database with SQLCipher (opt-in, Settings).
 *
 * - The database key is 32 random bytes, used as a SQLCipher raw key (no passphrase
 *   stretching needed). It is stored in the private "db_encryption" preferences, wrapped
 *   by the app's Android Keystore key ([SecretCodec]), so it never exists on disk in the
 *   clear and cannot be used on another device.
 * - Switching encryption on or off rewrites the database into a new file, verifies it,
 *   then swaps it in. A "pending" marker makes the swap crash-safe: [recover] (run before
 *   every database open) either finishes or rolls back an interrupted conversion.
 * - Evidence photos, PCAPs and other files in filesDir are NOT covered.
 * - The SQLCipher native library is only loaded when it is actually needed, so users who
 *   leave encryption off never run that code.
 *
 * In-app backups always contain a plaintext database inside the password-encrypted
 * archive ([exportPlaintext] / [importPlaintext]), so a backup made on an encrypted install
 * restores on any device.
 */
@android.annotation.SuppressLint("ApplySharedPref") // commit(): each marker must be on disk before the next file operation
object DatabaseEncryption {
    private const val PREFS = "db_encryption"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_WRAPPED = "db_key"
    private const val KEY_PENDING = "pending"
    private const val PENDING_ENCRYPT = "encrypt"
    private const val PENDING_DECRYPT = "decrypt"

    private const val SUFFIX_TEMP = ".converting"
    private const val SUFFIX_BACKUP = ".bak"

    private val codec = SecretCodec(KeystoreSecretKey.provider)

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun dbFile(context: Context): File = context.getDatabasePath(AppDatabase.NAME)

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, false)

    /** The factory Room must open the database with, or null when it is not encrypted. */
    fun openHelperFactory(context: Context): SupportSQLiteOpenHelper.Factory? {
        if (!isEnabled(context)) return null
        Sqlcipher.load()
        // clearPassphrase = false: Room may reopen the database within one process.
        return SupportOpenHelperFactory(storedKeySpec(context).toByteArray(Charsets.US_ASCII), null, false)
    }

    /**
     * Why the database can't be converted right now, or null when it can. Checked before
     * anything is closed or written.
     */
    fun precheck(context: Context, encrypt: Boolean): String? {
        if (isEnabled(context) == encrypt) return "The database is already ${if (encrypt) "encrypted" else "decrypted"}."
        val db = dbFile(context)
        val needed = db.length() * 2 + 1_048_576
        val free = db.parentFile?.usableSpace ?: Long.MAX_VALUE
        if (free < needed) return "Not enough free storage to convert the database (${needed / 1_048_576} MB needed)."
        return try {
            // Proves the keystore works before the database depends on it.
            val probe = codec.encrypt(KEY_WRAPPED, "probe")
            if (codec.decrypt(KEY_WRAPPED, probe) == "probe") null else "The device keystore is not working."
        } catch (e: Exception) {
            "The device keystore is not available (${e.javaClass.simpleName})."
        }
    }

    /**
     * Encrypts or decrypts the database in place. Closes Room first, so the caller MUST
     * restart the process afterwards, whether this returns or throws. On failure the
     * original database is left untouched.
     */
    fun convert(context: Context, encrypt: Boolean) {
        val appContext = context.applicationContext
        check(isEnabled(appContext) != encrypt) { "Nothing to convert" }
        AppDatabase.withDatabaseClosed {
            val prefs = prefs(appContext)
            val db = dbFile(appContext)
            if (encrypt) {
                prefs.edit().putString(KEY_WRAPPED, codec.encrypt(KEY_WRAPPED, newKeySpec())).commit()
            }
            if (!db.isFile) {
                // Nothing stored yet: only the setting changes.
                finish(prefs, encrypt)
                return@withDatabaseClosed
            }
            val keySpec = storedKeySpec(appContext)
            val temp = File(db.path + SUFFIX_TEMP)
            val backup = File(db.path + SUFFIX_BACKUP)
            prefs.edit().putString(KEY_PENDING, if (encrypt) PENDING_ENCRYPT else PENDING_DECRYPT).commit()
            try {
                deleteWithSidecars(temp)
                val shape = if (encrypt) {
                    Sqlcipher.export(source = db, sourceKey = null, dest = temp, destKey = keySpec)
                } else {
                    Sqlcipher.export(source = db, sourceKey = keySpec, dest = temp, destKey = null)
                }
                Sqlcipher.verify(temp, if (encrypt) keySpec else null, shape)

                // The source was checkpointed and closed by export(); a WAL left behind
                // would be replayed into the new file, so make sure none survives the swap.
                deleteSidecars(db)
                deleteSidecars(temp)
                backup.delete()
                if (!db.renameTo(backup)) throw IOException("Can't move the old database aside")
                if (!temp.renameTo(db)) {
                    backup.renameTo(db)
                    throw IOException("Can't move the converted database into place")
                }
                finish(prefs, encrypt)
                backup.delete()
            } catch (e: Exception) {
                recover(appContext)
                throw e
            }
        }
    }

    /**
     * Completes or rolls back a conversion that was interrupted (crash, kill, power loss).
     * Cheap when nothing is pending; called before every database open.
     */
    fun recover(context: Context) {
        val prefs = prefs(context)
        val db = dbFile(context)
        val temp = File(db.path + SUFFIX_TEMP)
        val backup = File(db.path + SUFFIX_BACKUP)
        val pending = prefs.getString(KEY_PENDING, null)
        if (pending == null) {
            // The marker is only cleared after the swap, so anything left here belongs to a
            // conversion that completed but was killed before tidying up. The old copy must
            // not linger: after encrypting, it is the plaintext database.
            if (backup.exists()) deleteWithSidecars(backup)
            if (temp.exists()) deleteWithSidecars(temp)
            return
        }
        val encrypt = pending == PENDING_ENCRYPT
        if (backup.isFile && db.isFile) {
            // Both renames happened: the converted database is in place.
            finish(prefs, encrypt)
            backup.delete()
        } else {
            // Not swapped (or only half): the original is authoritative.
            if (backup.isFile) backup.renameTo(db)
            val editor = prefs.edit().remove(KEY_PENDING)
            if (encrypt) editor.remove(KEY_WRAPPED)
            editor.commit()
        }
        deleteWithSidecars(temp)
    }

    /** Writes a plaintext copy of the (encrypted) live database to [dest], for the in-app backup. */
    fun exportPlaintext(context: Context, dest: File) {
        check(isEnabled(context)) { "Database is not encrypted" }
        Sqlcipher.load()
        deleteWithSidecars(dest)
        Sqlcipher.export(source = dbFile(context), sourceKey = storedKeySpec(context), dest = dest, destKey = null)
    }

    /** Replaces the live database with an encrypted copy of [plain] (backup restore). Room must be closed. */
    fun importPlaintext(context: Context, plain: File) {
        check(isEnabled(context)) { "Database is not encrypted" }
        Sqlcipher.load()
        val db = dbFile(context)
        deleteWithSidecars(db)
        db.parentFile?.mkdirs()
        val keySpec = storedKeySpec(context)
        val shape = Sqlcipher.export(source = plain, sourceKey = null, dest = db, destKey = keySpec)
        Sqlcipher.verify(db, keySpec, shape)
    }

    private fun finish(prefs: SharedPreferences, encrypt: Boolean) {
        val editor = prefs.edit().putBoolean(KEY_ENABLED, encrypt).remove(KEY_PENDING)
        if (!encrypt) editor.remove(KEY_WRAPPED)
        editor.commit()
    }

    private fun storedKeySpec(context: Context): String {
        val wrapped = prefs(context).getString(KEY_WRAPPED, null)
            ?: throw IllegalStateException("The database is encrypted but its key is missing")
        return codec.decrypt(KEY_WRAPPED, wrapped)
            ?: throw IllegalStateException("The database key can't be unwrapped: the device keystore key is gone")
    }

    private fun newKeySpec(): String {
        val raw = ByteArray(32).also { SecureRandom().nextBytes(it) }
        return Sqlcipher.rawKeySpec(raw)
    }

    private fun deleteSidecars(file: File) {
        listOf("-wal", "-shm", "-journal").forEach { File(file.path + it).delete() }
    }

    private fun deleteWithSidecars(file: File) {
        file.delete()
        deleteSidecars(file)
    }
}

/** Thin wrapper over the SQLCipher API; file-based so the instrumented test can drive it directly. */
internal object Sqlcipher {

    /** What must survive a conversion unchanged. */
    data class Shape(val userVersion: Int, val objectCount: Long)

    @Volatile
    private var loaded = false

    fun load() {
        if (loaded) return
        synchronized(this) {
            if (!loaded) {
                System.loadLibrary("sqlcipher")
                loaded = true
            }
        }
    }

    /** SQLCipher raw-key syntax: the 32 bytes are the AES key itself (no key derivation). */
    fun rawKeySpec(key: ByteArray): String {
        require(key.size == 32) { "SQLCipher raw keys are 32 bytes" }
        return "x'" + key.joinToString("") { "%02x".format(it) } + "'"
    }

    private fun open(file: File, keySpec: String?): SQLiteDatabase {
        load()
        // The create flag below is only there for ATTACH (see export); never create a
        // missing database here, an empty one would pass for a successful copy.
        if (!file.isFile) throw IOException("Database file is missing: ${file.name}")
        // An empty password opens a plaintext database.
        val password = keySpec?.toByteArray(Charsets.US_ASCII) ?: ByteArray(0)
        // SQLite applies the connection's open flags to attached databases too, so without
        // CREATE_IF_NECESSARY the export target could not be created (SQLITE_CANTOPEN).
        val flags = SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.CREATE_IF_NECESSARY
        // The library's default handler DELETES a database it considers corrupt, and a wrong
        // key looks exactly like corruption. Maintenance code must never do that: report only.
        return SQLiteDatabase.openDatabase(file.path, password, null, flags, keepFileOnCorruption, null)
    }

    private val keepFileOnCorruption = DatabaseErrorHandler { _, _ -> }

    private fun shapeOf(db: SQLiteDatabase): Shape {
        val objects = db.rawQuery("SELECT count(*) FROM sqlite_master", emptyArray<String>()).use { c ->
            if (c.moveToFirst()) c.getLong(0) else 0L
        }
        return Shape(db.version, objects)
    }

    /**
     * Copies every table, index, trigger and row of [source] into a new database at [dest],
     * each side encrypted with its key or plaintext when the key is null. Returns the
     * source's [Shape].
     */
    fun export(source: File, sourceKey: String?, dest: File, destKey: String?): Shape {
        val shape: Shape
        val db = open(source, sourceKey)
        try {
            db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", emptyArray<String>()).use { it.moveToFirst() }
            shape = shapeOf(db)
            // execSQL and a stepped query are used on purpose: both raise SQLite errors,
            // so a failed ATTACH or export can't pass silently.
            db.execSQL("ATTACH DATABASE ? AS target KEY ?", arrayOf<Any>(dest.path, destKey ?: ""))
            try {
                db.rawQuery("SELECT sqlcipher_export('target')", emptyArray<String>()).use { it.moveToFirst() }
            } finally {
                db.execSQL("DETACH DATABASE target")
            }
        } finally {
            db.close()
        }
        // sqlcipher_export copies content but not the schema version Room checks. It is set
        // through the copy's own connection, which also proves the copy opens with its key.
        val copy = open(dest, destKey)
        try {
            copy.version = shape.userVersion
        } finally {
            copy.close()
        }
        return shape
    }

    /** @throws IOException when [file] does not open with [keySpec], is damaged, or differs from [expected]. */
    fun verify(file: File, keySpec: String?, expected: Shape) {
        val actual = try {
            val db = open(file, keySpec)
            try {
                val ok = db.rawQuery("PRAGMA quick_check", emptyArray<String>()).use { c ->
                    c.moveToFirst() && c.getString(0) == "ok"
                }
                if (!ok) throw IOException("The converted database failed its integrity check")
                shapeOf(db)
            } finally {
                db.close()
            }
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            // Wrong key, not a database, damaged pages: SQLite reports these in several ways.
            throw IOException("The converted database can't be read", e)
        }
        if (actual != expected) throw IOException("The converted database is incomplete ($actual, expected $expected)")
    }
}
