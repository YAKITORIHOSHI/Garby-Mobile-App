package com.thesis.garby.ui

/**
 * The words of the Help tab, in one place and without Android types so they are easy to edit and
 * test. [HelpScreen] draws one card per step, each line short (owner, 2026-11-20: the first guide
 * was "too compressed"). A tab of its own since 2026-12-24.
 */
object GarbyGuide {
    const val title = "How to use GARBY"
    const val intro = "Every day after 5 in the morning, press Start Garby to begin. Then use Home for everything."

    enum class Section(val title: String) {
        EveryDay("Every day"),
        WhenSomethingHappens("If something happens"),
        Help("Getting help")
    }

    /** What a step is about; the page picks its icon from this. */
    enum class Topic { Places, Send, ChangeBag, BringBack, RedStop, Waiting, Colours, Supervisor }

    /** A colour the app shows, for the colour key. */
    enum class Tone { Green, Blue, Yellow, Red, Grey }

    /** One line. [label] is a word shown above or beside it (a choice, a colour). */
    data class Point(val text: String, val label: String? = null, val tone: Tone? = null)

    /** [numbered]: do the lines in this order. [note]: a reminder shown under the lines. */
    data class Step(
        val section: Section,
        val topic: Topic,
        val title: String,
        val points: List<Point>,
        val numbered: Boolean = false,
        val note: String? = null
    )

    private fun lines(vararg text: String) = text.map { Point(it) }

    val steps: List<Step> = listOf(
        Step(
            Section.EveryDay, Topic.Places, "Know the two places",
            lines(
                "The Base is where GARBY waits between trips.",
                "The Collection area is where you change the bag.",
                "The map on Home shows GARBY driving between them."
            ),
            note = "Never push or carry GARBY. If somebody moved it, tell the supervisor."
        ),
        Step(
            Section.EveryDay, Topic.Send, "Send it to the Collection area",
            lines(
                "When the bin is full, GARBY sounds its alarm and leaves by itself.",
                "Home shows how full and how heavy the bin is, with both limits.",
                "To send it yourself, press Go to the Collection area on Home.",
                "Check that its way is clear and stay nearby while it drives."
            ),
            note = "If the button is grey, the reason stands under it."
        ),
        Step(
            Section.EveryDay, Topic.ChangeBag, "Change the bag",
            lines(
                "At the Collection area, press the red STOP and wait for STOPPED.",
                "On Home, press Turn GARBY off.",
                "Wait 20 seconds, then switch GARBY's power off.",
                "Change the bag and close the bin.",
                "Switch GARBY on and wait about a minute.",
                "On Home, press Release the STOP.",
                "Bring GARBY back with Return to Base."
            ),
            numbered = true,
            note = "GARBY weighs from zero each time it is switched on. Put the new bag in before you switch it on."
        ),
        Step(
            Section.EveryDay, Topic.BringBack, "Bring it back to the Base",
            lines(
                "Check that the bag is fitted and everyone is clear.",
                "On Home, press Return to Base.",
                "Wait until Home shows At the Base."
            ),
            numbered = true
        ),
        Step(
            Section.WhenSomethingHappens, Topic.RedStop, "Use the red STOP",
            listOf(
                Point("The red STOP is on every page. It stops GARBY at once."),
                Point("Wait for STOPPED, then choose on Home:"),
                Point("GARBY drives on from there.", label = "Continue the trip"),
                Point("GARBY drives back to where the trip began.", label = "Go back to the start"),
                Point("GARBY stays there. The supervisor helps to bring it back.", label = "End the trip here"),
                Point("At the Base, a full bin or a gas alarm still starts a trip, even with STOP on."),
                Point("Before you work on GARBY, turn it off on Home and switch off its power.")
            ),
            note = "If somebody moved GARBY by hand, do not continue and do not go back: ask the supervisor. The " +
                "app needs the internet, so keep the STOP on the robot within reach too."
        ),
        Step(
            Section.WhenSomethingHappens, Topic.Waiting, "When GARBY waits",
            lines(
                "GARBY waits when a person or a thing is in its way.",
                "Low things count too, like a foot or a chair leg.",
                "It goes on by itself when the way is clear.",
                "Move the thing away. Never push GARBY."
            )
        ),
        Step(
            Section.WhenSomethingHappens, Topic.Colours, "Read the colours",
            listOf(
                Point("Good", label = "Green", tone = Tone.Green),
                Point("On the way", label = "Blue", tone = Tone.Blue),
                Point("Wait, or read the words", label = "Yellow", tone = Tone.Yellow),
                Point("Stopped, or needs help", label = "Red", tone = Tone.Red),
                Point("No news from GARBY", label = "Grey", tone = Tone.Grey)
            )
        ),
        Step(
            Section.Help, Topic.Supervisor, "Call the supervisor when",
            lines(
                "Home says that GARBY's place is not known.",
                "Status shows a red part for more than a few minutes.",
                "Somebody moved GARBY by hand.",
                "GARBY does not report after you switched it on."
            ),
            note = "The Developer page is for the supervisor only."
        )
    )
}
