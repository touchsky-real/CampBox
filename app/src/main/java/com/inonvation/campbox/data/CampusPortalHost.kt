package com.inonvation.campbox.data

import java.net.InetAddress

internal const val CAMPUS_PORTAL_HOST = "drcom.tyut.edu.cn"

/** 认证前公共 DNS 可能超时或指向拦截地址；仅官方域名使用已实测的服务器 IPv4。
 * URL 仍保留域名，使 HTTP Host 不变。此地址是服务器 250，不是网关 AC 249。
 * 其他域名始终交给当前 Wi-Fi 的解析器，不允许借用蜂窝或系统默认 DNS。
 */
internal fun campusWifiAddresses(
    hostname: String,
    wifiLookup: (String) -> List<InetAddress>,
): List<InetAddress> = if (hostname.equals(CAMPUS_PORTAL_HOST, ignoreCase = true)) {
    listOf(InetAddress.getByAddress(byteArrayOf(219.toByte(), 226.toByte(), 127, 250.toByte())))
} else {
    wifiLookup(hostname)
}

/** 仅在官方入口返回登录脚本及当前 Wi-Fi IP 时，才允许使用既有默认 AC。 */
internal fun campusPortalFromOfficialPage(body: String, wifiIp: String): DiscoveredPortal? {
    val loginScript = Regex("""<script\b[^>]*\bsrc\s*=\s*["']/?a41\.js(?:\?[^"']*)?["']""", RegexOption.IGNORE_CASE)
    val userIp = Regex("""\bv46ip\s*=\s*["']([^"']+)["']""").find(body)?.groupValues?.get(1)
    return if (body.contains("<!--Dr.COMWebLoginID_0.htm-->") &&
        loginScript.containsMatchIn(body) && userIp == wifiIp) {
        DiscoveredPortal(null, wifiIp)
    } else null
}
