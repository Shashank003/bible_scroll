package com.coderustlers.stillword

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.models.Period
import com.revenuecat.purchases.models.SubscriptionOption
import java.text.NumberFormat
import java.util.Currency

private val PaywallBlack = Color(0xFF090909)
private val PaywallGold = Color(0xFFE8A848)
private val PaywallMuted = Color(0xFFBEBBB7)

// Package labels are dashboard metadata. The real Google Play period determines the plan.
private fun Package.annual() = product.defaultOption?.billingPeriod?.let {
    it.unit == Period.Unit.YEAR && it.value == 1
} == true

@Composable
fun SubscriptionPaywall(back: () -> Unit) {
    val state by Subscriptions.state.collectAsState()
    val activity = LocalContext.current as Activity
    val uri = LocalUriHandler.current
    val plans = state.offering?.availablePackages.orEmpty()
        .filter { plan -> plan.product.defaultOption?.billingPeriod?.let {
            (it.unit == Period.Unit.YEAR && it.value == 1) ||
                (it.unit == Period.Unit.WEEK && it.value == 1)
        } == true }
        .distinctBy { it.product.defaultOption?.id }
        .sortedBy { if (it.annual()) 0 else 1 }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var rescue by rememberSaveable { mutableStateOf(false) }
    var showReferral by rememberSaveable { mutableStateOf(false) }
    var code by rememberSaveable { mutableStateOf("") }
    var codeError by rememberSaveable { mutableStateOf(false) }
    val selected = if (rescue) state.rescuePackage
        else plans.firstOrNull { it.identifier == selectedId } ?: plans.firstOrNull()
    val option = selected?.product?.defaultOption
    val regularAnnual = plans.firstOrNull { it.annual() }
    LaunchedEffect(Unit) { Subscriptions.refresh() }
    BackHandler {
        if (!state.busy) { if (rescue) rescue = false else back() }
    }
    MaterialTheme(colorScheme = darkColorScheme(primary = PaywallGold,
        background = PaywallBlack, surface = Color(0xFF202020), onSurface = Color.White)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(PaywallBlack)) {
            val heroHeight = (maxHeight * 0.47f).coerceIn(250.dp, 430.dp)
            if (state.hasAccess) {
                Column(Modifier.fillMaxSize().safeDrawingPadding().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterVertically)) {
                    Image(painterResource(R.drawable.stillword_logo), null, Modifier.size(100.dp))
                    Text("Your access is unlocked", color = Color.White, fontSize = 26.sp,
                        textAlign = TextAlign.Center)
                    Text(if (state.referralAccess) "Your referral code is active on this device."
                        else "Your Google Play subscription is connected to Stillword.",
                        color = PaywallMuted, textAlign = TextAlign.Center)
                    Text("The Android reading experience is the next part to connect.",
                        color = PaywallMuted, textAlign = TextAlign.Center)
                    if (state.isPremium) TextButton(onClick = {
                        uri.openUri("https://play.google.com/store/account/subscriptions?package=com.coderustlers.stillword")
                    }) { Text("Manage subscription") }
                }
            } else {
                if (rescue) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                    listOf(Color(0xFF0B212E), Color(0xFF306E91), Color(0xFF73A1BA)))))
                Column(Modifier.fillMaxSize()) {
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        if (!rescue) {
                            Box(Modifier.fillMaxWidth().height(heroHeight)) {
                                Image(painterResource(R.drawable.paywall_jesus), null,
                                    Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                                    alignment = Alignment.TopCenter)
                                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                                    0f to Color.Transparent, 0.48f to Color.Transparent,
                                    0.80f to PaywallBlack.copy(alpha = 0.65f), 1f to PaywallBlack)))
                                CloseButton(!state.busy, Modifier.statusBarsPadding().padding(12.dp)) { rescue = true }
                            }
                        } else {
                            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp)) {
                                CloseButton(!state.busy) { rescue = false }
                            }
                            Text("🕊", fontSize = 66.sp, modifier = Modifier.padding(vertical = 20.dp))
                        }
                        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp)
                            .offset(y = if (rescue) 0.dp else (-48).dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(if (rescue) "Make room for faith,\nat a special price."
                                else "Watch the Bible. Build your faith.",
                                color = if (rescue) PaywallGold else Color.White,
                                fontSize = if (rescue) 28.sp else 21.sp,
                                lineHeight = if (rescue) 35.sp else 27.sp,
                                fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            if (rescue) {
                                Text("Keep growing in the Word with annual access to Stillword.",
                                    color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center)
                                if (selected != null) RescueCard(selected, regularAnnual)
                                else Text("This annual offer isn’t available right now.",
                                    color = PaywallMuted, textAlign = TextAlign.Center)
                            } else {
                                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Benefit("▷", "Bible movies, story by story")
                                    Benefit("♧", "Make room for prayer with Stillmode")
                                    Benefit("▤", "Read Scripture one verse at a time")
                                    Benefit("▣", "A daily verse on your screen")
                                }
                                // Reviews and rating claims can be added once verified for this listing.
                                plans.forEach { plan ->
                                    PlanCard(plan, plan == selected, !state.busy) { selectedId = plan.identifier }
                                }
                            }
                            if (state.loadingPlans && selected == null) {
                                CircularProgressIndicator(Modifier.size(26.dp), color = PaywallGold)
                            }
                            if (!rescue && !state.loadingPlans && plans.isEmpty()) {
                                Text("Plans aren’t available right now.", color = PaywallMuted)
                            }
                            if (!rescue && !state.loadingPlans && plans.none { !it.annual() }) {
                                Text("The weekly plan isn’t available from Google Play yet.",
                                    color = PaywallMuted, fontSize = 12.sp, textAlign = TextAlign.Center)
                            }
                            state.message?.let { Text(it, color = Color(0xFFFFA99B),
                                fontSize = 13.sp, textAlign = TextAlign.Center) }
                            if (selected == null && !state.loadingPlans) TextButton(onClick = { Subscriptions.refresh() }) {
                                Text("Try again")
                            }
                            TextButton(onClick = { showReferral = true }, enabled = !state.busy) {
                                Text("Use referral code", color = PaywallGold)
                            }
                        }
                    }
                    Column(Modifier.fillMaxWidth().background(if (rescue) Color.Transparent else PaywallBlack)
                        .navigationBarsPadding().padding(horizontal = 22.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = { selected?.let { Subscriptions.purchase(activity, it) } },
                            enabled = selected != null && !state.busy && !state.checking,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PaywallGold, contentColor = PaywallBlack)) {
                            if (state.busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            else Text(if (option?.freePhase != null) "Start my free trial"
                                else if (rescue) "Start watching" else "Continue", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                        option?.let { Text(it.billingSummary(), color = PaywallMuted,
                            fontSize = 11.sp, lineHeight = 15.sp, textAlign = TextAlign.Center) }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            TextButton(onClick = { Subscriptions.restore() }, enabled = !state.busy) { Text("Restore", fontSize = 12.sp) }
                            TextButton(onClick = { uri.openUri("https://coderustlers.com/apps/stillword/terms/") }) { Text("Terms", fontSize = 12.sp) }
                            TextButton(onClick = { uri.openUri("https://coderustlers.com/apps/stillword/privacy/") }) { Text("Privacy", fontSize = 12.sp) }
                        }
                    }
                }
            }
        }
        if (showReferral) AlertDialog(
            onDismissRequest = { showReferral = false },
            title = { Text("Use referral code") },
            text = { OutlinedTextField(value = code, onValueChange = { code = it; codeError = false },
                label = { Text("Referral code") }, singleLine = true, isError = codeError,
                supportingText = { if (codeError) Text("That code isn’t valid. Please try again.") },
                shape = RoundedCornerShape(16.dp)) },
            confirmButton = { TextButton(onClick = {
                if (Subscriptions.redeemReferralCode(code)) showReferral = false else codeError = true
            }, enabled = code.isNotBlank()) { Text("Apply") } },
            dismissButton = { TextButton(onClick = { showReferral = false }) { Text("Cancel") } })
    }
}

@Composable
private fun CloseButton(enabled: Boolean, modifier: Modifier = Modifier, close: () -> Unit) {
    FilledIconButton(onClick = close, enabled = enabled, modifier = modifier.size(44.dp),
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.Black.copy(alpha = 0.3f))) {
        Text("×", color = Color.White, fontSize = 27.sp)
    }
}

@Composable
private fun Benefit(symbol: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(symbol, color = PaywallGold, fontSize = 20.sp, modifier = Modifier.width(24.dp))
        Text(text, color = PaywallMuted, fontSize = 14.sp)
    }
}

@Composable
private fun PlanCard(plan: Package, selected: Boolean, enabled: Boolean, choose: () -> Unit) {
    val option = plan.product.defaultOption ?: return
    val phase = option.fullPricePhase ?: return
    Surface(onClick = choose, enabled = enabled, modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp), color = Color.White.copy(alpha = if (selected) 0.14f else 0.06f),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) PaywallGold else Color.White.copy(alpha = 0.3f))) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = PaywallGold))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (plan.annual()) "Annual plan" else "Weekly plan", color = Color.White,
                    fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                if (plan.annual()) Text("${phase.price.formatted} / year", color = PaywallMuted, fontSize = 11.sp)
                option.freePhase?.let { Text("${it.billingPeriod.label()} free trial", color = PaywallGold, fontSize = 12.sp) }
            }
            Text(option.weeklyPrice(), color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun RescueCard(plan: Package, regular: Package?) {
    val option = plan.product.defaultOption ?: return
    val phase = option.fullPricePhase ?: return
    val regularPhase = regular?.product?.defaultOption?.fullPricePhase
    val discount = regularPhase?.takeIf { it.price.currencyCode == phase.price.currencyCode &&
        it.price.amountMicros > phase.price.amountMicros }?.let {
        ((1.0 - phase.price.amountMicros.toDouble() / it.price.amountMicros) * 100).toInt()
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
        .background(Color.White.copy(alpha = 0.08f)).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(if (discount != null) "SAVE $discount% · Special price" else "Annual access",
            color = PaywallGold, fontWeight = FontWeight.SemiBold)
        Text(option.weeklyPrice(), color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text("(billed yearly at ${phase.price.formatted})", color = PaywallMuted, fontSize = 12.sp)
    }
}

private fun SubscriptionOption.weeklyPrice(): String {
    val phase = fullPricePhase ?: return ""
    if (phase.billingPeriod.unit == Period.Unit.WEEK && phase.billingPeriod.value == 1)
        return "${phase.price.formatted}/week"
    if (phase.billingPeriod.unit != Period.Unit.YEAR || phase.billingPeriod.value != 1)
        return "${phase.price.formatted}/${phase.billingPeriod.label()}"
    // Same 52-week comparison used for annual plans; the full charge remains visible.
    val formatter = NumberFormat.getCurrencyInstance().apply {
        currency = Currency.getInstance(phase.price.currencyCode)
    }
    return "${formatter.format(phase.price.amountMicros / 1_000_000.0 / 52.0)}/week"
}

internal fun Period.label(): String {
    val word = when (unit) {
        Period.Unit.DAY -> "day"
        Period.Unit.WEEK -> "week"
        Period.Unit.MONTH -> "month"
        Period.Unit.YEAR -> "year"
        else -> return iso8601
    }
    return "$value $word${if (value == 1) "" else "s"}"
}

private fun SubscriptionOption.billingSummary(): String {
    val phases = pricingPhases.map { phase ->
        val period = phase.billingPeriod.label()
        val cycles = phase.billingCycleCount ?: 0
        when {
            phase.price.amountMicros == 0L -> "Free for $period"
            cycles > 0 -> "${phase.price.formatted} every $period for $cycles billing period${if (cycles == 1) "" else "s"}"
            else -> "${phase.price.formatted} every $period"
        }
    }
    return phases.joinToString(", then ") + ". Renews automatically unless canceled. Cancel in Google Play."
}
