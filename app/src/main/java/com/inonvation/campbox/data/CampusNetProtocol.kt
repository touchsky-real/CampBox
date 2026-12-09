package com.inonvation.campbox.data

import com.squareup.moshi.Moshi
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal enum class CampusReplyStatus { ACCEPTED, RETRYABLE, REJECTED }
internal data class CampusReply(val status: CampusReplyStatus, val message: String)

private val campusJson = Moshi.Builder().build().adapter(Map::class.java)

/** 解析 JSON/JSONP，不能用字符串包含 result:1 判定（会误认 result:10）。 */
internal fun parseCampusReply(raw: String): CampusReply {
    val start = raw.indexOf('{')
    val end = raw.lastIndexOf('}')
    val fields = if (start >= 0 && end > start) {
        runCatching { campusJson.fromJson(raw.substring(start, end + 1)) }.getOrNull()
    } else null
    if (fields == null) return CampusReply(CampusReplyStatus.REJECTED, "认证网关响应无法识别，请稍后重试")
    fun number(key: String): Int? = when (val value = fields[key]) {
        is Number -> value.toInt().takeIf { value.toDouble() == it.toDouble() }
        is String -> value.toIntOrNull()
        else -> null
    }
    val message = (fields["msg"] as? String).orEmpty().trim()
    return when {
        number("ret_code") == 8 || (message.contains("Portal", true) && message.contains("超时")) ->
            CampusReply(CampusReplyStatus.RETRYABLE, "Portal 协议认证超时，校园网会话暂未就绪")
        number("result") == 1 || message.contains("终端IP已在线", true) || message.contains("Portal协议认证成功") ->
            CampusReply(CampusReplyStatus.ACCEPTED, message)
        message.contains("密码") && (message.contains("错误") || message.contains("失败")) ->
            CampusReply(CampusReplyStatus.REJECTED, "账号或密码错误，请核对后重试")
        else -> CampusReply(CampusReplyStatus.REJECTED,
            if (message.isBlank()) "认证被网关拒绝，请检查账号或校园网状态" else "认证失败：${message.take(120)}")
    }
}

internal data class DiscoveredPortal(val acIp: String?, val userIp: String?)

/** Dr.COM ePortal 手机端 UA，与官方登录页一致 */
internal const val CAMPUS_PORTAL_UA =
    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

/** Dr.COM ePortal 编码：每字符异或 0x77 转两位十六进制（算法对齐官方 a41.js，secret_key="drcom"） */
internal fun drcomEncode(text: String): String =
    text.toByteArray(Charsets.UTF_8).joinToString("") { "%02x".format((it.toInt() and 0xff) xor 0x77) }

/** 官方 ePortal /eportal/portal/login 表单参数；键顺序对齐官方页面，encrypt/v 为固定值 */
internal fun buildCampusLoginParams(
    username: String,
    password: String,
    userIp: String,
    acIp: String,
): List<Pair<String, String>> = listOf(
    "callback" to drcomEncode("dr1001"),
    "login_method" to drcomEncode("1"),
    "user_account" to drcomEncode(username),
    "user_password" to drcomEncode(password),
    "wlan_user_ip" to drcomEncode(userIp),
    "wlan_user_ipv6" to "",
    "wlan_user_mac" to drcomEncode("000000000000"),
    "wlan_ac_ip" to drcomEncode(acIp),
    "wlan_ac_name" to "",
    "mac_type" to drcomEncode("0"),
    "authex_enable" to "",
    "jsVersion" to drcomEncode("4.3"),
    "web" to drcomEncode("0"),
    "terminal_type" to drcomEncode("1"),
    "lang" to drcomEncode("en"),
    "user_agent" to drcomEncode(CAMPUS_PORTAL_UA),
    "enable_r3" to drcomEncode("0"),
    "encrypt" to "1",
    "v" to "1077",
)

/** HttpUrl 解码参数值，兼容 wlanacip / wlan_ac_ip 及不同大小写。 */
internal fun parseCampusPortal(location: String): DiscoveredPortal? {
    val url = location.replace("&amp;", "&").toHttpUrlOrNull() ?: return null
    fun ipParameter(key: String): String? {
        val name = url.queryParameterNames.firstOrNull {
            it.replace("_", "").equals(key, ignoreCase = true)
        } ?: return null
        return url.queryParameter(name)?.takeIf { value ->
            val parts = value.split('.')
            parts.size == 4 && parts.all { part ->
                part.isNotEmpty() && part.all { it in '0'..'9' } && part.toIntOrNull() in 0..255
            } && value != "0.0.0.0"
        }
    }
    val ac = ipParameter("wlanacip")
    val user = ipParameter("wlanuserip")
    return if (ac == null && user == null) null else DiscoveredPortal(ac, user)
}
