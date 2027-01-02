package com.datadrift.data.analysis

import kotlin.math.abs
import kotlin.math.sqrt

data class FeatureStatistics(
    val featureName: String,
    val type: String,  // "Numerical" | "Categorical"
    
    // Numerical stats
    val mean: Double? = null,
    val median: Double? = null,
    val stdDev: Double? = null,
    val min: Double? = null,
    val max: Double? = null,
    val q25: Double? = null,
    val q75: Double? = null,
    
    // Categorical stats
    val uniqueValues: Int = 0,
    val topCategory: String = "",
    val topCategoryFreq: Int = 0,
    
    // Quality metrics
    val totalRecords: Int = 0,
    val missingCount: Int = 0,
    val missingPercent: Double = 0.0,
    val outlierCount: Int = 0,
    val dataQualityScore: Double = 100.0  // 0-100
)

data class DataQualityIssue(
    val featureName: String,
    val issueType: String,  // "missing", "outlier", "range", "sparsity"
    val severity: String,   // "low", "medium", "high"
    val message: String
)

object StatisticsCalculator {

    fun calculateNumericalStats(values: List<Double>): FeatureStatistics? {
        if (values.isEmpty()) return null

        val sorted = values.sorted()
        val n = values.size

        val mean = values.average()
        val variance = values.map { (it - mean) * (it - mean) }.average()
        val stdDev = sqrt(variance)

        val median = if (n % 2 == 0) {
            (sorted[n / 2 - 1] + sorted[n / 2]) / 2
        } else {
            sorted[n / 2]
        }

        val q25 = sorted[(n / 4).coerceAtLeast(0)]
        val q75 = sorted[(3 * n / 4).coerceAtMost(n - 1)]
        val iqr = q75 - q25
        val lowerBound = q25 - 1.5 * iqr
        val upperBound = q75 + 1.5 * iqr
        val outlierCount = values.count { it < lowerBound || it > upperBound }

        return FeatureStatistics(
            featureName = "numeric_feature",
            type = "Numerical",
            mean = mean,
            median = median,
            stdDev = stdDev,
            min = sorted.first(),
            max = sorted.last(),
            q25 = q25,
            q75 = q75,
            totalRecords = n,
            missingCount = 0,
            missingPercent = 0.0,
            outlierCount = outlierCount,
            dataQualityScore = 100.0 - (outlierCount.toDouble() / n * 100).coerceIn(0.0, 50.0)
        )
    }

    fun calculateCategoricalStats(values: List<String>): FeatureStatistics? {
        if (values.isEmpty()) return null

        val grouped = values.groupBy { it }.mapValues { it.value.size }
        val topCategory = grouped.maxByOrNull { it.value }
        val uniqueCount = grouped.size
        val topFreq = topCategory?.value ?: 0

        // Sparsity check: if dominated by one category, it's low quality
        val domination = if (values.isNotEmpty()) topFreq.toDouble() / values.size else 0.0
        val qualityScore = if (domination > 0.95) 40.0 else 100.0

        return FeatureStatistics(
            featureName = "categorical_feature",
            type = "Categorical",
            uniqueValues = uniqueCount,
            topCategory = topCategory?.key ?: "N/A",
            topCategoryFreq = topFreq,
            totalRecords = values.size,
            dataQualityScore = qualityScore
        )
    }

    fun detectQualityIssues(stats: FeatureStatistics): List<DataQualityIssue> {
        val issues = mutableListOf<DataQualityIssue>()

        if (stats.missingPercent > 10.0) {
            issues.add(
                DataQualityIssue(
                    featureName = stats.featureName,
                    issueType = "missing",
                    severity = if (stats.missingPercent > 50.0) "high" else "medium",
                    message = "Missing values: ${String.format(java.util.Locale.US, "%.1f%%", stats.missingPercent)}"
                )
            )
        }

        if (stats.outlierCount > 0 && stats.totalRecords > 0) {
            val outlierPercent = (stats.outlierCount.toDouble() / stats.totalRecords) * 100
            if (outlierPercent > 5.0) {
                issues.add(
                    DataQualityIssue(
                        featureName = stats.featureName,
                        issueType = "outlier",
                        severity = "medium",
                        message = "Outliers detected: ${stats.outlierCount} (${String.format(java.util.Locale.US, "%.1f%%", outlierPercent)})"
                    )
                )
            }
        }

        // For categorical: sparsity warning
        if (stats.type == "Categorical") {
            val domination = stats.topCategoryFreq.toDouble() / stats.totalRecords
            if (domination > 0.95) {
                issues.add(
                    DataQualityIssue(
                        featureName = stats.featureName,
                        issueType = "sparsity",
                        severity = "medium",
                        message = "Heavily imbalanced: '${stats.topCategory}' dominates (${String.format(java.util.Locale.US, "%.1f%%", domination * 100)})"
                    )
                )
            }
        }

        if (stats.dataQualityScore < 70.0) {
            issues.add(
                DataQualityIssue(
                    featureName = stats.featureName,
                    issueType = "range",
                    severity = "low",
                    message = "Data quality score: ${String.format(java.util.Locale.US, "%.0f%%", stats.dataQualityScore)}"
                )
            )
        }

        return issues
    }
}
