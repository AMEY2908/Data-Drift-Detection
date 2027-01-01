package com.datadrift.data.history

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.datadrift.data.engine.ColumnSetup
import com.datadrift.data.engine.ColumnType
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ProfileTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test fun setupSurvivesStorage() {
        val setup = ColumnSetup(setOf("a,b", "“id”"), mapOf("zip" to ColumnType.CATEGORY, "x\ny" to ColumnType.NUMBER))
        val converter = ColumnSetupConverter()
        assertEquals(setup, converter.read(converter.write(setup)))
        assertEquals(ColumnSetup(), converter.read(converter.write(ColumnSetup())))
    }

    /** Builds a version 1 database from its exported schema, as an existing user has it. */
    @Test fun upgradeKeepsSavedRuns() = runBlocking {
        val file = context.getDatabasePath("upgrade.db").apply { parentFile!!.mkdirs() }
        val schema = JSONObject(File("schemas/com.datadrift.data.history.HistoryDatabase/1.json").readText()).getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                fun sql(text: String) = db.execSQL(text.replace("\${TABLE_NAME}", entity.getString("tableName")))
                sql(entity.getString("createSql"))
                val indices = entity.getJSONArray("indices")
                for (k in 0 until indices.length()) sql(indices.getJSONObject(k).getString("createSql"))
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL("INSERT INTO runs VALUES (7, 5, 'January', 'a.csv', 'b.csv', 1, 'key', 3, 2, 1)")
            db.execSQL("INSERT INTO run_columns VALUES (1, 7, 0, 'price', 'Numerical', 'High', 9.5, 'why')")
            db.version = 1
        }
        val database = Room.databaseBuilder(context, HistoryDatabase::class.java, "upgrade.db").build()
        try {
            val saved = database.dao().find(7)!!
            assertEquals("January", saved.run.title)
            assertTrue(saved.run.pinned)
            assertEquals(9.5, saved.columns.single().score, 0.0)
            val profile = Profile(name = "Bank", low = .1, medium = .2, high = .5, setup = ColumnSetup(setOf("id")))
            val id = database.profiles().add(profile)
            assertEquals(profile.copy(id = id), database.profiles().all().first().single())
        } finally {
            database.close()
        }
    }
}
