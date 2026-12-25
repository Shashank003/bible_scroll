package com.coderustlers.stillword

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.*

internal data class Devotional(
    val id:String,val date:String,val series:String,val seriesDay:Int,val title:String,
    val references:List<String>,val introduction:String,val reflection:String,val application:String,val prayer:String,val author:String
) {
    val artwork get()=if(date.startsWith("2026-12")) R.drawable.devotional_december else R.drawable.devotional_january
    fun passage(library:BibleLibrary)=references.mapNotNull { library.indexById[it]?.let(library.verses::get) }
    fun minutes(library:BibleLibrary)=readingMinutes(listOf(introduction,reflection,application,prayer)+passage(library).map {it.text})
}
internal fun featuredDevotional(entries:List<Devotional>,today:String):Devotional? =
    entries.firstOrNull {it.date==today} ?: entries.firstOrNull {it.date>today} ?: entries.lastOrNull()
internal class DevotionalStore(private val prefs:SharedPreferences) {
    var entries by mutableStateOf<List<Devotional>>(emptyList()); private set
    var failed by mutableStateOf(false); private set
    var completed by mutableStateOf(prefs.getStringSet("devotional.completed",emptySet()).orEmpty().toSet()); private set
    var bookmarks by mutableStateOf(prefs.getStringSet("devotional.bookmarks",emptySet()).orEmpty().toSet()); private set
    suspend fun load(context:Context) {
        try {
            entries=withContext(Dispatchers.IO) {
                val json=JSONArray(context.assets.open("devotionals.json").bufferedReader().use {it.readText()})
                (0 until json.length()).map { index -> val d=json.getJSONObject(index)
                    val refs=d.getJSONArray("scriptureReferences")
                    Devotional(d.getString("id"),d.getString("date"),d.getString("series"),d.getInt("seriesDay"),d.getString("title"),
                        (0 until refs.length()).map {refs.getString(it)},d.getString("introduction"),d.getString("reflection"),
                        d.getString("application"),d.getString("prayer"),d.getString("author"))
                }.sortedBy {it.date}.also { list -> require(list.map {it.id}.toSet().size==list.size && list.all {it.id==it.date}) }
            }
            failed=false
        } catch(cancelled:kotlinx.coroutines.CancellationException) {throw cancelled}
        catch(_:Exception) {failed=true}
    }
    fun bookmark(d:Devotional) {bookmarks=if(d.id in bookmarks) bookmarks-d.id else bookmarks+d.id; prefs.edit().putStringSet("devotional.bookmarks",bookmarks).apply()}
    fun finish(d:Devotional) {completed=completed+d.id; prefs.edit().putStringSet("devotional.completed",completed).apply()}
    fun position(d:Devotional,translation:String)=prefs.getInt("devotional.position.$translation.${d.id}",0)
    fun savePosition(d:Devotional,translation:String,index:Int) {prefs.edit().putInt("devotional.position.$translation.${d.id}",index).apply()}
}
internal data class DevotionalStep(val heading:String,val caption:String,val text:String,val artwork:Int?=null)
internal fun devotionalSteps(d:Devotional,library:BibleLibrary):List<DevotionalStep> = buildList {
    add(DevotionalStep(d.title,"${d.series} · Day ${d.seriesDay}",d.introduction,d.artwork))
    d.passage(library).forEach {verse -> verseWords(verse.text).chunked(65).forEach {add(DevotionalStep(verse.reference,library.translation,it.joinToString(" ")))} }
    verseWords(d.reflection).chunked(65).forEach {add(DevotionalStep("A moment to reflect","REFLECTION",it.joinToString(" ")))}
    add(DevotionalStep("Carry it into your day","ONE SMALL PRACTICE",d.application))
    add(DevotionalStep("A quiet prayer","PAUSE & PRAY",d.prayer))
    add(DevotionalStep("Keep a little stillness","READ · REFLECT · RESPOND","You have made room for Scripture, reflection, and prayer. Take one small response with you as you return to your day."))
}
internal fun displayPublicationDate(key:String):String {
    val parser=SimpleDateFormat("yyyy-MM-dd",Locale.US).apply {isLenient=false}
    return runCatching {SimpleDateFormat("MMM d, yyyy",Locale.getDefault()).format(parser.parse(key)!!)}.getOrDefault(key)
}
internal class OpeningActivity(private val prefs:SharedPreferences) {
    var days by mutableStateOf(prefs.getStringSet("activity.openedDays",emptySet()).orEmpty().toSet()); private set
    fun record() {val day=readingDate(); if(day !in days) {days=days+day; prefs.edit().putStringSet("activity.openedDays",days).apply()}}
    fun streak():Int {
        val cursor=GregorianCalendar(); val format=SimpleDateFormat("yyyy-MM-dd",Locale.US)
        if(format.format(cursor.time) !in days) cursor.add(Calendar.DAY_OF_YEAR,-1)
        var count=0
        while(format.format(cursor.time) in days) {count++; cursor.add(Calendar.DAY_OF_YEAR,-1)}
        return count
    }
    fun best():Int {
        val parser=SimpleDateFormat("yyyy-MM-dd",Locale.US)
        var best=0; var run=0; var previous:Calendar?=null
        days.sorted().forEach {day ->
            val current=GregorianCalendar().apply {time=parser.parse(day)!!}
            val expected=previous?.clone() as? Calendar
            expected?.add(Calendar.DAY_OF_YEAR,1)
            run=if(expected!=null && parser.format(expected.time)==day) run+1 else 1
            best=maxOf(best,run); previous=current
        }
        return best
    }
}
internal data class BibleProgressSummary(val done:Int,val total:Int,val booksDone:Int) {
    val fraction get()=if(total==0)0f else done.toFloat()/total
    val percent get()=(fraction*100).toInt()
}
internal fun bibleProgress(library:BibleLibrary,completed:Set<String>):BibleProgressSummary {
    var done=0; var books=0
    library.books.forEach {book -> val count=book.chapters.indices.count {"${book.id}.${it+1}" in completed}; done+=count; if(count==book.chapters.size)books++}
    return BibleProgressSummary(done,library.books.sumOf {it.chapters.size},books)
}
