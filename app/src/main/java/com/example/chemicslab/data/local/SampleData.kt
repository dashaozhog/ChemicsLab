package com.example.chemicslab.data.local

import com.example.chemicslab.domain.model.Difficulty
import com.example.chemicslab.domain.model.Experiment
import com.example.chemicslab.domain.model.SimulationTemplate
import com.example.chemicslab.domain.model.Subject

/** Local in-memory source. Replaced by Room in lab No. 5. */
val sampleItems: List<Experiment> = listOf(
    Experiment(
        1, "Acid-base titration", Subject.CHEMISTRY, 10, 30, Difficulty.HARD,
        "Find the concentration of hydrochloric acid by adding sodium hydroxide drop by drop.",
        listOf("Burette", "Conical flask", "Pipette", "Phenolphthalein"),
        "Wear goggles and gloves. Rinse spills of acid or alkali with plenty of water."
    ),
    Experiment(
        2, "pH of household substances", Subject.CHEMISTRY, 8, 20, Difficulty.EASY,
        "Compare the pH of lemon juice, soap solution, milk and water using universal indicator.",
        listOf("Test tubes", "Universal indicator", "Dropper"),
        "Do not taste any of the substances."
    ),
    Experiment(
        3, "Reaction rate and temperature", Subject.CHEMISTRY, 9, 25, Difficulty.MEDIUM,
        "Measure how fast an effervescent tablet dissolves in cold, warm and hot water.",
        listOf("Beakers", "Thermometer", "Stopwatch", "Effervescent tablets"),
        "Hot water can scald. Use tongs for hot beakers.",
        simulationTemplate = SimulationTemplate.REACTION_RATE
    ),
    Experiment(
        4, "Neutralization with an indicator", Subject.CHEMISTRY, 9, 25, Difficulty.MEDIUM,
        "Neutralize an alkali with an acid and watch the indicator change color.",
        listOf("Conical flask", "Burette", "Methyl orange"),
        "Wear goggles. Add reagents slowly."
    ),
    Experiment(
        5, "Pendulum period", Subject.PHYSICS, 9, 20, Difficulty.EASY,
        "Measure how the thread length changes the period of oscillation and compare it with the formula for small angles.",
        listOf("Thread", "Weight", "Stopwatch", "Ruler"),
        "Keep the angle small and the area around the pendulum clear."
    ),
    Experiment(
        6, "Free fall acceleration", Subject.PHYSICS, 9, 25, Difficulty.MEDIUM,
        "Determine g by timing the fall of a steel ball from several heights.",
        listOf("Steel ball", "Electronic timer", "Measuring tape"),
        "Do not stand under the falling ball."
    ),
    Experiment(
        7, "Ohm's law for a circuit section", Subject.PHYSICS, 8, 30, Difficulty.MEDIUM,
        "Study the relation between voltage, current and resistance with a rheostat.",
        listOf("Power supply", "Ammeter", "Voltmeter", "Resistor", "Rheostat"),
        "Check the circuit with the teacher before switching on the power.",
        simulationTemplate = SimulationTemplate.OHMS_LAW
    ),
    Experiment(
        8, "Focal length of a lens", Subject.PHYSICS, 11, 35, Difficulty.HARD,
        "Find the focal length of a converging lens by measuring image and object distances.",
        listOf("Converging lens", "Light source", "Screen", "Optical bench"),
        "Do not look directly at the light source."
    )
)
