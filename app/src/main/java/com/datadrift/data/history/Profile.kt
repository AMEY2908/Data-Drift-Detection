package com.datadrift.data.history

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.TypeConverter
import androidx.room.Update
import com.datadrift.data.engine.ColumnSetup
import com.datadrift.data.engine.ColumnType
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

/** Named thresholds and column choices for one kind of dataset. */
@Entity(tableName = "profiles", indices = [Index("name", unique = true)])
data class Profile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val low: Double,
    val medium: Double,
    val high: Double,
    val setup: ColumnSetup = ColumnSetup()
) {
    companion object { const val MAX_NAME = 40 }
}

class ColumnSetupConverter {
    @TypeConverter
    fun write(setup: ColumnSetup): String = JSONObject()
        .put("skipped", JSONArray(setup.skipped.sorted()))
        .put("types", JSONObject(setup.types.mapValues { it.value.name }))
        .toString()

    @TypeConverter
    fun read(text: String): ColumnSetup {
        val json = JSONObject(text)
        val skipped = json.getJSONArray("skipped")
        val types = json.getJSONObject("types")
        return ColumnSetup(
            List(skipped.length()) { skipped.getString(it) }.toSet(),
            types.keys().asSequence().associateWith { ColumnType.valueOf(types.getString(it)) }
        )
    }
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY name COLLATE NOCASE")
    fun all(): Flow<List<Profile>>

    @Query("SELECT * FROM profiles WHERE id = :id")
    suspend fun find(id: Long): Profile?

    @Insert
    suspend fun add(profile: Profile): Long

    @Update
    suspend fun update(profile: Profile)

    @Query("DELETE FROM profiles WHERE id = :id")
    suspend fun delete(id: Long)
}
