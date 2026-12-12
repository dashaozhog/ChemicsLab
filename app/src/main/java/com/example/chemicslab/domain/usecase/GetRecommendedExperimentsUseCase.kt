package com.example.chemicslab.domain.usecase

import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.model.Subject
import com.example.chemicslab.domain.repository.ExperimentRepository
import kotlinx.coroutines.flow.first

/**
 * Returns experiments recommended for a student of the given grade.
 *
 * Business rules:
 * 1. Input must be valid: grade in MIN_GRADE..MAX_GRADE, limit in 1..MAX_LIMIT (else IllegalArgumentException).
 * 2. Only experiments for the student's grade or lower are suitable (a 9th grader must not get a 11th-grade lab).
 * 3. If a subject is given, only experiments of that subject are returned.
 * 4. Simpler experiments come first: by difficulty (EASY -> HARD), then by duration (shorter first).
 * 5. At most `limit` experiments are returned.
 */
class GetRecommendedExperimentsUseCase(
    private val experimentRepository: ExperimentRepository
) {
    suspend operator fun invoke(
        studentGrade: Int,
        subject: Subject? = null,
        limit: Int = DEFAULT_LIMIT
    ): List<Experiment> {
        // Rule 1
        require(studentGrade in MIN_GRADE..MAX_GRADE) {
            "Grade must be from $MIN_GRADE to $MAX_GRADE"
        }
        require(limit in 1..MAX_LIMIT) { "Limit must be from 1 to $MAX_LIMIT" }

        return experimentRepository.observeExperiments().first()
            .filter { it.grade <= studentGrade }                      // Rule 2
            .filter { subject == null || it.subject == subject }      // Rule 3
            .sortedWith(                                              // Rule 4
                compareBy<Experiment> { it.difficulty }.thenBy { it.durationMinutes }
            )
            .take(limit)                                              // Rule 5
    }

    private companion object {
        const val MIN_GRADE = 5
        const val MAX_GRADE = 11
        const val DEFAULT_LIMIT = 5
        const val MAX_LIMIT = 50
    }
}
