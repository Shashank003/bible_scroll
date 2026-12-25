package com.coderustlers.stillword

import org.junit.Assert.*
import org.junit.Test

class ReadingProgressTest {
    private val plan=readingPlans.first()
    @Test fun usersCanContinueWithoutWaitingButCannotDoubleCount() {
        val done=ReadingProgress().finish(plan,0,"2026-12-23")
        assertEquals(1,done.completed)
        assertEquals(1,done.assignment(plan,"2026-12-23"))
        assertEquals(done,done.finish(plan,0,"2026-12-23"))
        assertEquals(2,done.finish(plan,1,"2026-12-23").completed)
        assertTrue(done.doneToday("2026-12-23"))
        assertFalse(done.doneToday("2026-12-24"))
        assertEquals(1,done.assignment(plan,"2027-01-01"))
    }
    @Test fun revisitingOldDayDoesNotAdvanceOrSatisfyNewDate() {
        val progress=ReadingProgress(5,"2026-12-22")
        assertEquals(progress,progress.finish(plan,2,"2026-12-23"))
        assertFalse(progress.finish(plan,2,"2026-12-23").doneToday("2026-12-23"))
        assertEquals(6,progress.finish(plan,5,"2026-12-23").completed)
    }
    @Test fun completedPlanRemainsAtFinalAssignment() {
        val progress=ReadingProgress(plan.days,"2026-12-23")
        assertEquals(plan.days-1,progress.assignment(plan,"2026-12-24"))
        assertEquals(progress,progress.finish(plan,plan.days,"2026-12-24"))
    }
    @Test fun plansPartitionTheirChaptersInOrderWithoutGapsOrRepeats() {
        val books=(0 until 66).map {index ->BibleBook(if(index==0)"GEN" else if(index==18)"PSA" else if(index==42)"JOH" else "B$index","Book $index",
            List(if(index==0)50 else if(index==18)150 else if(index==42)21 else 5) {listOf("A verse")})}
        val library=BibleLibrary("KJV",books)
        readingPlans.forEach {p ->
            val chapters=(0 until p.days).flatMap {p.chapters(library,it)}
            assertEquals(chapters.size,chapters.toSet().size)
            val expected=when(p.bookId) {"ALL"->books;"NT"->books.drop(39);else->listOf(library.bookById.getValue(p.bookId))}
                .flatMap {book->book.chapters.indices.map {ReadingChapter(book.id,it+1)}}.let {if(p.id=="psalms-30")it.take(30) else it}
            assertEquals(expected,chapters)
        }
    }
}
