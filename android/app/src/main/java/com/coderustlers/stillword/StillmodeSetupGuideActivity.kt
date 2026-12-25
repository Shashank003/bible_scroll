package com.coderustlers.stillword

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Rational
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.lang.ref.WeakReference

class StillmodeSetupGuideActivity : ComponentActivity() {
    private var inPictureInPicture by mutableStateOf(false)
    private var video: VideoView? = null
    private var ready = false
    private var videoRatio = Rational(9, 16)
    private var playbackFailed by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activeGuide = WeakReference(this)
        setContent {
            MaterialTheme {
                Column(Modifier.fillMaxSize().background(Color.Black)
                    .then(if (inPictureInPicture) Modifier else Modifier.safeDrawingPadding())) {
                    if (!inPictureInPicture) {
                        TextButton(onClick = { finish() }) { Text("‹ Back", color = Color.White) }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        AndroidView(factory = { context ->
                            VideoView(context).apply {
                                video = this
                                setOnPreparedListener { player ->
                                    player.setVolume(0f, 0f)
                                    player.isLooping = true
                                    if (player.videoWidth > 0 && player.videoHeight > 0) {
                                        val ratio = player.videoWidth.toFloat() / player.videoHeight
                                        videoRatio = if (ratio in 0.42f..2.39f) {
                                            Rational(player.videoWidth, player.videoHeight)
                                        } else Rational(9, 16)
                                    }
                                    ready = true
                                    start()
                                }
                                setOnErrorListener { _, _, _ ->
                                    ready = false
                                    playbackFailed = true
                                    true
                                }
                                setVideoURI(Uri.parse("android.resource://${context.packageName}/${R.raw.stillmode_setup}"))
                            }
                        }, modifier = Modifier.fillMaxSize())
                        if (playbackFailed) Text("The setup video couldn’t play.", color = Color.White)
                    }
                    if (!inPictureInPicture) {
                        Text("In Accessibility, select Stillword Stillmode and turn it on.",
                            color = Color.White, modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
                        HomeButton("Open Settings", ::openSettings, Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
                    }
                }
            }
        }
    }

    private fun openSettings() {
        val settings = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(settings)
        val entered = if (ready && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(videoRatio).build())
        } else false
        if (!entered) finish()
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPictureInPicture = isInPictureInPictureMode
    }

    override fun onDestroy() {
        video?.stopPlayback()
        if (activeGuide?.get() === this) activeGuide = null
        super.onDestroy()
    }

    companion object {
        private var activeGuide: WeakReference<StillmodeSetupGuideActivity>? = null

        internal fun closeFloatingGuide() {
            activeGuide?.get()?.takeIf { it.inPictureInPicture }?.finish()
        }
    }
}
