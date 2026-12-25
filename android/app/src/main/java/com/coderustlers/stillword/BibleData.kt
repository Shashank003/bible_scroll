package com.coderustlers.stillword

import android.content.Context
import android.util.JsonReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal data class BibleBook(val id: String, val name: String, val chapters: List<List<String>>)
internal data class BibleVerse(val bookId: String, val bookName: String, val chapter: Int, val number: Int, val text: String) {
    val id get() = "$bookId.$chapter.$number"
    val reference get() = "$bookName $chapter:$number"
    val chapterId get() = "$bookId.$chapter"
}
internal class BibleLibrary(val translation: String, val books: List<BibleBook>) {
    val verses = books.flatMap { book -> book.chapters.flatMapIndexed { chapter, texts ->
        texts.mapIndexed { number, text -> BibleVerse(book.id, book.name, chapter + 1, number + 1,
            text.ifBlank { "This verse number has no text in this edition." }) }
    } }
    val chapterVerses = verses.groupBy { it.chapterId }
    val indexById = verses.withIndex().associate { it.value.id to it.index }
    val bookById = books.associateBy { it.id }
    fun chapterLength(verse: BibleVerse) = bookById.getValue(verse.bookId).chapters[verse.chapter - 1].size
    fun completedChapter(from: Int, to: Int): String? {
        if (to != from + 1 || from !in verses.indices || to !in verses.indices) return null
        val previous = verses[from]
        return previous.chapterId.takeIf {
            previous.number == chapterLength(previous) && verses[to].chapterId != it
        }
    }
}

/** Decode each bundled translation once, off the UI thread. Swipes never read files. */
internal class BibleRepository(context: Context) {
    private val assets = context.applicationContext.assets
    private val cache = mutableMapOf<String, BibleLibrary>()
    private val mutex = Mutex()
    suspend fun load(translation: String): BibleLibrary = withContext(Dispatchers.IO) {
        require(translation in listOf("KJV", "WEB"))
        mutex.withLock {
            cache[translation] ?: assets.open("bible/${translation.lowercase()}.json").bufferedReader().use { input ->
                val books = mutableListOf<BibleBook>()
                JsonReader(input).use { reader ->
                    reader.beginArray()
                    while (reader.hasNext()) {
                        var id = ""; var name = ""
                        val chapters = mutableListOf<List<String>>()
                        reader.beginObject()
                        while (reader.hasNext()) when (reader.nextName()) {
                            "id" -> id = reader.nextString()
                            "name" -> name = reader.nextString()
                            "chapters" -> {
                                reader.beginArray()
                                while (reader.hasNext()) {
                                    val texts = mutableListOf<String>()
                                    reader.beginArray()
                                    while (reader.hasNext()) texts += reader.nextString()
                                    reader.endArray()
                                    chapters += texts
                                }
                                reader.endArray()
                            }
                            else -> reader.skipValue()
                        }
                        reader.endObject()
                        require(id.isNotEmpty() && name.isNotEmpty() && chapters.isNotEmpty())
                        books += BibleBook(id, name, chapters)
                    }
                    reader.endArray()
                }
                BibleLibrary(translation, books).also {
                    require(it.verses.isNotEmpty())
                    cache[translation] = it
                }
            }
        }
    }
}

// Every word is retained, including long verses split into horizontal parts.
internal fun verseWords(text: String) = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
