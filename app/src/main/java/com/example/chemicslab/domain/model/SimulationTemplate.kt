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
    ),
    DENSITY(
        code = "density",
        templateId = "660e8400-e29b-41d4-a716-446655440009",
        label = "Густина та плавучість",
        defaultSubject = Subject.PHYSICS,
    ),
    STATES_OF_MATTER(
        code = "states_of_matter",
        templateId = "660e8400-e29b-41d4-a716-446655440010",
        label = "Агрегатні стани (H₂O)",
        defaultSubject = Subject.PHYSICS,
    ),
    BALLISTICS(
        code = "ballistics",
        templateId = "660e8400-e29b-41d4-a716-446655440011",
        label = "Балістика (опір повітря)",
        defaultSubject = Subject.PHYSICS,
    ),
    MISSILE_INTERCEPT(
        code = "missile_intercept",
        templateId = "660e8400-e29b-41d4-a716-446655440012",
        label = "Перехоплення ракети (PN)",
        defaultSubject = Subject.PHYSICS,
    ),
    INCLINED_PLANE(
        code = "inclined_plane",
        templateId = "660e8400-e29b-41d4-a716-446655440013",
        label = "Похила площина (сили)",
        defaultSubject = Subject.PHYSICS,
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
            id == 13 ||
                title.contains("inclined", ignoreCase = true) ||
                title.contains("ramp", ignoreCase = true) ||
                title.contains("free-body", ignoreCase = true) ||
                title.contains("friction", ignoreCase = true) ||
                title.contains("похил", ignoreCase = true) ||
                title.contains("тертя", ignoreCase = true) -> INCLINED_PLANE
            id == 12 ||
                title.contains("intercept", ignoreCase = true) ||
                title.contains("missile", ignoreCase = true) ||
                title.contains("перехоп", ignoreCase = true) ||
                title.contains("ракет", ignoreCase = true) -> MISSILE_INTERCEPT
            id == 11 ||
                title.contains("ballistic", ignoreCase = true) ||
                title.contains("artillery", ignoreCase = true) ||
                title.contains("rocket", ignoreCase = true) ||
                title.contains("trajectory", ignoreCase = true) ||
                title.contains("баліст", ignoreCase = true) ||
                title.contains("траєктор", ignoreCase = true) -> BALLISTICS
            id == 10 ||
                title.contains("states of matter", ignoreCase = true) ||
                title.contains("pressure chamber", ignoreCase = true) ||
                title.contains("steam", ignoreCase = true) ||
                title.contains("агрегат", ignoreCase = true) ||
                title.contains("тиск", ignoreCase = true) -> STATES_OF_MATTER
            id == 9 ||
                title.contains("density", ignoreCase = true) ||
                title.contains("buoyancy", ignoreCase = true) ||
                title.contains("густин", ignoreCase = true) ||
                title.contains("плавуч", ignoreCase = true) ||
                title.contains("архімед", ignoreCase = true) -> DENSITY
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
