package com.brinworks.filecheck.engine

/**
 * V6.3 백그라운드 감시·검사 문구와 정책입니다.
 *
 * 실제 동작 범위(정직하게 화면에도 적습니다):
 * - 실시간 감시: 사용자가 켰을 때만 포그라운드 서비스 + 알림 한 줄. 새로 설치·업데이트된 앱만 해시 대조합니다.
 *   기기를 재부팅하면 BootReceiver가 켜져 있던 감시를 다시 시작합니다.
 * - 주기 백그라운드 검사: WorkManager 하루 1회(24시간) 주기, 배터리 부족 아님 조건. 어플 해시 대조만 합니다.
 *   안드로이드 절전·배터리 최적화·강제 종료 상태에서는 늦어지거나 건너뛸 수 있습니다(OS 정책).
 * - 문자 감시: NotificationListenerService(시스템이 바인딩). 알림 접근을 허용한 경우에만 문자 알림의 링크를 봅니다.
 *   상시 전체 파일 검사 루프는 돌리지 않습니다.
 */
object BackgroundWatch {
    const val WORK_NAME = "bringuard_periodic_scan"
    const val INTERVAL_HOURS = 24L

    const val OS_NOTE = "안드로이드 절전·배터리 최적화가 켜져 있거나 배터리가 부족하면 주기 검사가 늦어지거나 건너뛸 수 있습니다. 앱을 완전히 강제 종료한 뒤에는 다시 여실 때까지 백그라운드 검사가 멈출 수 있습니다."
    const val REALTIME_NOTE = "실시간 감시를 켜시면 알림창에 ‘실시간 감시 중’이 표시되고, 새로 설치되거나 업데이트된 앱을 바로 확인합니다."

    fun realtimeLine(enabled: Boolean, running: Boolean): String = when {
        running -> "켜짐 · 알림창에 ‘실시간 감시 중’이 표시됩니다."
        enabled -> "켜는 중입니다. 잠시만 기다려 주시면 됩니다."
        else -> "꺼짐 · 켜시면 새로 설치되거나 업데이트된 앱을 바로 확인합니다."
    }

    fun periodicLine(enabled: Boolean, lastRunAt: Long): String = when {
        !enabled -> "꺼짐 · 켜시면 하루에 한 번 어플을 다시 확인합니다."
        lastRunAt <= 0L -> "켜짐 · 충전 중이거나 배터리가 넉넉할 때 하루에 한 번 확인합니다."
        else -> "켜짐 · 마지막 주기 검사 ${formatDateTime(lastRunAt)}"
    }

    fun periodicResultSummary(threats: Int, cautions: Int): String =
        if (threats > 0) "확인된 위협 ${threats}개 · 주의 ${cautions}개"
        else if (cautions > 0) "확인된 위협 없음 · 주의 ${cautions}개"
        else "확인된 위협 없음"
}
