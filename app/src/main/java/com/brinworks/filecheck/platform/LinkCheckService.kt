package com.brinworks.filecheck.platform

import android.content.Context
import com.brinworks.filecheck.engine.ExtractedLink
import com.brinworks.filecheck.engine.LinkGuard
import com.brinworks.filecheck.engine.LinkSanitizer
import com.brinworks.filecheck.engine.LinkVerdict
import com.brinworks.filecheck.engine.PhishingSet

data class LinkCheckResult(val link: ExtractedLink, val verdict: LinkVerdict)

/**
 * 링크 2단 판정: ① 앱에 내장·갱신한 피싱 도메인 목록 ② AI 추정(키가 있을 때만).
 * AI에는 링크의 호스트와 경로만 보낸다. 쿼리스트링·발신번호·문자 본문은 보내지 않는다.
 * LinkSanitizer(뮤린 모듈)는 보내기 전 정제와 참고 근거(LinkVerdict.reference)에만 쓰고,
 * 단축URL 같은 휴리스틱만으로 판정을 주의·위협으로 올리지 않는다.
 */
class LinkCheckService(private val context: Context) {
    private val repository = PhishingRepository(context)
    private val advisor = AiAdvisor(context)

    fun loadPhishing(refreshIfDue: Boolean = false): PhishingSet? {
        if (refreshIfDue) {
            try {
                if (repository.isDue(System.currentTimeMillis())) repository.checkForUpdate()
            } catch (_: Exception) {
            }
        }
        return repository.load()?.set
    }

    fun isAiConfigured(): Boolean = advisor.isConfigured()

    /** 블로킹. IO 스레드에서 호출한다. */
    fun checkAll(links: List<ExtractedLink>): List<LinkCheckResult> {
        val phishing = loadPhishing(refreshIfDue = true)
        val aiReasons = HashMap<String, String>()
        val sentKeys = HashSet<String>()
        if (advisor.isConfigured()) {
            var sent = 0
            for (link in links) {
                if (!LinkGuard.needsAiCheck(link, phishing)) continue
                if (sent >= MAX_AI_PER_SCAN) break
                val key = link.host + link.path
                if (!sentKeys.add(key)) continue
                sent++
                // LinkSanitizer로 호스트·경로만 남긴 값을 한 번 더 확인해 AI에 보낸다.
                // 정제 결과가 없으면 원래 호스트·경로를 쓴다.
                val safe = LinkSanitizer.sanitize("https://${link.host}${link.path}")
                val sendHost = safe?.host ?: link.host
                val sendPath = safe?.path ?: link.path
                when (val r = advisor.evaluateLink(sendHost, sendPath)) {
                    is AiAdvisor.LinkResult.Ok -> if (r.cautious) aiReasons[key] = r.reason
                    is AiAdvisor.LinkResult.Failed, AiAdvisor.LinkResult.NotConfigured -> {
                    }
                }
            }
        }
        return links.map { link ->
            LinkCheckResult(link, LinkGuard.evaluate(link, phishing, aiReasons[link.host + link.path]))
        }
    }

    companion object {
        const val MAX_AI_PER_SCAN = 5
    }
}
