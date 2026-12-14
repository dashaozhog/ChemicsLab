package com.example.chemicslab.domain.model

// Pure Kotlin: no android.* and no Compose imports.
enum class SimulationTemplate(
    val code: String,
    val templateId: String,
    val label: String,
    val defaultSubject: Subject,
) {
    TITRATION(
        code = "titration",
        templateId = "660e8400-e29b-41d4-a716-446655440001",
        label = "Титрування",
        defaultSubject = Subject.CHEMISTRY,
    ),
    OHMS_LAW(
        code = "ohms_law",
        templateId = "660e8400-e29b-41d4-a716-446655440007",
        label = "Закон Ома",
        defaultSubject = Subject.PHYSICS,
    ),
    REACTION_RATE(
        code = "reaction_rate",
        templateId = "660e8400-e29b-41d4-a716-446655440003",
        label = "Швидкість реакції",
        defaultSubject = Subject.CHEMISTRY,
    );

    companion object {
        fun fromTemplateIdOrCode(raw: String?): SimulationTemplate? {
            val normalized = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            return entries.firstOrNull {
                it.templateId.equals(normalized, ignoreCase = true) ||
                    it.code.equals(normalized, ignoreCase = true) ||
                    it.name.equals(normalized, ignoreCase = true)
            }
        }

        fun inferFromMetadata(
            id: Int,
            title: String,
            subject: Subject,
        ): SimulationTemplate = when {
            id == 7 ||
                title.contains("ohm", ignoreCase = true) ||
                title.contains("ом", ignoreCase = true) ||
                title.contains("circuit", ignoreCase = true) ||
                title.contains("коло", ignoreCase = true) -> OHMS_LAW
            id == 3 ||
                title.contains("reaction", ignoreCase = true) ||
                title.contains("temperature", ignoreCase = true) ||
                title.contains("швидк", ignoreCase = true) ||
                title.contains("температур", ignoreCase = true) -> REACTION_RATE
            subject == Subject.PHYSICS -> OHMS_LAW
            else -> TITRATION
        }
    }
}
