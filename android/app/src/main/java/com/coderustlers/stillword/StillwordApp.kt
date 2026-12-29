package com.coderustlers.stillword

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal data class ReaderPalette(val background: Color,val ink: Color,val brown: Color,val muted: Color,val line: Color,val surface: Color)
internal val LocalReaderPalette = staticCompositionLocalOf { ReaderPalette(Color(0xFFF7F3ED),Color(0xFF382A20),Color(0xFF875632),Color(0xFF8E857B),Color(0xFFE8DBCE),Color(0xFFFFFCF7)) }
internal const val DefaultReaderFontSize = 24f

internal val ReaderCream: Color @Composable get() = LocalReaderPalette.current.background
internal val ReaderInk: Color @Composable get() = LocalReaderPalette.current.ink
internal val ReaderBrown: Color @Composable get() = LocalReaderPalette.current.brown
internal val ReaderMuted: Color @Composable get() = LocalReaderPalette.current.muted
internal val ReaderLine: Color @Composable get() = LocalReaderPalette.current.line
internal val ReaderSurface: Color @Composable get() = LocalReaderPalette.current.surface
internal val ReaderSoft: Color @Composable get() = if(LocalReaderPalette.current.background==Color(0xFF191613)) Color(0xFF33291F) else Color(0xFFF0E5D8)
private enum class MainTab(val title: String, val icon: AppIcon) {
    Home("Home", AppIcon.Home), Shorts("Shorts", AppIcon.Shorts),
    Reading("Daily Reading", AppIcon.Sun), Stillmode("Stillmode", AppIcon.Leaf), Bible("The Bible", AppIcon.Book)
}

@Composable
internal fun StillwordApp(openStillmode: Boolean, onStillmodeOpened: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(MainTab.Home) }
    LaunchedEffect(openStillmode) {
        if (openStillmode) {
            tab = MainTab.Stillmode
            onStillmodeOpened()
        }
    }
    var readerLaunch by remember {mutableIntStateOf(0)}
    val context = LocalContext.current
    val repository = remember { BibleRepository(context) }
    val prefs = remember { context.getSharedPreferences("bible_reader", android.content.Context.MODE_PRIVATE) }
    val readingStore=rememberReadingStore(prefs)
    var translation by rememberSaveable { mutableStateOf(prefs.getString("translation", "KJV") ?: "KJV") }
    var library by remember { mutableStateOf<BibleLibrary?>(null) }
    LaunchedEffect(library,WidgetNavigation.verse) {
        WidgetNavigation.verse?.let {id ->if(library?.indexById?.containsKey(id)==true) {
            prefs.edit().putString("verse",id).apply();readerLaunch++;tab=MainTab.Bible;WidgetNavigation.verse=null
        }}
    }
    var loadingError by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(translation, retry) {
        loadingError = false
        try {
            val loaded = repository.load(translation)
            readingStore.load(loaded)
            library = loaded
            prefs.edit().putString("translation", translation).apply()
        } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
        catch (_: Exception) { loadingError = true }
    }
    var theme by rememberSaveable { mutableStateOf(prefs.getString("theme", "System") ?: "System") }
    val dark = theme == "Dark" || (theme == "System" && androidx.compose.foundation.isSystemInDarkTheme())
    val palette = if(dark) ReaderPalette(Color(0xFF191613),Color(0xFFF3E8D9),Color(0xFFD5AD83),Color(0xFFB1A79A),Color(0xFF443B32),Color(0xFF25201B)) else LocalReaderPalette.current
    CompositionLocalProvider(LocalReaderPalette provides palette) {
    MaterialTheme(colorScheme=if(dark) darkColorScheme(primary=palette.brown,background=palette.background,surface=palette.surface,onSurface=palette.ink) else lightColorScheme(primary=palette.brown,background=palette.background,surface=palette.surface,onSurface=palette.ink)) {
    Column(Modifier.fillMaxSize().background(ReaderCream).safeDrawingPadding()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            // Reader location is persisted before a tab switch and restored on return.
            val loaded = library
            if (tab == MainTab.Bible) {
                if (loaded != null && loaded.translation == translation) {
                    key(loaded.translation,readerLaunch) {
                        AndroidBibleReader(loaded, prefs, onTranslation = { translation = it })
                    }
                } else Column(Modifier.align(Alignment.Center).padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (loadingError) {
                        Text("We couldn’t open this Bible.", color = ReaderInk)
                        Text("Please try again. No internet connection is needed.", color = ReaderMuted, textAlign = TextAlign.Center)
                        OutlinedButton(onClick = { retry++ }) { Text("Try again") }
                    } else {
                        CircularProgressIndicator(color = ReaderBrown, modifier = Modifier.size(26.dp), strokeWidth = 2.dp)
                        Text("Opening your Bible…", color = ReaderMuted)
                    }
                }
            } else if(tab == MainTab.Home && loaded != null && loaded.translation == translation) {
                AndroidHome(loaded,prefs,theme,onTheme={ theme=it; prefs.edit().putString("theme",it).apply() },
                    onRead={ id -> prefs.edit().putString("verse",id).apply();readerLaunch++; tab=MainTab.Bible })
            } else if(tab == MainTab.Reading && loaded != null && loaded.translation == translation) {
                DailyReadingScreen(loaded,readingStore,prefs.getFloat("font_size",DefaultReaderFontSize).coerceIn(22f,42f))
            } else if(tab == MainTab.Home || tab == MainTab.Reading) {
                CircularProgressIndicator(Modifier.align(Alignment.Center),color=ReaderBrown)
                if(loadingError) TextButton(onClick={retry++},modifier=Modifier.align(Alignment.BottomCenter)) { Text("Try again") }
            } else if(tab==MainTab.Stillmode) AndroidStillmode(prefs)
            else AndroidShorts(prefs)
        }
        Surface(Modifier.fillMaxWidth().padding(start=12.dp, end=12.dp, top=6.dp, bottom=8.dp),
            shape = RoundedCornerShape(30.dp), color = ReaderSurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, ReaderLine), shadowElevation = 3.dp) {
            Row(Modifier.padding(5.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                MainTab.entries.forEach { item ->
                    val selected = item == tab
                    Surface(onClick = { tab = item }, modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(25.dp), color = if (selected) ReaderBrown.copy(alpha=0.15f) else Color.Transparent) {
                        Column(Modifier.heightIn(min=50.dp).padding(horizontal=2.dp, vertical=6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box {
                                AppGlyph(item.icon, if (selected) ReaderBrown else ReaderMuted, Modifier.size(20.dp))
                                val plan=readingStore.active
                                if(item==MainTab.Reading && plan!=null && !readingStore.progress(plan).doneToday(readingStore.today) && readingStore.progress(plan).completed<plan.days) {
                                    Box(Modifier.align(Alignment.BottomCenter).offset(y=4.dp).width(12.dp).height(3.dp)
                                        .clip(RoundedCornerShape(3.dp)).background(ReaderBrown))
                                }
                            }
                            Text(item.title, color = if(selected) ReaderBrown else ReaderMuted,
                                fontSize = 10.sp, lineHeight = 12.sp, maxLines = 2, textAlign = TextAlign.Center,
                                fontWeight = if(selected) FontWeight.SemiBold else FontWeight.Normal)
                        }
                    }
                }
            }
        }
        library?.takeIf {it.translation==translation}?.let {loaded -> DailyReadingHost(loaded,readingStore,prefs.getFloat("font_size",DefaultReaderFontSize))}
    }
}

    }
    }

@Composable
internal fun ShortsComingSoon() {
    val background = Brush.verticalGradient(listOf(ReaderCream, ReaderSoft, ReaderCream))
    Box(Modifier.fillMaxSize().background(background).padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 420.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(1.65f).clip(RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.paywall_sunrise), contentDescription = null,
                    modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                Box(Modifier.size(54.dp).background(Color(0xFF302219).copy(alpha = 0.78f), RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center) {
                    AppGlyph(AppIcon.Shorts, Color(0xFFFFF3E1), Modifier.size(24.dp))
                }
            }
            Text("Coming soon", color = ReaderBrown, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp)
            Text("Watch the Bible,\nstory by story.", fontFamily = FontFamily.Serif, fontSize = 30.sp,
                lineHeight = 36.sp, color = ReaderInk, textAlign = TextAlign.Center)
        }
    }
}
