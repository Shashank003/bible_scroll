package com.coderustlers.stillword

import androidx.compose.ui.text.font.FontFamily
import android.content.SharedPreferences
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.util.Calendar
import java.util.GregorianCalendar

internal data class DailyPrayer(val theme:String,val reference:String,val scripture:String,val prayer:String,val reflection:String)
@Composable
internal fun AndroidStillmode(prefs:SharedPreferences) {
    val context=LocalContext.current
    var prayers by remember {mutableStateOf<List<DailyPrayer>>(emptyList())}
    var failed by remember {mutableStateOf(false)}
    var today by remember {mutableStateOf(readingDate())}
    var completedDate by remember { mutableStateOf(prefs.getString("prayer.completed", null)) }
    val done = completedDate == today
    var praying by rememberSaveable {mutableStateOf(false)}
    var step by rememberSaveable {mutableIntStateOf(0)}
    var connected by remember { mutableStateOf(stillmodeConnected(context)) }
    var consent by remember { mutableStateOf(prefs.getBoolean(StillmodeConsentKey, false)) }
    var blocking by remember { mutableStateOf(prefs.getBoolean(StillmodeEnabledKey, false)) }
    var selectedApps by remember { mutableStateOf(prefs.getStringSet(StillmodeAppsKey, emptySet()).orEmpty().toSet()) }
    var showDisclosure by rememberSaveable { mutableStateOf(false) }
    var choosingApps by rememberSaveable { mutableStateOf(false) }
    var awaitingAccessibility by rememberSaveable { mutableStateOf(false) }
    val openSetupGuide: () -> Unit = {
        awaitingAccessibility = true
        context.startActivity(Intent(context, StillmodeSetupGuideActivity::class.java))
    }
    fun refreshDate() {
        val date = readingDate()
        if (date != today) {
            today = date
            praying = false
            step = 0
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refreshDate()
        connected = stillmodeConnected(context)
        completedDate = prefs.getString("prayer.completed", null)
        blocking = prefs.getBoolean(StillmodeEnabledKey, false)
        if (awaitingAccessibility) {
            awaitingAccessibility = false
            StillmodeSetupGuideActivity.closeFloatingGuide()
            if (connected && selectedApps.isEmpty()) {
                choosingApps = true
            }
        }
    }
    LaunchedEffect(Unit) {
        try {prayers=withContext(Dispatchers.IO) {
            val json=JSONArray(context.assets.open("stillmode-prayers.json").bufferedReader().use {it.readText()})
            (0 until json.length()).map {i->val d=json.getJSONObject(i);DailyPrayer(d.getString("theme"),d.getString("reference"),d.getString("scripture"),d.getString("prayer"),d.getString("reflection"))}
        }} catch(c:kotlinx.coroutines.CancellationException) {throw c} catch(_:Exception) {failed=true}
    }
    LaunchedEffect(today) {
        while (true) {
            val midnight = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            delay((midnight.timeInMillis - System.currentTimeMillis()).coerceIn(1L, 30_000L))
            refreshDate()
        }
    }
    val date=GregorianCalendar()
    val prayer=prayers.getOrNull(prayerIndex(date,prayers.size))
    val canPray = connected && consent && blocking && selectedApps.isNotEmpty()
    val needsReconnect = consent && !connected
    val pausedCount = if (canPray && !done) selectedApps.size else 0
    LaunchedEffect(canPray) {
        if (!canPray) {
            praying = false
            step = 0
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                Modifier.size(46.dp).background(
                    Brush.linearGradient(listOf(ReaderSoft, ReaderSurface)),
                    RoundedCornerShape(16.dp)
                ),
                contentAlignment = Alignment.Center
            ) {
                AppGlyph(AppIcon.Leaf, ReaderBrown, Modifier.size(23.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Stillmode", fontFamily = FontFamily.Serif, fontSize = 25.sp,
                    lineHeight = 30.sp, color = ReaderInk)
                Text("Daily prayer and app blocking", fontSize = 13.sp,
                    lineHeight = 18.sp, color = ReaderMuted)
            }
        }
        HomeCard {
            HomeEyebrow("STILLMODE STATUS")
            Text(when {
                needsReconnect -> "Accessibility disconnected"
                canPray && pausedCount == 1 -> "1 app paused"
                canPray && pausedCount > 1 -> "$pausedCount apps paused"
                canPray -> "Your apps are available"
                else -> "Set up Stillmode"
            }, fontFamily = FontFamily.Serif, fontSize = 21.sp, color = ReaderInk)
            Text(when {
                needsReconnect -> "Reconnect Android Accessibility to resume blocking your selected apps."
                !connected || !consent -> "Connect Android Accessibility to pause apps like Instagram and TikTok until you finish your daily prayer."
                !canPray -> "Choose the apps you want to block. Stillmode turns on when you save your selection."
                done -> "Today’s prayer is complete. Blocking resumes at midnight, local time."
                else -> "Today’s prayer is incomplete. Finish it to use your selected apps. Stillmode resets at midnight, local time."
            }, color = ReaderMuted, fontSize = 14.sp, lineHeight = 22.sp)
            when {
                needsReconnect -> HomeButton("Reconnect", openSetupGuide)
                !connected || !consent -> HomeButton("Connect Android Accessibility", { showDisclosure = true })
                else -> HomeButton(if (canPray) "Edit apps · ${selectedApps.size}" else "Choose apps", {
                    choosingApps = true
                })
            }
            if (blocking) TextButton(onClick = {
                prefs.edit().putBoolean(StillmodeEnabledKey, false).apply()
                blocking = false
            }) { Text("Turn off Stillmode", color = ReaderBrown) }
        }
        if (canPray) HomeCard {
            Image(painterResource(R.drawable.paywall_sunrise), contentDescription = null,
                modifier = Modifier.fillMaxWidth().aspectRatio(2.6f).clip(RoundedCornerShape(14.dp)),
                contentScale = ContentScale.Crop)
            HomeEyebrow("TODAY’S PRAYER")
            Text(prayer?.theme ?: if (failed) "Prayer unavailable" else "Preparing your prayer…",
                fontFamily = FontFamily.Serif, fontSize = 25.sp, lineHeight = 31.sp, color = ReaderInk)
            if (prayer != null) {
                Text(if (done) "✓ Prayer complete" else "${prayer.reference} · KJV",
                    color = if (done) Color(0xFF61915A) else ReaderMuted, fontSize = 13.sp)
                HomeButton(if (done) "Pray again" else "Begin today’s prayer", {
                    step = 0
                    praying = true
                })
            }
        }
    }
    if (showDisclosure) AlertDialog(
        onDismissRequest = { showDisclosure = false },
        title = { Text("How Stillmode uses Accessibility") },
        text = { Text("When Stillmode is active, Stillword uses Android Accessibility to detect which app opens, even when Stillword is closed. It uses the app’s identifier to show a pause screen for the apps you choose. Stillword does not read screen content, store app-opening history, or send this information off your device. You can turn Stillmode off anytime.") },
        confirmButton = { TextButton(onClick = {
            showDisclosure = false
            prefs.edit().putBoolean(StillmodeConsentKey, true).apply()
            consent = true
            if (connected) {
                choosingApps = true
            } else {
                openSetupGuide()
            }
        }) { Text("Agree and continue") } },
        dismissButton = { TextButton(onClick = { showDisclosure = false }) { Text("Not now") } }
    )
    if (choosingApps) {
        val apps by produceState<List<Pair<String, String>>?>(null) {
            value = withContext(Dispatchers.IO) { stillmodeApps(context) }
        }
        var draft by remember { mutableStateOf(selectedApps) }
        HomePage("Choose apps", onClose = { choosingApps = false }) {
            Text("Choose from your installed apps.", color = ReaderMuted, modifier = Modifier.padding(horizontal = 20.dp))
            LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp)) {
                when (val available = apps) {
                    null -> item { CircularProgressIndicator(Modifier.padding(16.dp)) }
                    else -> {
                        if (available.isEmpty()) item { Text("No eligible apps found.", Modifier.padding(vertical = 20.dp)) }
                        items(available, key = { it.first }) { (id, name) ->
                            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable {
                                draft = if (id in draft) draft - id else draft + id
                            }, verticalAlignment = Alignment.CenterVertically) {
                                Text(name, Modifier.weight(1f), color = ReaderInk)
                                Checkbox(checked = id in draft, onCheckedChange = null)
                            }
                        }
                    }
                }
            }
            if (apps != null) HomeButton("Save changes", {
                val available = apps.orEmpty().map { it.first }.toSet()
                selectedApps = draft.intersect(available)
                connected = stillmodeConnected(context)
                blocking = connected && consent && selectedApps.isNotEmpty()
                prefs.edit().putStringSet(StillmodeAppsKey, selectedApps)
                    .putBoolean(StillmodeEnabledKey, blocking).apply()
                choosingApps = false
            }, Modifier.padding(20.dp))
        }
    }
    if (canPray && praying && prayer != null) {
        val back: () -> Unit = { if (step in 1..2) step-- else praying = false }
        Dialog(onDismissRequest = back, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(
                Modifier.fillMaxSize().background(Brush.verticalGradient(
                    listOf(ReaderCream, ReaderSoft, ReaderCream)
                )).safeDrawingPadding()
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = back) { Text("‹ Back", color = ReaderBrown) }
                    Spacer(Modifier.weight(1f))
                    Row(
                        Modifier.clearAndSetSemantics {
                            contentDescription = if (step == 3) "Prayer complete" else "Step ${step + 1} of 3"
                        },
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        repeat(3) { index ->
                            Box(Modifier.size(20.dp, 3.dp).background(
                                if (index <= step) ReaderBrown else ReaderLine,
                                RoundedCornerShape(2.dp)
                            ))
                        }
                    }
                }
                AnimatedContent(
                    targetState = step,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                    transitionSpec = {
                        val motion = if (targetState == 3) {
                            scaleIn(tween(320), initialScale = 0.92f)
                        } else {
                            slideInVertically(tween(320)) { height ->
                                if (targetState > initialState) height / 16 else -height / 16
                            }
                        }
                        (fadeIn(tween(280, delayMillis = 70)) + motion) togetherWith fadeOut(tween(110))
                    },
                    label = "Prayer step"
                ) { page ->
                    Column(
                        Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                            .padding(horizontal = 28.dp, vertical = 20.dp)
                            .then(if (page == 3) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (page == 0) {
                            Image(painterResource(R.drawable.paywall_sunrise), contentDescription = null,
                                modifier = Modifier.fillMaxWidth().aspectRatio(2.5f).clip(RoundedCornerShape(22.dp)),
                                contentScale = ContentScale.Crop)
                        } else {
                            Box(Modifier.size(60.dp).background(ReaderSurface, RoundedCornerShape(24.dp)),
                                contentAlignment = Alignment.Center) {
                                AppGlyph(when (page) {
                                    1 -> AppIcon.Leaf
                                    2 -> AppIcon.Book
                                    else -> AppIcon.Check
                                }, if (page == 3) Color(0xFF477647) else ReaderBrown, Modifier.size(27.dp))
                            }
                        }
                        if (page == 0) HomeEyebrow("DAILY PRAYER")
                        Text(when (page) {
                            0 -> prayer.theme
                            1 -> "Today’s prayer"
                            2 -> "Take a moment to reflect"
                            else -> "Prayer complete"
                        }, color = ReaderInk, fontFamily = FontFamily.Serif, fontSize = 28.sp,
                            lineHeight = 34.sp, textAlign = TextAlign.Center)
                        if (page < 3) Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = ReaderSurface,
                            shape = RoundedCornerShape(24.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, ReaderLine)
                        ) {
                            Column(Modifier.padding(horizontal = 22.dp, vertical = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text(when (page) {
                                    0 -> "“${prayer.scripture}”"
                                    1 -> prayer.prayer
                                    else -> prayer.reflection
                                }, color = ReaderInk, fontFamily = FontFamily.Serif, fontSize = 19.sp,
                                    lineHeight = 29.sp, fontStyle = if (page == 0) FontStyle.Italic else FontStyle.Normal,
                                    textAlign = if (page == 0) TextAlign.Center else TextAlign.Start,
                                    modifier = Modifier.fillMaxWidth())
                                if (page == 0) Text("${prayer.reference} · KJV", color = ReaderBrown,
                                    fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
                            }
                        }
                        if (page == 2) {
                            Text("Take a quiet moment to pray in your own words.", color = ReaderMuted,
                                textAlign = TextAlign.Center, fontSize = 14.sp, lineHeight = 21.sp)
                        }
                        if (page == 3) {
                            Text("Your apps are available again until midnight.", color = ReaderMuted,
                                textAlign = TextAlign.Center, fontSize = 15.sp, lineHeight = 22.sp)
                        }
                    }
                }
                HomeButton(if (step == 3) "Done" else "Continue", {
                    if (step == 3) {
                        praying = false
                    } else if (readingDate() != today) {
                        refreshDate()
                    } else {
                        if (step == 2) {
                            prefs.edit().putString("prayer.completed", today).apply()
                            completedDate = today
                        }
                        step++
                    }
                }, Modifier.padding(horizontal = 24.dp, vertical = 16.dp))
            }
        }
    }
}
internal fun prayerIndex(date:Calendar,count:Int):Int {
    if(count==0)return 0
    val utc=java.util.TimeZone.getTimeZone("UTC")
    val day=GregorianCalendar(utc).apply {clear();set(date.get(Calendar.YEAR),date.get(Calendar.MONTH),date.get(Calendar.DAY_OF_MONTH))}
    val epoch=GregorianCalendar(utc).apply {clear();set(2026,Calendar.JANUARY,1)}
    return Math.floorMod((day.timeInMillis-epoch.timeInMillis)/86_400_000,count.toLong()).toInt()
}
