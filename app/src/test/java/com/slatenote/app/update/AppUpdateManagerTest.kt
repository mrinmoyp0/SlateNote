package com.slatenote.app.update

import com.google.common.truth.Truth.assertThat
import com.slatenote.app.model.PenWorkspaceConfig
import org.junit.Test

class AppUpdateManagerTest {

    @Test
    fun isRemoteVersionNewer_comparesSemVerAccurately() {
        assertThat(AppUpdateManager.isRemoteVersionNewer("v2.5.1", "2.5.0")).isTrue()
        assertThat(AppUpdateManager.isRemoteVersionNewer("v2.10.0", "2.5.0")).isTrue()
        assertThat(AppUpdateManager.isRemoteVersionNewer("3.0", "2.9.9")).isTrue()
        assertThat(AppUpdateManager.isRemoteVersionNewer("v2.5.0", "2.5.0-beta1")).isTrue()

        assertThat(AppUpdateManager.isRemoteVersionNewer("v2.5.0", "2.5.0")).isFalse()
        assertThat(AppUpdateManager.isRemoteVersionNewer("2.4.9", "2.5.0")).isFalse()
        assertThat(AppUpdateManager.isRemoteVersionNewer("v2.5.0-rc1", "2.5.0")).isFalse()
        assertThat(AppUpdateManager.isRemoteVersionNewer("invalid", "2.5.0")).isFalse()
    }

    @Test
    fun parseLatestReleaseJson_selectsApkAssetAndRejectsDraftOrPrerelease() {
        val validJson = """
            {
              "tag_name": "v2.6.0",
              "name": "SlateNote v2.6.0",
              "body": "- Added new paper templates\n- Performance improvements",
              "html_url": "https://github.com/mrinmoyp0/SlateNote/releases/tag/v2.6.0",
              "draft": false,
              "prerelease": false,
              "published_at": "2026-12-30T10:00:00Z",
              "assets": [
                {
                  "name": "checksums.txt",
                  "size": 128,
                  "browser_download_url": "https://github.com/mrinmoyp0/SlateNote/releases/download/v2.6.0/checksums.txt"
                },
                {
                  "name": "SlateNote.apk",
                  "size": 7480000,
                  "content_type": "application/vnd.android.package-archive",
                  "browser_download_url": "https://github.com/mrinmoyp0/SlateNote/releases/download/v2.6.0/SlateNote.apk"
                }
              ]
            }
        """.trimIndent()

        val release = AppUpdateManager.parseLatestReleaseJson(validJson)
        assertThat(release).isNotNull()
        assertThat(release!!.tagName).isEqualTo("v2.6.0")
        assertThat(release.normalizedVersion).isEqualTo("2.6.0")
        assertThat(release.apkAssetName).isEqualTo("SlateNote.apk")
        assertThat(release.apkSizeBytes).isEqualTo(7480000L)
        assertThat(release.apkDownloadUrl).endsWith("/SlateNote.apk")

        val draftJson = """{"tag_name":"v2.7.0","draft":true,"prerelease":false}"""
        val preJson = """{"tag_name":"v2.7.0-rc1","draft":false,"prerelease":true}"""
        assertThat(AppUpdateManager.parseLatestReleaseJson(draftJson)).isNull()
        assertThat(AppUpdateManager.parseLatestReleaseJson(preJson)).isNull()
    }

    @Test
    fun dailyAutoUpdateGate_promptsOnlyOnceOnFirstLaunchPerDay_andHonorsToggleAndSkip() {
        val release260 = AppUpdateRelease(
            tagName = "v2.6.0",
            normalizedVersion = "2.6.0",
            title = "SlateNote v2.6.0",
            releaseNotes = "Bug fixes",
            releasePageUrl = GITHUB_RELEASES_WEB_URL,
            apkDownloadUrl = "https://github.com/mrinmoyp0/SlateNote/releases/download/v2.6.0/SlateNote.apk",
            apkAssetName = "SlateNote.apk",
            apkSizeBytes = 7_500_000L,
            publishedAt = "2026-12-29T08:00:00Z"
        )

        // First launch on 2026-12-29
        val freshCfg = PenWorkspaceConfig(autoCheckUpdates = true)
        assertThat(AppUpdateManager.shouldAutoCheckOnLaunch(freshCfg, "2026-12-29")).isTrue()
        assertThat(AppUpdateManager.shouldAutoPromptRelease(release260, "2.5.0", freshCfg, "2026-12-29")).isTrue()

        // Subsequent launch same calendar day (2026-12-29) must NOT check or popup again
        val afterFirstLaunchToday = freshCfg.copy(
            lastUpdateCheckDate = "2026-12-29",
            lastUpdatePromptDate = "2026-12-29"
        )
        assertThat(AppUpdateManager.shouldAutoCheckOnLaunch(afterFirstLaunchToday, "2026-12-29")).isFalse()
        assertThat(AppUpdateManager.shouldAutoPromptRelease(release260, "2.5.0", afterFirstLaunchToday, "2026-12-29")).isFalse()

        // Next calendar day (2026-12-30): re-allows auto-check unless user skipped v2.6.0
        assertThat(AppUpdateManager.shouldAutoCheckOnLaunch(afterFirstLaunchToday, "2026-12-30")).isTrue()
        assertThat(AppUpdateManager.shouldAutoPromptRelease(release260, "2.5.0", afterFirstLaunchToday, "2026-12-30")).isTrue()

        val skippedCfg = afterFirstLaunchToday.copy(skippedUpdateVersion = "2.6.0")
        assertThat(AppUpdateManager.shouldAutoPromptRelease(release260, "2.5.0", skippedCfg, "2026-12-30")).isFalse()

        val release261 = release260.copy(tagName = "v2.6.1", normalizedVersion = "2.6.1")
        assertThat(AppUpdateManager.shouldAutoPromptRelease(release261, "2.5.0", skippedCfg, "2026-12-30")).isTrue()

        // Auto-check toggle turned OFF suppresses automatic launch checks/popups
        val disabledCfg = freshCfg.copy(autoCheckUpdates = false)
        assertThat(AppUpdateManager.shouldAutoCheckOnLaunch(disabledCfg, "2026-12-31")).isFalse()
        assertThat(AppUpdateManager.shouldAutoPromptRelease(release260, "2.5.0", disabledCfg, "2026-12-31")).isFalse()
    }

    @Test
    fun resolveBrowserUpdateUrl_enforcesHttpsAndFallsBackToReleasePage() {
        val withApk = AppUpdateRelease(
            tagName = "v2.5.1",
            normalizedVersion = "2.5.1",
            title = "SlateNote v2.5.1",
            releaseNotes = "",
            releasePageUrl = "https://github.com/mrinmoyp0/SlateNote/releases/tag/v2.5.1",
            apkDownloadUrl = "https://github.com/mrinmoyp0/SlateNote/releases/download/v2.5.1/SlateNote.apk",
            apkAssetName = "SlateNote.apk",
            apkSizeBytes = 7_400_000L,
            publishedAt = ""
        )
        assertThat(AppUpdateManager.resolveBrowserUpdateUrl(withApk))
            .isEqualTo("https://github.com/mrinmoyp0/SlateNote/releases/download/v2.5.1/SlateNote.apk")

        val noApk = withApk.copy(apkDownloadUrl = null)
        assertThat(AppUpdateManager.resolveBrowserUpdateUrl(noApk))
            .isEqualTo("https://github.com/mrinmoyp0/SlateNote/releases/tag/v2.5.1")

        val insecure = withApk.copy(
            apkDownloadUrl = "http://evil.example/SlateNote.apk",
            releasePageUrl = "http://evil.example/page"
        )
        assertThat(AppUpdateManager.resolveBrowserUpdateUrl(insecure)).isEqualTo(GITHUB_RELEASES_WEB_URL)
    }
}
