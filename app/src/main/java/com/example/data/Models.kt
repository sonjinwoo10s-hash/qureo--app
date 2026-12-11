package com.example.data

enum class CourseTarget(val labelAr: String, val code: String) {
    ALL("الكل (شامل)", "ALL"),
    JAVASCRIPT("JavaScript", "JS"),
    PYTHON("Python", "PY"),
    FINANCIAL_LITERACY("Financial Literacy", "SPX"),
}

enum class LogLevel {
    INFO,
    SUCCESS,
    WARN,
    ERROR,
}

data class LogEntry(
    val id: Long,
    val timestamp: String,
    val message: String,
    val level: LogLevel = LogLevel.INFO,
)

data class AppConfig(
    val id: Int = 1,
    val themeColor: String = "#00E5FF",
    val bannerText: String = "",
    val maintenanceMode: Boolean = false,
    val proxyUrl: String = "",
)

data class AccessCodeRecord(
    val id: String,
    val code: String,
    val studentId: String,
    val studentPassword: String,
    val maxUses: Int,
    val usedCount: Int,
    val deviceId: String? = null,
    val createdAt: String? = null,
    val isActive: Boolean = true,
) {
    val remainingUses: Int
        get() = (maxUses - usedCount).coerceAtLeast(0)

    val isExhausted: Boolean
        get() = usedCount >= maxUses || !isActive
}

data class SolverProgress(
    val isRunning: Boolean = false,
    val currentCourse: String = "جاهز للبدء",
    val currentStep: String = "في انتظار بدء الحل...",
    val completedUnits: Int = 0,
    val totalUnits: Int = 0,
    val solvedItemsCount: Int = 0,
    val progressFraction: Float = 0f,
    val elapsedSeconds: Long = 0L,
    val detectedGrade: String? = null,
    val studentDisplayName: String? = null,
    val itemsPerMinute: Double = 0.0,
)
