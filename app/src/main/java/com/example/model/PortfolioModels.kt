// © 2026 Craig. All rights reserved.
package com.example.model

enum class CbcPathway(val code: String) {
    STEM("STEM"),
    SOCIAL_SCIENCES("SOCIAL_SCIENCES"),
    ARTS_SPORTS("ARTS_SPORTS"),
    JUNIOR_GENERAL("JUNIOR_GENERAL");

    companion object {
        fun fromCode(raw: String?): CbcPathway =
            entries.firstOrNull { it.code == raw } ?: STEM
    }
}

enum class SelfRating(val code: String) {
    NONE("NONE"),
    EE("EE"),
    ME("ME"),
    AE("AE"),
    BE("BE");

    companion object {
        fun fromCode(raw: String?): SelfRating =
            entries.firstOrNull { it.code == raw } ?: NONE
    }
}

enum class ItemKind(val code: String) {
    PHOTO("photo"),
    VIDEO("video"),
    DOCUMENT("document"),
    NOTE("note");

    companion object {
        fun fromCode(raw: String?): ItemKind =
            entries.firstOrNull { it.code == raw } ?: NOTE
    }
}

enum class SyncStatus(val code: String) {
    SYNCED("synced"),
    QUEUED("queued"),
    LOCAL_ONLY("local_only");

    companion object {
        fun fromCode(raw: String?): SyncStatus =
            entries.firstOrNull { it.code == raw } ?: LOCAL_ONLY
    }
}

enum class ConsentMethod(val code: String) {
    IN_APP_GUARDIAN("IN_APP_GUARDIAN"),
    SCHOOL_PAPER("SCHOOL_PAPER"),
    NONE("NONE");

    companion object {
        fun fromCode(raw: String?): ConsentMethod =
            entries.firstOrNull { it.code == raw } ?: NONE
    }
}

enum class AppLanguage(val code: String) {
    EN("en"),
    SW("sw");

    companion object {
        fun fromCode(raw: String?): AppLanguage =
            entries.firstOrNull { it.code == raw } ?: EN
    }
}

enum class ThemeMode(val code: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromCode(raw: String?): ThemeMode =
            entries.firstOrNull { it.code == raw } ?: SYSTEM
    }
}

data class CbcCompetency(
    val id: String,
    val nameEn: String,
    val nameSw: String
)

data class LearningArea(
    val id: String,
    val nameEn: String,
    val nameSw: String,
    val pathway: CbcPathway,
    val minGrade: Int,
    val maxGrade: Int,
    val coreForAllPathways: Boolean = false,
    val kicdReviewPending: Boolean = true
)

data class LearnerProfile(
    val id: String = "local_learner",
    val userId: String = "local_learner",
    val displayName: String = "",
    val grade: Int = 10,
    val pathway: String = CbcPathway.STEM.code,
    val schoolName: String = "",
    val schoolCode: String = "",
    val birthYear: Int = 2010,
    val minorAccount: Boolean = true,
    val consentGiven: Boolean = false,
    val guardianName: String = "",
    val consentMethod: String = ConsentMethod.NONE.code,
    val consentAtMillis: Long? = null,
    val consentWithdrawn: Boolean = false,
    val language: String = AppLanguage.EN.code,
    val storageUsedBytes: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class PortfolioProject(
    val id: String = "",
    val userId: String = "local_learner",
    val title: String = "",
    val description: String = "",
    val learningAreaId: String = "",
    val learningAreaName: String = "",
    val pathway: String = CbcPathway.STEM.code,
    val grade: Int = 10,
    val term: Int = 1,
    val schoolYear: Int = 2026,
    val competencyIds: List<String> = emptyList(),
    val reflection: String = "",
    val selfRating: String = SelfRating.NONE.code,
    val itemKinds: List<String> = emptyList(),
    val itemCount: Int = 0,
    val totalBytes: Long = 0L,
    val coverThumbBase64: String? = null,
    val trashed: Boolean = false,
    val trashedAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class PortfolioItem(
    val id: String = "",
    val userId: String = "local_learner",
    val projectId: String = "",
    val kind: String = ItemKind.NOTE.code,
    val title: String = "",
    val caption: String = "",
    val noteContent: String = "",
    val mimeType: String = "",
    val fileName: String = "",
    val localUri: String = "",
    val thumbBase64: String? = null,
    val sizeBytes: Long = 0L,
    val durationSeconds: Int = 0,
    val syncStatus: String = SyncStatus.LOCAL_ONLY.code,
    val exifStripped: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)
