package com.brinworks.filecheck.engine

import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * V6.9 링크 평판 조회 응답을 해석하는 순수 Kotlin 규칙.
 * Android 의존성 없이 JVM 단위 테스트에서 그대로 검사한다.
 *
 * · 도메인 등록 나이(RDAP): 등록한 지 [MIN_DOMAIN_AGE_DAYS]일 미만이면 주의.
 * · Google Safe Browsing v4 Lookup: 위협 목록 일치(threatMatches)가 있으면 주의.
 * · abuse.ch URLhaus host 조회: 악성코드 배포 호스트(is_malware)로 등록돼 있으면 주의.
 * 셋 다 '주의' 근거이며 '확인된 위협'으로 단정하지 않는다.
 */
object LinkReputationRules {

    /** 이 일수 미만으로 등록된 도메인을 '새 도메인'으로 본다. */
    const val MIN_DOMAIN_AGE_DAYS = 30

    /** 등록 시각(ms)과 지금(ms)으로 지난 날 수. */
    fun ageDays(registeredMs: Long, nowMs: Long): Int = ((nowMs - registeredMs) / 86_400_000L).toInt()

    fun isYoungDomain(days: Int): Boolean = days in 0 until MIN_DOMAIN_AGE_DAYS

    fun youngDomainReason(domain: String, days: Int): String =
        if (days <= 0) "등록한 지 하루가 지나지 않은 새 도메인입니다($domain)."
        else "등록한 지 ${days}일 된 새 도메인입니다($domain)."

    /** "2007-10-09T18:20:50Z" (또는 밀리초·오프셋이 붙은 형태)을 UTC 밀리초로. 해석할 수 없으면 null. */
    fun parseIsoUtcMillis(text: String): Long? {
        val s = text.trim()
        if (s.length < 19) return null
        return try {
            val f = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
            f.timeZone = TimeZone.getTimeZone("UTC")
            f.isLenient = false
            f.parse(s.substring(0, 19))?.time
        } catch (_: Exception) {
            null
        }
    }

    /** RDAP 응답(JSON)에서 registration 이벤트를 찾아 등록 후 지난 날 수를 돌려준다. 없으면 null. */
    fun ageDaysFromRdap(json: String, nowMs: Long): Int? {
        return try {
            val root = JSONObject(json)
            val events = root.optJSONArray("events") ?: return null
            var registered: Long? = null
            for (i in 0 until events.length()) {
                val e = events.optJSONObject(i) ?: continue
                if (e.optString("eventAction", "").equals("registration", ignoreCase = true)) {
                    registered = parseIsoUtcMillis(e.optString("eventDate", ""))
                    break
                }
            }
            val reg = registered ?: return null
            ageDays(reg, nowMs)
        } catch (_: Exception) {
            null
        }
    }

    /** RDAP 등록 나이 응답에서 주의 문구를 만든다. 젊은 도메인이 아니거나 해석 불가면 null. */
    fun youngDomainCaution(json: String, domain: String, nowMs: Long): String? {
        val days = ageDaysFromRdap(json, nowMs) ?: return null
        return if (isYoungDomain(days)) youngDomainReason(domain, days) else null
    }

    /** Safe Browsing threatType → 한국어 이름. */
    fun safeBrowsingThreatLabel(type: String): String = when (type.uppercase(Locale.US)) {
        "MALWARE" -> "악성코드"
        "SOCIAL_ENGINEERING" -> "피싱(사회공학)"
        "UNWANTED_SOFTWARE" -> "원치 않는 소프트웨어"
        "POTENTIALLY_HARMFUL_APPLICATION" -> "유해 앱"
        else -> type
    }

    /** Safe Browsing threatMatches:find 응답. 일치가 있으면 주의 문구, 없으면 null. */
    fun safeBrowsingCaution(json: String): String? {
        return try {
            val root = JSONObject(json)
            val matches = root.optJSONArray("matches") ?: return null
            if (matches.length() == 0) return null
            val labels = LinkedHashSet<String>()
            for (i in 0 until matches.length()) {
                val m = matches.optJSONObject(i) ?: continue
                val t = m.optString("threatType", "").trim()
                if (t.isNotEmpty()) labels.add(safeBrowsingThreatLabel(t))
            }
            val suffix = if (labels.isEmpty()) "" else "(${labels.joinToString(", ")})"
            "Google Safe Browsing 위협 목록과 일치합니다$suffix."
        } catch (_: Exception) {
            null
        }
    }

    /** URLhaus host 조회 응답. 악성코드 배포 호스트(is_malware)이면 주의 문구, 아니면 null. */
    fun urlhausCaution(json: String): String? {
        return try {
            val root = JSONObject(json)
            val status = root.optString("query_status", "").trim().lowercase(Locale.US)
            if (status != "is_malware") return null
            val count = root.optInt("url_count", -1)
            if (count > 0) "URLhaus에 악성코드 배포 호스트로 등록된 도메인입니다(URL ${count}개)."
            else "URLhaus에 악성코드 배포 호스트로 등록된 도메인입니다."
        } catch (_: Exception) {
            null
        }
    }
}
