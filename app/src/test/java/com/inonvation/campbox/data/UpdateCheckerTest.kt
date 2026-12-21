package com.inonvation.campbox.data

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UpdateCheckerTest {
    @Test
    fun `补丁版本更新则判定为新版本`() {
        assertTrue(isNewerVersion("3.1.2", "3.1.1"))
    }

    @Test
    fun `相同版本不算新版本`() {
        assertFalse(isNewerVersion("3.1.2", "3.1.2"))
    }

    @Test
    fun `旧版本不算新版本`() {
        assertFalse(isNewerVersion("3.0.9", "3.1.0"))
    }

    @Test
    fun `主版本号升级判定为新版本`() {
        assertTrue(isNewerVersion("4.0.0", "3.9.9"))
    }

    @Test
    fun `段数不同时按数值比较`() {
        assertTrue(isNewerVersion("3.2", "3.1.5"))
        assertFalse(isNewerVersion("3.1", "3.1.0"))
    }

    @Test
    fun `当前版本为空时任何版本均为新版本`() {
        assertTrue(isNewerVersion("0.0.1", ""))
    }

    @Test
    fun `带v前缀的标签同样可以比较`() {
        assertTrue(isNewerVersion("v3.1.2", "3.1.1"))
    }

    @Test
    fun `缺少APK附件时不拼接镜像前缀`() {
        kotlin.test.assertEquals("", resolveDownloadUrl("", "https://gh-proxy.com/"))
        kotlin.test.assertEquals("", resolveDownloadUrl("   ", "https://gh-proxy.com/"))
    }

    @Test
    fun `存在APK附件时按镜像前缀拼接或直连`() {
        val apk = "https://github.com/touchsky-real/CampBox/releases/download/v3.1.10/CampBox.apk"
        kotlin.test.assertEquals("https://gh-proxy.com/$apk", resolveDownloadUrl(apk, "https://gh-proxy.com/"))
        kotlin.test.assertEquals(apk, resolveDownloadUrl(apk, ""))
    }
}
