package com.thesis.garby.ui

import com.thesis.garby.realtime.OperatorAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The words of the Help tab (GarbyGuide.kt). */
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
        for (words in listOf("Base", "Collection area", "Turn GARBY off", "Release the STOP", "Return to Base", "STOPPED",
            "still starts a trip, even with STOP on")) {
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
        assertTrue(at("red STOP") < at("Turn GARBY off"))
        assertTrue(at("Turn GARBY off") < at("Change the bag"))
        assertTrue(at("Change the bag") < at("Switch GARBY on"))
        assertTrue(at("Switch GARBY on") < at("Release the STOP"))
    }

    /** The guide names the buttons as Home shows them. */
    @Test
    fun theGuideUsesTheWordsOnTheButtons() {
        val text = GarbyGuide.steps.joinToString(" ") { stepText(it) }
        for (request in listOf(OperatorAction.Continue, OperatorAction.Reverse, OperatorAction.PiShutdown)) {
            assertTrue(request.name, text.contains(homeRequest(request).button))
        }
        assertTrue(text.contains(homeRequest(OperatorAction.Release).button))
        assertTrue(text.contains(homeRequest(OperatorAction.Release, endsTrip = true).button))
    }
}
