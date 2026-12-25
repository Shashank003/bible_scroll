package com.coderustlers.stillword

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun DevotionalHomeCard(d:Devotional,library:BibleLibrary,store:DevotionalStore,onOpen:()->Unit,onLibrary:()->Unit) {
    val done=d.id in store.completed
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            HomeEyebrow("DAILY DEVOTIONAL");Spacer(Modifier.weight(1f))
            TextButton(onClick=onLibrary) {Text("Library ↗",color=ReaderBrown,fontSize=12.sp)}
        }
        Surface(onClick=onOpen,color=ReaderSurface,shape=RoundedCornerShape(28.dp),border=BorderStroke(1.dp,ReaderLine),shadowElevation=2.dp) {
            Column {
                Box {
                    Image(painterResource(d.artwork),null,Modifier.fillMaxWidth().height(132.dp),contentScale=ContentScale.Crop)
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(54.dp).background(Brush.verticalGradient(listOf(Color.Transparent,ReaderSurface))))
                    Surface(Modifier.align(Alignment.TopEnd).padding(14.dp),color=ReaderSurface.copy(alpha=0.9f),shape=RoundedCornerShape(30.dp)) {
                        Text("${d.minutes(library)} MIN",fontSize=10.sp,letterSpacing=1.sp,color=ReaderBrown,modifier=Modifier.padding(horizontal=10.dp,vertical=7.dp))
                    }
                }
                Column(Modifier.padding(horizontal=22.dp).padding(top=8.dp,bottom=22.dp),verticalArrangement=Arrangement.spacedBy(13.dp)) {
                    HomeEyebrow("${d.series.uppercase()} · DAY ${d.seriesDay}")
                    Text(d.title,fontFamily=FontFamily.Serif,fontSize=22.sp,color=ReaderInk)
                    Text(d.introduction,color=ReaderMuted,fontSize=14.sp,lineHeight=22.sp)
                    HorizontalDivider(color=ReaderLine)
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        if(done) {AppGlyph(AppIcon.Check,Color(0xFF61915A),Modifier.size(14.dp));Spacer(Modifier.width(5.dp))}
                        Text(if(done)"Done" else if(d.date==readingDate())"A quiet moment for today" else displayPublicationDate(d.date),color=if(done)Color(0xFF61915A) else ReaderMuted,fontSize=11.sp,modifier=Modifier.weight(1f))
                        Text(if(done)"Read again →" else "Read devotional →",color=ReaderBrown,fontSize=12.sp)
                    }
                }
            }
        }
    }
}
@Composable
internal fun DevotionalArchive(store:DevotionalStore,onClose:()->Unit,onOpen:(Devotional)->Unit) {
    var savedOnly by rememberSaveable {mutableStateOf(false)}
    val entries=store.entries.filter {!savedOnly || it.id in store.bookmarks}
    HomePage(if(savedOnly)"Saved devotionals" else "Devotional library",onClose) {
        FilterChip(selected=savedOnly,onClick={savedOnly=!savedOnly},label={Text("Bookmarked only")},modifier=Modifier.padding(horizontal=22.dp))
        if(entries.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {Text("Bookmark a devotional to keep it here.",color=ReaderMuted)}
        LazyColumn(Modifier.weight(1f),contentPadding=PaddingValues(22.dp),verticalArrangement=Arrangement.spacedBy(10.dp),overscrollEffect=null) {
            entries.groupBy {it.date.take(7)}.forEach {(_,monthEntries) ->
                item {HomeEyebrow(if(monthEntries.first().date.startsWith("2026-12"))"DECEMBER 2026" else "JANUARY 2027")}
                items(monthEntries,key={it.id}) {d ->
                    Surface(color=ReaderSurface,shape=RoundedCornerShape(18.dp)) {
                        Row(Modifier.fillMaxWidth().padding(start=14.dp,end=5.dp),verticalAlignment=Alignment.CenterVertically) {
                            Row(Modifier.weight(1f).clickable {onOpen(d)}.padding(vertical=14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                                Box(Modifier.size(46.dp,52.dp).background(ReaderSoft,RoundedCornerShape(14.dp)),contentAlignment=Alignment.Center) {Text("${d.seriesDay}",fontFamily=FontFamily.Serif,fontSize=18.sp,color=ReaderInk)}
                                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {Text(d.title,fontFamily=FontFamily.Serif,fontSize=16.sp,color=ReaderInk);Text(displayPublicationDate(d.date),color=ReaderMuted,fontSize=11.sp)}
                                if(d.id in store.completed) AppGlyph(AppIcon.Check,Color(0xFF61915A),Modifier.size(18.dp))
                            }
                            IconButton(onClick={store.bookmark(d)},modifier=Modifier.semantics {contentDescription=if(d.id in store.bookmarks)"Remove bookmark" else "Bookmark devotional"}) {
                                AppGlyph(if(d.id in store.bookmarks) AppIcon.Check else AppIcon.Bookmark,ReaderBrown,Modifier.size(19.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
@Composable
internal fun DevotionalDetail(d:Devotional,library:BibleLibrary,store:DevotionalStore,onClose:()->Unit) {
    var reading by rememberSaveable(d.id) {mutableStateOf(false)}
    val done=d.id in store.completed
    HomePage("Daily devotional",onClose) {
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(24.dp)) {
            Box {
                Image(painterResource(d.artwork),null,Modifier.fillMaxWidth().height(220.dp),contentScale=ContentScale.Crop)
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(100.dp).background(Brush.verticalGradient(listOf(Color.Transparent,ReaderCream))))
            }
            Column(Modifier.padding(horizontal=24.dp).padding(bottom=32.dp),verticalArrangement=Arrangement.spacedBy(22.dp)) {
                HomeEyebrow("DAILY DEVOTIONAL · ${displayPublicationDate(d.date).uppercase()}")
                Text(d.title,fontFamily=FontFamily.Serif,fontSize=28.sp,color=ReaderInk)
                Text("${d.series} · Day ${d.seriesDay}",fontSize=14.sp,color=ReaderMuted)
                Text("${d.minutes(library)} minute reading · ${library.translation}",fontSize=12.sp,color=ReaderMuted)
                Text(d.introduction,fontFamily=FontFamily.Serif,fontSize=18.sp,lineHeight=26.sp,color=ReaderInk)
                if(done) Text("✓ You finished this devotional",color=Color(0xFF61915A),fontSize=14.sp)
                HomeButton(if(done)"Read again →" else if(store.position(d,library.translation)>0)"Continue reading →" else "Begin devotional →",onClick={
                    if(done)store.savePosition(d,library.translation,0);reading=true
                })
                OutlinedButton(onClick={store.bookmark(d)},modifier=Modifier.fillMaxWidth()) {Text(if(d.id in store.bookmarks)"Bookmarked" else "Bookmark devotional",color=ReaderBrown)}
                HomeCard {
                    Text("Inside this reading",fontFamily=FontFamily.Serif,fontSize=19.sp,color=ReaderInk)
                    listOf(Triple("Read","Scripture, in its own words",AppIcon.Book),Triple("Reflect","A little space to consider the passage",AppIcon.Sun),Triple("Respond","One practice and a short prayer",AppIcon.Leaf)).forEach {(title,subtitle,icon) ->
                        Row(horizontalArrangement=Arrangement.spacedBy(14.dp),verticalAlignment=Alignment.CenterVertically) {
                            AppGlyph(icon,ReaderBrown)
                            Column(verticalArrangement=Arrangement.spacedBy(3.dp)) {Text(title,color=ReaderInk,fontSize=14.sp);Text(subtitle,color=ReaderMuted,fontSize=12.sp)}
                        }
                    }
                }
                HomeEyebrow("SCRIPTURE FOR THIS READING")
                Text(d.passage(library).joinToString(" · ") {it.reference},color=ReaderMuted,fontFamily=FontFamily.Serif,fontSize=15.sp)
                Text(d.author,color=ReaderMuted,fontSize=11.sp)
            }
        }
    }
    if(reading) DevotionalReader(d,library,store,onClose={reading=false})
}
@Composable
private fun DevotionalReader(d:Devotional,library:BibleLibrary,store:DevotionalStore,onClose:()->Unit) {
    val steps=remember(d,library) {devotionalSteps(d,library)}
    var page by rememberSaveable(d.id,library.translation) {mutableIntStateOf(store.position(d,library.translation).coerceIn(steps.indices))}
    var finished by rememberSaveable(d.id) {mutableStateOf(false)}
    val haptic=LocalHapticFeedback.current
    fun move(index:Int) {page=index.coerceIn(steps.indices);store.savePosition(d,library.translation,page);haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)}
    fun finish() {store.finish(d);finished=true;haptic.performHapticFeedback(HapticFeedbackType.LongPress)}
    HomePage(library.translation,onClose) {
        AnimatedContent(targetState=finished,transitionSpec={fadeIn() togetherWith fadeOut()},label="Devotional completion",modifier=Modifier.weight(1f)) {done ->
            if(done) Column(Modifier.fillMaxSize().padding(28.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(24.dp,Alignment.CenterVertically)) {
                AppGlyph(AppIcon.Check,Color(0xFF61915A),Modifier.size(56.dp))
                Text("Devotional complete",fontFamily=FontFamily.Serif,fontSize=27.sp,color=ReaderInk,textAlign=TextAlign.Center)
                Text("This devotional is marked as read. Carry its practice with you today.",color=ReaderMuted,textAlign=TextAlign.Center)
                TextButton(onClick={move(0);finished=false}) {Text("Read again",color=ReaderBrown)}
                HomeButton("Return to devotional",onClick=onClose)
            } else Column(Modifier.fillMaxSize()) {
                VerseDeck(page,steps.size,{move(it)},Modifier.weight(1f).fillMaxWidth(),onEndAttempt={finish()}) {index ->
                    val step=steps[index]
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                    val useCompactText = maxHeight < 560.dp
                    Column(Modifier.fillMaxSize().then(if(maxHeight<470.dp)Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(horizontal=28.dp,vertical=18.dp),
                        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(22.dp,Alignment.CenterVertically)) {
                        step.artwork?.let {Image(painterResource(it),null,Modifier.fillMaxWidth().height(128.dp).clip(RoundedCornerShape(24.dp)),contentScale=ContentScale.Crop)}
                        Text(step.caption.uppercase(),fontSize=10.sp,letterSpacing=1.4.sp,color=ReaderBrown,textAlign=TextAlign.Center)
                        Text(step.heading,fontFamily=FontFamily.Serif,fontSize=25.sp,color=ReaderInk,textAlign=TextAlign.Center)
                        HorizontalDivider(Modifier.width(40.dp),color=ReaderLine)
                        Text(step.text,fontFamily=FontFamily.Serif,fontSize=if(useCompactText)17.sp else 19.sp,lineHeight=if(useCompactText)24.sp else 28.sp,color=ReaderInk,textAlign=if(step.caption=="REFLECTION")TextAlign.Start else TextAlign.Center)
                    }
                    }
                }
                Column(Modifier.padding(horizontal=24.dp).padding(top=12.dp,bottom=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    LinearProgressIndicator(progress={(page+1).toFloat()/steps.size},modifier=Modifier.fillMaxWidth(),color=ReaderBrown,trackColor=ReaderLine,drawStopIndicator={})
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        IconButton(onClick={move(page-1)},enabled=page>0,modifier=Modifier.semantics {contentDescription="Previous page"}) {AppGlyph(AppIcon.Back,ReaderBrown)}
                        if(page==steps.lastIndex) HomeButton("Finish devotional",onClick={finish()},modifier=Modifier.weight(1f))
                        else {Text("${page+1} of ${steps.size}",color=ReaderMuted,fontSize=12.sp,textAlign=TextAlign.Center,modifier=Modifier.weight(1f));IconButton(onClick={move(page+1)},modifier=Modifier.semantics {contentDescription="Next page"}) {AppGlyph(AppIcon.Next,ReaderBrown)}}
                    }
                    Text("Swipe up to continue, down to go back",fontSize=10.sp,color=ReaderMuted,textAlign=TextAlign.Center,modifier=Modifier.fillMaxWidth())
                }
            }
        }
    }
}
