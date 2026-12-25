package com.example.pocketbike.ui.common

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

object DateFormatting {
    private val polishShortMonths = listOf(
        "sty", "lut", "mar", "kwi", "maj", "cze",
        "lip", "sie", "wrz", "paź", "lis", "gru"
    )

    private val inputDisplayFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd.MM.yyyy")

    /**
     * Formats an ISO date string (YYYY-MM-DD) into a readable Polish date, e.g. "18 wrz 2025".
     */
    fun formatIsoToPolishDisplay(isoDate: String): String {
        val trimmed = isoDate.trim()
        if (trimmed.isEmpty()) return "—"
        return try {
            val date = LocalDate.parse(trimmed, DateTimeFormatter.ISO_LOCAL_DATE)
            val monthAbbr = polishShortMonths[date.monthValue - 1]
            "${date.dayOfMonth} $monthAbbr ${date.year}"
        } catch (_: DateTimeParseException) {
            trimmed
        }
    }

    /**
     * Formats a LocalDate for the date input field (DD.MM.YYYY).
     */
    fun formatForInputField(date: LocalDate): String =
        date.format(inputDisplayFormatter)

    /**
     * Formats a LocalDate as ISO YYYY-MM-DD for database storage.
     */
    fun formatToIso(date: LocalDate): String =
        date.format(DateTimeFormatter.ISO_LOCAL_DATE)

    /**
     * Converts Material 3 DatePicker UTC millis to a LocalDate.
     */
    fun utcMillisToLocalDate(millis: Long): LocalDate =
        Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()

    /**
     * Converts a LocalDate to UTC midnight millis for Material 3 DatePicker.
     */
    fun localDateToUtcMillis(date: LocalDate): Long =
        date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}
