package com.inonvation.campbox.data

import java.net.InetAddress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class CampusPortalHostTest {
    @Test fun `官方域名无需DNS也能得到服务器地址而非AC地址`() {
        for (host in listOf("drcom.tyut.edu.cn", "DRCOM.TYUT.EDU.CN")) {
            val addresses = campusWifiAddresses(host) { error("认证前不能依赖官方域名DNS") }
            assertEquals("219.226.127.250", addresses.single().hostAddress)
        }
    }

    @Test fun `其他域名保留WiFi解析结果且不吞掉DNS失败`() {
        val address = InetAddress.getByAddress(byteArrayOf(10, 1, 2, 3))
        for (host in listOf("www.baidu.com", "drcom.tyut.edu.cn.example.com", "other.tyut.edu.cn")) {
            assertEquals(listOf(address), campusWifiAddresses(host) { requested ->
                assertEquals(host, requested)
                listOf(address)
            })
        }
        assertFailsWith<java.net.UnknownHostException> {
            campusWifiAddresses("www.baidu.com") { throw java.net.UnknownHostException() }
        }
    }

    @Test fun `仅本机IP一致的官方登录页可作为外网探针失败兜底`() {
        val body = """<!--Dr.COMWebLoginID_0.htm--><script src="a41.js?version=1"></script><script>v46ip='10.1.2.3' ;</script>"""
        assertEquals(DiscoveredPortal(null, "10.1.2.3"),
            campusPortalFromOfficialPage(body, "10.1.2.3"))
        assertNull(campusPortalFromOfficialPage(body, "10.1.2.4"))
        assertNull(campusPortalFromOfficialPage("<html>网络正常</html>", "10.1.2.3"))
        assertNull(campusPortalFromOfficialPage("<script>var v46ip='10.1.2.3';</script>", "10.1.2.3"))
        assertNull(campusPortalFromOfficialPage("<script src='/a41.js'></script>", "10.1.2.3"))
        assertNull(campusPortalFromOfficialPage(body.replace("<!--Dr.COMWebLoginID_0.htm-->", ""), "10.1.2.3"))
        assertNull(campusPortalFromOfficialPage(body.replace("a41.js", "other-a41.js"), "10.1.2.3"))
        assertEquals(DiscoveredPortal(null, "10.1.2.3"),
            campusPortalFromOfficialPage(body.replace("a41.js", "/a41.js"), "10.1.2.3"))
    }
}
