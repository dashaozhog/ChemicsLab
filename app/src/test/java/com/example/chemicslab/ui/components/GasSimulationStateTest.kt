package com.example.chemicslab.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.random.Random

class GasSimulationStateTest {

    @Test
    fun `boundary collision reflects velocity and clamps particle inside bounds`() {
        val state = GasSimulationState(particleCount = 1, density = 1f, random = Random(42))
        state.updateBounds(width = 200f, height = 200f)
        val p = state.particles[0]
        p.x = 198f
        p.y = 100f
        p.vx = 100f
        p.vy = 0f

        state.step(deltaTimeSeconds = 0.05f)

        assertTrue("Particle should bounce back left", p.vx < 0f)
        assertTrue("Particle x should be clamped inside right edge", p.x <= 200f - p.baseRadiusPx)
    }

    @Test
    fun `thermal burst repels nearby particle and decays energyBoost over 300ms`() {
        val state = GasSimulationState(particleCount = 1, density = 1f, random = Random(7))
        state.updateBounds(width = 400f, height = 400f)
        val p = state.particles[0]
        p.x = 150f
        p.y = 100f
        p.vx = 0f
        p.vy = 0f

        // Tap 50dp to the left -> particle should be pushed right (+x)
        state.applyThermalBurst(tapX = 100f, tapY = 100f)

        assertTrue("Expected positive outward vx impulse", p.vx > 100f)
        assertEquals(1f, p.energyBoost, 0.001f)

        // Advance 350ms (7 steps of 0.05s) -> energyBoost should fully decay to 0
        repeat(7) { state.step(0.05f) }
        assertEquals(0f, p.energyBoost, 0.001f)
    }

    @Test
    fun `velocity damping slows high-speed particle back toward baseline drift`() {
        val state = GasSimulationState(particleCount = 1, density = 1f, random = Random(11))
        state.updateBounds(width = 1000f, height = 1000f)
        val p = state.particles[0]
        p.x = 500f
        p.y = 500f
        p.vx = 300f
        p.vy = 0f

        val initialSpeed = hypot(p.vx, p.vy)
        repeat(20) { state.step(1f / 60f) }
        val dampedSpeed = hypot(p.vx, p.vy)

        assertTrue("Expected damping to reduce speed", dampedSpeed < initialSpeed)
    }

    @Test
    fun `tilt sensor input accelerates particles in screen direction`() {
        val state = GasSimulationState(particleCount = 1, density = 1f, random = Random(3))
        state.updateBounds(width = 500f, height = 500f)
        val p = state.particles[0]
        p.x = 250f
        p.y = 250f
        p.vx = 0f
        p.vy = 0f

        // Negative sensorX = tilted right -> positive +X acceleration
        state.updateTilt(sensorX = -5f, sensorY = 3f)
        state.step(0.05f)

        assertTrue("Expected +X acceleration from right tilt", p.vx > 0f)
        assertTrue("Expected +Y acceleration from downward tilt", p.vy > 0f)
    }
}
