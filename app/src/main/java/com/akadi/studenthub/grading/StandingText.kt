package com.akadi.studenthub.grading

/**
 * English copy for the standing card, matching the shared vectors. Kept apart
 * from the engine so the UI can move it to string resources later.
 */
fun Standing.message(): String = when (this) {
    Standing.Ungraded -> "No grades entered yet"
    Standing.IncCurrent -> "Pending: complete requirements"
    Standing.IncLapsed -> "INC lapsed to 5.00. Enter your grade once it's released."
    is Standing.Passing ->
        if (nextMilestone == null || gapToMilestone == null) {
            "You are at ${current.toPlainString()}. Highest milestone reached."
        } else {
            "You are at ${current.toPlainString()}. You need ${gapToMilestone.toPlainString()} " +
                "to reach ${nextMilestone.toPlainString()}."
        }
    is Standing.Failing -> "${gapToPassing.toPlainString()} above the passing grade"
    is Standing.MidtermOnly -> buildString {
        append("Needed to pass: ${toPass.label()}.")
        if (nextMilestone != null && neededForNextMilestone != null) {
            append(" Next milestone: ${nextMilestone.toPlainString()} (needs ${neededForNextMilestone.toPlainString()}).")
        }
    }
}

fun NeededGradeResult.label(): String = when (status) {
    NeededStatus.ANY_PASSING_GRADE -> "any passing grade"
    NeededStatus.NOT_REACHABLE -> "not reachable"
    NeededStatus.REACHABLE -> neededGrade?.toPlainString() ?: "not reachable"
}
