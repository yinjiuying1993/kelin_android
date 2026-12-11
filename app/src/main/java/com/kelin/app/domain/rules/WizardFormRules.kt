package com.kelin.app.domain.rules

import java.time.DateTimeException
import java.time.LocalDate

/**
 * Local wizard input checks. They do not describe a server reading.
 * A lunar year's leap month is the low 4 bits of [LUNAR_YEAR]. 0 means no leap month.
 */
object WizardFormRules {
    const val MIN_YEAR: Int = 1900
    const val MAX_YEAR: Int = 2100
    const val QUESTION_LIMIT: Int = 200

    fun parsedYear(text: String): Int? = text.toIntOrNull()?.takeIf { it in MIN_YEAR..MAX_YEAR }

    fun parsedMonth(text: String): Int? = text.toIntOrNull()?.takeIf { it in 1..12 }

    fun parsedDay(text: String): Int? = text.toIntOrNull()?.takeIf { it in 1..30 }

    fun isValidSolar(year: Int, month: Int, day: Int): Boolean {
        if (year !in MIN_YEAR..MAX_YEAR || month !in 1..12) return false
        return try {
            val date = LocalDate.of(year, month, day)
            date.year == year && date.monthValue == month && date.dayOfMonth == day
        } catch (error: DateTimeException) {
            false
        }
    }

    fun hasLeapMonth(year: Int, month: Int): Boolean {
        if (year !in MIN_YEAR..MAX_YEAR || month !in 1..12) return false
        return leapMonthOf(year) == month
    }

    const val EMPTY_HISTORY: String = "还没有记录"

    fun showsLeapSwitch(calendar: WizardCalendar?): Boolean = calendar == WizardCalendar.LUNAR

    fun leapSwitchEnabled(calendar: WizardCalendar?, year: Int?, month: Int?): Boolean {
        if (!showsLeapSwitch(calendar) || year == null || month == null) return false
        return hasLeapMonth(year, month)
    }

    fun settledLeapMonth(
        calendar: WizardCalendar?,
        year: Int?,
        month: Int?,
        requested: Boolean,
    ): Boolean = requested && leapSwitchEnabled(calendar, year, month)

    fun hourLabel(hour: Int?): String? = hour?.takeIf { it in 0..23 }?.let { "${it}时" }

    fun isValidBirth(
        calendar: WizardCalendar,
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        leapMonth: Boolean,
        gender: WizardGender?,
    ): Boolean {
        if (hour !in 0..23 || gender == null) return false
        return when (calendar) {
            WizardCalendar.SOLAR -> !leapMonth && isValidSolar(year, month, day)
            WizardCalendar.LUNAR -> lunarDate(year, month, day, leapMonth)
        }
    }

    fun calendarGenderLine(
        calendar: WizardCalendar,
        leapMonth: Boolean,
        gender: WizardGender,
    ): String {
        val calendarText = when (calendar) {
            WizardCalendar.SOLAR -> "阳历"
            WizardCalendar.LUNAR -> if (leapMonth) "阴历 · 闰月" else "阴历"
        }
        val genderText = when (gender) {
            WizardGender.MALE -> "男"
            WizardGender.FEMALE -> "女"
        }
        return "$calendarText · $genderText"
    }

    fun displaySectionText(value: String): Pair<String, Boolean> {
        if (value.isEmpty()) return "这次没有写出来" to true
        return value to false
    }

    fun movingLineTitle(line: Int): String = when (line) {
        1 -> "动爻 一"
        2 -> "动爻 二"
        3 -> "动爻 三"
        4 -> "动爻 四"
        5 -> "动爻 五"
        6 -> "动爻 六"
        else -> "动爻 $line"
    }

    fun verseDisplay(verse: String): Pair<String, Boolean> {
        val display = displaySectionText(verse)
        if (display.second) return display
        return breakingAfterFirstPeriod(display.first) to false
    }

    private fun breakingAfterFirstPeriod(verse: String): String {
        val index = verse.indexOf('。')
        if (index < 0 || index == verse.lastIndex) return verse
        return verse.substring(0, index + 1) + "\n" + verse.substring(index + 1)
    }

    fun trimmedQuestion(raw: String): String = raw.trim()

    fun codePointCount(raw: String): Int {
        val trimmed = trimmedQuestion(raw)
        return trimmed.codePointCount(0, trimmed.length)
    }

    fun isQuestionAcceptable(raw: String): Boolean = codePointCount(raw) in 1..QUESTION_LIMIT

    const val QUESTION_PLACEHOLDER: String = "想问的事写在这里"

    fun questionCounter(raw: String): String = "${codePointCount(raw)}/$QUESTION_LIMIT"

    fun questionCounterIsDanger(raw: String): Boolean = codePointCount(raw) > QUESTION_LIMIT

    fun digitsOnly(raw: String): String = raw.filter { it.isDigit() }.take(3)

    fun parsedNumber(raw: String): Int? {
        if (raw.isEmpty() || raw.length > 3 || raw.any { !it.isDigit() }) return null
        val value = raw.toIntOrNull() ?: return null
        return value.takeIf { it in 1..999 }
    }

    fun parsedNumbers(first: String, second: String): Pair<Int, Int>? {
        val left = parsedNumber(first) ?: return null
        val right = parsedNumber(second) ?: return null
        return left to right
    }

    /** Local identity of one attempt. Null means the form is not ready to send. */
    fun birthDraftKey(
        calendar: WizardCalendar,
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        leapMonth: Boolean,
        gender: WizardGender?,
    ): String? {
        if (!isValidBirth(calendar, year, month, day, hour, leapMonth, gender)) return null
        return listOf(calendar.name, year, month, day, hour, leapMonth, gender!!.name)
            .joinToString("\u0000")
    }

    fun divinationDraftKey(first: String, second: String, question: String): String? {
        val numbers = parsedNumbers(first, second) ?: return null
        if (!isQuestionAcceptable(question)) return null
        return "${numbers.first}\u0000${numbers.second}\u0000${trimmedQuestion(question)}"
    }

    fun tarotDraftKey(question: String): String? {
        if (!isQuestionAcceptable(question)) return null
        return trimmedQuestion(question)
    }

    private fun lunarDate(year: Int, month: Int, day: Int, leapMonth: Boolean): Boolean {
        if (year !in MIN_YEAR..MAX_YEAR || month !in 1..12 || day !in 1..30) return false
        if (lunarCode(year) == null) return false
        val limit = if (leapMonth) {
            if (leapMonthOf(year) != month) return false
            leapDays(year)
        } else {
            monthDays(year, month)
        }
        return day in 1..limit
    }

    private fun leapMonthOf(year: Int): Int {
        val code = lunarCode(year) ?: return 0
        return code and 0xf
    }

    private fun monthDays(year: Int, month: Int): Int {
        val code = lunarCode(year) ?: return 0
        return if (code and (0x10000 shr month) == 0) 29 else 30
    }

    private fun leapDays(year: Int): Int {
        val code = lunarCode(year) ?: return 0
        if (leapMonthOf(year) == 0) return 0
        return if (code and 0x10000 != 0) 30 else 29
    }

    private fun lunarCode(year: Int): Int? = LUNAR_YEAR.getOrNull(year - MIN_YEAR)

    private val LUNAR_YEAR: IntArray = intArrayOf(
        0x04bd8, 0x04ae0, 0x0a570, 0x054d5, 0x0d260, 0x0d950, 0x16554, 0x056a0, 0x09ad0, 0x055d2,
        0x04ae0, 0x0a5b6, 0x0a4d0, 0x0d250, 0x1d255, 0x0b540, 0x0d6a0, 0x0ada2, 0x095b0, 0x14977,
        0x04970, 0x0a4b0, 0x0b4b5, 0x06a50, 0x06d40, 0x1ab54, 0x02b60, 0x09570, 0x052f2, 0x04970,
        0x06566, 0x0d4a0, 0x0ea50, 0x16a95, 0x05ad0, 0x02b60, 0x186e3, 0x092e0, 0x1c8d7, 0x0c950,
        0x0d4a0, 0x1d8a6, 0x0b550, 0x056a0, 0x1a5b4, 0x025d0, 0x092d0, 0x0d2b2, 0x0a950, 0x0b557,
        0x06ca0, 0x0b550, 0x15355, 0x04da0, 0x0a5b0, 0x14573, 0x052b0, 0x0a9a8, 0x0e950, 0x06aa0,
        0x0aea6, 0x0ab50, 0x04b60, 0x0aae4, 0x0a570, 0x05260, 0x0f263, 0x0d950, 0x05b57, 0x056a0,
        0x096d0, 0x04dd5, 0x04ad0, 0x0a4d0, 0x0d4d4, 0x0d250, 0x0d558, 0x0b540, 0x0b6a0, 0x195a6,
        0x095b0, 0x049b0, 0x0a974, 0x0a4b0, 0x0b27a, 0x06a50, 0x06d40, 0x0af46, 0x0ab60, 0x09570,
        0x04af5, 0x04970, 0x064b0, 0x074a3, 0x0ea50, 0x06b58, 0x05ac0, 0x0ab60, 0x096d5, 0x092e0,
        0x0c960, 0x0d954, 0x0d4a0, 0x0da50, 0x07552, 0x056a0, 0x0abb7, 0x025d0, 0x092d0, 0x0cab5,
        0x0a950, 0x0b4a0, 0x0baa4, 0x0ad50, 0x055d9, 0x04ba0, 0x0a5b0, 0x15176, 0x052b0, 0x0a930,
        0x07954, 0x06aa0, 0x0ad50, 0x05b52, 0x04b60, 0x0a6e6, 0x0a4e0, 0x0d260, 0x0ea65, 0x0d530,
        0x05aa0, 0x076a3, 0x096d0, 0x04afb, 0x04ad0, 0x0a4d0, 0x1d0b6, 0x0d250, 0x0d520, 0x0dd45,
        0x0b5a0, 0x056d0, 0x055b2, 0x049b0, 0x0a577, 0x0a4b0, 0x0aa50, 0x1b255, 0x06d20, 0x0ada0,
        0x14b63, 0x09370, 0x049f8, 0x04970, 0x064b0, 0x168a6, 0x0ea50, 0x06b20, 0x1a6c4, 0x0aae0,
        0x092e0, 0x0d2e3, 0x0c960, 0x0d557, 0x0d4a0, 0x0da50, 0x05d55, 0x056a0, 0x0a6d0, 0x055d4,
        0x052d0, 0x0a9b8, 0x0a950, 0x0b4a0, 0x0b6a6, 0x0ad50, 0x055a0, 0x0aba4, 0x0a5b0, 0x052b0,
        0x0b273, 0x06930, 0x07337, 0x06aa0, 0x0ad50, 0x14b55, 0x04b60, 0x0a570, 0x054e4, 0x0d160,
        0x0e968, 0x0d520, 0x0daa0, 0x16aa6, 0x056d0, 0x04ae0, 0x0a9d4, 0x0a2d0, 0x0d150, 0x0f252,
        0x0d520,
    )
}

enum class WizardCalendar {
    SOLAR,
    LUNAR,
}

enum class WizardGender {
    FEMALE,
    MALE,
}
