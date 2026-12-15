package com.example.chemicslab.data.mapper

import com.example.chemicslab.data.local.ExperimentEntity
import com.example.chemicslab.data.local.SyncStatus
import com.example.chemicslab.data.remote.dto.ExperimentDto
import com.example.chemicslab.domain.model.Difficulty
import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.model.SimulationTemplate
import com.example.chemicslab.domain.model.Subject
import java.util.UUID

fun ExperimentDto.toEntity(
    existing: ExperimentEntity? = null,
    updatedAt: Long = System.currentTimeMillis(),
): ExperimentEntity = ExperimentEntity(
    id = existing?.id ?: uuidToStableInt(id),
    remoteId = id,
    templateId = templateId ?: existing?.templateId,
    title = title?.takeIf { it.isNotBlank() } ?: "Без назви",
    subject = parseSubject(subject).name,
    grade = gradeMin?.takeIf { it in 5..11 }
        ?: gradeMax?.takeIf { it in 5..11 }
        ?: 8,
    durationMinutes = durationMinutes?.takeIf { it > 0 } ?: 20,
    difficulty = parseDifficulty(difficulty).name,
    description = description?.takeIf { it.isNotBlank() } ?: "",
    equipment = existing?.equipment ?: emptyList(),
    safetyNote = safetyNote?.takeIf { it.isNotBlank() } ?: "",
    isFavorite = existing?.isFavorite ?: false,
    updatedAt = updatedAt,
    syncStatus = SyncStatus.SYNCED,
    ownerUserId = existing?.ownerUserId,
)

fun ExperimentEntity.toDomain(): Experiment {
    val parsedSubject = parseSubject(subject)
    val resolvedTemplate = SimulationTemplate.fromTemplateIdOrCode(templateId)
        ?: SimulationTemplate.inferFromMetadata(id = id, title = title, subject = parsedSubject)
    return Experiment(
        id = id,
        title = title,
        subject = parsedSubject,
        grade = grade,
        durationMinutes = durationMinutes,
        difficulty = parseDifficulty(difficulty),
        description = description,
        equipment = equipment,
        safetyNote = safetyNote,
        isFavorite = isFavorite,
        simulationTemplate = resolvedTemplate,
    )
}

fun ExperimentEntity.toDto(): ExperimentDto = ExperimentDto(
    id = remoteId,
    templateId = templateId,
    title = title,
    subject = subject.lowercase(),
    gradeMin = grade,
    gradeMax = grade,
    difficulty = difficulty.lowercase(),
    durationMinutes = durationMinutes,
    description = description,
    safetyNote = safetyNote,
    isPublished = true,
)

fun Experiment.toEntity(
    status: SyncStatus,
    updatedAt: Long,
    remoteId: String = deterministicUuid(id),
    templateId: String? = null,
    ownerUserId: String? = null,
): ExperimentEntity = ExperimentEntity(
    id = id,
    remoteId = remoteId,
    templateId = templateId ?: simulationTemplate.templateId,
    title = title,
    subject = subject.name,
    grade = grade,
    durationMinutes = durationMinutes,
    difficulty = difficulty.name,
    description = description,
    equipment = equipment,
    safetyNote = safetyNote,
    isFavorite = isFavorite,
    updatedAt = updatedAt,
    syncStatus = status,
    ownerUserId = ownerUserId,
)

fun ExperimentDto.toDomain(): Experiment = toEntity().toDomain()

fun uuidToStableInt(uuid: String): Int =
    (uuid.hashCode() and 0x7fffffff).takeIf { it != 0 } ?: 1

private fun deterministicUuid(id: Int): String =
    UUID.nameUUIDFromBytes("chemicslab-experiment-$id".toByteArray()).toString()

private fun parseSubject(raw: String?): Subject {
    val normalized = raw?.trim() ?: return Subject.CHEMISTRY
    return Subject.entries.firstOrNull {
        it.name.equals(normalized, ignoreCase = true) ||
            it.label.equals(normalized, ignoreCase = true)
    } ?: Subject.CHEMISTRY
}

private fun parseDifficulty(raw: String?): Difficulty {
    val normalized = raw?.trim() ?: return Difficulty.MEDIUM
    return Difficulty.entries.firstOrNull {
        it.name.equals(normalized, ignoreCase = true) ||
            it.label.equals(normalized, ignoreCase = true)
    } ?: Difficulty.MEDIUM
}
