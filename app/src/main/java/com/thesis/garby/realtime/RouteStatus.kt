package com.thesis.garby.realtime

/** Pi-owned last known place and request eligibility; never live localization or GO evidence. */
data class RouteStatus(
    val place: RobotLocation = RobotLocation.Unknown,
    val placeSource: String = "",
    val placeAtMs: Long = 0L,
    val canGo: Boolean = false,
    val goBlocked: String = "",
    val canReturn: Boolean = false,
    val returnBlocked: String = "",
    val canSetPlace: Boolean = false,
    val setPlaceBlocked: String = ""
)

/** Only absence selects the older Pi rules. A present malformed object remains blocked. */
fun parseRouteStatus(value: Any?): RouteStatus? {
    if (value == null) return null
    val map = value as? Map<*, *> ?: return RouteStatus()
    fun text(key: String, limit: Int = 160) = (map[key] as? String)?.trim()?.take(limit).orEmpty()
    val at = map["placeAt"] as? Number
    return RouteStatus(
        place = RobotLocation.fromWire(text("place")) ?: RobotLocation.Unknown,
        placeSource = text("placeSource", 40),
        placeAtMs = at?.takeIf { it.toDouble().isFinite() && it.toDouble() >= 0 &&
            it.toDouble() == it.toLong().toDouble() }?.toLong() ?: 0L,
        canGo = map["canGo"] == true,
        goBlocked = text("goBlocked"),
        canReturn = map["canReturn"] == true,
        returnBlocked = text("returnBlocked"),
        canSetPlace = map["canSetPlace"] == true,
        setPlaceBlocked = text("setPlaceBlocked")
    )
}

/** Null means the new route gate passed, or an older Pi explicitly has no route object. */
fun routeRequestBlockReason(
    operator: OperatorStatus?, loaded: Boolean, nowMs: Long, returning: Boolean
): String? {
    if (!loaded) return "Waiting for GARBY's route report."
    val route = operator?.route ?: return null
    if (!operator.isFresh(nowMs)) return "Waiting for a fresh GARBY route report."
    return if (returning) {
        if (route.canReturn) null else route.returnBlocked.ifBlank { "GARBY is not ready to return to Base." }
    } else {
        if (route.canGo) null else route.goBlocked.ifBlank { "GARBY is not ready to go to the Collection area." }
    }
}
