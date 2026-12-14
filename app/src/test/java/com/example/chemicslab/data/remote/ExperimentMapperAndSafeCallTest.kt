package com.example.chemicslab.data.remote

import com.example.chemicslab.data.local.SyncStatus
import com.example.chemicslab.data.mapper.toDomain
import com.example.chemicslab.data.mapper.toDto
import com.example.chemicslab.data.mapper.toEntity
import com.example.chemicslab.data.remote.dto.ExperimentDto
import com.example.chemicslab.domain.model.Difficulty
import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.model.SimulationTemplate
import com.example.chemicslab.domain.model.Subject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException

class ExperimentMapperAndSafeCallTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `decodes sample_response json and maps to domain models`() {
        val sampleFile = listOf(
            File("docs/sample_response.json"),
            File("../docs/sample_response.json"),
        ).firstOrNull { it.exists() }
            ?: error("docs/sample_response.json not found")

        val dtos = json.decodeFromString<List<ExperimentDto>>(sampleFile.readText())
        val domainItems = dtos.map { it.toDomain() }

        assertEquals(3, domainItems.size)
        val first = domainItems.first()
        assertTrue(first.id > 0)
        assertEquals("Acid-base titration", first.title)
        assertEquals(Subject.CHEMISTRY, first.subject)
        assertEquals(10, first.grade)
        assertEquals(30, first.durationMinutes)
        assertEquals(Difficulty.HARD, first.difficulty)
        assertEquals(emptyList<String>(), first.equipment)
        assertFalse(first.isFavorite)
    }

    @Test
    fun `toDomain applies safe defaults when optional fields are null or unknown`() {
        val raw = """
            [
              {
                "id": "550e8400-e29b-41d4-a716-446655440042",
                "title": "   ",
                "subject": "UNKNOWN_SUBJECT",
                "difficulty": null,
                "unknown_server_field": 123
              }
            ]
        """.trimIndent()

        val dto = json.decodeFromString<List<ExperimentDto>>(raw).single()
        val domain = dto.toDomain()

        assertTrue(domain.id > 0)
        assertEquals("Без назви", domain.title)
        assertEquals(Subject.CHEMISTRY, domain.subject)
        assertEquals(8, domain.grade)
        assertEquals(20, domain.durationMinutes)
        assertEquals(Difficulty.MEDIUM, domain.difficulty)
        assertEquals("", domain.description)
        assertEquals(emptyList<String>(), domain.equipment)
        assertEquals("", domain.safetyNote)
        assertFalse(domain.isFavorite)
    }

    @Test
    fun `safeCall maps SocketTimeoutException to Timeout before IOException`() = runTest {
        val result = safeCall<List<ExperimentDto>> {
            throw SocketTimeoutException("Timed out")
        }

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is DataError.Timeout)
    }

    @Test
    fun `safeCall maps IOException to NoConnection`() = runTest {
        val result = safeCall<List<ExperimentDto>> {
            throw IOException("Network unavailable")
        }

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is DataError.NoConnection)
    }

    @Test
    fun `simulationTemplate round-trips through entity and dto template_id`() {
        val experiment = Experiment(
            id = 42,
            title = "Електричне коло",
            subject = Subject.PHYSICS,
            grade = 8,
            durationMinutes = 25,
            difficulty = Difficulty.MEDIUM,
            description = "Перевірка закону Ома",
            equipment = listOf("Джерело струму", "Резистор"),
            safetyNote = "Не перевищуйте потужність 2 Вт",
            simulationTemplate = SimulationTemplate.OHMS_LAW,
        )

        val entity = experiment.toEntity(status = SyncStatus.PENDING, updatedAt = 1_000L)
        val dto = entity.toDto()
        val restored = dto.toDomain()

        assertEquals(SimulationTemplate.OHMS_LAW.templateId, entity.templateId)
        assertEquals(SimulationTemplate.OHMS_LAW.templateId, dto.templateId)
        assertEquals(SimulationTemplate.OHMS_LAW, restored.simulationTemplate)
    }

    @Test(expected = CancellationException::class)
    fun `safeCall rethrows CancellationException`() = runTest {
        safeCall<List<ExperimentDto>> {
            throw CancellationException("Cancelled")
        }
    }
}
