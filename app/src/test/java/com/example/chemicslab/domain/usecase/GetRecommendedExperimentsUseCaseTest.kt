package com.example.chemicslab.domain.usecase

import com.example.chemicslab.domain.model.Difficulty
import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.model.Subject
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test


class GetRecommendedExperimentsUseCaseTest {

    private val repository = FakeExperimentRepository()
    private val useCase = GetRecommendedExperimentsUseCase(repository)

    private fun experiment(
        id: Int,
        grade: Int = 9,
        subject: Subject = Subject.CHEMISTRY,
        difficulty: Difficulty = Difficulty.EASY,
        duration: Int = 20
    ) = Experiment(
        id = id,
        title = "Experiment $id",
        subject = subject,
        grade = grade,
        durationMinutes = duration,
        difficulty = difficulty,
        description = "Description $id",
        equipment = listOf("Beaker"),
        safetyNote = "Wear goggles"
    )

    @Test
    fun `excludes experiments for older grades and sorts by difficulty then duration`(): Unit = runTest {
        repository.experiments = listOf(
            experiment(1, grade = 9, difficulty = Difficulty.MEDIUM, duration = 25),
            experiment(2, grade = 8, difficulty = Difficulty.EASY, duration = 30),
            experiment(3, grade = 8, difficulty = Difficulty.EASY, duration = 20),
            experiment(4, grade = 11, difficulty = Difficulty.HARD, duration = 35)
        )

        val result = useCase(studentGrade = 9)

        assertEquals(listOf(3, 2, 1), result.map { it.id })
    }

    @Test
    fun `returns only the requested subject`() = runTest {
        repository.experiments = listOf(
            experiment(1, subject = Subject.CHEMISTRY),
            experiment(2, subject = Subject.PHYSICS),
            experiment(3, subject = Subject.PHYSICS)
        )

        val result = useCase(studentGrade = 9, subject = Subject.PHYSICS)

        assertEquals(listOf(2, 3), result.map { it.id })
    }

    @Test
    fun `applies the limit after sorting`() = runTest {
        repository.experiments = listOf(
            experiment(1, duration = 30),
            experiment(2, duration = 10),
            experiment(3, duration = 20)
        )

        val result = useCase(studentGrade = 9, limit = 2)

        assertEquals(listOf(2, 3), result.map { it.id })
    }

    @Test
    fun `returns empty list when there are no experiments`() = runTest {
        assertEquals(emptyList<Experiment>(), useCase(studentGrade = 9))
    }

    @Test
    fun `returns empty list when every experiment is above the student grade`() = runTest {
        repository.experiments = listOf(experiment(1, grade = 11), experiment(2, grade = 10))

        assertEquals(emptyList<Experiment>(), useCase(studentGrade = 8))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects grade below the allowed range`() = runTest {
        useCase(studentGrade = 4)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects zero limit`() = runTest {
        useCase(studentGrade = 9, limit = 0)
    }
}
