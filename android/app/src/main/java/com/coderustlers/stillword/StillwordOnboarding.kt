package com.coderustlers.stillword

import androidx.compose.ui.text.font.FontFamily
import android.app.TimePickerDialog
import android.content.Context
import android.net.Uri
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

private val Cream = Color(0xFFFFF7EC)
private val Brown = Color(0xFF793C1B)
private val Ink = Color(0xFF292421)
private val Muted = Color(0xFF877C73)
private val Night = Color(0xFF0B101B)

@Composable
fun StillwordOnboarding() {
    val context = LocalContext.current
    val subscription by Subscriptions.state.collectAsState()
    val prefs = remember { context.getSharedPreferences("onboarding_4_1", Context.MODE_PRIVATE) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    var questionIndex by rememberSaveable { mutableIntStateOf(0) }
    var launching by rememberSaveable { mutableStateOf(true) }
    var answer by rememberSaveable(questionIndex) { mutableStateOf(prefs.getString(readingQuestions[questionIndex].id, "") ?: "") }
    var signature by rememberSaveable { mutableStateOf(prefs.getString("signature", "") ?: "") }
    var drawnSignature by rememberSaveable { mutableStateOf(prefs.getString("drawn_signature", "") ?: "") }
    var hour by rememberSaveable { mutableIntStateOf(prefs.getInt("reminder_hour", 9)) }
    var minute by rememberSaveable { mutableIntStateOf(prefs.getInt("reminder_minute", 0)) }
    var reminderStatus by rememberSaveable { mutableStateOf("") }
    val requestReminder = rememberDailyReminder(hour, minute) { granted ->
        if (granted) { reminderStatus = ""; step = 12 }
        else reminderStatus = "Notifications are off. You can continue without a reminder."
    }
    fun back() {
        when (step) {
            6 -> if (questionIndex > 0) questionIndex-- else step = 5
            7 -> step = 6
            8 -> step = 6
            9 -> { questionIndex = readingQuestions.lastIndex; step = 6 }
            else -> if (step > 0) step--
        }
    }
    BackHandler(enabled = step > 0) { if (!subscription.busy) back() }
    LaunchedEffect(Unit) { delay(650); launching = false }
    if (launching) {
        Box(Modifier.fillMaxSize().background(Cream), contentAlignment = Alignment.Center) {
            Image(painterResource(R.drawable.stillword_logo), "Stillword", Modifier.size(100.dp).clip(RoundedCornerShape(24.dp)))
        }
        return
    }
    AnimatedContent(targetState = step, label = "Onboarding screen") { screen ->
        when (screen) {
            0 -> Page(dark = true, back = null, next = { step++ }) {
                Image(painterResource(R.drawable.onboarding_distraction), null,
                    Modifier.fillMaxWidth().heightIn(max = 390.dp))
                Eyebrow("MAKE ROOM FOR GOD", Color.White.copy(alpha = .55f))
                Headline("Social media addiction pulls you away from God", Color.White)
            }
            1 -> Page(dark = true, back = { back() }, next = { step++ }) {
                Eyebrow("A DIFFERENT KIND OF SCROLL", Color.White.copy(alpha = .55f))
                Headline("Turn scrolling\ninto Scripture.", Color.White)
                Body("One swipe. One verse. A moment to draw closer to God.", Color.White.copy(alpha = .65f))
            }
            2, 3, 4 -> {
                val titles = listOf("Every scroll feeds your soul.", "Reading the whole Bible is not impossible.", "Go deeper into every verse.")
                val subtitles = listOf("One verse at a time. A moment to draw closer to God.", "Pick a reading plan and follow it, one day at a time.", "Explore the meaning, discover the context, and understand how Scripture speaks to your life.")
                val videos = listOf(R.raw.onboarding_scripture, R.raw.onboarding_reading_plan, R.raw.onboarding_verse_study)
                Page(back = { back() }, next = { step++ }) {
                    Headline(titles[screen - 2])
                    Body(subtitles[screen - 2])
                    DemoVideo(videos[screen - 2])
                }
            }
            5 -> Page(back = { back() }, next = { step++ }) {
                Headline("Stillmode™ can block distracting apps until you read the Bible every day.")
                LockedSocialApps()
                Body("Choose which distractions to pause and make room for your daily prayer.")
                Body("Android app blocking will be connected separately. No apps are blocked during onboarding.")
            }
            6 -> {
                val question = readingQuestions[questionIndex]
                Page(back = { back() }, next = {
                    prefs.edit().putString(question.id, answer.trim()).apply()
                    if (question.id == "socialHours") step = 7
                    else if (questionIndex == readingQuestions.lastIndex) step = 8
                    else questionIndex++
                }, enabled = answer.isNotBlank()) {
                    LinearProgressIndicator(progress = { (questionIndex + 1f) / readingQuestions.size }, modifier = Modifier.fillMaxWidth(), color = Brown)
                    Eyebrow("${questionIndex + 1} OF ${readingQuestions.size}")
                    Headline(question.title)
                    if (question.id == "name") {
                        OutlinedTextField(value = answer, onValueChange = { answer = it.take(60) }, singleLine = true,
                            label = { Text("Your name") }, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp))
                    } else question.options.forEach { option ->
                        val selected = answer == option
                        Surface(onClick = { answer = option }, shape = RoundedCornerShape(19.dp),
                            color = if (selected) Color(0xFFF0DFCC) else Color.White,
                            border = androidx.compose.foundation.BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Brown else Color(0xFFE9DED2))) {
                            Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(option, Modifier.weight(1f), color = Ink, fontSize = 15.sp)
                                Text(if (selected) "●" else "○", color = Brown, fontSize = 21.sp)
                            }
                        }
                    }
                }
            }
            7 -> {
                val option = prefs.getString("socialHours", "")
                val years = listOf(5, 10, 15, 20).getOrElse(readingQuestions[1].options.indexOf(option)) { 5 }
                val number by animateFloatAsState(years.toFloat(), label = "Screen time comparison")
                Page(back = { back() }, next = { questionIndex++; step = 6 }) {
                    Text("🤯", fontSize = 72.sp)
                    Headline("At this rate you are going to spend")
                    Eyebrow("ESTIMATE OVER 60 YEARS")
                    Text("${number.toInt()} years", color = Brown, fontSize = 55.sp, fontWeight = FontWeight.Bold)
                    Body("on your phone")
                }
            }
            8 -> PreferencesLoading(prefs) { step = 9 }
            9 -> Page(back = { back() }, next = { step++ }) {
                Text("🕊️", fontSize = 74.sp)
                Body("You can choose how you spend your time.")
                Headline("Make more time\nfor God.", Brown)
                Body("Start with ${prefs.getString("duration", "a few minutes a day")} for Scripture and prayer.")
            }
            10 -> Page(back = { back() }, next = { step++ }) {
                Text("📖", fontSize = 74.sp)
                Headline("You could read the entire Bible in 30 days.")
                Body("If you traded your screen time for Scripture time.")
            }
            11 -> Page(back = { back() }, next = {
                prefs.edit().putInt("reminder_hour", hour).putInt("reminder_minute", minute).apply()
                requestReminder()
            }, button = "Enable daily reminder", secondary = "Not now", secondaryAction = { step++ }) {
                Text("🔔", fontSize = 60.sp)
                Headline("A little Scripture,\nevery day.")
                Body("Choose a quiet moment. We’ll send you a gentle reminder.")
                Surface(onClick = { TimePickerDialog(context, { _, h, m -> hour = h; minute = m }, hour, minute, false).show() },
                    shape = RoundedCornerShape(24.dp), color = Color.White) {
                    Column(Modifier.fillMaxWidth().padding(25.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Eyebrow("YOUR DAILY MOMENT")
                        Text("%02d:%02d".format(hour, minute), fontSize = 34.sp, color = Brown, modifier = Modifier.padding(top = 14.dp))
                        Body("Tap to change the time")
                    }
                }
                if (reminderStatus.isNotEmpty()) Body(reminderStatus)
            }
            12 -> Page(back = { back() }, next = {
                prefs.edit().putString("signature", signature.trim()).putString("drawn_signature", drawnSignature).putLong("pledge_date", System.currentTimeMillis()).apply()
                step++
            }, button = "Continue", enabled = signature.isNotBlank() || drawnSignature.count { it == ';' } >= 3) {
                Headline("Make your commitment")
                Body("“Commit thy works unto the LORD, and thy thoughts shall be established.”\n\nProverbs 16:3 · KJV")
                Surface(shape = RoundedCornerShape(26.dp), color = Color.White) {
                    Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        Eyebrow("MY COMMITMENT")
                        Text("I, ${prefs.getString("name", "")}, will use Stillword to put God first every day, and read the Bible before I scroll.", color = Ink, fontSize = 19.sp, lineHeight = 27.sp)
                        SignaturePad(drawnSignature) { drawnSignature = it }
                        OutlinedTextField(value = signature, onValueChange = { signature = it.take(100) }, label = { Text("Type your signature") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Text(DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date()), color = Muted, fontSize = 13.sp)
                    }
                }
            }
            13 -> Page(back = { back() }, next = { step++ }) {
                Headline("Read the Bible\nevery day with Stillword")
                AppStoreRanking()
                Reviews()
            }
            else -> SubscriptionPaywall(back = { back() })
        }
    }
}

@Composable
private fun Page(dark: Boolean = false, back: (() -> Unit)?, next: (() -> Unit)?, button: String = "Continue",
                 enabled: Boolean = true, secondary: String? = null, secondaryAction: (() -> Unit)? = null,
                 content: @Composable ColumnScope.() -> Unit) {
    val foreground = if (dark) Color.White else Ink
    Column(Modifier.fillMaxSize().background(if (dark) Night else Cream).safeDrawingPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (back != null) TextButton(onClick = back, modifier = Modifier.size(48.dp)) { Text("‹", color = foreground, fontSize = 29.sp) }
            Spacer(Modifier.weight(1f))
            Text("STILLWORD", color = foreground.copy(alpha = .4f), letterSpacing = 3.sp, fontSize = 10.sp, modifier = Modifier.padding(end = 16.dp))
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterVertically), content = content)
        if (next != null) {
            Button(onClick = next, enabled = enabled, shape = RoundedCornerShape(19.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Brown, disabledContainerColor = Color(0xFFEAD9C9)),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 26.dp).height(52.dp)) {
                Text(button, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text("  →", fontSize = 20.sp)
            }
        }
        if (secondary != null && secondaryAction != null) TextButton(onClick = secondaryAction, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text(secondary, color = Muted) }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun Headline(text: String, color: Color = Ink) = Text(text, color = color, fontSize = 28.sp,
    fontWeight = FontWeight.Bold, lineHeight = 34.sp, textAlign = TextAlign.Center)
@Composable
private fun Body(text: String, color: Color = Muted) = Text(text, color = color, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
@Composable
private fun Eyebrow(text: String, color: Color = Brown) = Text(text, color = color, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)

@Composable
private fun DemoVideo(resource: Int) {
    val context = LocalContext.current
    val lifecycle = (context as ComponentActivity).lifecycle
    var view by remember { mutableStateOf<VideoView?>(null) }
    AndroidView(factory = { VideoView(it).apply {
        setVideoURI(Uri.parse("android.resource://${it.packageName}/$resource"))
        setOnPreparedListener { player -> player.isLooping = true; player.setVolume(0f, 0f); start() }
        view = this
    } }, modifier = Modifier.width(210.dp).height(400.dp).clip(RoundedCornerShape(26.dp)).background(Color.Black))
    DisposableEffect(resource, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) view?.pause()
            if (event == Lifecycle.Event.ON_RESUME) view?.start()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); view?.stopPlayback() }
    }
}

@Composable
private fun PreferencesLoading(prefs: android.content.SharedPreferences, next: () -> Unit) {
    var percent by rememberSaveable { mutableIntStateOf(0) }
    val lifecycle = (LocalContext.current as ComponentActivity).lifecycle
    var active by remember { mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ -> active = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(active) {
        if (active) {
            while (percent < 100) { delay(70); percent++ }
            delay(200); next()
        }
    }
    Page(back = null, next = null) {
        Box(Modifier.size(170.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxSize(), color = Brown, strokeWidth = 7.dp)
            Text("$percent%", fontSize = 29.sp, fontWeight = FontWeight.Bold, color = Brown)
        }
        Headline("Preparing your reading preferences")
        listOf("goal", "duration", "content").forEach { key -> prefs.getString(key, null)?.let { Body(it) } }
    }
}

@Composable
private fun Reviews() {
    val reviews = listOf(
        "Kevin" to "It's such a simple idea, but it makes a huge difference. Instead of scrolling through random content, I'm spending more time with God's Word.",
        "Mark" to "Honestly, this is the first Bible app I've been able to stick with. It makes reading Scripture feel so simple and natural.",
        "Sydney" to "I used to spend so much time mindlessly scrolling. Now I actually look forward to opening my phone and reading a few Bible verses.",
        "Jason" to "I love how easy it is to discover new verses. Sometimes I come across exactly what I needed to hear that day."
    )
    reviews.forEach { (name, quote) ->
        Surface(color = Color.White, shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("★★★★★", color = Color(0xFFD88A22), letterSpacing = 3.sp)
                Text(quote, color = Ink, fontSize = 16.sp, lineHeight = 24.sp)
                Text(name, color = Muted, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun SignaturePad(value: String, changed: (String) -> Unit) {
    val latest = rememberUpdatedState(value)
    Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(18.dp)).background(Cream)) {
        if (value.isEmpty()) Text("Sign here with your finger", color = Muted, fontSize = 14.sp, modifier = Modifier.align(Alignment.Center))
        Canvas(Modifier.fillMaxSize().pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { point -> changed(latest.value + "|${point.x / size.width},${point.y / size.height};") },
                onDrag = { change, _ ->
                    change.consume()
                    val point = change.position
                    changed(latest.value + "${point.x / size.width},${point.y / size.height};")
                }
            )
        }) {
            value.split("|").forEach { stroke ->
                val points = stroke.split(";").mapNotNull { point ->
                    val coordinates = point.split(",")
                    val x = coordinates.getOrNull(0)?.toFloatOrNull()
                    val y = coordinates.getOrNull(1)?.toFloatOrNull()
                    if (x != null && y != null) Offset(x * size.width, y * size.height) else null
                }
                points.zipWithNext().forEach { (from, to) -> drawLine(Brown, from, to, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round) }
            }
        }
        if (value.isNotEmpty()) TextButton(onClick = { changed("") }, modifier = Modifier.align(Alignment.TopEnd)) { Text("Clear") }
    }
}

@Composable
private fun AppStoreRanking() {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(25.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFF5E7D5), Color(0xFFFFFAF2))))
            .border(1.dp, Color(0xFFE8D6BF), RoundedCornerShape(25.dp)).padding(vertical = 23.dp, horizontal = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("TRENDING GLOBALLY", color = Brown.copy(alpha = .75f), fontSize = 10.sp,
            letterSpacing = 2.5.sp, fontWeight = FontWeight.SemiBold)
        Text("#9", color = Brown, fontSize = 54.sp, lineHeight = 60.sp,
            fontFamily = FontFamily.Serif, fontWeight = FontWeight.Medium)
        Text("in Books", color = Ink, fontSize = 20.sp, fontFamily = FontFamily.Serif)
        Text("on the Apple App Store", color = Muted, fontSize = 12.sp, letterSpacing = .3.sp,
            modifier = Modifier.padding(top = 4.dp))
    }
}
