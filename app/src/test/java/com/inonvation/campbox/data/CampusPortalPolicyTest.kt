package com.inonvation.campbox.data

import okhttp3.HttpUrl.Companion.toHttpUrl
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CampusPortalPolicyTest {
    @Test fun `入口是官方 HTTP 页并带默认 AC 与登录返回地址`() {
        val url = CAMPUS_PORTAL_URL.toHttpUrl()
        assertEquals("drcom.tyut.edu.cn", url.host)
        assertEquals("http", url.scheme)
        assertEquals(80, url.port)
        assertEquals("219.226.127.249", url.queryParameter("wlanacip"))
        assertEquals("http://www.msftconnecttest.com/redirect", url.queryParameter("url"))
    }

    @Test fun `已发现的会话参数优先于默认 AC`() {
        val url = campusPortalUrl("10.1.1.1", "10.2.2.2").toHttpUrl()
        assertEquals("10.1.1.1", url.queryParameter("wlanacip"))
        assertEquals("10.2.2.2", url.queryParameter("wlanuserip"))
    }

    @Test fun `缺参数时保留默认 AC 本机 IP 留空`() {
        val url = campusPortalUrl(null, null).toHttpUrl()
        assertEquals("219.226.127.249", url.queryParameter("wlanacip"))
        assertNull(url.queryParameter("wlanuserip"))
    }

    @Test fun `只补本机 IP 时不覆盖默认 AC`() {
        val url = campusPortalUrl(null, "10.2.2.2").toHttpUrl()
        assertEquals("219.226.127.249", url.queryParameter("wlanacip"))
        assertEquals("10.2.2.2", url.queryParameter("wlanuserip"))
    }
}
