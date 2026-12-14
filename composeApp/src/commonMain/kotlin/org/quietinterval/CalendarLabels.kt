package org.quietinterval

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

private val monthNames = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
private val weekdayNames = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
internal fun monthName(month: Month) = monthNames[month.ordinal]
internal fun weekdayName(day: DayOfWeek) = weekdayNames[day.ordinal]
internal fun LocalDate.shortLabel() = "${day} ${monthName(month).take(3)}"
