package com.akadi.studenthub.data

import com.akadi.studenthub.grading.PeriodGrade
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** One quiz, lab or exam entered as score / max, e.g. 50 / 61. Scores above max count as bonus. */
data class Assessment(val score: Double, val max: Double) {
    val percent: Double get() = score / max * 100
}

data class ScoreCategory(val name: String, val weight: Double, val items: List<Assessment> = emptyList()) {
    /** Mean of the items' percentages; null with no items. */
    val average: Double? get() = if (items.isEmpty()) null else items.map { it.percent }.average()
}

data class ScoreTerm(val categories: List<ScoreCategory>) {
    /** Weighted mean of category averages; categories without scores are left out of both sums. */
    val percent: Double?
        get() {
            val used = categories.filter { it.average != null && it.weight > 0 }
            val total = used.sumOf { it.weight }
            return if (total <= 0) null else used.sumOf { it.average!! * it.weight } / total
        }
}

data class GradeStep(val minPercent: Double, val grade: BigDecimal)

/** Percent to grade: the first step whose minimum the percent reaches, else [below]. */
data class GradeScale(val steps: List<GradeStep>, val below: BigDecimal) {
    fun grade(percent: Double): BigDecimal {
        val p = roundPercent(percent)
        return steps.sortedByDescending { it.minPercent }.firstOrNull { p >= BigDecimal.valueOf(it.minPercent) }?.grade ?: below
    }

    companion object {
        val DEFAULT = GradeScale(
            listOf(96 to "1.00", 91 to "1.25", 86 to "1.50", 81 to "1.75", 76 to "2.00", 71 to "2.25", 66 to "2.50", 61 to "2.75", 60 to "3.00")
                .map { (min, g) -> GradeStep(min.toDouble(), BigDecimal(g)) },
            BigDecimal("5.00"),
        )
    }
}

enum class ScorePeriod { Midterm, Finals }

data class ScoreSheet(
    val midterm: ScoreTerm = DEFAULT_TERM,
    val finals: ScoreTerm = DEFAULT_TERM,
    val midtermWeight: Double = 47.5,
    val finalsWeight: Double = 52.5,
    val scale: GradeScale = GradeScale.DEFAULT,
) {
    fun term(period: ScorePeriod) = if (period == ScorePeriod.Midterm) midterm else finals

    fun withTerm(period: ScorePeriod, term: ScoreTerm) =
        if (period == ScorePeriod.Midterm) copy(midterm = term) else copy(finals = term)

    /** Needs both terms; the two term weights are normalised so they need not sum to 100. */
    val overallPercent: Double?
        get() {
            val m = midterm.percent ?: return null
            val f = finals.percent ?: return null
            val total = midtermWeight + finalsWeight
            return if (total <= 0) null else (m * midtermWeight + f * finalsWeight) / total
        }

    fun grade(percent: Double?): BigDecimal? = percent?.let(scale::grade)

    fun toJson(): String = buildJsonObject {
        put("v", 1)
        put("midterm_weight", midtermWeight)
        put("finals_weight", finalsWeight)
        put("midterm", termJson(midterm))
        put("finals", termJson(finals))
        put("scale", buildJsonArray { scale.steps.forEach { add(buildJsonArray { add(JsonPrimitive(it.minPercent)); add(JsonPrimitive(it.grade.toPlainString())) }) } })
        put("below", scale.below.toPlainString())
    }.toString()

    companion object {
        val DEFAULT_TERM = ScoreTerm(
            listOf(
                ScoreCategory("Quizzes", 15.0),
                ScoreCategory("Lab Exercises", 10.0),
                ScoreCategory("Lab Practical", 7.5),
                ScoreCategory("Term Exams", 15.0),
            ),
        )

        fun fromJson(text: String): ScoreSheet {
            val o = Json.parseToJsonElement(text).jsonObject
            return ScoreSheet(
                midterm = parseTerm(o.getValue("midterm").jsonArray),
                finals = parseTerm(o.getValue("finals").jsonArray),
                midtermWeight = o.getValue("midterm_weight").jsonPrimitive.double,
                finalsWeight = o.getValue("finals_weight").jsonPrimitive.double,
                scale = GradeScale(
                    o.getValue("scale").jsonArray.map {
                        val pair = it.jsonArray
                        GradeStep(pair[0].jsonPrimitive.double, BigDecimal(pair[1].jsonPrimitive.content))
                    },
                    BigDecimal(o.getValue("below").jsonPrimitive.content),
                ),
            )
        }

        private fun termJson(term: ScoreTerm) = buildJsonArray {
            term.categories.forEach { c ->
                add(
                    buildJsonObject {
                        put("name", c.name)
                        put("weight", c.weight)
                        put("items", buildJsonArray { c.items.forEach { add(buildJsonArray { add(JsonPrimitive(it.score)); add(JsonPrimitive(it.max)) }) } })
                    },
                )
            }
        }

        private fun parseTerm(array: JsonArray) = ScoreTerm(
            array.map { e ->
                val c = e.jsonObject
                ScoreCategory(
                    c.getValue("name").jsonPrimitive.content,
                    c.getValue("weight").jsonPrimitive.double,
                    c.getValue("items").jsonArray.map { Assessment(it.jsonArray[0].jsonPrimitive.double, it.jsonArray[1].jsonPrimitive.double) },
                )
            },
        )
    }
}

/**
 * The subject's grades after its scores went from [before] to [after]. A period with scores takes
 * their grade, one whose last score was removed goes back to empty, and one that never had scores
 * keeps what the student set. An INC stays until its completion grade is recorded.
 */
fun Subject.withScores(before: ScoreSheet?, after: ScoreSheet): Subject {
    fun next(current: PeriodGrade?, period: ScorePeriod): PeriodGrade? {
        fun from(sheet: ScoreSheet?) = sheet?.grade(sheet.term(period).percent)?.let { PeriodGrade.Value(it) }
        return when (current) {
            PeriodGrade.Inc -> current
            else -> from(after) ?: current.takeIf { it != from(before) }
        }
    }
    return copy(midterm = next(midterm, ScorePeriod.Midterm), final = next(final, ScorePeriod.Finals))
}

/** Two decimals, half-up, so 95.999… reads and grades as 96.00. */
fun roundPercent(percent: Double): BigDecimal = BigDecimal.valueOf(percent).setScale(2, RoundingMode.HALF_UP)

/** A typed number for scores and weights: 0 or more, else null. */
fun parseScoreNumber(text: String): Double? = text.trim().toDoubleOrNull()?.takeIf { it >= 0 && it.isFinite() }

/** A score entry; max must be above 0, the score may exceed it. */
fun parseAssessment(score: String, max: String): Assessment? {
    val s = parseScoreNumber(score) ?: return null
    val m = parseScoreNumber(max)?.takeIf { it > 0 } ?: return null
    return Assessment(s, m)
}

/** A grade on the 1.00–5.00 scale, or null. */
fun parseScaleGrade(text: String): BigDecimal? =
    text.trim().toBigDecimalOrNull()?.takeIf { it >= BigDecimal.ONE && it <= BigDecimal("5") }?.setScale(2, RoundingMode.HALF_UP)
