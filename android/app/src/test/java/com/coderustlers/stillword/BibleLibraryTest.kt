package com.coderustlers.stillword

import org.junit.Assert.*
import org.junit.Test

class BibleLibraryTest {
    private val library = BibleLibrary("KJV", listOf(
        BibleBook("GEN", "Genesis", listOf(listOf("a", "b"), listOf("c"))),
        BibleBook("EXO", "Exodus", listOf(listOf("d", "")))
    ))
    @Test fun canonicalReferencesKeepEveryVerseIncludingEmptySlots() {
        assertEquals(listOf("GEN.1.1", "GEN.1.2", "GEN.2.1", "EXO.1.1", "EXO.1.2"), library.verses.map { it.id })
        assertEquals(4, library.indexById["EXO.1.2"])
        assertTrue(library.verses.last().text.isNotBlank())
    }
    @Test fun onlyAdjacentForwardChapterBoundaryCountsAsCompleted() {
        assertEquals("GEN.1", library.completedChapter(1, 2))
        assertEquals("GEN.2", library.completedChapter(2, 3))
        assertNull(library.completedChapter(0, 1))
        assertNull(library.completedChapter(0, 3))
        assertNull(library.completedChapter(2, 1))
        assertNull(library.completedChapter(4, 5))
        assertNull(library.completedChapter(-1, 0))
    }
    @Test fun chapterLengthUsesSelectedBookAndChapter() {
        assertEquals(2, library.chapterLength(library.verses[0]))
        assertEquals(1, library.chapterLength(library.verses[2]))
    }
}
