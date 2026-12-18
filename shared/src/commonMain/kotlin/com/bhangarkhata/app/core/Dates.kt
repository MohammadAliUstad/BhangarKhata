package com.bhangarkhata.app.core

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.Uuid

fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()

/** Today as "2026-12-13". Days are stored as ISO strings so they sort and group simply. */
fun today(): String = localDateOf(nowMillis()).toString()

fun localDateOf(epochMillis: Long): LocalDate =
    Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.currentSystemDefault()).date

fun dayMinus(day: String, days: Int): String =
    LocalDate.parse(day).minus(DatePeriod(days = days)).toString()

private val monthShort = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** "13 Dec" (or "13 Dec 2025" when not this year). */
fun formatDay(day: String): String {
    val date = runCatching { LocalDate.parse(day) }.getOrNull() ?: return day
    val thisYear = localDateOf(nowMillis()).year
    val base = "${date.day} ${monthShort[date.month.ordinal]}"
    return if (date.year == thisYear) base else "$base ${date.year}"
}

/** "4:05 PM" */
fun formatTime(epochMillis: Long): String {
    val dt = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.currentSystemDefault())
    val hour12 = if (dt.hour % 12 == 0) 12 else dt.hour % 12
    val amPm = if (dt.hour < 12) "AM" else "PM"
    return "$hour12:${dt.minute.toString().padStart(2, '0')} $amPm"
}

fun formatDayTime(epochMillis: Long): String =
    "${formatDay(localDateOf(epochMillis).toString())}, ${formatTime(epochMillis)}"

fun newId(): String = Uuid.random().toString()
