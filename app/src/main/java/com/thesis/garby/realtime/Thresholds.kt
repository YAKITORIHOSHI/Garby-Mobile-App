package com.thesis.garby.realtime

/** Thresholds displayed from the executor's bin level and load dispatch rules. */
object ExecutorThresholds {
    const val BIN_FULL_DISTANCE_CM = 40f  // owner, 2026-12-31 (90 since 2026-12-03)
    const val LOAD_TRIGGER_KG = 4.0f

    /** Heavier readings are treated as invalid by the executor. */
    const val LOAD_VALID_MAX_KG = 20.0f

    /** The bin's floor as the sensor in the lid sees it (owner, 2026-11-23): an empty bin reads 91 to 98 cm. */
    const val BIN_DEPTH_CM = 100f

    /** The load card turns amber from 75% of the trigger. */
    const val LOAD_CAUTION_KG = 3.0f

    /** The gas alarm (RasPi/bridge_core.py, in the sensor board's own units): one sensor this high... */
    const val GAS_HIGH = 700f

    /** ...or all three raised to these values at the same time. */
    val GAS_RAISED = mapOf(SensorKey.Mq4 to 400f, SensorKey.Mq137 to 400f, SensorKey.Mq135 to 500f)
}

/** Match the Pi's usable bin echoes in centimetres. */
internal fun isUsableBinDistance(distanceCm: Float): Boolean =
    distanceCm > 0f && distanceCm <= 600f

/** Ordered severities used by dashboard indicators. */
enum class Severity { Normal, Elevated, High, Danger }

enum class LoadLevel { Light, Filling, AtTrigger, OutOfRange }

/** Null for the -1 "unavailable" sentinel and other invalid readings. */
fun loadLevel(kg: Float): LoadLevel? = when {
    !kg.isFinite() || kg < 0f -> null
    kg > ExecutorThresholds.LOAD_VALID_MAX_KG -> LoadLevel.OutOfRange
    kg >= ExecutorThresholds.LOAD_TRIGGER_KG -> LoadLevel.AtTrigger
    kg >= ExecutorThresholds.LOAD_CAUTION_KG -> LoadLevel.Filling
    else -> LoadLevel.Light
}
