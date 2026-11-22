package com.thesis.garby.ui

/**
 * The words of the "How to use GARBY" guide, in one place and without Android types so they are
 * easy to edit and test. [GarbyGuideSheet] draws them as a full page: one card per step, each line
 * short (owner, 2026-11-20: the dialog was "too compressed"). Its "i" is at the top of Controls
 * (owner, 2026-11-20; it was on Home's top bar).
 */
object GarbyGuide {
    const val title = "How to use GARBY"
    const val intro = "Eight short steps. Open this guide again any time with the i at the top of Controls."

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
                "Base is where GARBY waits between trips.",
                "The Collection area is where you empty the bin or change its bag.",
                "Home tracks GARBY along its route and remembers its last confirmed place after shutdown."
            ),
            note = "The trip marker uses the wheels' reported travel. If someone moves GARBY by hand, ask the supervisor " +
                "to correct its place."
        ),
        Step(
            Section.EveryDay, Topic.Send, "Send it to the Collection area",
            lines(
                "Check that GARBY is at the Base and its way is clear.",
                "On Home, press Go to the Collection area and confirm.",
                "Stay nearby and follow what Home says while it drives."
            ),
            numbered = true,
            note = "If the button is grey, read the reason under it."
        ),
        Step(
            Section.EveryDay, Topic.ChangeBag, "Change the bag",
            lines(
                "At the Collection area, press the red STOP and wait for Stop confirmed.",
                "Open Controls → Danger and press Shut down Raspberry Pi.",
                "Wait at least 20 seconds until it is off, then switch the robot off.",
                "Change the bag and close it securely.",
                "Switch the robot on and wait about a minute.",
                "Home shows At the Collection area again. Press Release stop.",
                "Bring GARBY back with Return to Base (next step)."
            ),
            numbered = true,
            note = "If Home shows a different place or Not known, ask the supervisor."
        ),
        Step(
            Section.EveryDay, Topic.BringBack, "Bring it back to Base",
            lines(
                "Check that the bag is fitted and everyone is clear.",
                "On Home, press Return to Base and confirm.",
                "Wait until Home shows At the Base before using it again."
            ),
            numbered = true
        ),
        Step(
            Section.WhenSomethingHappens, Topic.RedStop, "Use the red STOP",
            listOf(
                Point("The red STOP at the bottom of every screen stops GARBY and keeps it stopped."),
                Point("Wait for Stop confirmed, then choose one of these on Controls:"),
                Point("Finishes the interrupted trip.", label = "Continue"),
                Point("Takes GARBY back to where that trip began.", label = "Reverse to start"),
                Point("Ends the trip and leaves GARBY waiting.", label = "Release stop")
            ),
            note = "Continue and Reverse to start also release the stop. Use them only if GARBY has not " +
                "been moved by hand. Keep the robot's own stop within reach too: the phone needs a connection."
        ),
        Step(
            Section.WhenSomethingHappens, Topic.Waiting, "Let GARBY wait for a clear way",
            lines(
                "GARBY stops for people or things moving near it.",
                "In the long hallway it also stops for anything in its way.",
                "It carries on by itself when the way is clear.",
                "Keep people clear and stay nearby. Never push it through a blockage."
            )
        ),
        Step(
            Section.WhenSomethingHappens, Topic.Colours, "Read the colours and messages",
            listOf(
                Point("Ready or normal", label = "Green", tone = Tone.Green),
                Point("Working or on the way", label = "Blue", tone = Tone.Blue),
                Point("Wait, or check the message", label = "Yellow", tone = Tone.Yellow),
                Point("Stopped, or needs attention", label = "Red", tone = Tone.Red),
                Point("Information missing or old", label = "Grey", tone = Tone.Grey)
            ),
            note = "Always read the words too. Bin shows a weight and a distance reading: the distance is " +
                "not how full the bin is. Air shows what the air sensors report."
        ),
        Step(
            Section.Help, Topic.Supervisor, "Call the supervisor when",
            lines(
                "The place says Not known.",
                "A fault keeps coming back.",
                "GARBY was moved by hand.",
                "GARBY does not report again after switching it on."
            ),
            note = "Do not guess its place. Leave the sensor and Developer tools to the supervisor."
        )
    )
}
