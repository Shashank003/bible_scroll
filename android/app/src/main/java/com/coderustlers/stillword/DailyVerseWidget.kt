package com.coderustlers.stillword

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.GregorianCalendar

internal object WidgetNavigation {var verse by mutableStateOf<String?>(null)}
class DailyVerseWidget:AppWidgetProvider() {
    override fun onUpdate(context:Context,manager:AppWidgetManager,ids:IntArray) {update(context,manager,ids)}
    override fun onReceive(context:Context,intent:Intent) {
        super.onReceive(context,intent)
        if(intent.action in listOf(Intent.ACTION_DATE_CHANGED,Intent.ACTION_TIME_CHANGED,Intent.ACTION_TIMEZONE_CHANGED,Intent.ACTION_BOOT_COMPLETED)) {
            val manager=AppWidgetManager.getInstance(context)
            update(context,manager,manager.getAppWidgetIds(ComponentName(context,DailyVerseWidget::class.java)))
        }
    }
    private fun update(context:Context,manager:AppWidgetManager,ids:IntArray) {
        if(ids.isEmpty())return
        val pending=goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val library=BibleRepository(context).load("KJV")
                val verse=library.verses[dailyVerseIndex(GregorianCalendar(),library.verses.size)]
                ids.forEach {id ->
                    val intent=Intent(context,MainActivity::class.java).putExtra("widget_verse",verse.id).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    val open=PendingIntent.getActivity(context,id,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                    val views=RemoteViews(context.packageName,R.layout.daily_verse_widget).apply {
                        setTextViewText(R.id.widget_reference,"${verse.reference} · KJV")
                        setTextViewText(R.id.widget_verse,verse.text)
                        setOnClickPendingIntent(R.id.widget_root,open)
                    }
                    manager.updateAppWidget(id,views)
                }
            } catch(_:Exception) { /* Keep the last valid daily verse if a resource cannot be read. */ }
            finally {pending.finish()}
        }
    }
}
