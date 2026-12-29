package com.coderustlers.stillword

import androidx.compose.ui.text.font.FontFamily
import android.app.Activity
import android.content.SharedPreferences
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.LayoutInflater
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

internal data class FilmEpisode(val id:String,val title:String,val videoURL:String,val coverURL:String?)
internal data class FilmStory(val id:String,val title:String,val reference:String,val newTestament:Boolean,val coverURL:String?,val episodes:List<FilmEpisode>)
private data class FilmSelection(val stories: List<FilmStory>, val episode: FilmEpisode, val resume: Boolean)
private const val SHORTS_API="https://biblescrollbackend-production.up.railway.app/v1/shorts"
private suspend fun shortsRequest(path:String="",body:JSONObject?=null):JSONObject=withContext(Dispatchers.IO) {
    val connection=URL(SHORTS_API+path).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout=15_000;connection.readTimeout=20_000;connection.useCaches=false
        if(body!=null) {connection.requestMethod="POST";connection.doOutput=true;connection.setRequestProperty("Content-Type","application/json")
            connection.outputStream.use {it.write(body.toString().toByteArray(Charsets.UTF_8))}}
        check(connection.responseCode==200)
        JSONObject(connection.inputStream.bufferedReader().use {it.readText()})
    } finally {connection.disconnect()}
}
internal fun parseFilmCatalog(json:JSONObject):List<FilmStory> {
    fun JSONObject.secureUrl(key:String)=optString(key).takeIf {it.startsWith("https://")}
    val stories=json.getJSONArray("stories")
    return (0 until stories.length()).map {index ->
        val story=stories.getJSONObject(index);val episodes=story.getJSONArray("episodes")
        FilmStory(story.getString("id"),story.getString("title"),story.getString("reference"),story.optBoolean("isNewTestament"),story.secureUrl("coverURL"),
            (0 until episodes.length()).mapNotNull {i ->val e=episodes.getJSONObject(i);e.secureUrl("videoURL")?.let {FilmEpisode(e.getString("id"),e.getString("title"),it,e.secureUrl("coverURL"))}})
    }.filter {it.episodes.isNotEmpty()}.also {list->require(list.map {it.id}.distinct().size==list.size)}
}
@Composable
internal fun AndroidShorts(prefs:SharedPreferences) {
    var stories by remember {mutableStateOf<List<FilmStory>>(emptyList())}
    var featured by remember {mutableStateOf<List<FilmStory>>(emptyList())}
    var failed by remember {mutableStateOf(false)}
    var loading by remember {mutableStateOf(true)}
    var attempt by remember {mutableIntStateOf(0)}
    var selection by remember { mutableStateOf<FilmSelection?>(null) }
    var historyRevision by remember {mutableIntStateOf(0)}
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (!loading && selection == null) attempt++
    }
    LaunchedEffect(attempt) {
        loading=true;failed=false
        try {stories=parseFilmCatalog(shortsRequest());featured=stories.shuffled()}
        catch(c:CancellationException) {throw c} catch(_:Exception) {failed=true}
        finally {loading=false}
    }
    fun play(episode: FilmEpisode, continueWatching: Boolean = false) {
        selection = FilmSelection(stories, episode, continueWatching)
    }
    val history=remember(stories,historyRevision) {stories.flatMap {s->s.episodes.map {s to it}}.filter {prefs.getInt("film.position.${it.second.id}",0)>0 && !prefs.getBoolean("film.done.${it.second.id}",false)}
        .sortedByDescending {prefs.getLong("film.opened.${it.second.id}",0)}.distinctBy {it.first.id}.take(5)}
    if (!loading && !failed && stories.isEmpty()) {
        ShortsComingSoon()
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical=18.dp),verticalArrangement=Arrangement.spacedBy(28.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal=22.dp),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)) {Text("Shorts",fontFamily=FontFamily.Serif,fontSize=27.sp,color=ReaderInk);Text("Watch the Bible, story by story.",color=ReaderMuted,fontSize=13.sp)}
            TextButton(onClick={attempt++},enabled=!loading) {Text("Refresh",color=ReaderBrown,fontSize=12.sp)}
        }
        if(loading&&stories.isEmpty()) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally),color=ReaderBrown)
        if(failed) Column(Modifier.padding(horizontal=22.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {Text("Connect to the internet to load Bible stories.",color=ReaderMuted);HomeButton("Try again",{attempt++})}
        if(stories.isNotEmpty()) {
            LazyRow(contentPadding=PaddingValues(horizontal=22.dp),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                items(featured,key={it.id}) {s -> FilmCover(s.title,s.reference,s.coverURL,Modifier.width(240.dp).height(296.dp)) {play(s.episodes.first())}}
            }
            FilmHeading("Continue watching")
            if(history.isEmpty()) Box(Modifier.padding(horizontal=22.dp)) {HomeCard {Text("Your unfinished stories will appear here.",color=ReaderMuted,fontSize=14.sp)}}
            else LazyRow(contentPadding=PaddingValues(horizontal=22.dp),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                items(history,key={it.first.id}) {(s,e) ->FilmCover(s.title,e.title,e.coverURL ?: s.coverURL,Modifier.width(150.dp).height(200.dp)) {play(e,true)}}
            }
            listOf("Old Testament" to false,"New Testament" to true).forEach {(title,nt) ->
                val group=stories.filter {it.newTestament==nt}
                if(group.isNotEmpty()) {FilmHeading(title);LazyRow(contentPadding=PaddingValues(horizontal=22.dp),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                    items(group,key={it.id}) {s ->FilmCover(s.title,s.reference,s.coverURL,Modifier.width(140.dp).height(194.dp)) {play(s.episodes.first())}}
                }}
            }
            FilmHeading("Story by story")
            stories.forEach {s ->
                Text(s.title,fontFamily=FontFamily.Serif,fontSize=20.sp,color=ReaderInk,modifier=Modifier.padding(horizontal=22.dp))
                LazyRow(contentPadding=PaddingValues(horizontal=22.dp),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                    items(s.episodes,key={it.id}) {e ->FilmCover(e.title,"Episode ${s.episodes.indexOf(e)+1}",e.coverURL ?: s.coverURL,Modifier.width(152.dp).height(197.dp)) {play(e)}}
                }
            }
        }
    }
    selection?.let { ShortsPlayer(it, prefs) { selection = null; historyRevision++ } }
}
@Composable private fun FilmHeading(title:String) {Text(title,fontFamily=FontFamily.Serif,fontSize=23.sp,color=ReaderInk,modifier=Modifier.padding(horizontal=22.dp))}
@Composable private fun FilmCover(title:String,subtitle:String,url:String?,modifier:Modifier,onClick:()->Unit) {
    var bitmap by remember(url) {mutableStateOf<Bitmap?>(null)}
    LaunchedEffect(url) {if(url!=null) try {
        bitmap=withContext(Dispatchers.IO) {
            val c=URL(url).openConnection().apply {connectTimeout=10_000;readTimeout=15_000}
            c.getInputStream().use {BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply {inSampleSize=2})}
        }
    } catch(c:CancellationException) {throw c} catch(_:Exception) {}}
    Box(modifier.clip(RoundedCornerShape(20.dp)).background(Color(0xFF42392E)).clickable(onClick=onClick)) {
        bitmap?.let {Image(it.asImageBitmap(),null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)}
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent,Color.Black.copy(alpha=0.85f)))))
        Column(Modifier.align(Alignment.BottomStart).padding(16.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
            Text(title,color=Color.White,fontFamily=FontFamily.Serif,fontSize=17.sp)
            Text(subtitle,color=Color.White.copy(alpha=0.75f),fontSize=11.sp)
        }
    }
}
private data class FilmPage(val story:FilmStory,val episode:FilmEpisode?)
@OptIn(ExperimentalMaterial3Api::class)
@androidx.annotation.OptIn(UnstableApi::class)
@Composable private fun ShortsPlayer(selection: FilmSelection, prefs: SharedPreferences, onClose: () -> Unit) {
    val pages = remember(selection) {
        selection.stories.flatMap { story -> story.episodes.map { FilmPage(story, it) } + FilmPage(story, null) }
    }
    val startIndex = remember(selection) { pages.indexOfFirst { it.episode === selection.episode } }
    var index by remember(selection) { mutableIntStateOf(startIndex) }
    val page=pages[index];val episode=page.episode
    val context=LocalContext.current
    val activity=context as? Activity
    val player = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(AudioAttributes.DEFAULT, true)
        }
    }
    var playing by remember {mutableStateOf(true)}
    var controls by remember {mutableStateOf(true)}
    var controlsGeneration by remember {mutableIntStateOf(0)}
    var error by remember {mutableStateOf(false)}
    var loading by remember {mutableStateOf(true)}
    var position by remember {mutableIntStateOf(0)}
    var durationMillis by remember {mutableIntStateOf(1)}
    var favourite by remember(page.story.id) {mutableStateOf(prefs.getBoolean("film.favourite.${page.story.id}",false))}
    var liked by remember(episode?.id) {mutableStateOf(prefs.getBoolean("film.like.${episode?.id}",false))}
    var rating by remember(page.story.id) {mutableIntStateOf(prefs.getInt("film.rating.${page.story.id}",0))}
    var saving by remember {mutableStateOf(false)}
    var ratingError by remember {mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    val initialPosition = remember(selection) {
        if (selection.resume) prefs.getInt("film.position.${selection.episode.id}", 0).toLong() else 0L
    }
    var hasOpenedEpisode by remember { mutableStateOf(false) }
    fun persist() {
        if (episode != null && player.currentMediaItem?.mediaId == episode.id && player.currentPosition > 0) {
            prefs.edit().putInt("film.position.${episode.id}", player.currentPosition.toInt())
                .putLong("film.opened.${episode.id}", System.currentTimeMillis()).apply()
        }
    }
    fun move(target: Int) {
        if (target !in pages.indices || saving) return
        persist()
        player.pause()
        index = target
        playing = true
        controls = true
        controlsGeneration++
        error = false
        loading = true
        position = 0
        durationMillis = 1
        ratingError = false
    }
    fun rate(stars:Int) {
        if(saving)return
        rating=stars;saving=true;ratingError=false
        val key="film.feedback.${page.story.id}";val feedback=prefs.getString(key,null) ?: UUID.randomUUID().toString().also {prefs.edit().putString(key,it).apply()}
        scope.launch {try {check(shortsRequest("/ratings",JSONObject().put("storyID",page.story.id).put("feedbackID",feedback).put("rating",stars)).optBoolean("saved"));prefs.edit().putInt("film.rating.${page.story.id}",stars).apply()}
            catch(c:CancellationException) {throw c} catch(_:Exception) {ratingError=true} finally {saving=false}}
    }
    val persistLatest by rememberUpdatedState({persist()})
    DisposableEffect(player, activity) {
        val previous = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            persistLatest()
            player.release()
            if (previous != null) activity.requestedOrientation = previous
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        persist()
        player.pause()
        playing = false
        controls = true
    }
    val onEpisodeEnded by rememberUpdatedState {
        episode?.let { prefs.edit().putBoolean("film.done.${it.id}", true).apply() }
        move(index + 1)
    }
    DisposableEffect(player, index) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                loading = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) durationMillis = player.duration.toInt().coerceAtLeast(1)
                if (state == Player.STATE_ENDED && episode != null) onEpisodeEnded()
            }

            override fun onPlayerError(failure: PlaybackException) {
                error = true
                loading = false
                playing = false
                controls = true
            }
        }
        player.addListener(listener)
        if (episode == null) {
            player.clearMediaItems()
        } else {
            val item = MediaItem.Builder().setUri(episode.videoURL).setMediaId(episode.id).build()
            player.setMediaItem(item, if (hasOpenedEpisode) 0L else initialPosition)
            hasOpenedEpisode = true
            player.playWhenReady = playing
            player.prepare()
        }
        onDispose { player.removeListener(listener) }
    }
    LaunchedEffect(index, playing, loading, controlsGeneration) {
        if (playing && !loading) {
            delay(3_000)
            controls = false
        }
    }
    LaunchedEffect(index) {
        while (episode != null) {
            delay(500)
            if (player.currentMediaItem?.mediaId == episode.id) position = player.currentPosition.toInt()
        }
    }
    Dialog(onDismissRequest=onClose,properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)) {
        var drag by remember {mutableFloatStateOf(0f)}
        Box(Modifier.fillMaxSize().background(Color.Black).pointerInput(index) {
            detectHorizontalDragGestures(onDragStart={drag=0f},onDragEnd={if(kotlin.math.abs(drag)>80)move(index+if(drag<0)1 else -1)}) {change,amount->change.consume();drag+=amount}
        }) {
            AnimatedContent(index,transitionSpec={slideInHorizontally {if(targetState>initialState)it else -it} togetherWith slideOutHorizontally {if(targetState>initialState)-it else it}},label="Next episode") {activeIndex ->
                val activePage=pages[activeIndex]
                if(activePage.episode!=null) key(activeIndex) {
                    AndroidView(
                        factory = {
                            LayoutInflater.from(it).inflate(R.layout.shorts_video_player, null) as PlayerView
                        },
                        modifier = Modifier.fillMaxSize(),
                        update = { view ->
                            view.player = player.takeIf { activeIndex == index }
                        },
                        onRelease = { it.player = null }
                    )
                } else Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF132D3D),Color(0xFF356E87)))).padding(24.dp),
                    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(16.dp,Alignment.CenterVertically)) {
                    Text("YOU FINISHED",color=Color.White.copy(alpha=0.6f),fontSize=10.sp,letterSpacing=2.sp)
                    Text(activePage.story.title,color=Color.White,fontFamily=FontFamily.Serif,fontSize=25.sp)
                    Text("Rate this series",color=Color.White.copy(alpha=0.8f),fontSize=13.sp)
                    Row {repeat(5) {star->TextButton(onClick={rate(star+1)},enabled=!saving) {Text(if(star<rating)"★" else "☆",color=Color(0xFFE1B973),fontSize=27.sp)}}}
                    if(saving) Text("Saving…",color=Color.White,fontSize=12.sp)
                    else if(ratingError) TextButton(onClick={rate(rating)}) {Text("Couldn’t save · Retry",color=Color.White)}
                    else if(rating>0) Text("Thank you for your rating",color=Color.White,fontSize=12.sp)
                    if(activeIndex<pages.lastIndex) TextButton(onClick={move(activeIndex+1)},enabled=activeIndex==index&&!saving) {Text("Continue to ${pages[activeIndex+1].story.title} →",color=Color.White)}
                    else TextButton(onClick=onClose) {Text("Back to Shorts",color=Color.White)}
                }
            }
            if(episode!=null) {
                Box(Modifier.fillMaxSize().clickable(enabled = !error) {playing=!playing;player.playWhenReady=playing;controls=true;controlsGeneration++})
                if(loading&&!error) CircularProgressIndicator(Modifier.align(Alignment.Center),color=Color.White,strokeWidth=2.dp)
                if(error) Column(Modifier.align(Alignment.Center).padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Text("This episode couldn’t play. Check your connection.",color=Color.White)
                    TextButton(onClick={playing=true;loading=true;error=false;player.playWhenReady=true;player.prepare()}) {Text("Try again",color=Color.White)}
                }
                if(controls||!playing) {
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(170.dp).background(Brush.verticalGradient(listOf(Color.Transparent,Color.Black.copy(alpha=0.8f)))))
                    Column(Modifier.align(Alignment.BottomStart).safeDrawingPadding().padding(start=38.dp,end=90.dp,bottom=28.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                        Text(page.story.title,color=Color.White.copy(alpha=0.8f),fontSize=12.sp)
                        Text(episode.title,color=Color.White,fontFamily=FontFamily.Serif,fontSize=21.sp)
                        Text("Ep. ${page.story.episodes.indexOf(episode)+1} of ${page.story.episodes.size}",color=Color.White.copy(alpha=0.7f),fontSize=11.sp)
                    }
                    Column(Modifier.align(Alignment.CenterEnd).safeDrawingPadding().padding(end=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        TextButton(onClick={liked=!liked;prefs.edit().putBoolean("film.like.${episode.id}",liked).apply()}) {Text(if(liked)"♥" else "♡",fontSize=26.sp,color=if(liked)Color(0xFFE75665) else Color.White)}
                        TextButton(onClick={favourite=!favourite;prefs.edit().putBoolean("film.favourite.${page.story.id}",favourite).apply()}) {Text(if(favourite)"★" else "☆",fontSize=26.sp,color=Color.White)}
                    }
                    Slider(value=position.toFloat().coerceIn(0f,durationMillis.toFloat()),onValueChange={position=it.toInt();player.seekTo(position.toLong());controlsGeneration++},
                        valueRange=0f..durationMillis.toFloat(),modifier=Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(horizontal=35.dp).height(24.dp),
                        thumb={},track={state->LinearProgressIndicator(progress={state.value/state.valueRange.endInclusive},modifier=Modifier.fillMaxWidth().height(2.dp),color=Color.White,trackColor=Color.White.copy(alpha=0.3f),drawStopIndicator={})})
                    if(!playing&&!error) Text("Ⅱ",color=Color.White,fontSize=36.sp,modifier=Modifier.align(Alignment.Center))
                }
                if(page.story.episodes.first()==episode && controls) Text("Swipe left for the next episode →",color=Color.White.copy(alpha=0.8f),fontSize=10.sp,modifier=Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(24.dp))
            }
            if(controls||!playing||episode==null) IconButton(onClick=onClose,modifier=Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(start=16.dp,top=8.dp).semantics {contentDescription="Back to Shorts"}) {AppGlyph(AppIcon.Back,Color.White)}
        }
    }
}
