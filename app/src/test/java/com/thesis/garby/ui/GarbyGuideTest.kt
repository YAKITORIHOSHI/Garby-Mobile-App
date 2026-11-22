package com.thesis.garby.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The words of "How to use GARBY" (GarbyGuide.kt), opened from the i at the top of Controls. */
class GarbyGuideTest {
    private fun stepText(step: GarbyGuide.Step) =
        (listOf(step.title) + step.points.map { "${it.label.orEmpty()} ${it.text}" } + listOfNotNull(step.note))
            .joinToString(" ")

    @Test
    fun theInstructionsCoverBothPlacesAndTheBagChange() {
        val text = GarbyGuide.steps.joinToString(" ") { stepText(it) }
        assertTrue(GarbyGuide.steps.size >= 5)
        assertTrue(GarbyGuide.steps.all { step ->
            step.title.isNotBlank() && step.points.isNotEmpty() && step.points.all { it.text.isNotBlank() }
        })
        for (words in listOf("Base", "Collection area", "Shut down", "Release stop", "Return to Base", "STOP")) {
            assertTrue(words, text.contains(words))
        }
    }

    /** Owner, 2026-11-20: the guide was "too compressed". Short lines, one step per card. */
    @Test
    fun theInstructionsAreShortLinesInEverySection() {
        val long = GarbyGuide.steps.flatMap { it.points }.filter { it.text.length > 90 }
        assertTrue("lines over 90 characters: $long", long.isEmpty())
        assertEquals(GarbyGuide.Topic.entries.toSet(), GarbyGuide.steps.map { it.topic }.toSet())
        assertEquals(GarbyGuide.Section.entries.toSet(), GarbyGuide.steps.map { it.section }.toSet())
        // Sections stay together, in their order, so each heading appears once on the page.
        val order = GarbyGuide.steps.map { it.section.ordinal }
        assertEquals(order.sorted(), order)
        val colours = GarbyGuide.steps.single { it.topic == GarbyGuide.Topic.Colours }
        assertEquals(GarbyGuide.Tone.entries.toSet(), colours.points.mapNotNull { it.tone }.toSet())
    }

    @Test
    fun theBagChangeIsNumberedInTheSafeOrder() {
        val bag = GarbyGuide.steps.single { it.topic == GarbyGuide.Topic.ChangeBag }
        assertTrue(bag.numbered)
        val lines = bag.points.map { it.text }
        fun at(words: String) = lines.indexOfFirst { it.contains(words) }.also { assertTrue(words, it >= 0) }
        assertTrue(at("red STOP") < at("Shut down Raspberry Pi"))
        assertTrue(at("Shut down Raspberry Pi") < at("Change the bag"))
        assertTrue(at("Change the bag") < at("Switch the robot on"))
        assertTrue(at("Switch the robot on") < at("Release stop"))
    }
}
