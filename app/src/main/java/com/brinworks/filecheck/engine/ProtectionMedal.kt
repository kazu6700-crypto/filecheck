package com.brinworks.filecheck.engine

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** 보호 메달 등급. Phone Guardian식 주제(브론즈 → 실버 → 골드)를 따릅니다. */
enum class MedalTier(val label: String, val fullLabel: String, val symbol: String) {
    BRONZE("브론즈", "브론즈 메달", "🥉"),
    SILVER("실버", "실버 메달", "🥈"),
    GOLD("골드", "골드 메달", "🥇")
}

/** 지금까지의 실제 검사 기록으로 계산한 메달 진행 상황. */
data class MedalProgress(
    val tier: MedalTier,
    val totalScans: Int,
    val daysSinceFirstScan: Int,
    val nextTier: MedalTier?,
    val scansTowardNext: Int,
    val scansRequired: Int,
    val daysTowardNext: Int,
    val daysRequired: Int,
    val fraction: Float,
    val progressLine: String,
    val nextLine: String
)

/**
 * 기기에 저장된 실제 검사 횟수와 첫 검사 이후 지난 날짜만으로 메달을 계산합니다.
 * 검사하지 않은 상태를 더 높게 보여 주지 않습니다.
 */
object ProtectionMedal {

    const val SILVER_SCANS = 3
    const val SILVER_DAYS = 3
    const val GOLD_SCANS = 7
    const val GOLD_DAYS = 7

    /** 첫 검사 시각과 지금 시각 사이의 날짜 수(기기 시간대 기준, 같은 날은 0). */
    fun daysBetween(firstMillis: Long, nowMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Int {
        if (firstMillis <= 0L || nowMillis <= 0L) return 0
        val firstDate = Instant.ofEpochMilli(firstMillis).atZone(zone).toLocalDate()
        val nowDate = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        return ChronoUnit.DAYS.between(firstDate, nowDate).toInt().coerceAtLeast(0)
    }

    fun evaluate(totalScans: Int, daysSinceFirstScan: Int): MedalProgress {
        val scans = totalScans.coerceAtLeast(0)
        val days = daysSinceFirstScan.coerceAtLeast(0)
        val tier = when {
            scans >= GOLD_SCANS && days >= GOLD_DAYS -> MedalTier.GOLD
            scans >= SILVER_SCANS && days >= SILVER_DAYS -> MedalTier.SILVER
            else -> MedalTier.BRONZE
        }
        return when (tier) {
            MedalTier.BRONZE -> toward(tier, scans, days, MedalTier.SILVER, SILVER_SCANS, SILVER_DAYS)
            MedalTier.SILVER -> toward(tier, scans, days, MedalTier.GOLD, GOLD_SCANS, GOLD_DAYS)
            MedalTier.GOLD -> MedalProgress(
                tier = MedalTier.GOLD,
                totalScans = scans,
                daysSinceFirstScan = days,
                nextTier = null,
                scansTowardNext = GOLD_SCANS,
                scansRequired = GOLD_SCANS,
                daysTowardNext = GOLD_DAYS,
                daysRequired = GOLD_DAYS,
                fraction = 1f,
                progressLine = "검사 ${scans}회 · 첫 검사 후 ${days}일",
                nextLine = "최고 등급에 도달했습니다. 지금처럼 꾸준히 검사하시면 됩니다."
            )
        }
    }

    private fun toward(
        tier: MedalTier,
        scans: Int,
        days: Int,
        next: MedalTier,
        targetScans: Int,
        targetDays: Int
    ): MedalProgress {
        val scanProgress = scans.coerceAtMost(targetScans)
        val dayProgress = days.coerceAtMost(targetDays)
        val fraction = ((scanProgress.toFloat() / targetScans) + (dayProgress.toFloat() / targetDays)) / 2f
        return MedalProgress(
            tier = tier,
            totalScans = scans,
            daysSinceFirstScan = days,
            nextTier = next,
            scansTowardNext = scanProgress,
            scansRequired = targetScans,
            daysTowardNext = dayProgress,
            daysRequired = targetDays,
            fraction = fraction.coerceIn(0f, 1f),
            progressLine = "검사 $scanProgress/${targetScans}회 · 첫 검사 후 $dayProgress/${targetDays}일",
            nextLine = "${next.label} 메달 요건: 검사 ${targetScans}회 · 첫 검사 후 ${targetDays}일"
        )
    }
}
