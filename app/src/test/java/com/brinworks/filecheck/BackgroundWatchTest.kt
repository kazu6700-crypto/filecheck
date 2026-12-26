package com.brinworks.filecheck

import com.brinworks.filecheck.engine.BackgroundWatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** V6.3 백그라운드 감시·주기 검사(WorkManager) · 알림 채널 · 재부팅 리시버 검증. */
class BackgroundWatchTest {

    private val manifest = File("src/main/AndroidManifest.xml").readText()
    private val gradle = File("build.gradle.kts").readText()
    private val main = File("src/main/java/com/brinworks/filecheck/MainActivity.kt").readText()
    private val platformDir = File("src/main/java/com/brinworks/filecheck/platform")
    private val strings = File("src/main/res/values/strings.xml").readText()
    private val layout = File("src/main/res/layout/activity_main.xml").readText()

    @Test fun realtimeLine_reflectsActualServiceState() {
        val running = BackgroundWatch.realtimeLine(enabled = true, running = true)
        assertTrue(running.startsWith("켜짐"))
        assertTrue(running.contains("실시간 감시 중"))
        val starting = BackgroundWatch.realtimeLine(enabled = true, running = false)
        assertTrue("설정은 켜졌지만 서비스가 아직 안 떴을 때 켜짐이라고 거짓말하지 않습니다", starting.contains("켜는 중"))
        val off = BackgroundWatch.realtimeLine(enabled = false, running = false)
        assertTrue(off.startsWith("꺼짐"))
        assertTrue(off.endsWith("니다."))
    }

    @Test fun periodicLine_mentionsLastRunAndHonestLimits() {
        val off = BackgroundWatch.periodicLine(false, 0L)
        assertTrue(off.startsWith("꺼짐"))
        val waiting = BackgroundWatch.periodicLine(true, 0L)
        assertTrue(waiting.startsWith("켜짐"))
        assertTrue(waiting.contains("하루에 한 번"))
        val ran = BackgroundWatch.periodicLine(true, 1_766_000_000_000L)
        assertTrue(ran.contains("마지막 주기 검사"))
        // OS 제약을 정직하게 적습니다.
        assertTrue(BackgroundWatch.OS_NOTE.contains("절전"))
        assertTrue(BackgroundWatch.OS_NOTE.contains("건너뛸 수 있습니다"))
        assertTrue(BackgroundWatch.OS_NOTE.contains("강제 종료"))
        assertEquals(24L, BackgroundWatch.INTERVAL_HOURS)
        assertTrue(BackgroundWatch.WORK_NAME.isNotBlank())
    }

    @Test fun periodicResultSummary_countsOnlyWhatWasFound() {
        assertEquals("확인된 위협 없음", BackgroundWatch.periodicResultSummary(0, 0))
        assertTrue(BackgroundWatch.periodicResultSummary(0, 2).contains("주의 2개"))
        assertTrue(BackgroundWatch.periodicResultSummary(1, 0).contains("확인된 위협 1개"))
    }

    @Test fun workManagerDependencyAndWorkerExist() {
        assertTrue("WorkManager 의존성이 있어야 합니다", gradle.contains("androidx.work:work-runtime-ktx"))
        val worker = File(platformDir, "PeriodicScanWorker.kt")
        assertTrue("주기 검사 Worker가 있어야 합니다", worker.isFile)
        val w = worker.readText()
        assertTrue(w.contains("CoroutineWorker"))
        assertTrue(w.contains("WatchPrefs.periodicScanEnabled"))
        assertTrue(w.contains("AppJudge.judge"))
        assertTrue(w.contains("setPeriodicLastRunAt"))
        assertTrue(w.contains("Notifications.postScanResult"))
        val scan = File(platformDir, "BackgroundScan.kt").readText()
        assertTrue(scan.contains("PeriodicWorkRequestBuilder<PeriodicScanWorker>"))
        assertTrue(scan.contains("setRequiresBatteryNotLow(true)"))
        assertTrue(scan.contains("ExistingPeriodicWorkPolicy.UPDATE"))
    }

    @Test fun bootReceiverRestartsOnlyWhatUserEnabled() {
        assertTrue("BOOT_COMPLETED 권한 선언", manifest.contains("android.permission.RECEIVE_BOOT_COMPLETED"))
        assertTrue("리시버 등록", manifest.contains(".platform.BootReceiver"))
        assertTrue(manifest.contains("android.intent.action.BOOT_COMPLETED"))
        assertTrue(manifest.contains("android.intent.action.MY_PACKAGE_REPLACED"))
        val boot = File(platformDir, "BootReceiver.kt")
        assertTrue("BootReceiver가 있어야 합니다", boot.isFile)
        val b = boot.readText()
        assertTrue("켜 둔 실시간 감시만 다시 시작", b.contains("if (WatchPrefs.realtimeEnabled(ctx)) RealtimeWatchService.start(ctx)"))
        assertTrue("켜 둔 주기 검사만 다시 예약", b.contains("if (WatchPrefs.periodicScanEnabled(ctx)) BackgroundScan.ensureScheduled(ctx)"))
        // 꺼 둔 기능을 켜는 코드가 없어야 합니다.
        assertFalse("BootReceiver가 기능을 켜면 안 됩니다", b.contains("setRealtimeEnabled(ctx, true)"))
        assertFalse("BootReceiver가 기능을 켜면 안 됩니다", b.contains("setPeriodicScanEnabled(ctx, true)"))
    }

    @Test fun realtimeServiceTracksRunningState_andOnResumeResyncs() {
        val svc = File(platformDir, "RealtimeWatchService.kt").readText()
        assertTrue(svc.contains("var isRunning: Boolean = false"))
        assertTrue(svc.contains("isRunning = true"))
        assertTrue(svc.contains("isRunning = false"))
        assertTrue("onResume 동기화", main.contains("syncBackgroundState()"))
        assertTrue(main.contains("WatchPrefs.realtimeEnabled(this) && !RealtimeWatchService.isRunning"))
        assertTrue(main.contains("RealtimeWatchService.start(this)"))
        // 화면 표시는 실제 서비스 상태를 함께 봅니다.
        assertTrue(main.contains("BackgroundWatch.realtimeLine(rt, running)"))
    }

    @Test fun homeExposesRealtimeAndPeriodicTogglesWithStatus() {
        assertTrue(layout.contains("android:id=\"@+id/switchHomeRealtime\""))
        assertTrue(layout.contains("android:id=\"@+id/switchHomePeriodic\""))
        assertTrue(layout.contains("android:id=\"@+id/switchPeriodicWatch\""))
        assertTrue(layout.contains("android:id=\"@+id/tvHomeRealtimeStatus\""))
        assertTrue(layout.contains("android:id=\"@+id/tvHomePeriodicStatus\""))
        assertTrue(layout.contains("android:id=\"@+id/tvPeriodicStatus\""))
        assertTrue(layout.contains("@string/home_watch_note"))
        assertTrue(main.contains("onPeriodicToggled"))
        assertTrue(main.contains("BackgroundScan.setEnabled(this, checked)"))
    }

    @Test fun notificationChannelForPeriodicScanExists() {
        val n = File(platformDir, "Notifications.kt").readText()
        assertTrue(n.contains("CHANNEL_SCAN_RESULT"))
        assertTrue(n.contains("\"주기 검사 결과\""))
        assertTrue(n.contains("fun postScanResult("))
        assertTrue(strings.contains("name=\"watch_periodic_desc\""))
        assertTrue(strings.contains("name=\"bg_limit_note\""))
    }
}
