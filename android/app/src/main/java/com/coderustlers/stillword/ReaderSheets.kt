package com.coderustlers.stillword

import androidx.compose.ui.text.font.FontFamily
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BookmarksSheet(library: BibleLibrary, ids: Set<String>, onDismiss: () -> Unit,
    onRemove: (String) -> Unit, onSelect: (String) -> Unit) {
    val verses = remember(library, ids) { ids.mapNotNull { library.indexById[it] }.sorted().map { library.verses[it] } }
    ModalBottomSheet(onDismissRequest=onDismiss,containerColor=ReaderCream,
        sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),sheetGesturesEnabled=false,dragHandle=null) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.8f).padding(horizontal=22.dp)) {
            Row(Modifier.fillMaxWidth().padding(top=12.dp),verticalAlignment=Alignment.CenterVertically) {
                Text("Bookmarks",fontSize=22.sp,fontFamily=FontFamily.Serif,color=ReaderInk,modifier=Modifier.weight(1f))
                TextButton(onClick=onDismiss) { Text("Done",color=ReaderBrown) }
            }
            Text("${library.translation} · Your saved passages",color=ReaderMuted,fontSize=12.sp,modifier=Modifier.padding(bottom=18.dp))
            if(verses.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
                Text("Bookmark a verse to find it here.",color=ReaderMuted)
            } else LazyColumn(Modifier.weight(1f),overscrollEffect=null,contentPadding=PaddingValues(bottom=24.dp),
                verticalArrangement=Arrangement.spacedBy(10.dp)) {
                items(verses,key={it.id}) { verse ->
                    Surface(onClick={onSelect(verse.id)},color=ReaderSurface,shape=RoundedCornerShape(18.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Row(verticalAlignment=Alignment.CenterVertically) {
                                Text(verse.reference,color=ReaderBrown,fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f))
                                TextButton(onClick={onRemove(verse.id)}) { Text("Remove",color=ReaderMuted,fontSize=12.sp) }
                            }
                            Text(verse.text,color=ReaderInk,fontFamily=FontFamily.Serif,fontSize=15.sp,lineHeight=21.sp,maxLines=3)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VerseNoteSheet(verse: BibleVerse, note: String, onDismiss: () -> Unit, onChange: (String) -> Unit) {
    ModalBottomSheet(onDismissRequest=onDismiss,containerColor=ReaderCream,
        sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.8f).imePadding().padding(horizontal=24.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text(verse.reference,fontFamily=FontFamily.Serif,fontSize=20.sp,color=ReaderInk,modifier=Modifier.weight(1f))
                TextButton(onClick=onDismiss) { Text("Done",color=ReaderBrown) }
            }
            Text(verse.text,color=ReaderMuted,fontFamily=FontFamily.Serif,fontSize=15.sp,lineHeight=21.sp,maxLines=3)
            Row(Modifier.fillMaxWidth().padding(top=22.dp,bottom=10.dp)) {
                Text("Your notes",color=ReaderInk,modifier=Modifier.weight(1f))
                Text("Saved on this device",color=ReaderMuted,fontSize=11.sp)
            }
            OutlinedTextField(value=note,onValueChange=onChange,placeholder={Text("Write your thoughts…")},
                shape=RoundedCornerShape(16.dp),modifier=Modifier.fillMaxWidth().weight(1f).padding(bottom=24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PassageSheet(library:BibleLibrary,current:BibleVerse,completed:Set<String>,onDismiss:()->Unit,onSelect:(String)->Unit) {
    var bookId by rememberSaveable { mutableStateOf<String?>(null) }
    var chapter by rememberSaveable { mutableStateOf<Int?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    val book=library.books.firstOrNull{it.id==bookId}
    val state=rememberModalBottomSheetState(skipPartiallyExpanded=true)
    // Keep list-edge flings from dragging the passage sheet itself.
    ModalBottomSheet(onDismissRequest=onDismiss,sheetState=state,containerColor=ReaderCream,
        sheetGesturesEnabled=false,dragHandle=null) {
        BackHandler(book!=null) { if(chapter!=null) chapter=null else bookId=null }
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.88f).padding(horizontal=22.dp)) {
            Row(Modifier.fillMaxWidth().padding(top=12.dp,bottom=16.dp),verticalAlignment=Alignment.CenterVertically) {
                if(book!=null) TextButton(onClick={if(chapter!=null)chapter=null else bookId=null}) { Text("‹ Back",color=ReaderBrown) }
                Text(if(book==null) "Choose a passage" else if(chapter==null)book.name else "${book.name} $chapter",
                    fontSize=20.sp,fontFamily=FontFamily.Serif,color=ReaderInk,modifier=Modifier.weight(1f))
                TextButton(onClick=onDismiss) { Text("Done",color=ReaderBrown) }
            }
            if(book==null) {
                OutlinedTextField(search,{search=it},placeholder={Text("Search books")},singleLine=true,
                    shape=RoundedCornerShape(18.dp),modifier=Modifier.fillMaxWidth().padding(bottom=14.dp))
                LazyColumn(modifier=Modifier.weight(1f),overscrollEffect=null,
                    verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    val books=library.books.filter{it.name.contains(search,true)}
                    if(books.isEmpty()) item { Text("No books found.",color=ReaderMuted,modifier=Modifier.padding(18.dp)) }
                    items(books,key={it.id}) { item ->
                        val old=library.books.indexOf(item)<39
                        if(item.id=="GEN" || item.id=="MAT") Text(if(old)"OLD TESTAMENT" else "NEW TESTAMENT",
                            color=ReaderMuted,letterSpacing=2.sp,fontSize=10.sp,modifier=Modifier.padding(top=12.dp,bottom=10.dp))
                        Surface(onClick={bookId=item.id},color=ReaderSurface,shape=RoundedCornerShape(16.dp)) {
                            Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(item.name,color=ReaderInk,fontSize=15.sp)
                                    Text("${item.chapters.size} chapters",color=ReaderMuted,fontSize=12.sp)
                                }
                                if(item.chapters.indices.all{"${item.id}.${it+1}" in completed}) AppGlyph(AppIcon.Check,Color(0xFF53804A),Modifier.size(18.dp))
                                else AppGlyph(AppIcon.Next,ReaderMuted,Modifier.size(18.dp))
                            }
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            } else if(chapter==null) {
                Text("Choose a chapter",color=ReaderMuted,fontSize=13.sp,modifier=Modifier.padding(bottom=18.dp))
                LazyVerticalGrid(columns=GridCells.Adaptive(68.dp),modifier=Modifier.weight(1f),overscrollEffect=null,
                    horizontalArrangement=Arrangement.spacedBy(12.dp),
                    verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    items((1..book.chapters.size).toList()) { number ->
                        val active=book.id==current.bookId && number==current.chapter
                        Surface(onClick={chapter=number},shape=RoundedCornerShape(16.dp),
                            color=if(active)ReaderBrown else ReaderBrown.copy(alpha=0.12f),
                            border=BorderStroke(1.dp,if(active)ReaderBrown else ReaderLine)) {
                            Box(Modifier.aspectRatio(1f),contentAlignment=Alignment.Center) {
                                Text("$number",fontSize=20.sp,color=if(active)Color.White else ReaderInk)
                                if("${book.id}.$number" in completed) AppGlyph(AppIcon.Check,if(active)Color.White else Color(0xFF53804A),
                                    Modifier.align(Alignment.TopEnd).padding(7.dp).size(13.dp))
                            }
                        }
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            } else {
                val number=chapter!!
                Button(onClick={onSelect("${book.id}.$number.1")},modifier=Modifier.fillMaxWidth().padding(bottom=12.dp),
                    colors=ButtonDefaults.buttonColors(containerColor=ReaderBrown),shape=RoundedCornerShape(18.dp)) {
                    Text("Read chapter",modifier=Modifier.padding(vertical=7.dp))
                }
                Text("OR CHOOSE A VERSE",color=ReaderMuted,fontSize=10.sp,letterSpacing=2.sp,modifier=Modifier.padding(vertical=10.dp))
                LazyColumn(modifier=Modifier.weight(1f),overscrollEffect=null) {
                    items(book.chapters[number-1].withIndex().toList(),key={it.index}) { (i,text) ->
                        Surface(onClick={onSelect("${book.id}.$number.${i+1}")},color=Color.Transparent) {
                            Row(Modifier.fillMaxWidth().padding(vertical=14.dp),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                                Text("${i+1}",color=ReaderBrown,fontWeight=FontWeight.Bold,modifier=Modifier.width(24.dp))
                                Text(text.ifBlank{"No text in this edition."},color=ReaderInk,fontFamily=FontFamily.Serif,
                                    fontSize=15.sp,lineHeight=22.sp,maxLines=2)
                            }
                        }
                        HorizontalDivider(color=ReaderLine)
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TranslationSheet(current:String,onDismiss:()->Unit,onSelect:(String)->Unit) {
    ModalBottomSheet(onDismissRequest=onDismiss,containerColor=ReaderCream) {
        Column(Modifier.fillMaxWidth().padding(start=24.dp,end=24.dp,bottom=32.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("Your Bible",fontFamily=FontFamily.Serif,fontSize=24.sp,color=ReaderInk)
            Text("Two translations. Always available offline.",color=ReaderMuted,fontSize=14.sp)
            listOf("KJV" to "King James Version","WEB" to "World English Bible").forEach { (id,name) ->
                Surface(onClick={onSelect(id)},shape=RoundedCornerShape(16.dp),color=ReaderSurface,border=BorderStroke(1.dp,ReaderLine)) {
                    Row(Modifier.fillMaxWidth().padding(18.dp),verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                            Text(id,color=ReaderInk,fontSize=16.sp,fontWeight=FontWeight.Bold)
                            Text(name,color=ReaderMuted,fontSize=14.sp)
                            Text("OFFLINE",color=ReaderBrown,fontSize=9.sp,letterSpacing=1.sp)
                        }
                        if(current==id) AppGlyph(AppIcon.Check,ReaderBrown,Modifier.size(24.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FontSheet(size:Float,onDismiss:()->Unit,onChange:(Float)->Unit) {
    ModalBottomSheet(onDismissRequest=onDismiss,containerColor=ReaderCream) {
        Column(Modifier.fillMaxWidth().padding(start=24.dp,end=24.dp,bottom=32.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
            Text("Make yourself comfortable",fontFamily=FontFamily.Serif,fontSize=22.sp,color=ReaderInk)
            Text("Text size",color=ReaderMuted)
            Slider(value=size,onValueChange=onChange,valueRange=22f..42f,steps=9,
                colors=SliderDefaults.colors(thumbColor=ReaderBrown,activeTrackColor=ReaderBrown))
            Text("Be still, and know that I am God.",fontFamily=FontFamily.Serif,fontSize=size.sp,
                lineHeight=(size*1.4).sp,color=ReaderInk)
            Text("Long verses continue in horizontal parts, with every word preserved.",color=ReaderMuted,fontSize=13.sp,lineHeight=20.sp)
        }
    }
}
