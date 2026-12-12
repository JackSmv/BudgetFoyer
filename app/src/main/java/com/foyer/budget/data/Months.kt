package com.foyer.budget.data

import java.time.LocalDate
import java.time.YearMonth

fun YearMonth.key(): String = toString() // "yyyy-MM"
fun String.toYearMonth(): YearMonth = YearMonth.parse(this)
val LocalDate.yearMonth: YearMonth get() = YearMonth.from(this)
