package com.coderustlers.stillword

import androidx.compose.ui.text.font.FontFamily
import android.app.TimePickerDialog
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.text.DateFormat
import java.util.Calendar

@Composable
internal fun AndroidSettings(library:BibleLibrary,prefs:SharedPreferences,theme:String,onTheme:(String)->Unit,onBookmarks:()->Unit,onClose:()->Unit) {
    val context=LocalContext.current
    var page by rememberSaveable {mutableStateOf("Settings")}
    var fontSize by remember {mutableFloatStateOf(prefs.getFloat("font_size",DefaultReaderFontSize).coerceIn(22f,42f))}
    val subscription by Subscriptions.state.collectAsState()
    val reminder=remember {context.getSharedPreferences("onboarding_4_1",android.content.Context.MODE_PRIVATE)}
    var reminderEnabled by remember {mutableStateOf(reminder.getBoolean("reminder_enabled",false))}
    var hour by rememberSaveable {mutableIntStateOf(reminder.getInt("reminder_hour",9))}
    var minute by rememberSaveable {mutableIntStateOf(reminder.getInt("reminder_minute",0))}
    var notificationsAllowed by remember {mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled())}
    var notificationMessage by remember {mutableStateOf<String?>(null)}
    fun openLink(url:String) {runCatching {context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}}
    val enableReminder=rememberDailyReminder(hour,minute) {allowed ->
        notificationsAllowed=allowed;reminderEnabled=allowed
        notificationMessage=if(allowed) "Your daily reminder is on." else "Notifications are off. You can enable them in Android settings."
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {notificationsAllowed=NotificationManagerCompat.from(context).areNotificationsEnabled()}
    BackHandler(page!="Settings") {page="Settings"}
    HomePage(page,onClose) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
            if(page!="Settings") TextButton(onClick={page="Settings"},contentPadding=PaddingValues(0.dp)) {Text("‹ Settings",color=ReaderBrown)}
            when(page) {
                "Settings" -> HomeCard {
                    listOf("General","Contact and support","Subscription","Legal").forEachIndexed {index,title ->
                        SettingsRow(title) {page=title}
                        if(index<3) HorizontalDivider(color=ReaderLine)
                    }
                }
                "General" -> {
                    HomeEyebrow("APPEARANCE")
                    HomeCard {
                        Text("Theme",color=ReaderInk,fontSize=16.sp)
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            listOf("Light","Dark","System").forEach {value -> FilterChip(theme==value,onClick={onTheme(value)},label={Text(value,fontSize=12.sp)})}
                        }
                    }
                    HomeCard {
                        Text("Bible font size",color=ReaderInk,fontSize=16.sp)
                        Text("${fontSize.toInt()} pt",color=ReaderMuted,fontSize=12.sp)
                        Slider(fontSize,onValueChange={fontSize=it;prefs.edit().putFloat("font_size",it).apply()},valueRange=22f..42f,steps=9)
                        Text("Be still, and know that I am God.",fontFamily=FontFamily.Serif,fontSize=fontSize.sp,lineHeight=(fontSize*1.35f).sp,color=ReaderInk)
                    }
                    HomeCard {SettingsRow("Bible verse widget") {page="Bible verse widget"}}
                    HomeCard {SettingsRow("Notification settings") {page="Notifications"}}
                }
                "Bible verse widget" -> {
                    Text("Scripture, at a glance.",fontFamily=FontFamily.Serif,fontSize=24.sp,color=ReaderInk)
                    HomeCard {
                        Text("1. Touch and hold an empty area on your Home screen.",color=ReaderInk)
                        Text("2. Tap Widgets and find Stillword.",color=ReaderInk)
                        Text("3. Drag the daily verse widget onto your Home screen.",color=ReaderInk)
                        Text("4. Resize it to show more of the passage.",color=ReaderInk)
                    }
                    Text("The KJV verse changes each day and works offline. Android controls widget refresh timing. Tap to open the full verse in Stillword.",color=ReaderMuted,fontSize=14.sp,lineHeight=22.sp)
                }
                "Notifications" -> {
                    Text("A daily moment for Scripture.",fontFamily=FontFamily.Serif,fontSize=24.sp,color=ReaderInk)
                    Text("Choose when Stillword reminds you, even when the app is closed.",color=ReaderMuted,fontSize=14.sp,lineHeight=22.sp)
                    HomeCard {
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Text("Daily reminder",modifier=Modifier.weight(1f),color=ReaderInk)
                            Switch(checked=reminderEnabled && notificationsAllowed,onCheckedChange={enabled ->
                                if(enabled)enableReminder() else {
                                    reminderEnabled=false;reminder.edit().putBoolean("reminder_enabled",false).apply();DailyReminderReceiver.cancel(context)
                                }
                            })
                        }
                        val time=Calendar.getInstance().apply {set(Calendar.HOUR_OF_DAY,hour);set(Calendar.MINUTE,minute)}
                        SettingsRow("Reminder time",android.text.format.DateFormat.getTimeFormat(context).format(time.time)) {
                            TimePickerDialog(context,{_,h,m ->
                                hour=h;minute=m;reminder.edit().putInt("reminder_hour",h).putInt("reminder_minute",m).apply()
                                if(reminderEnabled)DailyReminderReceiver.schedule(context)
                            },hour,minute,android.text.format.DateFormat.is24HourFormat(context)).show()
                        }
                    }
                    notificationMessage?.let {Text(it,color=ReaderMuted,fontSize=13.sp)}
                    TextButton(onClick={runCatching {context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,context.packageName))}}) {Text("Open Android notification settings",color=ReaderBrown)}
                    Text("Android may adjust delivery times to save battery. Reminders resume after restarting your phone.",color=ReaderMuted,fontSize=12.sp,lineHeight=19.sp)
                }
                "Contact and support" -> {
                    Text("We’re here to help.",fontFamily=FontFamily.Serif,fontSize=24.sp,color=ReaderInk)
                    Text("Email contact@coderustlers.com. We usually respond pretty fast :)",color=ReaderMuted,fontSize=15.sp,lineHeight=22.sp)
                    HomeButton("Email us",onClick={runCatching {context.startActivity(Intent(Intent.ACTION_SENDTO,Uri.parse("mailto:contact@coderustlers.com")).putExtra(Intent.EXTRA_SUBJECT,"Stillword support"))}})
                }
                "Subscription" -> {
                    val entitlement=subscription.customerInfo?.entitlements?.active?.get(Subscriptions.ENTITLEMENT_ID)
                    HomeCard {
                        HomeEyebrow("YOUR PLAN")
                        Text(when {entitlement!=null -> "Stillword Premium";subscription.referralAccess -> "Referral access";subscription.checking -> "Checking your plan…";else -> "No active subscription"},color=ReaderInk,fontFamily=FontFamily.Serif,fontSize=22.sp)
                        if(entitlement!=null) {
                            Text(entitlement.productIdentifier,color=ReaderMuted,fontSize=13.sp)
                            entitlement.expirationDate?.let {date ->Text("${if(entitlement.willRenew)"Renews" else "Access until"} ${DateFormat.getDateInstance(DateFormat.MEDIUM).format(date)}",color=ReaderMuted,fontSize=14.sp)}
                            Text(if(entitlement.willRenew)"Your subscription renews automatically through Google Play." else "Auto-renewal is off.",color=ReaderMuted,fontSize=12.sp)
                        } else if(subscription.referralAccess) Text("Access is enabled on this device. No Google Play subscription is active.",color=ReaderMuted,fontSize=13.sp)
                    }
                    HomeButton(if(subscription.busy)"Restoring…" else "Restore purchases",onClick={if(!subscription.busy)Subscriptions.restore()})
                    OutlinedButton(onClick={openLink("https://play.google.com/store/account/subscriptions?package=${context.packageName}")},modifier=Modifier.fillMaxWidth()) {Text("Manage or cancel subscription",color=ReaderBrown)}
                    subscription.message?.let {Text(it,color=ReaderMuted,fontSize=13.sp)}
                    Text("Google Play handles billing and cancellation. Canceling stops the next renewal; access continues through the paid period.",color=ReaderMuted,fontSize=12.sp,lineHeight=19.sp)
                }
                "Legal" -> HomeCard {
                    SettingsRow("Privacy policy") {openLink("https://coderustlers.com/apps/stillword/privacy/")}
                    HorizontalDivider(color=ReaderLine)
                    SettingsRow("Terms of service") {openLink("https://coderustlers.com/apps/stillword/terms/")}
                    HorizontalDivider(color=ReaderLine)
                    SettingsRow("Refund policy") {page="Refund policy"}
                    HorizontalDivider(color=ReaderLine)
                    SettingsRow("Copyright info") {page="Copyright info"}
                }
                "Refund policy" -> {
                    Text("Purchases through Google Play",fontFamily=FontFamily.Serif,fontSize=23.sp,color=ReaderInk)
                    Text("Google Play processes subscription payments and refund requests. Eligibility depends on your purchase and applicable consumer law. Canceling a subscription does not automatically request a refund.",color=ReaderMuted,fontSize=15.sp,lineHeight=22.sp)
                    HomeButton("Google Play refund help",onClick={openLink("https://support.google.com/googleplay/answer/2479637")})
                    Text("For help, email contact@coderustlers.com.",color=ReaderMuted)
                }
                "Copyright info" -> {
                    Text("Stillword · Code Rustlers",fontFamily=FontFamily.Serif,fontSize=23.sp,color=ReaderInk)
                    Text("App design and original content © Code Rustlers. All rights reserved.",color=ReaderMuted,fontSize=15.sp,lineHeight=22.sp)
                    Text("Bible text: King James Version (KJV) and World English Bible (WEB). Text is bundled for offline reading. Reading completion, bookmarks and notes are shared across translations on this device.",color=ReaderMuted,fontSize=15.sp,lineHeight=22.sp)
                    TextButton(onClick={openLink("https://ebible.org/web/")}) {Text("World English Bible source",color=ReaderBrown)}
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
@Composable
private fun SettingsRow(title:String,subtitle:String?=null,onClick:()->Unit) {
    TextButton(onClick=onClick,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),contentPadding=PaddingValues(vertical=7.dp)) {
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
            Text(title,color=ReaderInk,fontSize=15.sp)
            subtitle?.let {Text(it,color=ReaderMuted,fontSize=13.sp)}
        }
        AppGlyph(AppIcon.Next,ReaderMuted,Modifier.size(16.dp))
    }
}
