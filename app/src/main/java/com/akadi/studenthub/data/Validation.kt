package com.akadi.studenthub.data

import com.akadi.studenthub.grading.TermKey

/** Field errors for the Add subject form; empty when the input can be saved. */
data class SubjectErrors(val name: String? = null, val code: String? = null, val units: String? = null) {
    val isEmpty get() = name == null && code == null && units == null
}

object Limits {
    const val NAME_MAX = 80
    const val CODE_MAX = 20
    const val UNITS_MIN = 1
    const val UNITS_MAX = 6
    const val YEAR_MIN = 2000
    const val YEAR_MAX = 2100
}

fun NewSubject.validate(): SubjectErrors = SubjectErrors(
    name = when {
        name.isBlank() -> "Enter the subject's name."
        name.trim().length > Limits.NAME_MAX -> "Keep the name under ${Limits.NAME_MAX} characters."
        else -> null
    },
    code = if (code.trim().length > Limits.CODE_MAX) "Keep the code under ${Limits.CODE_MAX} characters." else null,
    units = if (units !in Limits.UNITS_MIN..Limits.UNITS_MAX) {
        "Units must be from ${Limits.UNITS_MIN} to ${Limits.UNITS_MAX}."
    } else {
        null
    },
)

/** Why a new term can't be created, or null when it can. */
fun validateNewTerm(key: TermKey, existing: List<Term>): String? = when {
    key.startYear !in Limits.YEAR_MIN..Limits.YEAR_MAX -> "Pick a school year from ${Limits.YEAR_MIN} to ${Limits.YEAR_MAX}."
    existing.any { it.key == key } -> "You already have ${key.label()}."
    else -> null
}
