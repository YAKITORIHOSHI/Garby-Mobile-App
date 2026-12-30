package com.thesis.garby.ui

import androidx.compose.ui.graphics.Color
import com.thesis.garby.realtime.GeneralStatus
import com.thesis.garby.realtime.HealthLevel
import com.thesis.garby.realtime.ReturnCheck
import com.thesis.garby.realtime.ReturnStage
import com.thesis.garby.realtime.Severity
import com.thesis.garby.realtime.worstLevel
import com.thesis.garby.ui.theme.GarbyColors

fun severityColor(severity: Severity): Color = when (severity) {
    Severity.Normal -> GarbyColors.Ok
    Severity.Elevated -> GarbyColors.Caution
    Severity.High -> GarbyColors.Warning
    Severity.Danger -> GarbyColors.Danger
}

fun healthColor(level: HealthLevel): Color = when (level) {
    HealthLevel.Ok -> GarbyColors.Ok
    HealthLevel.Caution -> GarbyColors.Caution
    HealthLevel.Fault -> GarbyColors.Danger
    HealthLevel.Unknown -> GarbyColors.Neutral
}

fun returnCheckLabel(check: ReturnCheck): String = when (check) {
    ReturnCheck.AtDestination -> "It is at the Collection area"
    ReturnCheck.RobotOnline -> "It is switched on and reporting"
    ReturnCheck.BleLink -> "Its parts are connected"
    ReturnCheck.Lidar -> "It can see around itself"
    ReturnCheck.Cloud -> "This phone can reach GARBY"
    ReturnCheck.Internet -> "This phone has internet"
    ReturnCheck.NoReturnInFlight -> "It is not already on its way back"
}

data class StageUi(val label: String, val color: Color)

fun returnStageUi(stage: ReturnStage): StageUi = when (stage) {
    ReturnStage.WaitingForAcceptance -> StageUi("Waiting for GARBY", GarbyColors.Caution)
    ReturnStage.NotAccepted -> StageUi("Not started", GarbyColors.Danger)
    ReturnStage.Returning -> StageUi("On the way back", GarbyColors.Info)
    ReturnStage.Overdue -> StageUi("Did not arrive", GarbyColors.Danger)
    ReturnStage.BackAtBase -> StageUi("Back at the Base", GarbyColors.Ok)
    ReturnStage.Failed -> StageUi("Not finished", GarbyColors.Danger)
    ReturnStage.Unknown -> StageUi("Not known", GarbyColors.Neutral)
}

fun partLevelLabel(level: HealthLevel): String = when (level) {
    HealthLevel.Ok -> "Works"
    HealthLevel.Caution -> "Check"
    HealthLevel.Fault -> "Not working"
    HealthLevel.Unknown -> "Not known"
}

/** The Status tab's first card. */
data class Verdict(val title: String, val advice: String, val level: HealthLevel)

private const val WAIT_FOR_IT = "Is GARBY switched on? It needs about a minute after that, and the internet."
private const val RESTART_IT = "Turn GARBY off on Home, switch its power off and on, and wait about a minute. " +
    "Still the same? Ask the supervisor."

/** The worst part decides, but GARBY works without its text messages. */
fun garbyVerdict(general: GeneralStatus): Verdict {
    if (!general.loaded) return Verdict("Checking…", WAIT_FOR_IT, HealthLevel.Unknown)
    if (!general.reported || !general.piFresh) return Verdict("GARBY is not reporting", WAIT_FOR_IT, HealthLevel.Unknown)
    val parts = general.parts ?: return Verdict("GARBY is reporting", "GARBY can work.", HealthLevel.Ok)
    val levels = with(parts) { listOf(lidar, sensors, mcuLink, motors, mpu, loadCell) }.map { it.level }
    val worst = worstLevel(levels)
    val count = (levels + parts.sim.level).count { it == worst }
    return when (worst) {
        HealthLevel.Ok -> if (parts.sim.level == HealthLevel.Ok) Verdict("Everything works", "GARBY can work.", worst)
            else Verdict("GARBY can work", "Only its text messages do not work now. Tell the supervisor if it stays that way.",
                HealthLevel.Caution)
        HealthLevel.Unknown -> Verdict("GARBY is still starting", WAIT_FOR_IT, worst)
        HealthLevel.Caution -> Verdict(if (count == 1) "One part needs a look" else "$count parts need a look", RESTART_IT, worst)
        HealthLevel.Fault -> Verdict(if (count == 1) "One part does not work" else "$count parts do not work", RESTART_IT, worst)
    }
}
