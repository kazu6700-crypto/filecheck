package com.brinworks.filecheck.platform

import android.content.Context
import com.brinworks.filecheck.engine.ExtractedLink
import com.brinworks.filecheck.engine.LinkGuard
import com.brinworks.filecheck.engine.LinkSanitizer
import com.brinworks.filecheck.engine.LinkVerdict
import com.brinworks.filecheck.engine.OnDeviceUrlModel
import com.brinworks.filecheck.engine.PhishingSet
import com.brinworks.filecheck.engine.ReputationCaution

data class LinkCheckResult(val link: ExtractedLink, val verdict: LinkVerdict)

/**
 * 링크 판정: ① 앱에 내장·갱신한 피싱 도메인 목록
 * ② V6.9 링크 평판 조회(도메인 등록 나이 RDAP · Safe Browsing · URLhaus — 설정된 것만)
 * ③ V8.0 온디바이스 URL 모델(기기 안에서만 계산하는 AI 보조 판정 · 오프라인 · 기본 임계값)
 * ④ AI 추정(키가 있을 때만).
 * AI·평판 조회에는 링크의 호스트와 정제된 경로만 보낸다. 쿼리스트링·발신번호·문자 본문은 보내지 않는다.
 * 온디바이스 모델은 네트워크를 쓰지 않고 host·path 문자열만으로 계산한다.
 * LinkSanitizer(뮤린 모듈)는 보내기 전 정제와 참고 근거(LinkVerdict.reference)에만 쓰고,
 * 단축URL 같은 휴리스틱만으로 판정을 주의·위협으로 올리지 않는다.
 */
class LinkCheckService(private val context: Context) {
    private val repository = PhishingRepository(context)
    private val advisor = AiAdvisor(context)
    private val reputation = LinkReputationService(context)
    private val onDeviceRepository = OnDeviceModelRepository(context)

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

    fun isReputationConfigured(): Boolean = reputation.isEnabled()

    /** 블로킹. IO 스레드에서 호출한다. */
    fun checkAll(links: List<ExtractedLink>): List<LinkCheckResult> {
        val phishing = loadPhishing(refreshIfDue = true)

        // ② 링크 평판 조회 — 화이트리스트·목록 일치가 아닌 링크만, 회차당 상한까지.
        val reputationFindings = HashMap<String, ReputationCaution>()
        val reputationKeys = HashSet<String>()
        if (reputation.isEnabled()) {
            var looked = 0
            for (link in links) {
                if (!LinkGuard.needsReputationCheck(link, phishing)) continue
                if (looked >= MAX_REPUTATION_PER_SCAN) break
                val key = link.host + link.path
                if (!reputationKeys.add(key)) continue
                looked++
                // LinkSanitizer로 호스트·경로만 남긴 값을 넘긴다. 정제 결과가 없으면 원래 호스트·경로.
                val safe = LinkSanitizer.sanitize("https://${link.host}${link.path}")
                val sendHost = safe?.host ?: link.host
                val sendPath = safe?.path ?: link.path
                try {
                    reputation.lookup(sendHost, sendPath)?.let { reputationFindings[key] = it }
                } catch (_: Exception) {
                }
            }
        }

        // ③ V8.0 온디바이스 AI 보조 판정 — 화이트리스트·목록 일치가 아닌 링크만, 기기 안에서만 계산(네트워크 없음).
        //    IP 호스트는 모델 대신 규칙(IP_CAUTION)으로 다루므로 건너뛴다.
        val onDeviceResults = HashMap<String, OnDeviceUrlModel.Result>()
        val urlModel = try {
            onDeviceRepository.urlModel()
        } catch (_: Exception) {
            null
        }
        if (urlModel != null) {
            for (link in links) {
                if (!LinkGuard.needsAiCheck(link, phishing)) continue
                if (LinkGuard.isIpv4Host(link.host)) continue
                val key = link.host + link.path
                if (onDeviceResults.containsKey(key)) continue
                try {
                    onDeviceResults[key] = urlModel.score(link.host, link.path)
                } catch (_: Exception) {
                }
            }
        }

        // ④ AI 추정 — 평판 단서가 붙은 링크는 건너뛰어 무료 한도를 아낀다.
        val aiReasons = HashMap<String, String>()
        val sentKeys = HashSet<String>()
        if (advisor.isConfigured()) {
            var sent = 0
            for (link in links) {
                if (!LinkGuard.needsAiCheck(link, phishing)) continue
                val key = link.host + link.path
                if (reputationFindings.containsKey(key)) continue
                if (sent >= MAX_AI_PER_SCAN) break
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
            val key = link.host + link.path
            LinkCheckResult(link, LinkGuard.evaluate(link, phishing, aiReasons[key], reputationFindings[key], onDeviceResults[key]))
        }
    }

    companion object {
        const val MAX_AI_PER_SCAN = 5
        const val MAX_REPUTATION_PER_SCAN = 5
    }
}
