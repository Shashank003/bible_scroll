package com.coderustlers.stillword

import androidx.compose.ui.text.font.FontFamily

import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

internal data class ReadingChapter(val bookId:String,val chapter:Int) { val id get()="$bookId.$chapter" }
internal data class ReadingPlan(val id:String,val title:String,val bookId:String,val days:Int,val description:String,
    val artwork:Int=R.drawable.devotional_january) {
    fun chapters(library:BibleLibrary,day:Int):List<ReadingChapter> {
        val all=when(bookId) {
            "NT" -> library.books.drop(39)
            "ALL" -> library.books
            else -> listOfNotNull(library.bookById[bookId])
        }.flatMap {book -> book.chapters.indices.map {ReadingChapter(book.id,it+1)}}.let {if(id=="psalms-30")it.take(30) else it}
        val safe=day.coerceIn(0,days-1)
        return all.subList(safe*all.size/days,(safe+1)*all.size/days)
    }
    fun verses(library:BibleLibrary,day:Int):List<BibleVerse> {
        return chapters(library,day).flatMap {library.chapterVerses[it.id].orEmpty()}
    }
    fun assignment(library:BibleLibrary,day:Int)=chapters(library,day).joinToString(" · ") {"${library.bookById[it.bookId]?.name} ${it.chapter}"}
}
internal val readingPlans=listOf(
    ReadingPlan("john-21","Start with John","JOH",21,"One chapter. A little closer."),
    ReadingPlan("genesis-25","In the Beginning","GEN",25,"Genesis in 25 readings",R.drawable.devotional_december),
    ReadingPlan("psalms-30","A Psalm a Day","PSA",30,"Thirty moments of prayer"),
    ReadingPlan("new-testament-90","Walk Through the New Testament","NT",90,"Follow the life of Jesus and the early church.",R.drawable.devotional_december),
    ReadingPlan("bible-365","The Whole Story","ALL",365,"Read the Bible, one day at a time.")
)
// Existing plan identifiers retain their original assignments and progress.
private val legacyPlans=listOf(ReadingPlan("john","Start with John","JOH",21,"One chapter each day"),
    ReadingPlan("proverbs","A Proverb a Day","PRO",31,"Daily wisdom"),ReadingPlan("genesis","Genesis","GEN",50,"One chapter each day"))
internal fun readingDate(): String = SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date())

/** Users may continue at their own pace. Re-reading a finished day never advances progress. */
internal data class ReadingProgress(val completed:Int=0,val completedOn:String="") {
    fun doneToday(today:String)=completed>0 && completedOn==today
    fun assignment(plan:ReadingPlan,today:String)=completed.coerceIn(0,plan.days-1)
    fun finish(plan:ReadingPlan,day:Int,today:String):ReadingProgress =
        if(day!=completed || completed>=plan.days) this else ReadingProgress(completed+1,today)
}
internal data class ReadingSession(val plan:ReadingPlan,val day:Int)
internal class ReadingStore(private val prefs:SharedPreferences) {
    var revision by mutableIntStateOf(0); private set
    var today by mutableStateOf(readingDate()); private set
    var session by mutableStateOf<ReadingSession?>(null); private set
    private var library:BibleLibrary?=null
    fun load(value:BibleLibrary) {library=value}
    val active:ReadingPlan? get() {revision;return (readingPlans+legacyPlans).firstOrNull {it.id==prefs.getString("reading_plan",null)}}
    fun refreshDate() {today=readingDate()}
    fun progress(plan:ReadingPlan):ReadingProgress {
        revision
        return ReadingProgress(prefs.getInt("reading.${plan.id}.completed",0).coerceIn(0,plan.days),prefs.getString("reading.${plan.id}.date","").orEmpty())
    }
    fun select(plan:ReadingPlan) {prefs.edit().putString("reading_plan",plan.id).apply();revision++}
    fun open(plan:ReadingPlan,day:Int=progress(plan).assignment(plan,today)) {session=ReadingSession(plan,day)}
    fun close() {session=null}
    fun finish(plan:ReadingPlan,day:Int) {
        refreshDate()
        val next=progress(plan).finish(plan,day,today)
        val chapters=prefs.getStringSet("completed_chapters",emptySet()).orEmpty().toSet()+library?.let {plan.chapters(it,day).map {c->c.id}}.orEmpty()
        prefs.edit().putInt("reading.${plan.id}.completed",next.completed).putString("reading.${plan.id}.date",next.completedOn)
            .putStringSet("completed_chapters",chapters).apply();revision++
    }
    fun position(plan:ReadingPlan,day:Int)=prefs.getInt("reading.${plan.id}.$day.position",0)
    fun savePosition(plan:ReadingPlan,day:Int,index:Int) {prefs.edit().putInt("reading.${plan.id}.$day.position",index).apply()}
}
@Composable
internal fun rememberReadingStore(prefs: SharedPreferences): ReadingStore {
    val store=remember(prefs) { ReadingStore(prefs) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { store.refreshDate() }
    LaunchedEffect(store) { while(true) { delay(30_000); store.refreshDate() } }
    return store
}
internal fun readingMinutes(texts: List<String>) = ((texts.sumOf { verseWords(it).size }+179)/180).coerceAtLeast(1)

@Composable
internal fun TodayReadingCard(library:BibleLibrary,store:ReadingStore,onBrowse:(()->Unit)?=null,onClick:()->Unit) {
    val plan=store.active
    val progress=plan?.let {store.progress(it)}
    val complete=plan!=null && progress!!.completed>=plan.days
    val day=plan?.let {progress!!.assignment(it,store.today)} ?: 0
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Surface(onClick=onClick,color=ReaderSurface,shape=RoundedCornerShape(26.dp),border=BorderStroke(1.dp,ReaderLine),shadowElevation=2.dp) {
            Column(Modifier.fillMaxWidth().padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                    androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(plan?.artwork ?: R.drawable.devotional_december),null,
                        Modifier.size(78.dp,90.dp).then(Modifier.clipReadingArt()),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        HomeEyebrow("TODAY’S READING")
                        Text(plan?.title ?: "Choose your plan",fontFamily=FontFamily.Serif,fontSize=18.sp,color=ReaderInk)
                        Text(if(plan==null)"From a Psalm a day to the whole Bible." else plan.assignment(library,day),color=ReaderMuted,fontSize=12.sp,lineHeight=17.sp,maxLines=2)
                        if(plan!=null) Text(if(complete)"Plan completed · Read again" else "Day ${day+1} of ${plan.days} · ${readingMinutes(plan.verses(library,day).map {it.text})} min",color=ReaderBrown,fontSize=11.sp)
                    }
                    AppGlyph(AppIcon.Next,ReaderBrown,Modifier.size(16.dp))
                }
                if(plan!=null) {
                    LinearProgressIndicator(progress={progress!!.completed.toFloat()/plan.days},modifier=Modifier.fillMaxWidth().height(4.dp),color=ReaderBrown,trackColor=ReaderLine,drawStopIndicator={})
                    if(progress!!.doneToday(store.today)) Text("✓ You’ve read today",color=Color(0xFF61915A),fontSize=11.sp)
                }
            }
        }
        if(onBrowse!=null) OutlinedButton(onClick=onBrowse,modifier=Modifier.fillMaxWidth(),border=BorderStroke(1.dp,ReaderLine),shape=RoundedCornerShape(26.dp)) {
            Text("Browse reading plans  →",color=ReaderBrown,fontSize=13.sp,modifier=Modifier.padding(vertical=5.dp))
        }
    }
}
private fun Modifier.clipReadingArt()=this.clip(RoundedCornerShape(18.dp))

@Composable
internal fun DailyReadingScreen(library:BibleLibrary,store:ReadingStore,fontSize:Float) {
    var browse by rememberSaveable {mutableStateOf(false)}
    val active=store.active
    BackHandler(browse && active!=null) {browse=false}
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(22.dp)) {
        Text(if(browse||active==null)"Find your daily rhythm." else "Make space\nfor the Word.",fontFamily=FontFamily.Serif,fontSize=27.sp,color=ReaderInk,modifier=Modifier.padding(top=16.dp))
        if(!browse && active!=null) {
            TodayReadingCard(library,store,onBrowse={browse=true}) {store.open(active)}
            val progress=store.progress(active)
            val day=progress.assignment(active,store.today)
            HomeEyebrow("DAY ${day+1} · ${readingMinutes(active.verses(library,day).map {it.text})} MINUTES")
            Text(active.assignment(library,day),color=ReaderInk,fontFamily=FontFamily.Serif,fontSize=20.sp)
            HomeButton(if(progress.completed>=active.days)"Read again" else "Begin reading →",{store.open(active)})
            if(progress.completed>0) {
                Text("Completed readings",fontFamily=FontFamily.Serif,fontSize=20.sp,color=ReaderInk)
                // Keep very long plans inexpensive to open; previous days are in a dropdown.
                var selected by rememberSaveable(active.id) {mutableIntStateOf(0)}
                var expanded by remember {mutableStateOf(false)}
                Box {
                    OutlinedButton(onClick={expanded=true}) {Text("Day ${selected+1} ▾",color=ReaderBrown)}
                    DropdownMenu(expanded,onDismissRequest={expanded=false},modifier=Modifier.heightIn(max=300.dp)) {
                        repeat(progress.completed) {index -> DropdownMenuItem(text={Text("Day ${index+1}")},onClick={selected=index;expanded=false})}
                    }
                }
                Text(active.assignment(library,selected),color=ReaderMuted)
                TextButton(onClick={store.open(active,selected)}) {Text("Read again",color=ReaderBrown)}
            }
        } else {
            Text("Choose a plan that fits the time you have. Your progress is kept when you switch.",color=ReaderMuted,fontSize=14.sp,lineHeight=22.sp)
            readingPlans.forEach {plan ->
                var allMinutes by remember(library,plan) {mutableIntStateOf(0)}
                LaunchedEffect(library,plan) {allMinutes=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    (0 until plan.days).sumOf {readingMinutes(plan.verses(library,it).map {v->v.text})}
                }}
                Surface(onClick={store.select(plan);browse=false},color=ReaderSurface,shape=RoundedCornerShape(26.dp),border=BorderStroke(1.dp,ReaderLine)) {
                    Column {
                        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(plan.artwork),null,Modifier.fillMaxWidth().height(116.dp),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
                        Column(Modifier.padding(22.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                            HomeEyebrow("${plan.days} DAYS · ${if(allMinutes==0) "" else "ABOUT ${(allMinutes+plan.days-1)/plan.days} MIN / DAY"}")
                            Text(plan.title,fontFamily=FontFamily.Serif,fontSize=22.sp,color=ReaderInk)
                            Text(plan.description,color=ReaderMuted,fontSize=14.sp)
                            Text(if(plan.id==active?.id)"Your current plan ✓" else "Choose plan →",color=ReaderBrown,fontSize=14.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
@Composable
internal fun DailyReadingHost(library:BibleLibrary,store:ReadingStore,fontSize:Float) {
    store.session?.let {s -> key(s.plan.id,s.day) {DailyChapterReader(library,store,s.plan,s.day,fontSize) {store.close()}}}
}

@Composable
private fun DailyChapterReader(library: BibleLibrary,store: ReadingStore,plan: ReadingPlan,day: Int,fontSize: Float,onClose:()->Unit) {
    val verses=remember(library,plan,day) {plan.verses(library,day)}
    var index by rememberSaveable(plan.id,day) { mutableIntStateOf(store.position(plan,day).coerceIn(0,(verses.size-1).coerceAtLeast(0))) }
    var finished by rememberSaveable(plan.id,day) { mutableStateOf(false) }
    var scrolling by remember { mutableStateOf(false) }
    val haptic=LocalHapticFeedback.current
    fun finish() {
        if(finished) return
        store.finish(plan,day); finished=true
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    fun move(next: Int) {
        val target = next.coerceIn(verses.indices)
        if (target == index) return
        index = target
        store.savePosition(plan, day, index)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Column(Modifier.fillMaxSize().background(ReaderCream).safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
                TextButton(onClick=onClose) { Text("‹ Back",color=ReaderBrown) }
                Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {
                    Text(plan.title,color=ReaderInk,fontSize=15.sp)
                    Text("Day ${day+1} of ${plan.days} · ${library.translation}",color=ReaderMuted,fontSize=11.sp)
                }
                Text("${index+1}/${verses.size}",color=ReaderMuted,fontSize=12.sp,modifier=Modifier.padding(12.dp))
            }
            AnimatedContent(targetState=finished,transitionSpec={fadeIn() togetherWith fadeOut()},label="Reading complete",modifier=Modifier.weight(1f)) { done ->
                if(done) Column(Modifier.fillMaxSize().padding(30.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(24.dp,Alignment.CenterVertically)) {
                    AppGlyph(AppIcon.Check,Color(0xFF61915A),Modifier.size(56.dp))
                    Text("Reading complete",fontFamily=FontFamily.Serif,fontSize=27.sp,color=ReaderInk,textAlign=TextAlign.Center)
                    Text(if(store.progress(plan).completed==plan.days) "You've finished ${plan.title}." else "Your reading progress has been saved.",color=ReaderMuted,textAlign=TextAlign.Center)
                    Button(onClick=onClose,colors=ButtonDefaults.buttonColors(containerColor=ReaderBrown)) { Text("Done",Modifier.padding(horizontal=32.dp,vertical=8.dp)) }
                    TextButton(onClick={index=0; store.savePosition(plan,day,0); finished=false}) { Text("Read again",color=ReaderBrown) }
                } else if(verses.isNotEmpty()) Box(Modifier.fillMaxSize()) {
                    VerseDeck(index,verses.size,{move(it)},Modifier.fillMaxSize().padding(horizontal=30.dp),
                        onEndAttempt={finish()},onScrollingChange={scrolling=it}) { page ->
                        VersePage(verses[page],library.translation,fontSize,
                            previous=if(page>0) ({move(page-1)}) else null,
                            next=if(page<verses.lastIndex) ({move(page+1)}) else ({finish()}),
                            nextLabel=if(page==verses.lastIndex) "Finish reading" else "Next verse",
                            hint=if(page==verses.lastIndex) "Swipe up to finish" else "Swipe up for the next verse")
                    }
                    VerseProgressRail(index + 1, verses.size, Modifier.align(Alignment.CenterStart),
                        scrolling, "Daily reading progress") { move(it - 1) }
                } else Text("This chapter isn't available in this edition.",color=ReaderInk,modifier=Modifier.padding(24.dp))
            }
        }
    }
}
