package com.coderustlers.stillword

import androidx.compose.ui.text.font.FontFamily
import android.content.SharedPreferences
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

/** Stable rotation across every verse, matching the iOS Gregorian-day calculation. */
internal fun dailyVerseIndex(date: Calendar,count:Int):Int {
    require(count>0)
    fun gcd(first:Int,second:Int):Int {var a=first;var b=second;while(b!=0){val r=a%b;a=b;b=r};return a}
    var step=minOf(7919,count);while(gcd(step,count)!=1)step--
    val year=date.get(Calendar.YEAR).toLong()-1
    val day=365*year+year/4-year/100+year/400+date.get(Calendar.DAY_OF_YEAR)-1
    return Math.floorMod(Math.floorMod(day,count.toLong())*step,count.toLong()).toInt()
}
@Composable
internal fun HomeCard(modifier:Modifier=Modifier,content:@Composable ColumnScope.()->Unit) {
    Surface(modifier=modifier.fillMaxWidth(),color=ReaderSurface,shape=RoundedCornerShape(20.dp),
        border=BorderStroke(1.dp,ReaderLine),shadowElevation=1.dp) {
        Column(Modifier.background(Brush.linearGradient(listOf(ReaderSurface,ReaderSurface,ReaderSoft.copy(alpha=0.55f)))).padding(18.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
    }
}
@Composable internal fun HomeEyebrow(text:String) {Text(text,fontSize=10.sp,lineHeight=15.sp,letterSpacing=1.2.sp,fontWeight=FontWeight.SemiBold,color=ReaderBrown)}
@Composable internal fun HomeButton(text:String,onClick:()->Unit,modifier:Modifier=Modifier) {
    Button(onClick=onClick,modifier=modifier.fillMaxWidth().heightIn(min=48.dp),shape=RoundedCornerShape(28.dp),
        colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF70492E),contentColor=Color.White)) {Text(text,fontSize=14.sp,fontWeight=FontWeight.SemiBold)}
}
@Composable
internal fun HomePage(title:String,onClose:()->Unit,content:@Composable ColumnScope.()->Unit) {
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Column(Modifier.fillMaxSize().background(ReaderCream).safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically) {
                Text(title,fontFamily=FontFamily.Serif,fontSize=20.sp,color=ReaderInk,modifier=Modifier.weight(1f))
                TextButton(onClick=onClose) {Text("Done",color=ReaderBrown)}
            }
            content()
        }
    }
}
@Composable
internal fun AndroidHome(library:BibleLibrary,prefs:SharedPreferences,theme:String,
    onTheme:(String)->Unit,onRead:(String)->Unit) {
    val context=LocalContext.current
    var today by remember {mutableStateOf(GregorianCalendar())}
    val activity=remember {OpeningActivity(prefs)}
    val devotionals=remember {DevotionalStore(prefs)}
    var sheet by rememberSaveable {mutableStateOf<String?>(null)}
    var devotionalID by rememberSaveable {mutableStateOf<String?>(null)}
    var analysisID by rememberSaveable {mutableStateOf<String?>(null)}
    var bookmarks by remember {mutableStateOf(prefs.getStringSet("bookmarks",emptySet()).orEmpty().toSet())}
    val summary=bibleProgress(library,prefs.getStringSet("completed_chapters",emptySet()).orEmpty())
    fun updateDate() {today=GregorianCalendar(); activity.record()}
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {updateDate()}
    LaunchedEffect(Unit) {activity.record(); devotionals.load(context)}
    LaunchedEffect(Unit) {while(true){delay(60_000);updateDate()}}
    val daily=library.verses[dailyVerseIndex(today,library.verses.size)]
    val last=library.verses[library.indexById[prefs.getString("verse","GEN.1.1")] ?: 0]
    val hour=today.get(Calendar.HOUR_OF_DAY)
    Column(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(ReaderCream,ReaderCream,ReaderSoft.copy(alpha=0.6f))))
        .verticalScroll(rememberScrollState()).padding(horizontal=20.dp).padding(top=16.dp,bottom=30.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(SimpleDateFormat("EEEE, MMM d",Locale.getDefault()).format(today.time).uppercase(),fontSize=10.sp,letterSpacing=1.5.sp,color=ReaderMuted)
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text(if(hour<12)"Good morning" else if(hour<17)"Good afternoon" else "Good evening",fontFamily=FontFamily.Serif,fontSize=24.sp,color=ReaderInk,modifier=Modifier.weight(1f))
                TextButton(onClick={sheet="progress"},modifier=Modifier.semantics {contentDescription="Reading activity, ${activity.streak()} day opening streak"}) {
                    AppGlyph(AppIcon.Flame,Color(0xFFC67930),Modifier.size(19.dp));Spacer(Modifier.width(4.dp));Text("${activity.streak()}",color=ReaderInk)
                }
                IconButton(onClick={sheet="settings"},modifier=Modifier.semantics {contentDescription="Settings"}) {AppGlyph(AppIcon.Settings,ReaderInk,Modifier.size(22.dp))}
            }
        }
        HomeCard {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.Top) {
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {AppGlyph(AppIcon.Sun,ReaderMuted,Modifier.size(14.dp));HomeEyebrow("VERSE OF THE DAY")}
                    Text(daily.reference,fontSize=15.sp,fontWeight=FontWeight.SemiBold,color=ReaderInk,
                        modifier=Modifier.clickable {onRead(daily.id)}.padding(vertical=4.dp))
                }
                Surface(color=ReaderSoft,shape=RoundedCornerShape(30.dp)) {Text(library.translation,color=ReaderBrown,fontSize=10.sp,fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(horizontal=10.dp,vertical=7.dp))}
            }
            androidx.compose.foundation.text.selection.SelectionContainer {Text(daily.text,fontFamily=FontFamily.Serif,fontSize=20.sp,lineHeight=28.sp,color=ReaderInk)}
        }
        VerseLookupCard(library,onStudy={analysisID=it},onRead=onRead)
        val featured=featuredDevotional(devotionals.entries,readingDate())
        if(featured!=null) DevotionalHomeCard(featured,library,devotionals,onOpen={devotionalID=featured.id},onLibrary={sheet="devotionals"})
        else HomeCard {Text(if(devotionals.failed)"Devotionals unavailable" else "Opening your devotional…",color=ReaderMuted)}
        Box(Modifier.clickable {sheet="progress"}) {
            HomeCard {
                Row {Text("Your Bible journey",fontFamily=FontFamily.Serif,fontSize=17.sp,color=ReaderInk,modifier=Modifier.weight(1f));Text("${summary.percent}%",color=ReaderInk,fontSize=14.sp,fontWeight=FontWeight.SemiBold)}
                LinearProgressIndicator(progress={summary.fraction},color=Color(0xFF61915A),trackColor=ReaderLine,modifier=Modifier.fillMaxWidth().height(4.dp),drawStopIndicator={})
                Row {Text("${summary.done} of ${summary.total} chapters",fontSize=12.sp,color=ReaderMuted,modifier=Modifier.weight(1f));AppGlyph(AppIcon.Next,ReaderMuted,Modifier.size(14.dp))}
            }
        }
        Surface(onClick={onRead(last.id)},color=ReaderSurface,shape=RoundedCornerShape(20.dp)) {
            Row(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(ReaderSoft,ReaderSurface))).padding(20.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Image(painterResource(R.drawable.stillword_logo),null,Modifier.size(52.dp).clip(RoundedCornerShape(18.dp)))
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    HomeEyebrow("CONTINUE READING")
                    Text(last.reference,fontFamily=FontFamily.Serif,fontSize=19.sp,color=ReaderInk)
                    Text("Pick up where you left off",fontSize=12.sp,color=ReaderMuted)
                }
                AppGlyph(AppIcon.ArrowRight,ReaderBrown,Modifier.size(18.dp))
            }
        }
    }
    when(sheet) {
        "settings" -> AndroidSettings(library,prefs,theme,onTheme,onBookmarks={sheet="bookmarks"},onClose={sheet=null})
        "progress" -> ProgressPage(library,summary,activity,onClose={sheet=null})
        "devotionals" -> DevotionalArchive(devotionals,onClose={sheet=null},onOpen={devotionalID=it.id})
        "bookmarks" -> BookmarksSheet(library,bookmarks,onDismiss={sheet=null},onRemove={id ->bookmarks=bookmarks-id;prefs.edit().putStringSet("bookmarks",bookmarks).apply()}) {sheet=null;onRead(it)}
    }
    devotionals.entries.firstOrNull {it.id==devotionalID}?.let {DevotionalDetail(it,library,devotionals,onClose={devotionalID=null})}
    library.indexById[analysisID]?.let {VerseAnalysisPage(library.verses[it],library,onClose={analysisID=null})}
}

@Composable
private fun VerseLookupCard(library:BibleLibrary,onStudy:(String)->Unit,onRead:(String)->Unit) {
    var bookId by rememberSaveable {mutableStateOf("GEN")}
    var chapter by rememberSaveable {mutableIntStateOf(1)}
    var verse by rememberSaveable {mutableIntStateOf(1)}
    val book=library.bookById[bookId] ?: library.books.first()
    val safeChapter=chapter.coerceIn(1,book.chapters.size)
    val safeVerse=verse.coerceIn(1,book.chapters[safeChapter-1].size)
    val reference="${book.id}.$safeChapter.$safeVerse"
    HomeCard {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)) {AppGlyph(AppIcon.Search,ReaderInk,Modifier.size(18.dp));Text("Explore a verse",color=ReaderInk,fontSize=15.sp,fontWeight=FontWeight.SemiBold)}
        Text("Choose a passage to read or understand more deeply.",color=ReaderMuted,fontSize=12.sp,lineHeight=18.sp)
        PassageDropdown(book.name,library.books.map {it.name},Modifier.fillMaxWidth()) {bookId=library.books[it].id;chapter=1;verse=1}
        Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {HomeEyebrow("CHAPTER");PassageDropdown("$safeChapter",(1..book.chapters.size).map {"$it"}) {chapter=it+1;verse=1}}
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {HomeEyebrow("VERSE");PassageDropdown("$safeVerse",(1..book.chapters[safeChapter-1].size).map {"$it"}) {verse=it+1}}
        }
        HomeButton("Study this verse ↗",onClick={onStudy(reference)})
        TextButton(onClick={onRead(reference)},modifier=Modifier.fillMaxWidth()) {Text("Open in The Bible",color=ReaderBrown,fontSize=12.sp)}
    }
}
@Composable
private fun PassageDropdown(label:String,values:List<String>,modifier:Modifier=Modifier,onSelect:(Int)->Unit) {
    var expanded by remember {mutableStateOf(false)}
    Box(modifier) {
        Surface(onClick={expanded=true},shape=RoundedCornerShape(14.dp),color=ReaderSoft.copy(alpha=0.6f)) {
            Row(Modifier.fillMaxWidth().heightIn(min=48.dp).padding(horizontal=14.dp),verticalAlignment=Alignment.CenterVertically) {Text(label,color=ReaderInk,modifier=Modifier.weight(1f));AppGlyph(AppIcon.Down,ReaderMuted,Modifier.size(14.dp))}
        }
        DropdownMenu(expanded=expanded,onDismissRequest={expanded=false},modifier=Modifier.heightIn(max=360.dp)) {
            values.forEachIndexed {index,value -> DropdownMenuItem(text={Text(value)},onClick={expanded=false;onSelect(index)})}
        }
    }
}
@Composable
private fun ProgressPage(library:BibleLibrary,summary:BibleProgressSummary,activity:OpeningActivity,onClose:()->Unit) {
    HomePage("Your progress",onClose) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(24.dp)) {
            Text("A little time,\none day at a time.",fontFamily=FontFamily.Serif,fontSize=27.sp,color=ReaderInk)
            Text("Each visit is a chance to pause and read.",color=ReaderMuted,fontSize=14.sp)
            Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                HomeCard(Modifier.weight(1f)) {AppGlyph(AppIcon.Flame,ReaderBrown);Text("${activity.streak()} days",color=ReaderInk,fontSize=20.sp);Text("Opening streak",color=ReaderMuted,fontSize=12.sp)}
                HomeCard(Modifier.weight(1f)) {AppGlyph(AppIcon.Book,Color(0xFF61915A));Text("${summary.percent}%",color=ReaderInk,fontSize=20.sp);Text("Bible read",color=ReaderMuted,fontSize=12.sp)}
            }
            HomeCard {
                Row {Text("This week",color=ReaderInk,modifier=Modifier.weight(1f));Text("Best: ${activity.best()} days",color=ReaderMuted,fontSize=12.sp)}
                Row(Modifier.fillMaxWidth()) {
                    val start=GregorianCalendar().apply {set(Calendar.DAY_OF_WEEK,firstDayOfWeek)}
                    repeat(7) {offset ->
                        val day=(start.clone() as Calendar).apply {add(Calendar.DAY_OF_YEAR,offset)}
                        val opened=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(day.time) in activity.days
                        Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)) {
                            Text(SimpleDateFormat("EEEEE",Locale.getDefault()).format(day.time).take(1),color=ReaderMuted,fontSize=11.sp)
                            Box(Modifier.size(32.dp).background(if(opened)ReaderSoft else Color.Transparent,RoundedCornerShape(16.dp)),contentAlignment=Alignment.Center) {Text("${day.get(Calendar.DAY_OF_MONTH)}",color=if(opened)ReaderBrown else ReaderMuted,fontSize=12.sp)}
                        }
                    }
                }
                Text("Opening streaks count days you open the app. Tracking started on this device; earlier visits are not reconstructed.",color=ReaderMuted,fontSize=12.sp,lineHeight=18.sp)
            }
            HomeCard {
                Text("Bible progress",color=ReaderInk,fontSize=16.sp)
                LinearProgressIndicator(progress={summary.fraction},color=Color(0xFF61915A),trackColor=ReaderLine,modifier=Modifier.fillMaxWidth(),drawStopIndicator={})
                Text("${summary.done} of ${summary.total} chapters · ${summary.booksDone} books complete",color=ReaderMuted,fontSize=14.sp)
                Text("Completed chapters carry across Bible versions.",color=ReaderMuted,fontSize=12.sp)
            }
        }
    }
}
