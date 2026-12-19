// © 2026 Craig. All rights reserved.
package com.example.model

object CbcCatalog {
    const val QUOTA_BYTES: Long = 1_073_741_824L // 1 GB learner quota
    const val MAX_VIDEO_BYTES: Long = 104_857_600L // 100 MB
    const val MAX_VIDEO_SECONDS: Int = 120 // 2 minutes
    const val MAX_DOC_BYTES: Long = 20_971_520L // 20 MB
    const val MAX_PHOTO_INPUT_BYTES: Long = 10_485_760L // 10 MB before resizing
    const val CURRENT_SCHOOL_YEAR: Int = 2026
    const val DEFAULT_TERM: Int = 2

    val competencies: List<CbcCompetency> = listOf(
        CbcCompetency(
            id = "communication_collaboration",
            nameEn = "Communication and collaboration",
            nameSw = "Mawasiliano na ushirikiano"
        ),
        CbcCompetency(
            id = "critical_thinking",
            nameEn = "Critical thinking and problem solving",
            nameSw = "Fikra pevu na utatuzi wa matatizo"
        ),
        CbcCompetency(
            id = "imagination_creativity",
            nameEn = "Imagination and creativity",
            nameSw = "Ubunifu na uvumbuzi"
        ),
        CbcCompetency(
            id = "citizenship",
            nameEn = "Citizenship",
            nameSw = "Uraia"
        ),
        CbcCompetency(
            id = "digital_literacy",
            nameEn = "Digital literacy",
            nameSw = "Ujuzi wa kidijitali"
        ),
        CbcCompetency(
            id = "learning_to_learn",
            nameEn = "Learning to learn",
            nameSw = "Kujifunza kujifunza"
        ),
        CbcCompetency(
            id = "self_efficacy",
            nameEn = "Self-efficacy",
            nameSw = "Kujiamini na uwezo binafsi"
        )
    )

    val learningAreas: List<LearningArea> = listOf(
        // Core across all Senior School pathways (Grades 10-12)
        LearningArea(
            id = "core_csl",
            nameEn = "Community Service Learning",
            nameSw = "Huduma kwa Jamii (CSL)",
            pathway = CbcPathway.STEM,
            minGrade = 10,
            maxGrade = 12,
            coreForAllPathways = true
        ),
        LearningArea(
            id = "core_english",
            nameEn = "English",
            nameSw = "Kiingereza",
            pathway = CbcPathway.SOCIAL_SCIENCES,
            minGrade = 10,
            maxGrade = 12,
            coreForAllPathways = true
        ),
        LearningArea(
            id = "core_kiswahili",
            nameEn = "Kiswahili",
            nameSw = "Kiswahili",
            pathway = CbcPathway.SOCIAL_SCIENCES,
            minGrade = 10,
            maxGrade = 12,
            coreForAllPathways = true
        ),

        // Senior School: STEM Pathway (Grades 10-12)
        LearningArea("stem_math", "Mathematics", "Hisabati", CbcPathway.STEM, 10, 12),
        LearningArea("stem_biology", "Biology", "Biolojia", CbcPathway.STEM, 10, 12),
        LearningArea("stem_chemistry", "Chemistry", "Kemia", CbcPathway.STEM, 10, 12),
        LearningArea("stem_physics", "Physics", "Fizikia", CbcPathway.STEM, 10, 12),
        LearningArea("stem_computer", "Computer Studies", "Masomo ya Kompyuta", CbcPathway.STEM, 10, 12),
        LearningArea("stem_agriculture", "Agriculture", "Kilimo", CbcPathway.STEM, 10, 12),
        LearningArea("stem_home_science", "Home Science", "Sayansi Kimu", CbcPathway.STEM, 10, 12),
        LearningArea("stem_engineering", "Wood / Metal / Electricity Tech", "Ufundi na Teknolojia", CbcPathway.STEM, 10, 12),

        // Senior School: Social Sciences Pathway (Grades 10-12)
        LearningArea("soc_history", "History and Citizenship", "Historia na Uraia", CbcPathway.SOCIAL_SCIENCES, 10, 12),
        LearningArea("soc_geography", "Geography", "Jiografia", CbcPathway.SOCIAL_SCIENCES, 10, 12),
        LearningArea("soc_business", "Business Studies", "Masomo ya Biashara", CbcPathway.SOCIAL_SCIENCES, 10, 12),
        LearningArea("soc_cre_ire", "Religious Education (CRE/IRE/HRE)", "Elimu ya Dini", CbcPathway.SOCIAL_SCIENCES, 10, 12),
        LearningArea("soc_literature", "Literature in English / Fasihi", "Fasihi", CbcPathway.SOCIAL_SCIENCES, 10, 12),

        // Senior School: Arts and Sports Science Pathway (Grades 10-12)
        LearningArea("arts_fine", "Fine Arts", "Sanaa Nzuri", CbcPathway.ARTS_SPORTS, 10, 12),
        LearningArea("arts_music", "Music and Dance", "Muziki na Ngoma", CbcPathway.ARTS_SPORTS, 10, 12),
        LearningArea("arts_theatre", "Theatre and Film", "Tamthilia na Filamu", CbcPathway.ARTS_SPORTS, 10, 12),
        LearningArea("arts_sports", "Sports and Recreation", "Michezo na Burudani", CbcPathway.ARTS_SPORTS, 10, 12),
        LearningArea("arts_pe", "Physical Education", "Elimu ya Viungo", CbcPathway.ARTS_SPORTS, 10, 12),

        // Junior School (Grades 7-9) & Upper Primary (Grades 4-6) starter subjects
        LearningArea("jnr_integrated_science", "Integrated Science", "Sayansi Jumuishi", CbcPathway.JUNIOR_GENERAL, 4, 9),
        LearningArea("jnr_math", "Mathematics", "Hisabati", CbcPathway.JUNIOR_GENERAL, 4, 9),
        LearningArea("jnr_english", "English", "Kiingereza", CbcPathway.JUNIOR_GENERAL, 4, 9),
        LearningArea("jnr_kiswahili", "Kiswahili", "Kiswahili", CbcPathway.JUNIOR_GENERAL, 4, 9),
        LearningArea("jnr_creative_arts", "Creative Arts and Sports", "Sanaa Bunifu na Michezo", CbcPathway.JUNIOR_GENERAL, 4, 9),
        LearningArea("jnr_social_studies", "Social Studies", "Masomo ya Kijamii", CbcPathway.JUNIOR_GENERAL, 4, 9),
        LearningArea("jnr_agriculture", "Agriculture and Nutrition", "Kilimo na Lishe", CbcPathway.JUNIOR_GENERAL, 4, 9),
        LearningArea("jnr_pretech", "Pre-Technical Studies", "Masomo ya Ufundi Awali", CbcPathway.JUNIOR_GENERAL, 7, 9)
    )

    fun areasFor(grade: Int, pathway: CbcPathway): List<LearningArea> {
        return learningAreas.filter { area ->
            grade in area.minGrade..area.maxGrade &&
                (grade < 10 || area.coreForAllPathways || area.pathway == pathway)
        }.ifEmpty { learningAreas.filter { grade in it.minGrade..it.maxGrade } }
    }

    fun allAreasForGrade(grade: Int): List<LearningArea> {
        return learningAreas.filter { grade in it.minGrade..it.maxGrade }
    }

    fun competencyById(id: String): CbcCompetency? =
        competencies.firstOrNull { it.id == id }
}
