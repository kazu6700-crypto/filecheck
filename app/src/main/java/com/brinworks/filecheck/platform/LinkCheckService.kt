package com.brinworks.filecheck.platform

import android.content.Context
import com.brinworks.filecheck.engine.ExtractedLink
import com.brinworks.filecheck.engine.LinkGuard
import com.brinworks.filecheck.engine.LinkVerdict
import com.brinworks.filecheck.engine.PhishingSet

data class LinkCheckResult(val link: ExtractedLink, val verdict: LinkVerdict)

/**
 * 링크 2단 판정: ① 앱에 내장·갱신한 피싱 도메인 목록 ② AI 추정(키가 있을 때만).
 * AI에는 링크의 호스트와 경로만 보낸다. 쿼리스트링·발신번호·문자 본문은 보내지 않는다.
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
                when (val r = advisor.evaluateLink(link.host, link.path)) {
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
