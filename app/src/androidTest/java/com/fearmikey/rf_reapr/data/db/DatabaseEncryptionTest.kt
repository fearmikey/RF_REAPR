package com.fearmikey.rf_reapr.data.db

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException

/**
 * Exercises the SQLCipher conversion used by Settings > "Encrypt the database" against
 * real files on a device: the native library loads, a plaintext database becomes
 * unreadable ciphertext with all rows intact, Room opens it with the key, and it converts
 * back. Works on scratch files only; the app's own database is never touched.
 */
@RunWith(AndroidJUnit4::class)
class DatabaseEncryptionTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dir = File(context.cacheDir, "db-encryption-test")
    private val plain = File(dir, "plain.db")
    private val encrypted = File(dir, "encrypted.db")
    private val roundTrip = File(dir, "roundtrip.db")
    private val keySpec = Sqlcipher.rawKeySpec(ByteArray(32) { (it * 7 + 3).toByte() })

    @Before
    fun setUp() {
        dir.deleteRecursively()
        dir.mkdirs()
    }

    @After
    fun tearDown() {
        dir.deleteRecursively()
    }

    private fun createPlainDatabase(rows: Int) {
        SQLiteDatabase.openOrCreateDatabase(plain, null).use { db ->
            db.execSQL("CREATE TABLE notes (id INTEGER PRIMARY KEY, body TEXT NOT NULL)")
            db.execSQL("CREATE INDEX notes_body ON notes(body)")
            db.beginTransaction()
            repeat(rows) { db.execSQL("INSERT INTO notes (id, body) VALUES (?, ?)", arrayOf<Any>(it, "secret finding number $it")) }
            db.setTransactionSuccessful()
            db.endTransaction()
            db.version = 20
        }
    }

    @Test
    fun rawKeySpecUsesSqlcipherRawKeySyntax() {
        assertEquals("x'" + "00".repeat(32) + "'", Sqlcipher.rawKeySpec(ByteArray(32)))
        assertEquals(67, keySpec.length)
    }

    @Test
    fun encryptThenDecryptPreservesEveryRowAndTheSchemaVersion() {
        createPlainDatabase(rows = 500)

        val shape = Sqlcipher.export(source = plain, sourceKey = null, dest = encrypted, destKey = keySpec)
        assertEquals(20, shape.userVersion)
        // notes + its index, plus the android_metadata table the framework adds.
        assertEquals(3L, shape.objectCount)
        Sqlcipher.verify(encrypted, keySpec, shape)

        // The file on disk must not be a readable SQLite database or contain row text.
        val header = encrypted.inputStream().use { it.readNBytesCompat(16) }
        assertFalse(String(header, Charsets.ISO_8859_1).startsWith("SQLite format 3"))
        assertFalse(encrypted.readBytes().toString(Charsets.ISO_8859_1).contains("secret finding number"))
        assertTrue(plain.readBytes().toString(Charsets.ISO_8859_1).contains("secret finding number"))

        val back = Sqlcipher.export(source = encrypted, sourceKey = keySpec, dest = roundTrip, destKey = null)
        assertEquals(shape, back)
        Sqlcipher.verify(roundTrip, null, shape)
        SQLiteDatabase.openDatabase(roundTrip.path, null, SQLiteDatabase.OPEN_READONLY).use { db ->
            assertEquals(20, db.version)
            db.rawQuery("SELECT COUNT(*), MIN(body), MAX(id) FROM notes", null).use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(500, c.getInt(0))
                assertEquals("secret finding number 0", c.getString(1))
                assertEquals(499, c.getInt(2))
            }
        }
    }

    @Test
    fun wrongKeyAndTruncatedCopiesAreRejected() {
        createPlainDatabase(rows = 50)
        val shape = Sqlcipher.export(source = plain, sourceKey = null, dest = encrypted, destKey = keySpec)

        val otherKey = Sqlcipher.rawKeySpec(ByteArray(32) { 9 })
        try {
            Sqlcipher.verify(encrypted, otherKey, shape)
            fail("a database must not verify with the wrong key")
        } catch (_: IOException) {
        }
        try {
            Sqlcipher.verify(encrypted, null, shape)
            fail("ciphertext must not open as plaintext")
        } catch (_: IOException) {
        }
        try {
            Sqlcipher.verify(encrypted, keySpec, shape.copy(objectCount = shape.objectCount + 1))
            fail("a copy that lost schema objects must be rejected")
        } catch (_: IOException) {
        }
        try {
            Sqlcipher.verify(File(dir, "does-not-exist.db"), keySpec, shape)
            fail("a missing file must not be created and accepted")
        } catch (_: IOException) {
        }
        assertFalse(File(dir, "does-not-exist.db").exists())

        // Failed attempts with the wrong key must leave the file in place and usable:
        // SQLCipher's default corruption handler would have deleted it.
        assertTrue(encrypted.isFile)
        Sqlcipher.verify(encrypted, keySpec, shape)
    }

    /** The real schema: Room creates it encrypted, and reads back what it wrote after a reopen. */
    @Test
    fun roomOpensAndReopensAnEncryptedDatabase() {
        Sqlcipher.load()
        val name = "encryption-room-test"
        context.deleteDatabase(name)
        fun open() = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .openHelperFactory(SupportOpenHelperFactory(keySpec.toByteArray(Charsets.US_ASCII), null, false))
            .build()
        try {
            val first = open()
            runBlocking { first.findingDao().updateClassification(1, null, null) }
            first.openHelper.writableDatabase.execSQL(
                "INSERT INTO known_devices (projectId, mac, label, lastIp, notes, addedAt) VALUES ('p1', 'AA:BB:CC:DD:EE:FF', 'printer', NULL, NULL, 5)"
            )
            first.close()

            val file = context.getDatabasePath(name)
            assertFalse(String(file.inputStream().use { it.readNBytesCompat(16) }, Charsets.ISO_8859_1).startsWith("SQLite format 3"))

            val second = open()
            runBlocking { assertEquals(1, second.knownDeviceDao().getForProject("p1").size) }
            second.close()
        } finally {
            context.deleteDatabase(name)
        }
    }

    private fun java.io.InputStream.readNBytesCompat(count: Int): ByteArray {
        val buffer = ByteArray(count)
        var read = 0
        while (read < count) {
            val n = read(buffer, read, count - read)
            if (n < 0) break
            read += n
        }
        return buffer.copyOf(read)
    }
}
