package com.coderustlers.stillword

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal data class VerseAnalysis(val explanation:String,val deeperStudy:String,val historicalContext:String,
    val originalLanguage:String,val application:String,val relatedVerseIDs:List<String>)

private class AnalysisHttpException(val status: Int) : Exception("Verse analysis returned HTTP $status")

internal suspend fun requestVerseAnalysis(verse: BibleVerse, translation: String): VerseAnalysis {
    try {
        return fetchVerseAnalysis(verse, translation)
    } catch (error: AnalysisHttpException) {
        if (error.status !in 502..504) throw error
    }
    delay(750)
    return fetchVerseAnalysis(verse, translation)
}

private suspend fun fetchVerseAnalysis(verse:BibleVerse,translation:String):VerseAnalysis=withContext(Dispatchers.IO) {
    require(BuildConfig.AI_BACKEND_TOKEN.isNotBlank())
    val connection=URL("https://biblescrollbackend-production.up.railway.app/v1/analysis").openConnection() as HttpURLConnection
    try {
        connection.requestMethod="POST";connection.connectTimeout=15_000;connection.readTimeout=45_000
        connection.useCaches=false;connection.doOutput=true
        connection.setRequestProperty("Authorization","Bearer ${BuildConfig.AI_BACKEND_TOKEN}")
        connection.setRequestProperty("Content-Type","application/json")
        connection.setRequestProperty("Cache-Control","no-store")
        connection.outputStream.use {it.write(JSONObject().put("verseID",verse.id).put("translation",translation).toString().toByteArray(Charsets.UTF_8))}
        val status = connection.responseCode
        if (status !in 200..299) throw AnalysisHttpException(status)
        val json=JSONObject(connection.inputStream.bufferedReader().use {it.readText()})
        fun field(key:String)=json.getString(key).trim().also {require(it.isNotBlank())}
        val refs=json.optJSONArray("relatedVerseIDs")
        VerseAnalysis(field("explanation"),field("deeperStudy"),field("historicalContext"),field("originalLanguage"),field("application"),
            if(refs==null)emptyList() else (0 until refs.length()).map {refs.getString(it)})
    } finally {connection.disconnect()}
}
@Composable
internal fun VerseAnalysisPage(verse:BibleVerse,library:BibleLibrary,onClose:()->Unit) {
    var attempt by remember {mutableIntStateOf(0)}
    var result by remember(verse.id, library.translation, attempt) { mutableStateOf<VerseAnalysis?>(null) }
    var failed by remember(verse.id, library.translation, attempt) { mutableStateOf(false) }
    var related by remember {mutableStateOf<String?>(null)}
    LaunchedEffect(verse.id,library.translation,attempt) {
        try {result=requestVerseAnalysis(verse,library.translation)}
        catch(cancelled:kotlinx.coroutines.CancellationException) {throw cancelled}
        catch(_:Exception) {failed=true}
    }
    HomePage("Verse analysis",onClose) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
            HomeEyebrow(library.translation)
            Text(verse.reference,fontFamily=FontFamily.Serif,fontSize=28.sp,color=ReaderInk)
            HomeCard {Text(verse.text,fontFamily=FontFamily.Serif,fontSize=19.sp,lineHeight=27.sp,color=ReaderInk)}
            when {
                failed -> Surface(color=Color(0xFFFFE9E5),shape=androidx.compose.foundation.shape.RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        Text("AI features aren’t available right now.",color=Color(0xFF973E34),fontSize=16.sp)
                        Text("Please check your connection and try again.",color=Color(0xFF973E34),fontSize=13.sp)
                        TextButton(onClick={attempt++}) {Text("Try again",color=Color(0xFF973E34))}
                    }
                }
                result==null -> Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {CircularProgressIndicator(Modifier.size(20.dp),color=ReaderBrown,strokeWidth=2.dp);Text("Preparing your study…",color=ReaderMuted)}
                else -> result?.let {analysis ->
                    listOf("Simple explanation" to analysis.explanation,"Deeper study" to analysis.deeperStudy,"Historical context" to analysis.historicalContext,
                        "Original language" to analysis.originalLanguage,"Apply it" to analysis.application).forEachIndexed {index,(title,body) ->
                        var expanded by remember(verse.id,title) {mutableStateOf(index==0)}
                        HomeCard {
                            TextButton(onClick={expanded=!expanded},contentPadding=PaddingValues(0.dp),modifier=Modifier.fillMaxWidth()) {
                                Text(title,fontSize=16.sp,color=ReaderInk,modifier=Modifier.weight(1f));Text(if(expanded)"−" else "+",color=ReaderBrown)
                            }
                            if(expanded) Text(body,fontFamily=FontFamily.Serif,fontSize=17.sp,lineHeight=25.sp,color=ReaderInk)
                        }
                    }
                    val references=analysis.relatedVerseIDs.distinct().mapNotNull {id->library.indexById[id]?.let {library.verses[it]}}
                    if(references.isNotEmpty()) {
                        HomeEyebrow("RELATED VERSES")
                        references.forEach {v -> OutlinedButton(onClick={related=v.id},modifier=Modifier.fillMaxWidth()) {Text(v.reference,color=ReaderBrown)}}
                    }
                    Text("AI-generated study. Interpretations may vary; read the surrounding passage and check important details.",fontSize=12.sp,lineHeight=18.sp,color=ReaderMuted)
                }
            }
            HomeEyebrow("READ IN CONTEXT")
            library.chapterVerses[verse.chapterId].orEmpty().filter {kotlin.math.abs(it.number-verse.number)<=2}.forEach {v ->
                Text("${v.number}  ${v.text}",fontFamily=FontFamily.Serif,fontSize=15.sp,lineHeight=22.sp,color=if(v.id==verse.id)ReaderInk else ReaderMuted)
            }
        }
    }
    library.indexById[related]?.let {index -> VerseAnalysisPage(library.verses[index],library,onClose={related=null})}
}
