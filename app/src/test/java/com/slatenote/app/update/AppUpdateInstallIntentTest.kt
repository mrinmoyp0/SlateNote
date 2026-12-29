package com.slatenote.app.update

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.xmlpull.v1.XmlPullParser

@RunWith(RobolectricTestRunner::class)
class AppUpdateInstallIntentTest {

    @Suppress("DEPRECATION")
    @Test
    fun manifestAndFilePaths_excludeApkDropperSurfaceAndUseHttpsBrowserIntent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager

        val pkgInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val requestedPerms = pkgInfo.requestedPermissions?.toList().orEmpty()
        assertThat(requestedPerms).doesNotContain(Manifest.permission.REQUEST_INSTALL_PACKAGES)

        val authority = "${context.packageName}.fileprovider"
        val providerInfo = pm.resolveContentProvider(authority, PackageManager.GET_META_DATA)
        assertThat(providerInfo).isNotNull()

        val parser = providerInfo!!.loadXmlMetaData(pm, "android.support.FILE_PROVIDER_PATHS")
        assertThat(parser).isNotNull()

        var foundExportsCacheRoot = false
        var foundUpdatesCacheRoot = false
        var eventType = parser!!.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG && parser.name == "cache-path") {
                val name = parser.getAttributeValue(null, "name")
                val path = parser.getAttributeValue(null, "path")
                if (name == "exports" && path == "exports/") {
                    foundExportsCacheRoot = true
                }
                if (name == "updates" || path == "updates/") {
                    foundUpdatesCacheRoot = true
                }
            }
            eventType = parser.next()
        }
        assertThat(foundExportsCacheRoot).isTrue()
        assertThat(foundUpdatesCacheRoot).isFalse()

        val release = AppUpdateRelease(
            tagName = "v2.5.1",
            normalizedVersion = "2.5.1",
            title = "SlateNote v2.5.1",
            releaseNotes = "Play Protect fix",
            releasePageUrl = "https://github.com/mrinmoyp0/SlateNote/releases/tag/v2.5.1",
            apkDownloadUrl = "https://github.com/mrinmoyp0/SlateNote/releases/download/v2.5.1/SlateNote.apk",
            apkAssetName = "SlateNote.apk",
            apkSizeBytes = 7_400_000L,
            publishedAt = "2026-12-29T15:00:00Z"
        )
        val browserIntent = AppUpdateManager.buildBrowserUpdateIntent(release)
        assertThat(browserIntent.action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(browserIntent.data?.toString())
            .isEqualTo("https://github.com/mrinmoyp0/SlateNote/releases/download/v2.5.1/SlateNote.apk")
        assertThat(browserIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK)
            .isEqualTo(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
