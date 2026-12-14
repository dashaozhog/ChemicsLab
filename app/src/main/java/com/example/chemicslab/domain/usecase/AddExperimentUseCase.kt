package com.example.chemicslab.domain.usecase

import com.example.chemicslab.domain.model.Difficulty
import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.model.SimulationTemplate
import com.example.chemicslab.domain.model.Subject
import com.example.chemicslab.domain.repository.ExperimentRepository

class AddExperimentUseCase(
    private val repository: ExperimentRepository
) {
    suspend operator fun invoke(
        title: String,
        subject: Subject = Subject.CHEMISTRY,
        grade: Int = 9,
        durationMinutes: Int = 20,
        difficulty: Difficulty = Difficulty.EASY,
        description: String = "Опис експерименту",
        equipment: List<String> = emptyList(),
        safetyNote: String = "",
        simulationTemplate: SimulationTemplate = if (subject == Subject.PHYSICS) {
            SimulationTemplate.OHMS_LAW
        } else {
            SimulationTemplate.TITRATION
        }
    ) {
        val normalizedTitle = title.trim()
        require(normalizedTitle.length in 2..50) {
            "Назва має містити від 2 до 50 символів"
        }
        require(grade in 5..11) {
            "Клас має бути від 5 до 11"
        }
        require(durationMinutes in 5..120) {
            "Тривалість має бути від 5 до 120 хвилин"
        }
        val normalizedDescription = description.trim()
        require(normalizedDescription.length >= 5) {
            "Опис має містити щонайменше 5 символів"
        }
        val normalizedEquipment = equipment.map { it.trim() }.filter { it.isNotEmpty() }
        val normalizedSafety = safetyNote.trim()

        repository.addExperiment(
            Experiment(
                id = 0,
                title = normalizedTitle,
                subject = subject,
                grade = grade,
                durationMinutes = durationMinutes,
                difficulty = difficulty,
                description = normalizedDescription,
                equipment = normalizedEquipment,
                safetyNote = normalizedSafety,
                simulationTemplate = simulationTemplate
            )
        )
    }
}
