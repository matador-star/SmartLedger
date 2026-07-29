package com.smartledger.app.ui.stats

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals

/** Unit coverage for local period and Material picker date conversion. @author liujunjie */
class StatsDateRangesTest {

    private val shanghai = ZoneId.of("Asia/Shanghai")

    @Test
    fun `week defaults to monday through next monday`() {
        val anchor = LocalDate.of(2026, 7, 29).atStartOfDay(shanghai).toInstant().toEpochMilli()

        val window = StatsDateRanges.windowFor(StatsPeriod.WEEK, anchor, shanghai)

        assertEquals(LocalDate.of(2026, 7, 27), localDate(window.startInclusive))
        assertEquals(LocalDate.of(2026, 8, 3), localDate(window.endExclusive))
    }

    @Test
    fun `picker utc date becomes the same shanghai calendar date`() {
        val pickerValue = LocalDate.of(2026, 7, 28)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        val localStart = StatsDateRanges.pickerDateToLocalStart(pickerValue, shanghai)

        assertEquals(LocalDate.of(2026, 7, 28), localDate(localStart))
    }

    @Test
    fun `custom picker end date is inclusive`() {
        val start = pickerMillis(LocalDate.of(2026, 7, 1))
        val end = pickerMillis(LocalDate.of(2026, 7, 3))

        val window = StatsDateRanges.customWindowFromPicker(start, end, shanghai)

        assertEquals(LocalDate.of(2026, 7, 1), localDate(window.startInclusive))
        assertEquals(LocalDate.of(2026, 7, 4), localDate(window.endExclusive))
    }

    @Test
    fun `shifting a custom range keeps its number of calendar days`() {
        val window = StatsDateRanges.customWindowFromPicker(
            pickerMillis(LocalDate.of(2026, 7, 1)),
            pickerMillis(LocalDate.of(2026, 7, 3)),
            shanghai
        )

        val shifted = StatsDateRanges.shift(window, -1, shanghai)

        assertEquals(LocalDate.of(2026, 6, 28), localDate(shifted.startInclusive))
        assertEquals(LocalDate.of(2026, 7, 1), localDate(shifted.endExclusive))
    }

    private fun localDate(millis: Long): LocalDate =
        java.time.Instant.ofEpochMilli(millis).atZone(shanghai).toLocalDate()

    private fun pickerMillis(date: LocalDate): Long =
        date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}
