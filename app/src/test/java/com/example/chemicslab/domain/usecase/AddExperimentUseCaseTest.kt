package com.example.chemicslab.domain.usecase

import com.example.chemicslab.domain.model.Difficulty
import com.example.chemicslab.domain.model.Subject
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class AddExperimentUseCaseTest {

    private val repo = FakeExperimentRepository()
    private val useCase = AddExperimentUseCase(repo)

    @Test
    fun `trims title and description and saves experiment`() = runTest {
        useCase(
            title = "  Титрування кислоти  ",
            subject = Subject.CHEMISTRY,
            grade = 10,
            durationMinutes = 30,
            difficulty = Difficulty.MEDIUM,
            description = "  Визначення концентрації розчину.  ",
            equipment = listOf(" Бюретка ", " "),
            safetyNote = "  Одягніть окуляри  "
        )

        val saved = repo.saved.single()
        assertEquals("Титрування кислоти", saved.title)
        assertEquals("Визначення концентрації розчину.", saved.description)
        assertEquals(listOf("Бюретка"), saved.equipment)
        assertEquals("Одягніть окуляри", saved.safetyNote)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects too short title`() = runTest {
        useCase(
            title = "А",
            description = "Достатньо довгий опис"
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects out of range grade`() = runTest {
        useCase(
            title = "Коректна назва",
            grade = 12,
            description = "Достатньо довгий опис"
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects too short description`() = runTest {
        useCase(
            title = "Коректна назва",
            description = "Мало"
        )
    }
}
