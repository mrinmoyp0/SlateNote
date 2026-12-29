package com.slatenote.app.update

import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.xmlpull.v1.XmlPullParser

@RunWith(RobolectricTestRunner::class)
class AppUpdateInstallIntentTest {

    @Test
    fun manifestAndFilePaths_registerUpdatesCachePathAndInstallSettingsIntent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val authority = "${context.packageName}.fileprovider"
        val pm = context.packageManager

        val providerInfo = pm.resolveContentProvider(authority, PackageManager.GET_META_DATA)
        assertThat(providerInfo).isNotNull()

        val parser = providerInfo!!.loadXmlMetaData(pm, "android.support.FILE_PROVIDER_PATHS")
        assertThat(parser).isNotNull()

        var foundUpdatesCacheRoot = false
        var eventType = parser!!.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG && parser.name == "cache-path") {
                val name = parser.getAttributeValue(null, "name")
                val path = parser.getAttributeValue(null, "path")
                if (name == "updates" && path == "updates/") {
                    foundUpdatesCacheRoot = true
                }
            }
            eventType = parser.next()
        }
        assertThat(foundUpdatesCacheRoot).isTrue()

        val permIntent = AppUpdateManager.buildUnknownSourcesSettingsIntent(context)
        assertThat(permIntent.action).isEqualTo(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
        assertThat(permIntent.data?.scheme).isEqualTo("package")
        assertThat(permIntent.data?.schemeSpecificPart).isEqualTo(context.packageName)
    }
}
