package com.datadrift.data.history

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.datadrift.data.model.DriftResult
import com.datadrift.data.model.toSummary
import java.security.MessageDigest

/** Summary of one analysis. Raw CSV values are never stored. */
@Entity(tableName = "runs", indices = [Index("columnsKey")])
data class SavedRun(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAt: Long,
    val name: String = "",
    val referenceName: String,
    val currentName: String,
    val pinned: Boolean = false,
    /** Fingerprint of the column names. Runs that share it can be drawn as one trend. */
    val columnsKey: String,
    val totalFeatures: Int,
    val driftedFeatures: Int,
    val highDrift: Int
) {
    val title: String get() = name.ifBlank { "Run $id" }
}

@Entity(
    tableName = "run_columns",
    foreignKeys = [ForeignKey(SavedRun::class, ["id"], ["runId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("runId"), Index("feature")]
)
data class SavedColumn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val runId: Long = 0,
    val position: Int,
    val feature: String,
    val type: String,
    val severity: String,
    val score: Double,
    val reason: String
)

data class RunWithColumns(
    @Embedded val run: SavedRun,
    @Relation(parentColumn = "id", entityColumn = "runId") val columns: List<SavedColumn>
)

/** Score of one feature in one saved run. */
data class TrendPoint(
    val runId: Long,
    @ColumnInfo(name = "name") val runName: String,
    val createdAt: Long,
    val score: Double,
    val severity: String
) {
    val title: String get() = runName.ifBlank { "Run $runId" }
}

fun columnsKey(features: Collection<String>): String =
    MessageDigest.getInstance("SHA-256")
        // The length prefix keeps ["a,b"] and ["a", "b"] apart.
        .digest(features.sorted().joinToString("") { "${it.length}:$it" }.toByteArray())
        .joinToString("") { "%02x".format(it) }

fun List<DriftResult>.toSavedRun(referenceName: String, currentName: String, createdAt: Long): RunWithColumns {
    val summary = toSummary()
    return RunWithColumns(
        SavedRun(
            createdAt = createdAt, referenceName = referenceName, currentName = currentName,
            columnsKey = columnsKey(map { it.feature }), totalFeatures = summary.totalFeatures,
            driftedFeatures = summary.driftedFeatures, highDrift = summary.highDrift
        ),
        mapIndexed { i, r ->
            SavedColumn(position = i, feature = r.feature, type = r.type, severity = r.severity,
                score = r.driftScore, reason = r.reason)
        }
    )
}
