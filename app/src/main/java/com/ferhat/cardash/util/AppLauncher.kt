package com.ferhat.cardash.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast

object AppLauncher {

    fun openSpotify(context: Context) {
        launchPackageOrUrl(
            context = context,
            packages = listOf("com.spotify.music"),
            fallbackUrl = "https://open.spotify.com"
        )
    }

    fun openYouTubeMusic(context: Context) {
        launchPackageOrUrl(
            context = context,
            packages = listOf("com.google.android.apps.youtube.music"),
            fallbackUrl = "https://music.youtube.com"
        )
    }

    fun openYouTube(context: Context) {
        launchPackageOrUrl(
            context = context,
            packages = listOf(
                "com.github.libretube",
                "org.schabi.newpipe",
                "com.google.android.youtube"
            ),
            fallbackUrl = "https://m.youtube.com"
        )
    }

    fun openNotificationListenerSettings(context: Context) {
        runCatching {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Bildirim erişimi ayarları açılamadı", Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchPackageOrUrl(
        context: Context,
        packages: List<String>,
        fallbackUrl: String
    ) {
        val pm = context.packageManager
        for (pkg in packages) {
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return
            }
        }
        runCatching {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
        }.onFailure {
            Toast.makeText(context, "Uygulama bulunamadı", Toast.LENGTH_SHORT).show()
        }
    }
}
