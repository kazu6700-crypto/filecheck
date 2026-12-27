package com.brinworks.filecheck.platform

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.brinworks.filecheck.engine.AppJudge
import com.brinworks.filecheck.engine.AppRecord
import com.brinworks.filecheck.engine.ExemptionKind
import com.brinworks.filecheck.engine.PermissionIncrease
import com.brinworks.filecheck.engine.PermissionWatch
import com.brinworks.filecheck.engine.SafeExemption
import com.brinworks.filecheck.engine.SignatureSet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File

/**
 * 실시간 감시(사용자가 켤 때만 동작).
 * 새 앱 설치(PACKAGE_ADDED)·업데이트(PACKAGE_REPLACED) 순간 그 앱만 확인한다.
 * 상시 전체 재검사 루프는 돌리지 않는다.
 */
class RealtimeWatchService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var receiver: BroadcastReceiver? = null
    @Volatile private var sigSet: SignatureSet? = null
    @Volatile private var sigLoaded = false

    override fun onCreate() {
        super.onCreate()
        Notifications.ensureChannels(this)
        registerPackageReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            WatchPrefs.setRealtimeEnabled(this, false)
            isRunning = false
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        startAsForeground()
        if (!WatchPrefs.realtimeEnabled(this)) {
            isRunning = false
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        // V6.3: 실제로 포그라운드 서비스가 떠 있는 상태를 기록해 화면 표시와 어긋나지 않게 합니다.
        isRunning = true
        if (WatchPrefs.periodicScanEnabled(this)) BackgroundScan.ensureScheduled(this)
        return START_STICKY
    }

    private fun startAsForeground() {
        val n = Notifications.statusNotification(this)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    Notifications.NOTIF_ID_STATUS, n,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(Notifications.NOTIF_ID_STATUS, n)
            }
        } catch (_: Exception) {
            // 알림 권한이 없거나 시작할 수 없으면 조용히 꺼진 상태로 둔다.
            WatchPrefs.setRealtimeEnabled(this, false)
            stopSelf()
        }
    }

    private fun registerPackageReceiver() {
        if (receiver != null) return
        val r = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val i = intent ?: return
                val action = i.action ?: return
                if (action != Intent.ACTION_PACKAGE_ADDED && action != Intent.ACTION_PACKAGE_REPLACED) return
                val pkg = i.data?.schemeSpecificPart ?: i.getStringExtra(Intent.EXTRA_PACKAGE_NAME) ?: return
                scope.launch {
                    try {
                        handlePackage(pkg, action)
                    } catch (_: Exception) {
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        try {
            ContextCompat.registerReceiver(this, r, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            receiver = r
        } catch (_: Exception) {
        }
    }

    private fun handlePackage(pkg: String, action: String) {
        if (pkg == packageName) return
        val inventory = AppInventory(this)
        val rec = inventory.collectPackage(pkg) ?: return
        if (rec.isSystem) return
        val now = System.currentTimeMillis()

        // 설치된 APK 해시를 알려진 악성코드 목록과 대조한다(읽을 수 있을 때만).
        var hash: String? = null
        val dir = rec.sourceDir
        if (!dir.isNullOrBlank()) {
            val f = File(dir)
            hash = FileHashing.sha256File(f, maxBytes = 200L * 1024 * 1024)
        }
        val set = loadSignatures()
        val hashMatch = hash != null && set != null && set.contains(hash)
        val enriched: AppRecord = rec.copy(
            apkSha256 = hash,
            hashChecked = hash != null,
            hashMatch = hashMatch,
            apkSizeBytes = dir?.let { runCatching { File(it).length() }.getOrNull() }
        )
        val apkModel = try {
            OnDeviceModelRepository(this).apkModel()
        } catch (_: Exception) {
            null
        }
        val finding = AppJudge.judge(enriched, now, apkModel)

        // 권한 기준선 비교·갱신(기기 내부에만 저장)
        val store = PermissionStore(this)
        val prev = store.load()
        var increase: PermissionIncrease? = null
        if (prev != null) {
            val (inc, next) = PermissionWatch.checkSingle(prev, enriched, now)
            increase = inc
            if (next != prev) store.save(next)
        } else {
            val all = inventory.collect()
            val (_, snapshot) = PermissionWatch.compareAndUpdate(null, all, now)
            store.save(snapshot)
        }

        // V7.0: '이 앱은 안전해요(다시 안 띄우기)'로 무시한 앱은 '주의' 알림을 다시 띄우지 않는다.
        //       해시 일치(확인된 위협)는 예외가 있어도 그대로 알린다.
        val exempted = try {
            SafeExemption.isExempt(SafeExemptionStore.load(this), ExemptionKind.APP, pkg)
        } catch (_: Exception) {
            false
        }
        when {
            hashMatch -> Notifications.postAppAlert(
                this, finding.label, "알려진 악성코드 목록의 해시와 일치합니다."
            )
            finding.flagged && !exempted -> Notifications.postAppAlert(
                this, finding.label,
                finding.reasonSentence.ifBlank { "접근성 서비스가 켜져 있습니다." }
            )
            increase != null -> Notifications.postAppAlert(this, finding.label, increase.sentence)
            else -> Unit // 조용히 지나간다.
        }
    }

    private fun loadSignatures(): SignatureSet? {
        if (sigLoaded) return sigSet
        sigLoaded = true
        sigSet = try {
            SignatureRepository(this).load()?.set
        } catch (_: Exception) {
            null
        }
        return sigSet
    }

    override fun onDestroy() {
        isRunning = false
        receiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: Exception) {
            }
        }
        receiver = null
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "com.brinworks.filecheck.action.STOP_WATCH"

        /** V6.3: 실시간 감시 포그라운드 서비스가 지금 실제로 떠 있는지(화면 표시·onResume 재동기화에 사용). */
        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            try {
                val i = Intent(context, RealtimeWatchService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(i)
                } else {
                    context.startService(i)
                }
            } catch (_: Exception) {
            }
        }

        fun stop(context: Context) {
            WatchPrefs.setRealtimeEnabled(context, false)
            isRunning = false
            try {
                context.stopService(Intent(context, RealtimeWatchService::class.java))
            } catch (_: Exception) {
            }
        }
    }
}
