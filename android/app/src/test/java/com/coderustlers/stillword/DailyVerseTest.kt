package com.coderustlers.stillword

import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar

class DailyVerseTest {
    @Test fun rotationVisitsEveryVerseBeforeRepeating() {
        val day=GregorianCalendar(2026,Calendar.DECEMBER,23)
        val count=31102
        val indices=(0 until count).map {
            dailyVerseIndex(day,count).also { day.add(Calendar.DAY_OF_YEAR,1) }
        }
        assertEquals(count,indices.toSet().size)
        assertEquals(indices.first(),dailyVerseIndex(day,count))
    }
    @Test fun selectionIsStableWithinDayAndChangesAcrossYearBoundary() {
        val day=GregorianCalendar(2026,Calendar.DECEMBER,31,1,0)
        val first=dailyVerseIndex(day,31102)
        day.set(Calendar.HOUR_OF_DAY,23)
        assertEquals(first,dailyVerseIndex(day,31102))
        day.add(Calendar.DAY_OF_YEAR,1)
        assertNotEquals(first,dailyVerseIndex(day,31102))
        assertEquals(0,dailyVerseIndex(day,1))
    }
}
