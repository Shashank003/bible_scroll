package com.coderustlers.stillword

import androidx.compose.ui.text.font.FontFamily

import android.content.SharedPreferences
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun AndroidBibleReader(library: BibleLibrary, prefs: SharedPreferences, onTranslation: (String) -> Unit) {
    var index by rememberSaveable(library.translation) {
        mutableIntStateOf(library.indexById[prefs.getString("verse", "GEN.1.1")] ?: 0)
    }
    var fontSize by rememberSaveable { mutableFloatStateOf(prefs.getFloat("font_size", DefaultReaderFontSize).coerceIn(22f,42f)) }
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    var completed by remember { mutableStateOf(prefs.getStringSet("completed_chapters", emptySet()).orEmpty().toSet()) }
    var celebration by remember { mutableStateOf<String?>(null) }
    var scrolling by remember { mutableStateOf(false) }
    var bookmarks by remember { mutableStateOf(prefs.getStringSet("bookmarks", emptySet()).orEmpty().toSet()) }
    var note by remember( library.verses[index].id ) { mutableStateOf(prefs.getString("note.${library.verses[index].id}", "").orEmpty()) }
    val haptic = LocalHapticFeedback.current
    val verse = library.verses[index]
    fun move(target: Int, adjacent: Boolean = false) {
        val next = target.coerceIn(library.verses.indices)
        if (next == index) return
        if (adjacent) library.completedChapter(index, next)?.let { chapter ->
            completed = completed + chapter
            prefs.edit().putStringSet("completed_chapters", completed).apply()
            celebration = "${verse.bookName} ${verse.chapter} completed"
        }
        index = next
        prefs.edit().putString("verse", library.verses[next].id).apply()
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    LaunchedEffect(celebration) {
        if (celebration != null) { kotlinx.coroutines.delay(2200); celebration = null }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal=16.dp, vertical=12.dp),
            verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(7.dp)) {
            ReaderPill(onClick={sheet="translation"}) { Text(library.translation, fontWeight=FontWeight.SemiBold, fontSize=13.sp, color=ReaderInk) }
            ReaderPill(onClick={sheet="font"}, modifier=Modifier.semantics { contentDescription="Reading font size" }) {
                AppGlyph(AppIcon.Type,ReaderInk,Modifier.size(20.dp))
            }
            ReaderPill(onClick={sheet="bookmarks"}, modifier=Modifier.semantics { contentDescription="Bookmarks" }) {
                AppGlyph(AppIcon.Bookmark,ReaderBrown,Modifier.size(20.dp))
            }
            Spacer(Modifier.weight(1f))
            ReaderPill(onClick={sheet="passage"}, modifier=Modifier.weight(3f)) {
                Text(verse.reference, color=ReaderInk,fontSize=13.sp,fontWeight=FontWeight.Medium,
                    maxLines=1, overflow=TextOverflow.Ellipsis, modifier=Modifier.weight(1f))
                AppGlyph(AppIcon.Down,ReaderMuted,Modifier.size(14.dp))
            }
        }
        Row(Modifier.fillMaxWidth().padding(end=20.dp),horizontalArrangement=Arrangement.End) {
            TextButton(onClick={sheet="analysis"}) {Text("Verse analysis ↗",color=ReaderBrown,fontSize=11.sp)}
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            VerseDeck(index=index,count=library.verses.size,onMove={move(it,true)},
                modifier=Modifier.fillMaxSize().padding(horizontal=30.dp),
                onScrollingChange={scrolling=it}) { page ->
                key(library.verses[page].id) {
                    VersePage(library.verses[page], library.translation,fontSize,
                        previous=if(page>0) ({move(page-1,true)}) else null,
                        next=if(page<library.verses.lastIndex) ({move(page+1,true)}) else null)
                }
            }
            VerseProgressRail(verse.number,library.chapterLength(verse),Modifier.align(Alignment.CenterStart),
                scrolling,"Chapter progress") { number ->
                library.indexById["${verse.bookId}.${verse.chapter}.$number"]?.let { move(it) }
            }
            celebration?.let {
                Surface(Modifier.align(Alignment.TopCenter).padding(horizontal=30.dp,vertical=8.dp),
                    color=Color(0xFFEAF1E5),shape=RoundedCornerShape(20.dp),shadowElevation=2.dp) {
                    Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        AppGlyph(AppIcon.Check,Color(0xFF53804A),Modifier.size(18.dp))
                        Text(it,color=Color(0xFF46633D),fontSize=13.sp)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=24.dp),horizontalArrangement=Arrangement.Center,
            verticalAlignment=Alignment.CenterVertically) {
            TextButton(onClick={
                bookmarks=if(verse.id in bookmarks) bookmarks-verse.id else bookmarks+verse.id
                prefs.edit().putStringSet("bookmarks",bookmarks).apply()
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }) {
                AppGlyph(if(verse.id in bookmarks) AppIcon.Check else AppIcon.Bookmark,ReaderBrown,Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if(verse.id in bookmarks) "Bookmarked" else "Bookmark",color=ReaderBrown,fontSize=12.sp)
            }
            TextButton(onClick={sheet="note"}) {
                AppGlyph(AppIcon.Pencil,ReaderBrown,Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if(note.isBlank()) "Add note" else "Edit note",color=ReaderBrown,fontSize=12.sp)
            }
        }
    }
    when(sheet) {
        "analysis" -> VerseAnalysisPage(verse,library,onClose={sheet=null})
        "bookmarks" -> BookmarksSheet(library,bookmarks,onDismiss={sheet=null},onRemove={id ->
            bookmarks=bookmarks-id; prefs.edit().putStringSet("bookmarks",bookmarks).apply()
        }) { id -> library.indexById[id]?.let { move(it) }; sheet=null }
        "note" -> VerseNoteSheet(verse,note,onDismiss={sheet=null}) { value ->
            note=value
            prefs.edit().apply { if(value.isBlank()) remove("note.${verse.id}") else putString("note.${verse.id}",value) }.apply()
        }
        "passage" -> PassageSheet(library,verse,completed,onDismiss={sheet=null}) { id ->
            library.indexById[id]?.let { move(it) }; sheet=null
        }
        "translation" -> TranslationSheet(library.translation,onDismiss={sheet=null}) { sheet=null; onTranslation(it) }
        "font" -> FontSheet(fontSize,onDismiss={sheet=null}) {
            fontSize=it; prefs.edit().putFloat("font_size",it).apply()
        }
    }
}

@Composable
internal fun ReaderPill(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Surface(onClick=onClick,modifier=modifier,shape=RoundedCornerShape(24.dp),
        color=ReaderSurface,border=BorderStroke(1.dp,ReaderLine)) {
        Row(Modifier.heightIn(min=44.dp).padding(horizontal=13.dp),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(6.dp),content=content)
    }
}

/** Only three pages are composed. A gesture commits at most one adjacent verse, regardless of fling speed. */
@Composable
internal fun VerseDeck(
    index: Int,
    count: Int,
    onMove: (Int) -> Unit,
    modifier: Modifier,
    onEndAttempt: (() -> Unit)? = null,
    onScrollingChange: (Boolean) -> Unit = {},
    content: @Composable (Int) -> Unit
) {
    val endAttempt by rememberUpdatedState(onEndAttempt)
    val scrollingChanged by rememberUpdatedState(onScrollingChange)
    var edgeDrag by remember(index) { mutableFloatStateOf(0f) }
    var height by remember { mutableIntStateOf(1) }
    var offset by remember(index) { mutableFloatStateOf(0f) }
    var settling by remember { mutableStateOf(false) }
    val scope=rememberCoroutineScope()
    Box(modifier.onSizeChanged { height=it.height.coerceAtLeast(1) }.clipToBounds()
        .pointerInput(index,count,height) {
            detectVerticalDragGestures(
                onDragStart={ if(!settling) { edgeDrag=0f; scrollingChanged(true) } },
                onDragCancel={ if(!settling) { offset=0f; scrollingChanged(false) } },
                onDragEnd={
                    if(!settling) {
                        if(index==count-1 && edgeDrag < -height*0.08f && endAttempt!=null) {
                            offset=0f; edgeDrag=0f; scrollingChanged(false); endAttempt?.invoke()
                        } else {
                        val direction=when { offset < -height*0.08f -> 1; offset > height*0.08f -> -1; else -> 0 }
                        val target=(index+direction).coerceIn(0,count-1)
                        settling=true
                        scope.launch {
                            try {
                                val end=if(target==index) 0f else if(direction>0) -height.toFloat() else height.toFloat()
                                animate(offset,end,animationSpec=tween(180)) { value,_->offset=value }
                                if(target!=index) onMove(target)
                                offset=0f
                            } finally {
                                settling=false
                                scrollingChanged(false)
                            }
                        }
                        }
                    }
                },
                onVerticalDrag={ change,drag ->
                    if(!settling) {
                        change.consume()
                        if(index==count-1) edgeDrag+=drag
                        val raw=offset+drag
                        offset=if((index==0 && raw>0)||(index==count-1 && raw<0)) raw*0.25f
                            else raw.coerceIn(-height.toFloat(),height.toFloat())
                    }
                }
            )
        }) {
        for(page in (index-1).coerceAtLeast(0)..(index+1).coerceAtMost(count-1)) {
            Box(Modifier.fillMaxSize().offset { IntOffset(0,((page-index)*height+offset).roundToInt()) }) { content(page) }
        }
    }
}

@Composable
internal fun VersePage(verse: BibleVerse,translation: String,fontSize: Float,previous:(()->Unit)?,next:(()->Unit)?,
    nextLabel: String="Next verse",hint: String="Swipe up for the next verse") {
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val compact = maxHeight < 340.dp
    Column(Modifier.fillMaxSize().padding(top=if(compact) 4.dp else 22.dp,bottom=6.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(vertical=if(compact) 4.dp else 20.dp),contentAlignment=Alignment.Center) {
            VerseText(verse.text,fontSize)
        }
        Text(if(compact) "${verse.reference} · $translation" else verse.reference,color=ReaderMuted,fontSize=13.sp,letterSpacing=0.5.sp)
        if(!compact) Text(translation,color=ReaderMuted.copy(alpha=0.7f),fontSize=10.sp,letterSpacing=2.sp,
            modifier=Modifier.padding(top=8.dp,bottom=16.dp))
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
            IconButton(onClick={previous?.invoke()},enabled=previous!=null,modifier=Modifier.semantics { contentDescription="Previous verse" }) {
                AppGlyph(AppIcon.Back,if(previous!=null) ReaderBrown else ReaderLine,Modifier.size(18.dp))
            }
            Text(hint,color=ReaderMuted,fontSize=10.sp,textAlign=TextAlign.Center,modifier=Modifier.weight(1f))
            IconButton(onClick={next?.invoke()},enabled=next!=null,modifier=Modifier.semantics { contentDescription=nextLabel }) {
                AppGlyph(AppIcon.Next,if(next!=null) ReaderBrown else ReaderLine,Modifier.size(18.dp))
            }
        }
    }
    }
}

@Composable
private fun VerseText(text: String,fontSize: Float) {
    val measurer=rememberTextMeasurer()
    val density=LocalDensity.current
    var part by rememberSaveable(text) { mutableIntStateOf(0) }
    val haptic=LocalHapticFeedback.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width=constraints.maxWidth.coerceAtLeast(1)
        val height=(constraints.maxHeight-with(density){44.dp.roundToPx()}).coerceAtLeast(1)
        val style=TextStyle(fontFamily=FontFamily.Serif,fontSize=fontSize.sp,lineHeight=(fontSize*1.36f).sp,
            color=ReaderInk,textAlign=TextAlign.Center)
        val parts=remember(text,fontSize,width,height,density.fontScale) {
            val words=verseWords(text)
            buildList {
                var start=0
                while(start<words.size) {
                    var low=1; var high=minOf(38,words.size-start); var fit=1
                    while(low<=high) {
                        val middle=(low+high)/2
                        val result=measurer.measure(words.subList(start,start+middle).joinToString(" "),style,
                            constraints=Constraints(maxWidth=width,maxHeight=height))
                        if(!result.hasVisualOverflow) { fit=middle; low=middle+1 } else high=middle-1
                    }
                    add(words.subList(start,start+fit).joinToString(" ")); start+=fit
                }
            }.ifEmpty { listOf(text) }
        }
        val safePart=part.coerceIn(parts.indices)
        var dx by remember { mutableFloatStateOf(0f) }
        var horizontal by remember { mutableStateOf(false) }
        val changePart:(Int)->Unit={ delta ->
            val target=(safePart+delta).coerceIn(parts.indices)
            if(target!=safePart) { part=target; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
        }
        Column(Modifier.fillMaxSize().pointerInput(parts,safePart) {
            detectHorizontalDragGestures(onDragStart={dx=0f;horizontal=true},onDragEnd={
                if(horizontal && abs(dx)>35.dp.toPx()) changePart(if(dx<0) 1 else -1)
            },onHorizontalDrag={change,drag ->
                change.consume(); dx+=drag
            })
        },horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
            AnimatedContent(targetState=safePart,transitionSpec={
                val direction=if(targetState>initialState) 1 else -1
                slideInHorizontally(tween(180)){it*direction} togetherWith slideOutHorizontally(tween(180)){-it*direction}
            },label="Verse part",modifier=Modifier.weight(1f)) { number ->
                Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center) {
                    Text(parts[number.coerceIn(parts.indices)],style=style)
                }
            }
            if(parts.size>1) Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                IconButton(onClick={changePart(-1)},enabled=safePart>0,modifier=Modifier.size(44.dp).semantics { contentDescription="Previous part" }) { AppGlyph(AppIcon.Back,ReaderMuted,Modifier.size(14.dp)) }
                Text("${safePart+1} / ${parts.size} · swipe left",color=ReaderMuted,fontSize=11.sp)
                IconButton(onClick={changePart(1)},enabled=safePart<parts.lastIndex,modifier=Modifier.size(44.dp).semantics { contentDescription="Next part" }) { AppGlyph(AppIcon.Next,ReaderMuted,Modifier.size(14.dp)) }
            }
        }
    }
}

@Composable
internal fun VerseProgressRail(
    current: Int,
    total: Int,
    modifier: Modifier,
    scrolling: Boolean,
    label: String,
    onSelect: (Int) -> Unit
) {
    val brown=ReaderBrown
    val lineColor=ReaderLine
    var scrubbing by remember(total) { mutableStateOf(false) }
    val expanded = scrolling || scrubbing
    val trackWidth by animateDpAsState(if (expanded) 4.dp else 2.dp, label = "Verse rail width")
    val markerWidth by animateDpAsState(if (expanded) 7.dp else 3.dp, label = "Current verse width")
    val selectCurrent by rememberUpdatedState(onSelect)
    fun select(y: Float, height: Int) {
        selectCurrent(((y / height.coerceAtLeast(1)) * total).toInt().coerceIn(0, total - 1) + 1)
    }
    Column(modifier.fillMaxHeight().width(28.dp).padding(vertical=25.dp).semantics {
        contentDescription="$label, verse $current of $total"
        progressBarRangeInfo=ProgressBarRangeInfo(current.toFloat(),1f..total.toFloat())
        setProgress { value -> onSelect(value.roundToInt().coerceIn(1,total)); true }
    },horizontalAlignment=Alignment.CenterHorizontally) {
        Text("$current",fontSize=9.sp,color=ReaderBrown,fontWeight=FontWeight.Bold)
        Canvas(Modifier.weight(1f).fillMaxWidth().padding(vertical=8.dp)
            .pointerInput(total) { detectTapGestures { select(it.y, size.height) } }
            .pointerInput(total) {
                detectVerticalDragGestures(
                    onDragStart = { scrubbing = true; select(it.y, size.height) },
                    onDragEnd = { scrubbing = false },
                    onDragCancel = { scrubbing = false },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        select(change.position.y, size.height)
                    }
                )
            }) {
            val segment=size.height/total
            val gap=minOf(3.dp.toPx(),segment*0.25f)
            for(i in 1..total) drawLine(if(i==current) brown else if(i<current) Color(0xFFCFBC9F) else lineColor,
                Offset(size.width/2,segment*(i-1)+gap/2),Offset(size.width/2,segment*i-gap/2),
                if(i==current) markerWidth.toPx() else trackWidth.toPx(),StrokeCap.Round)
        }
        Text("$total",fontSize=9.sp,color=ReaderMuted)
    }
}
