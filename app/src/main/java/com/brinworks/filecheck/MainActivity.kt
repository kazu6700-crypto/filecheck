package com.brinworks.filecheck

import android.Manifest
import android.animation.ValueAnimator
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import android.provider.Telephony
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.widget.NestedScrollView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.brinworks.filecheck.engine.ActivityEvent
import com.brinworks.filecheck.engine.GuardianAnimState
import com.brinworks.filecheck.engine.ActivityKind
import com.brinworks.filecheck.engine.ActivityTimeline
import com.brinworks.filecheck.engine.AiCandidate
import com.brinworks.filecheck.engine.BackgroundWatch
import com.brinworks.filecheck.engine.FlaggedItem
import com.brinworks.filecheck.engine.GuardianOnboarding
import com.brinworks.filecheck.engine.KiriniGrowth
import com.brinworks.filecheck.engine.KiriniGrowthState
import com.brinworks.filecheck.engine.KiriniStage
import com.brinworks.filecheck.engine.LastScanCodec
import com.brinworks.filecheck.engine.LastScanSummary
import com.brinworks.filecheck.engine.OnboardingPermission
import com.brinworks.filecheck.engine.PermState
import com.brinworks.filecheck.engine.PermissionRow
import com.brinworks.filecheck.engine.ScanReward
import com.brinworks.filecheck.engine.AppFinding
import com.brinworks.filecheck.engine.AppJudge
import com.brinworks.filecheck.engine.AppRecord
import com.brinworks.filecheck.engine.AppUsageEntry
import com.brinworks.filecheck.engine.AppReport
import com.brinworks.filecheck.engine.ApkJudgement
import com.brinworks.filecheck.engine.AtomicCancellation
import com.brinworks.filecheck.engine.ExemptionEntry
import com.brinworks.filecheck.engine.ExemptionKind
import com.brinworks.filecheck.engine.Ev
import com.brinworks.filecheck.engine.SafeExemption
import com.brinworks.filecheck.engine.ExtractedLink
import com.brinworks.filecheck.engine.FileResult
import com.brinworks.filecheck.engine.GuardianHomeState
import com.brinworks.filecheck.engine.GuardianMessages
import com.brinworks.filecheck.engine.GuardianTheme
import com.brinworks.filecheck.engine.ProtectionMedal
import com.brinworks.filecheck.engine.ProtectionState
import com.brinworks.filecheck.engine.ScanTrendAggregator
import com.brinworks.filecheck.engine.WifiAssessment
import com.brinworks.filecheck.engine.WifiSecurityEvaluator
import com.brinworks.filecheck.engine.WifiSnapshot
import com.brinworks.filecheck.engine.WifiTransport
import com.brinworks.filecheck.engine.FileSort
import com.brinworks.filecheck.engine.FileState
import com.brinworks.filecheck.engine.Issue
import com.brinworks.filecheck.engine.Limits
import com.brinworks.filecheck.engine.LinkGuard
import com.brinworks.filecheck.engine.LinkVerdictType
import com.brinworks.filecheck.engine.PermissionIncrease
import com.brinworks.filecheck.engine.PermissionLabels
import com.brinworks.filecheck.engine.PermissionWatch
import com.brinworks.filecheck.engine.PhishingBlockText
import com.brinworks.filecheck.engine.ReasonText
import com.brinworks.filecheck.engine.ResultCategory
import com.brinworks.filecheck.engine.ResultItem
import com.brinworks.filecheck.engine.ResultLine
import com.brinworks.filecheck.engine.ResultSummary
import com.brinworks.filecheck.engine.ReportExporter
import com.brinworks.filecheck.engine.ScanEngine
import com.brinworks.filecheck.engine.ScanProgress
import com.brinworks.filecheck.engine.ScanReport
import com.brinworks.filecheck.engine.ScanSource
import com.brinworks.filecheck.engine.ScanStatus
import com.brinworks.filecheck.engine.SignatureSet
import com.brinworks.filecheck.engine.StepKind
import com.brinworks.filecheck.engine.StepOutcome
import com.brinworks.filecheck.engine.Tone
import com.brinworks.filecheck.engine.UnusedAppHelper
import com.brinworks.filecheck.engine.formatByteSize
import com.brinworks.filecheck.engine.formatCount
import com.brinworks.filecheck.engine.formatDate
import com.brinworks.filecheck.engine.formatDateTime
import com.brinworks.filecheck.engine.title
import com.brinworks.filecheck.platform.AiAdvisor
import com.brinworks.filecheck.platform.AllFilesAccess
import com.brinworks.filecheck.platform.ApkFileInspector
import com.brinworks.filecheck.platform.AppInventory
import com.brinworks.filecheck.platform.BackgroundScan
import com.brinworks.filecheck.platform.FileHashing
import com.brinworks.filecheck.platform.GuardianHistoryStore
import com.brinworks.filecheck.platform.KiriniPrefs
import com.brinworks.filecheck.platform.LinkCheckService
import com.brinworks.filecheck.platform.LinkReputationService
import com.brinworks.filecheck.platform.Notifications
import com.brinworks.filecheck.platform.OnDeviceModelRepository
import com.brinworks.filecheck.platform.OnboardingPrefs
import com.brinworks.filecheck.platform.PermissionStore
import com.brinworks.filecheck.platform.PhishingBlockStore
import com.brinworks.filecheck.platform.PhishingRepository
import com.brinworks.filecheck.platform.RealtimeWatchService
import com.brinworks.filecheck.platform.SafeExemptionStore
import com.brinworks.filecheck.platform.SafSource
import com.brinworks.filecheck.platform.SignatureRepository
import com.brinworks.filecheck.platform.SmsLinkListenerService
import com.brinworks.filecheck.platform.ThemePrefs
import com.brinworks.filecheck.platform.WatchPrefs
import com.brinworks.filecheck.platform.WifiSecuritySource
import com.brinworks.filecheck.ui.Anim
import com.brinworks.filecheck.ui.GuardianHeroView
import com.brinworks.filecheck.ui.GuardianKirinArt
import com.brinworks.filecheck.ui.Labels as UiLabels
import com.brinworks.filecheck.ui.ResultAdapter
import com.brinworks.filecheck.ui.ScanTrendView
import com.brinworks.filecheck.ui.ThemeColors
import com.brinworks.filecheck.ui.ThemeColorsProvider
import com.brinworks.filecheck.engine.ByteFormat
import com.brinworks.filecheck.engine.DuplicateFinder
import com.brinworks.filecheck.engine.FileEntry
import com.brinworks.filecheck.engine.FileManagerBackend
import com.brinworks.filecheck.engine.FullFolderScanner
import com.brinworks.filecheck.engine.JunkItem
import com.brinworks.filecheck.engine.JunkScanner
import com.brinworks.filecheck.platform.SafFileOps
import com.brinworks.filecheck.platform.UsageStatsSource
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.materialswitch.MaterialSwitch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

class MainActivity : AppCompatActivity() {

    private enum class Screen { DASHBOARD, CLEANER, FILES, LOG, PROGRESS, RESULT, ONBOARDING }
    /** V6.8: 첫 실행 온보딩의 2단계 — 1단계 인트로(브린가드 소개) → 2단계 권한 안내(리스트 5행). */
    private enum class OnboardingStage { INTRO, PERMISSIONS }
    private enum class ScanMode { FULL, APP, APK, SMS, FOLDER }
    private enum class ResultFilter { THREAT, CAUTION, INFO, ALL }
    private enum class CleanerMode { SAF, FULL }

    private data class FoundCard(val tag: String, val title: String, val reason: String, val threat: Boolean)

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var scanJob: Job? = null
    private var uiTickerJob: Job? = null
    private var activeCancel: AtomicCancellation? = null
    private var repository: SignatureRepository? = null
    private var phishingRepository: PhishingRepository? = null
    private var aiAdvisor: AiAdvisor? = null
    private var linkReputationService: LinkReputationService? = null
    private var permissionStore: PermissionStore? = null
    private var sigSet: SignatureSet? = null
    private var sigFromActive = false

    private var currentScreen = Screen.DASHBOARD
    private var lastScanMode = ScanMode.APP
    private var lastFolderUri: Uri? = null

    // 결과 상태
    private var outcomes: List<StepOutcome> = emptyList()
    private var allItems: List<ResultItem> = emptyList()
    private var increases: List<PermissionIncrease> = emptyList()
    private var selectedStep: StepKind? = null
    private var resultFilter = ResultFilter.ALL
    private var resultHeadline = ""
    private var resultSecondary = ""
    private var resultNotes: List<String> = emptyList()
    private var pendingExportText = ""
    private var pendingRealtimeEnable = false
    private var pendingSmsEnable = false
    private var pendingSmsSettings = false
    private var pendingSmsRecent = false
    private var suppressWatchToggle = false
    private var suppressFilter = false
    private var onboardingBuilt = false
    private var onboardingFromSettings = false
    private var onboardingStage = OnboardingStage.INTRO
    private var onboardingIntroBuilt = false
    private var onboardingIntroScroll: ScrollView? = null
    private var onboardingPermScroll: ScrollView? = null
    private var onboardingIntroCtaBar: LinearLayout? = null
    private var onboardingIntroBox: LinearLayout? = null
    private var introSigText: TextView? = null
    private var tvOnboardLocation: TextView? = null
    private var tvOnboardTitle: TextView? = null
    private var tvOnboardCount: TextView? = null
    private var progressOnboard: ProgressBar? = null
    private val permRowViews = LinkedHashMap<OnboardingPermission, PermRowViews>()
    private var onboardStartBtn: MaterialButton? = null
    private var onboardSkipBtn: MaterialButton? = null
    private var onboardCloseBtn: MaterialButton? = null
    private var onboardingCtaBar: LinearLayout? = null
    private var pendingNotifFromChip = false

    // 라이브 진행 상태(IO 스레드에서 갱신, UI가 130ms 간격으로 모아서 반영)
    private val uiLock = Any()
    private var uiCount = 0
    private var uiCountLabel = ""
    private var uiFraction = 0f
    private var uiBase = 0f
    private var uiSpan = 1f
    private var uiTarget = ""
    private var uiPath = ""
    private var uiBytes = ""
    private var uiPhase = ""
    private val uiStream = ArrayDeque<String>()
    private val uiFound = ArrayDeque<FoundCard>()
    private var progressAnimator: ValueAnimator? = null
    private var lastPhaseText = ""
    private var lastTargetText = ""
    private var lastPathText = ""
    private val foundCardViews = ArrayList<View>()

    // 뷰
    private lateinit var sectionLog: View
    private lateinit var sectionProgress: View
    private lateinit var sectionResult: View
    private lateinit var btnSettings: TextView
    private lateinit var btnLog: TextView
    private lateinit var btnAppScan: MaterialButton
    private lateinit var btnApkScan: MaterialButton
    private lateinit var btnSmsScan: MaterialButton
    private lateinit var switchRealtime: MaterialSwitch
    private lateinit var switchSmsWatch: MaterialSwitch
    private lateinit var tvRealtimeStatus: TextView
    private lateinit var tvSmsWatchStatus: TextView
    private lateinit var tvSigStatus: TextView
    private lateinit var tvSigMeta: TextView
    private lateinit var tvSigNote: TextView
    private lateinit var tvProgressPhase: TextView
    private lateinit var tvProgressPercent: TextView
    private lateinit var tvProgressCount: TextView
    private lateinit var tvProgressCountLabel: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvProgressTarget: TextView
    private lateinit var tvProgressPath: TextView
    private lateinit var tvProgressBytes: TextView
    private lateinit var foundBox: LinearLayout
    private lateinit var streamBox: LinearLayout
    private lateinit var btnCancel: MaterialButton
    private lateinit var resultHeader: View
    private lateinit var tvVerdict: TextView
    private lateinit var tvVerdictNote: TextView
    private lateinit var tvFunLine: TextView
    private lateinit var tvHeroNum: TextView
    private lateinit var tvHeroLabel: TextView
    private lateinit var tvSummaryNums: TextView
    private lateinit var tvPartialNote: TextView
    private lateinit var stepBox: LinearLayout
    private lateinit var tvIncreaseLine: TextView
    private lateinit var filterGroup: ChipGroup
    private lateinit var chipThreat: Chip
    private lateinit var chipCaution: Chip
    private lateinit var chipInfo: Chip
    private lateinit var chipAll: Chip
    private lateinit var rvResults: RecyclerView
    private lateinit var tvResultEmpty: TextView
    private lateinit var btnExport: MaterialButton
    private lateinit var btnRescan: MaterialButton
    private lateinit var btnHome: MaterialButton
    private lateinit var resultAdapter: ResultAdapter

    // V4 홈 대시보드 · 하단 탭
    private lateinit var sectionDashboard: View
    private lateinit var sectionCleaner: View
    private lateinit var sectionFiles: View
    private lateinit var tvDashStoragePct: TextView
    private lateinit var tvDashStorageFree: TextView
    private lateinit var tvDashStorageTotal: TextView
    private lateinit var progressStorage: ProgressBar
    private lateinit var btnDashScan: MaterialButton
    private lateinit var tabHome: TextView
    private lateinit var tabCleaner: TextView
    private lateinit var tabFiles: TextView
    private lateinit var bottomNav: View
    private var dashThreats = 0
    private var dashCautions = 0
    private var dashScanned = false
    private var lastScanAt = 0L

    // V6.2 가디언 키리니 홈(원형 전체 검사 버튼) · 활동·로그 · 히어로 애니메이션
    private lateinit var statusPill: View
    private lateinit var tvPillMark: TextView
    private lateinit var tvPillTitle: TextView
    private lateinit var tvPillWifi: TextView
    private lateinit var tvPillCipher: TextView
    private lateinit var tvSpeechBubble: TextView
    private lateinit var heroCard: View
    private lateinit var ivHero: GuardianHeroView
    private lateinit var tvHeroBadge: TextView
    private lateinit var btnCleanerShortcut: View
    private lateinit var btnSmsWatchShortcut: View
    private lateinit var tvSmsWatchShortcut: TextView
    private lateinit var tvTileWifiStatus: TextView
    private lateinit var btnWifiCheck: MaterialButton
    private lateinit var tvMedalTier: TextView
    private lateinit var tvMedalSymbol: TextView
    private lateinit var tvMedalProgress: TextView
    private lateinit var tvMedalNext: TextView
    private lateinit var progressMedal: ProgressBar
    private lateinit var tvTrendSummary: TextView
    private lateinit var scanTrendView: ScanTrendView
    private lateinit var timelineBox: LinearLayout
    private lateinit var progressHero: GuardianHeroView
    private lateinit var tvProgressHeal: TextView
    private lateinit var sectionOnboarding: View
    private lateinit var onboardingBox: LinearLayout
    private lateinit var tvKiriniLine: TextView
    private lateinit var progressKirini: ProgressBar
    private lateinit var btnLogBack: TextView
    private lateinit var tvLastScanBody: TextView
    private lateinit var switchHomeRealtime: MaterialSwitch
    private lateinit var switchHomePeriodic: MaterialSwitch
    private lateinit var switchPeriodicWatch: MaterialSwitch
    private lateinit var tvHomeRealtimeStatus: TextView
    private lateinit var tvHomeRealtimePermChip: TextView
    private lateinit var tvHomePeriodicStatus: TextView
    private lateinit var tvPeriodicStatus: TextView
    private lateinit var tvHomeMeta: TextView
    private lateinit var ivResultKirini: ImageView
    private lateinit var tvFoodGrant: TextView
    private lateinit var skippedBox: LinearLayout
    private lateinit var resultScroll: NestedScrollView
    private var palette: ThemeColors? = null
    private var lastWifiAssessment: WifiAssessment? = null
    private var pendingSmsWarning: SmsWarning? = null
    private var healFound = false
    private var pendingCelebrate = false
    /** V7.0: '이 앱은 안전해요(다시 안 띄우기)' 예외 목록(기기 안 저장). */
    private var exemptionEntries: List<ExemptionEntry> = emptyList()
    /** V7.0: 예외 토글 뒤 결과 요약 문구를 다시 계산할 때 쓰는 값. */
    private var resultIncomplete = false
    private var resultSkippedAny = false
    private var resultSummaryKind: StepKind? = null

    /** V6.5: 권한 행 하나의 배지 · 보조 안내 · 「앱 정보 열기」 버튼 뷰 묶음. */
    private data class PermRowViews(
        val badge: TextView,
        val note: TextView,
        val appInfo: MaterialButton
    )

    /** 위험한 문자 링크 경고 대화상자에 넘기는 값. */
    private data class SmsWarning(
        val host: String,
        val path: String,
        val type: String,
        val basis: String,
        val reason: String
    )

    // V4 클리너
    private lateinit var btnCleanerFullScan: MaterialButton
    private lateinit var btnCleanerPick: MaterialButton
    private lateinit var btnCleanerCancel: TextView
    private lateinit var btnCleanerDelete: MaterialButton
    private lateinit var btnCleanerSelectAll: TextView
    private lateinit var tvCleanerNote: TextView
    private lateinit var cleanerList: LinearLayout
    private lateinit var btnCleanerUnused: MaterialButton
    private lateinit var tvCleanerUnusedNote: TextView
    private lateinit var cleanerUnusedList: LinearLayout
    private var cleanerTreeUri: Uri? = null
    private var cleanerEntries: List<FileEntry> = emptyList()
    private var cleanerDocByPath: Map<String, String> = emptyMap()
    private val cleanerSelected = mutableSetOf<String>()
    private val cleanerChecks = mutableMapOf<String, CheckBox>()
    private var cleanerBusy = false
    private var cleanerAllSelected = false
    private var cleanerUnusedBusy = false
    private var pendingUsageAccess = false
    private var pendingUnusedRefresh = false
    // V6.6 전체 폴더 검사(모든 파일 액세스)
    private var cleanerMode = CleanerMode.SAF
    private var cleanerFullRoot = ""
    @Volatile private var cleanerFullCancelRequested = false
    private var pendingFullCleanerScan = false
    private var pendingFromCleanerButton = false

    // V4 파일 관리
    private lateinit var filesBrowserBox: View
    private lateinit var btnFilesBrowse: MaterialButton
    private lateinit var btnFilesFolder: MaterialButton
    private lateinit var btnFilesApk: MaterialButton
    private lateinit var tvFilesPath: TextView
    private lateinit var btnFilesUp: TextView
    private lateinit var btnFilesSort: TextView
    private lateinit var etFilesSearch: EditText
    private lateinit var tvFilesSummary: TextView
    private lateinit var btnFilesSelectAll: TextView
    private lateinit var btnFilesDelete: MaterialButton
    private lateinit var filesList: LinearLayout
    private lateinit var tvFilesEmpty: TextView
    private var filesTreeUri: Uri? = null
    private val filesDirStack = ArrayDeque<Pair<String, String>>()
    private var filesNodes: List<Pair<FileEntry, String>> = emptyList()
    private val filesSelected = mutableSetOf<String>()
    private var filesSort = FileSort.NAME_ASC
    private var filesSearchResults = false
    private var filesBusy = false
    private var filesSearchJob: Job? = null

    private val cleanerTreeLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            val uri = res.data?.data
            if (res.resultCode != RESULT_OK || uri == null) {
                toast(getString(R.string.cleaner_pick_cancelled))
                return@registerForActivityResult
            }
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            cleanerTreeUri = uri
            runCleanerScan(uri)
        }

    private val filesTreeLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            val uri = res.data?.data
            if (res.resultCode != RESULT_OK || uri == null) {
                toast(getString(R.string.files_pick_cancelled))
                return@registerForActivityResult
            }
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            filesTreeUri = uri
            filesDirStack.clear()
            filesDirStack.addLast(SafFileOps.treeRootDocId(uri) to SafFileOps.treeRootName(uri))
            filesSelected.clear()
            etFilesSearch.setText("")
            filesBrowserBox.visibility = View.VISIBLE
            refreshFilesBrowser()
        }

    private val apkPicker =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) onApkPicked(uri)
        }

    private val folderLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            val uri = res.data?.data
            if (res.resultCode != RESULT_OK || uri == null) {
                toast(getString(R.string.saf_cancelled))
                return@registerForActivityResult
            }
            if (uri.authority != SafSource.SUPPORTED_AUTHORITY) {
                toast(getString(R.string.saf_unsupported_location))
                return@registerForActivityResult
            }
            lastFolderUri = uri
            startFolderScan(uri)
        }

    private val notifPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            onNotificationPermissionResult(granted)
        }

    private val smsPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (pendingSmsRecent) {
                pendingSmsRecent = false
                if (granted) startRecentSmsScan() else onSmsPermissionDenied()
            }
        }

    // V6.5: 온보딩 알림·문자 권한 행. 결과를 무시하지 않고 상태 머신(onOnboardingPermResult)으로 처리합니다.
    private val onboardNotifLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            onOnboardingPermResult(OnboardingPermission.POST_NOTIFICATIONS, granted)
        }

    private val onboardSmsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            onOnboardingPermResult(OnboardingPermission.READ_SMS, granted)
        }

    // V6.6: Android 10 이하에서만 쓰는 '모든 파일 액세스' 행의 저장소 읽기 권한 요청입니다.
    // V6.7: 허용됐으면 권한 설정 행에서 돌아온 경우에도 대화상자 없이 전체 폴더 검사를 시작합니다.
    private val onboardStorageLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            onOnboardingPermResult(OnboardingPermission.ALL_FILES_ACCESS, granted)
            if (pendingFullCleanerScan && !pendingFromCleanerButton && (granted || AllFilesAccess.isGranted(this))) {
                pendingFullCleanerScan = false
                handleFullCleanerPermissionReturn(true, fromCleanerButton = false)
            }
        }

    // V6.3: 검사 결과에서 ‘문자 권한 주기’를 눌러 허용했으면 곧바로 전체 검사를 다시 시작합니다.
    // V6.5: 거부 · 영구 거부이면 토스트만 띄우지 않고 앱 설정으로 가는 대화상자를 보여 줍니다.
    private val skippedSmsPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                toast(getString(R.string.skipped_sms_granted_rerun))
                startFullScan()
            } else {
                onSmsPermissionDenied()
            }
        }

    private val exportLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
            onExportUri(uri)
        }

    // V6.7: Android 10 이하에서 '정리 후보 찾기'의 저장소 읽기 권한 요청 결과입니다. 대화상자 없이 바로 이어집니다.
    private val storagePermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (pendingFullCleanerScan) {
                pendingFullCleanerScan = false
                val fromCleanerButton = pendingFromCleanerButton
                pendingFromCleanerButton = false
                handleFullCleanerPermissionReturn(granted, fromCleanerButton)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        // V5: 고른 테마(기본 민트 · 다크 네이비 · 오렌지 · 스카이 블루)를 화면 구성 전에 적용합니다.
        setTheme(ThemePrefs.themeRes(this))
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        palette = null
        bindViews()
        repository = SignatureRepository(applicationContext)
        phishingRepository = PhishingRepository(applicationContext)
        aiAdvisor = AiAdvisor(applicationContext)
        linkReputationService = LinkReputationService(applicationContext)
        permissionStore = PermissionStore(applicationContext)
        Notifications.ensureChannels(this)

        resultAdapter = ResultAdapter()
        resultAdapter.onExemptToggle = { item -> onResultExemptToggled(item) }
        rvResults.layoutManager = LinearLayoutManager(this)
        rvResults.adapter = resultAdapter
        exemptionEntries = SafeExemptionStore.load(this)

        btnSettings.setOnClickListener { showSettingsDialog() }
        btnLog.setOnClickListener { showScreen(Screen.LOG) }
        btnAppScan.setOnClickListener { startAppScan() }
        btnApkScan.setOnClickListener {
            lastScanMode = ScanMode.APK
            apkPicker.launch(arrayOf("*/*"))
        }
        btnSmsScan.setOnClickListener {
            lastScanMode = ScanMode.SMS
            showSmsDialog()
        }
        btnCancel.setOnClickListener { cancelScan() }
        btnRescan.setOnClickListener { rescanLast() }
        btnHome.setOnClickListener {
            showScreen(Screen.DASHBOARD)
            refreshWatchUi()
        }
        btnDashScan.setOnClickListener { startFullScan() }
        heroCard.setOnClickListener { onKiriniTapped() }
        ivResultKirini.setOnClickListener { onResultKiriniTapped() }
        btnCleanerShortcut.setOnClickListener { showCleanerPickIntro(viewCleaner = true) }
        btnSmsWatchShortcut.setOnClickListener { showSmsWatchDialog() }
        btnLogBack.setOnClickListener {
            showScreen(Screen.DASHBOARD)
            refreshWatchUi()
        }
        btnWifiCheck.setOnClickListener { runWifiCheck() }
        tvHomeRealtimePermChip.setOnClickListener { requestNotifFromHomeChip() }
        tabHome.setOnClickListener { showScreen(Screen.DASHBOARD) }
        tabCleaner.setOnClickListener { showScreen(Screen.CLEANER) }
        tabFiles.setOnClickListener { showScreen(Screen.FILES) }
        btnCleanerFullScan.setOnClickListener { onFullCleanerClicked() }
        btnCleanerCancel.setOnClickListener { cancelFullCleanerScan() }
        btnCleanerPick.setOnClickListener {
            if (cleanerBusy) return@setOnClickListener
            // V6.4: 클리너 탭의 버튼도 홈 ‘정리’ 카드와 같은 설명 대화상자를 거친 뒤 폴더 선택기로 넘어갑니다.
            showCleanerPickIntro(viewCleaner = false)
        }
        btnCleanerDelete.setOnClickListener { confirmCleanerDelete() }
        btnCleanerSelectAll.setOnClickListener { toggleCleanerSelectAll() }
        btnCleanerUnused.setOnClickListener { onFindUnusedClicked() }
        btnFilesBrowse.setOnClickListener { openFilesTreePicker() }
        btnFilesFolder.setOnClickListener { openFolderPicker() }
        btnFilesApk.setOnClickListener {
            lastScanMode = ScanMode.APK
            apkPicker.launch(arrayOf("*/*"))
        }
        btnFilesUp.setOnClickListener { filesGoUp() }
        btnFilesSort.setOnClickListener { cycleFilesSort() }
        btnFilesSelectAll.setOnClickListener { toggleFilesSelectAll() }
        btnFilesDelete.setOnClickListener { confirmFilesDelete() }
        etFilesSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) { onFilesSearchChanged(s?.toString().orEmpty()) }
        })
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when (currentScreen) {
                    Screen.CLEANER, Screen.FILES, Screen.LOG, Screen.RESULT -> showScreen(Screen.DASHBOARD)
                    Screen.PROGRESS -> cancelScan()
                    Screen.ONBOARDING -> {
                        if (!OnboardingPrefs.isDone(this@MainActivity) && !onboardingFromSettings) finishOnboarding(skipped = true) else showScreen(Screen.DASHBOARD)
                    }
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })
        btnExport.setOnClickListener { showExportDialog() }
        tvIncreaseLine.setOnClickListener { if (increases.isNotEmpty()) showIncreasesDialog() }

        switchRealtime.setOnCheckedChangeListener { _, checked ->
            if (!suppressWatchToggle) onRealtimeToggled(checked)
        }
        switchHomeRealtime.setOnCheckedChangeListener { _, checked ->
            if (!suppressWatchToggle) onRealtimeToggled(checked)
        }
        switchSmsWatch.setOnCheckedChangeListener { _, checked ->
            if (!suppressWatchToggle) onSmsToggled(checked)
        }
        switchHomePeriodic.setOnCheckedChangeListener { _, checked ->
            if (!suppressWatchToggle) onPeriodicToggled(checked)
        }
        switchPeriodicWatch.setOnCheckedChangeListener { _, checked ->
            if (!suppressWatchToggle) onPeriodicToggled(checked)
        }
        filterGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            if (suppressFilter) return@setOnCheckedStateChangeListener
            resultFilter = when (checkedIds.firstOrNull()) {
                R.id.chipThreat -> ResultFilter.THREAT
                R.id.chipCaution -> ResultFilter.CAUTION
                R.id.chipInfo -> ResultFilter.INFO
                else -> ResultFilter.ALL
            }
            applyResultFilter()
        }
        tvResultEmpty.setOnClickListener(null)

        dashScanned = WatchPrefs.scanDone(this)
        dashThreats = WatchPrefs.lastScanThreats(this)
        dashCautions = WatchPrefs.lastScanCautions(this)
        lastScanAt = WatchPrefs.lastScanAt(this)

        buildOnboarding()
        buildOnboardingIntro()
        // V6.3 첫 실행: 권한 온보딩을 먼저 보여 주고, 이미 마쳤으면 홈으로 바로 들어옵니다.
        if (!OnboardingPrefs.isDone(this)) showScreen(Screen.ONBOARDING) else showScreen(Screen.DASHBOARD)
        refreshWatchUi()
        handleIntent(intent)
        loadSignature()
        loadPhishingAsync()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        // V6.7: 모든 파일 액세스 설정 화면에서 돌아오면 대화상자 없이 바로 전체 폴더 검사를 시작합니다.
        if (pendingFullCleanerScan) {
            pendingFullCleanerScan = false
            val fromCleanerButton = pendingFromCleanerButton
            pendingFromCleanerButton = false
            handleFullCleanerPermissionReturn(AllFilesAccess.isGranted(this), fromCleanerButton)
        }
        applyFullCleanerButtonLabel()
        if (pendingSmsSettings) {
            pendingSmsSettings = false
            if (isNotificationListenerEnabled()) {
                WatchPrefs.setSmsWatchEnabled(this, true)
                toast(getString(R.string.watch_sms_enabled_toast))
            } else {
                WatchPrefs.setSmsWatchEnabled(this, false)
                toast(getString(R.string.watch_sms_denied))
            }
        }
        if (pendingUsageAccess) {
            pendingUsageAccess = false
            if (UsageStatsSource.hasUsageAccess(this)) {
                runUnusedScan()
            } else {
                toast(getString(R.string.cleaner_unused_access_denied))
            }
        } else if (pendingUnusedRefresh && currentScreen == Screen.CLEANER && UsageStatsSource.hasUsageAccess(this)) {
            pendingUnusedRefresh = false
            runUnusedScan()
        }
        // V6.5: 시스템 설정 화면에서 돌아오면 온보딩 배지·진행률(N/4)을 즉시 갱신합니다.
        if (currentScreen == Screen.ONBOARDING) refreshOnboardingStates()
        // V6.3: 재부팅·강제 종료 뒤에도 ‘켜짐’ 표시와 실제 서비스가 어긋나지 않도록 동기화합니다.
        syncBackgroundState()
        refreshWatchUi()
        if (currentScreen == Screen.DASHBOARD) refreshDashboard()
    }

    /** V6.3: 저장된 설정과 실제 백그라운드 서비스·예약 상태를 맞춥니다. */
    private fun syncBackgroundState() {
        try {
            if (WatchPrefs.realtimeEnabled(this) && !RealtimeWatchService.isRunning) {
                RealtimeWatchService.start(this)
            }
            if (WatchPrefs.periodicScanEnabled(this)) BackgroundScan.ensureScheduled(this)
        } catch (_: Exception) {
        }
        scope.launch {
            delay(500)
            if (isFinishing || isDestroyed) return@launch
            refreshWatchUi()
            if (currentScreen == Screen.DASHBOARD) refreshDashboard()
        }
    }

    override fun onDestroy() {
        cleanerFullCancelRequested = true
        scanJob?.cancel()
        uiTickerJob?.cancel()
        if (::progressHero.isInitialized) stopHealAnimation()
        scope.cancel()
        super.onDestroy()
    }

    private fun bindViews() {
        sectionLog = findViewById(R.id.sectionLog)
        sectionProgress = findViewById(R.id.sectionProgress)
        sectionResult = findViewById(R.id.sectionResult)
        btnSettings = findViewById(R.id.btnSettings)
        btnLog = findViewById(R.id.btnLog)
        btnAppScan = findViewById(R.id.btnAppScan)
        btnApkScan = findViewById(R.id.btnApkScan)
        btnSmsScan = findViewById(R.id.btnSmsScan)
        switchRealtime = findViewById(R.id.switchRealtime)
        switchSmsWatch = findViewById(R.id.switchSmsWatch)
        tvRealtimeStatus = findViewById(R.id.tvRealtimeStatus)
        tvSmsWatchStatus = findViewById(R.id.tvSmsWatchStatus)
        tvSigStatus = findViewById(R.id.tvSigStatus)
        tvSigMeta = findViewById(R.id.tvSigMeta)
        tvSigNote = findViewById(R.id.tvSigNote)
        tvProgressPhase = findViewById(R.id.tvProgressPhase)
        tvProgressPercent = findViewById(R.id.tvProgressPercent)
        tvProgressCount = findViewById(R.id.tvProgressCount)
        tvProgressCountLabel = findViewById(R.id.tvProgressCountLabel)
        progressBar = findViewById(R.id.progressBar)
        tvProgressTarget = findViewById(R.id.tvProgressTarget)
        tvProgressPath = findViewById(R.id.tvProgressPath)
        tvProgressBytes = findViewById(R.id.tvProgressBytes)
        foundBox = findViewById(R.id.foundBox)
        streamBox = findViewById(R.id.streamBox)
        btnCancel = findViewById(R.id.btnCancel)
        resultHeader = findViewById(R.id.resultHeader)
        tvVerdict = findViewById(R.id.tvVerdict)
        tvVerdictNote = findViewById(R.id.tvVerdictNote)
        tvFunLine = findViewById(R.id.tvFunLine)
        tvHeroNum = findViewById(R.id.tvHeroNum)
        tvHeroLabel = findViewById(R.id.tvHeroLabel)
        tvSummaryNums = findViewById(R.id.tvSummaryNums)
        tvPartialNote = findViewById(R.id.tvPartialNote)
        stepBox = findViewById(R.id.stepBox)
        tvIncreaseLine = findViewById(R.id.tvIncreaseLine)
        filterGroup = findViewById(R.id.filterGroup)
        chipThreat = findViewById(R.id.chipThreat)
        chipCaution = findViewById(R.id.chipCaution)
        chipInfo = findViewById(R.id.chipInfo)
        chipAll = findViewById(R.id.chipAll)
        rvResults = findViewById(R.id.rvResults)
        tvResultEmpty = findViewById(R.id.tvResultEmpty)
        btnExport = findViewById(R.id.btnExport)
        btnRescan = findViewById(R.id.btnRescan)
        btnHome = findViewById(R.id.btnHome)

        sectionDashboard = findViewById(R.id.sectionDashboard)
        sectionCleaner = findViewById(R.id.sectionCleaner)
        sectionFiles = findViewById(R.id.sectionFiles)
        tvDashStoragePct = findViewById(R.id.tvDashStoragePct)
        tvDashStorageFree = findViewById(R.id.tvDashStorageFree)
        tvDashStorageTotal = findViewById(R.id.tvDashStorageTotal)
        progressStorage = findViewById(R.id.progressStorage)
        btnDashScan = findViewById(R.id.btnDashScan)
        statusPill = findViewById(R.id.statusPill)
        tvPillMark = findViewById(R.id.tvPillMark)
        tvPillTitle = findViewById(R.id.tvPillTitle)
        tvPillWifi = findViewById(R.id.tvPillWifi)
        tvPillCipher = findViewById(R.id.tvPillCipher)
        tvSpeechBubble = findViewById(R.id.tvSpeechBubble)
        heroCard = findViewById(R.id.heroCard)
        ivHero = findViewById(R.id.ivHero)
        tvHeroBadge = findViewById(R.id.tvHeroBadge)
        tvTileWifiStatus = findViewById(R.id.tvTileWifiStatus)
        btnWifiCheck = findViewById(R.id.btnWifiCheck)
        btnCleanerShortcut = findViewById(R.id.btnCleanerShortcut)
        btnSmsWatchShortcut = findViewById(R.id.btnSmsWatchShortcut)
        tvSmsWatchShortcut = findViewById(R.id.tvSmsWatchShortcut)
        tvMedalTier = findViewById(R.id.tvMedalTier)
        tvMedalSymbol = findViewById(R.id.tvMedalSymbol)
        tvMedalProgress = findViewById(R.id.tvMedalProgress)
        tvMedalNext = findViewById(R.id.tvMedalNext)
        progressMedal = findViewById(R.id.progressMedal)
        tvTrendSummary = findViewById(R.id.tvTrendSummary)
        scanTrendView = findViewById(R.id.scanTrendView)
        timelineBox = findViewById(R.id.timelineBox)
        progressHero = findViewById(R.id.progressHero)
        tvProgressHeal = findViewById(R.id.tvProgressHeal)
        // V6.3
        sectionOnboarding = findViewById(R.id.sectionOnboarding)
        onboardingBox = findViewById(R.id.onboardingBox)
        onboardingCtaBar = findViewById(R.id.onboardingCtaBar)
        // V6.8: 1단계 인트로(처음 실행에만) — 2단계 권한 안내는 위 onboardingScroll / onboardingBox 그대로
        onboardingIntroScroll = findViewById(R.id.onboardingIntroScroll)
        onboardingPermScroll = findViewById(R.id.onboardingScroll)
        onboardingIntroCtaBar = findViewById(R.id.onboardingIntroCtaBar)
        onboardingIntroBox = findViewById(R.id.onboardingIntroBox)
        tvKiriniLine = findViewById(R.id.tvKiriniLine)
        progressKirini = findViewById(R.id.progressKirini)
        btnLogBack = findViewById(R.id.btnLogBack)
        tvLastScanBody = findViewById(R.id.tvLastScanBody)
        switchHomeRealtime = findViewById(R.id.switchHomeRealtime)
        switchHomePeriodic = findViewById(R.id.switchHomePeriodic)
        switchPeriodicWatch = findViewById(R.id.switchPeriodicWatch)
        tvHomeRealtimeStatus = findViewById(R.id.tvHomeRealtimeStatus)
        tvHomeRealtimePermChip = findViewById(R.id.tvHomeRealtimePermChip)
        tvHomePeriodicStatus = findViewById(R.id.tvHomePeriodicStatus)
        tvPeriodicStatus = findViewById(R.id.tvPeriodicStatus)
        tvHomeMeta = findViewById(R.id.tvHomeMeta)
        ivResultKirini = findViewById(R.id.ivResultKirini)
        tvFoodGrant = findViewById(R.id.tvFoodGrant)
        skippedBox = findViewById(R.id.skippedBox)
        resultScroll = findViewById(R.id.resultScroll)
        tabHome = findViewById(R.id.tabHome)
        tabCleaner = findViewById(R.id.tabCleaner)
        tabFiles = findViewById(R.id.tabFiles)
        btnCleanerFullScan = findViewById(R.id.btnCleanerFullScan)
        btnCleanerPick = findViewById(R.id.btnCleanerPick)
        btnCleanerCancel = findViewById(R.id.btnCleanerCancel)
        btnCleanerDelete = findViewById(R.id.btnCleanerDelete)
        btnCleanerSelectAll = findViewById(R.id.btnCleanerSelectAll)
        tvCleanerNote = findViewById(R.id.tvCleanerNote)
        cleanerList = findViewById(R.id.cleanerList)
        btnCleanerUnused = findViewById(R.id.btnCleanerUnused)
        tvCleanerUnusedNote = findViewById(R.id.tvCleanerUnusedNote)
        cleanerUnusedList = findViewById(R.id.cleanerUnusedList)

        bottomNav = findViewById(R.id.bottomNav)
        filesBrowserBox = findViewById(R.id.filesBrowserBox)
        btnFilesBrowse = findViewById(R.id.btnFilesBrowse)
        btnFilesFolder = findViewById(R.id.btnFilesFolder)
        btnFilesApk = findViewById(R.id.btnFilesApk)
        tvFilesPath = findViewById(R.id.tvFilesPath)
        btnFilesUp = findViewById(R.id.btnFilesUp)
        btnFilesSort = findViewById(R.id.btnFilesSort)
        etFilesSearch = findViewById(R.id.etFilesSearch)
        tvFilesSummary = findViewById(R.id.tvFilesSummary)
        btnFilesSelectAll = findViewById(R.id.btnFilesSelectAll)
        btnFilesDelete = findViewById(R.id.btnFilesDelete)
        filesList = findViewById(R.id.filesList)
        tvFilesEmpty = findViewById(R.id.tvFilesEmpty)
        applyFullCleanerButtonLabel()
    }

    private fun pal(): ThemeColors = palette ?: ThemeColorsProvider.of(this).also { palette = it }

    private fun showScreen(screen: Screen) {
        currentScreen = screen
        sectionDashboard.visibility = if (screen == Screen.DASHBOARD) View.VISIBLE else View.GONE
        sectionCleaner.visibility = if (screen == Screen.CLEANER) View.VISIBLE else View.GONE
        sectionFiles.visibility = if (screen == Screen.FILES) View.VISIBLE else View.GONE
        sectionLog.visibility = if (screen == Screen.LOG) View.VISIBLE else View.GONE
        sectionProgress.visibility = if (screen == Screen.PROGRESS) View.VISIBLE else View.GONE
        sectionResult.visibility = if (screen == Screen.RESULT) View.VISIBLE else View.GONE
        sectionOnboarding.visibility = if (screen == Screen.ONBOARDING) View.VISIBLE else View.GONE
        bottomNav.visibility = if (screen == Screen.PROGRESS || screen == Screen.ONBOARDING) View.GONE else View.VISIBLE
        if (screen != Screen.PROGRESS) {
            uiTickerJob?.cancel()
            uiTickerJob = null
            if (::progressHero.isInitialized) stopHealAnimation()
        }
        highlightTab(screen)
        if (screen == Screen.DASHBOARD) refreshDashboard()
        if (screen == Screen.LOG) refreshLogScreen()
        // V6.8: 처음 실행은 1단계 인트로부터, 설정 → ‘권한 설정’은 곧바로 2단계 권한 안내 리스트.
        if (screen == Screen.ONBOARDING) showOnboardingStage(if (onboardingFromSettings) OnboardingStage.PERMISSIONS else OnboardingStage.INTRO)
        if (screen == Screen.CLEANER) applyFullCleanerButtonLabel()
    }

    private fun highlightTab(screen: Screen) {
        val active = when (screen) {
            Screen.DASHBOARD -> 0
            Screen.CLEANER -> 1
            Screen.FILES -> 2
            else -> -1
        }
        val tabs = listOf(tabHome, tabCleaner, tabFiles)
        val c = pal()
        tabs.forEachIndexed { i, tv ->
            tv.setTextColor(if (i == active) c.accent else c.muted)
            tv.setTypeface(null, if (i == active) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        }
    }

    // ---------- V5 가디언 홈 ----------

    private fun refreshDashboard() {
        refreshWifiState(manual = false)
        updateGuardianHero()
        updateDashStatus()
        updateKiriniHome()
        updateHomeWatchUi()
        updateHomeMeta()
        if (pendingCelebrate) {
            pendingCelebrate = false
            ivHero.playDone(GuardianAnimState.IDLE)
        }
    }

    /** 「로그 보기」 화면: 마지막 검사 · 검사 기록 · 7일 차트 · 상세 설정 · 진단 정보. */
    private fun refreshLogScreen() {
        refreshWifiState(manual = false)
        updateStorageGauge()
        updateMedalCard()
        updateTrendCard()
        renderTimeline()
        updateLastScanCard()
        renderPhishingBlockLog()
    }

    /** V6.8: ‘로그 보기’의 「피싱 차단 기록」 — 알림 접근 단계에서 가린 위험 문자 알림(최근 10건). */
    private fun renderPhishingBlockLog() {
        val tv: TextView = findViewById(R.id.tvPhishingBlockLog)
        val list = PhishingBlockStore.load(this)
        if (list.isEmpty()) {
            tv.text = getString(R.string.phishing_block_log_empty)
            return
        }
        val sb = StringBuilder()
        for (r in list.take(10)) {
            if (sb.isNotEmpty()) sb.append("\n")
            sb.append(PhishingBlockText.line(r, formatDateTime(r.atMillis)))
        }
        tv.text = sb.toString()
    }

    private fun updateGuardianHero() {
        ivHero.setStage(KiriniPrefs.load(this).stage)
        ivHero.bindArtwork()
        ivHero.setAccent(pal().accent, pal().accentSoft)
    }

    /** V6.3: 홈의 키리니 단계 그림 · 성장 중 · 보유 먹이 수 · 숫자 없는 성장 막대. */
    private fun updateKiriniHome() {
        val st = KiriniPrefs.load(this)
        ivHero.setStage(st.stage)
        ivHero.bindArtwork()
        tvKiriniLine.text = KiriniGrowth.homeLine(st)
        progressKirini.progress = (KiriniGrowth.progressFraction(st) * 1000f).toInt().coerceIn(0, 1000)
        // V6.4: 키리니 방에서 먹이를 준 뒤 돌아왔을 때 결과 화면의 작은 키리니도 현재 단계로 맞춥니다.
        if (::ivResultKirini.isInitialized) ivResultKirini.setImageResource(GuardianKirinArt.resFor(st.stage))
    }

    private fun updateHomeWatchUi() {
        suppressWatchToggle = true
        val rtEnabled = WatchPrefs.realtimeEnabled(this)
        switchHomeRealtime.isChecked = rtEnabled
        tvHomeRealtimeStatus.text = BackgroundWatch.realtimeLine(rtEnabled, RealtimeWatchService.isRunning)
        val pEnabled = WatchPrefs.periodicScanEnabled(this)
        switchHomePeriodic.isChecked = pEnabled
        tvHomePeriodicStatus.text = BackgroundWatch.periodicLine(pEnabled, WatchPrefs.periodicLastRunAt(this))
        suppressWatchToggle = false
        updateNotifPermChip()
    }

    /** V6.5: 홈 ‘백그라운드 감시’ 카드의 실시간 감시 아래에 알림 권한 상태 칩을 보여 줍니다. */
    private fun updateNotifPermChip() {
        if (!::tvHomeRealtimePermChip.isInitialized) return
        tvHomeRealtimePermChip.visibility = if (Notifications.canPost(this)) View.GONE else View.VISIBLE
    }

    /** V6.3: 마지막 검사 시각과 안전하게 지킨 기간(일). */
    private fun updateHomeMeta() {
        val history = GuardianHistoryStore.load(this)
        val lastLabel = if (lastScanAt > 0L) formatDateTime(lastScanAt) else "-"
        val days = KiriniGrowth.safeDays(history.firstScanAtMillis, System.currentTimeMillis())
        tvHomeMeta.text = GuardianMessages.homeMeta(lastLabel, days)
    }

    /** V6.3: ‘활동 · 로그’의 마지막 검사 카드 — 건수만이 아니라 어떤 항목이었는지 보여 줍니다. */
    private fun updateLastScanCard() {
        val summary = LastScanCodec.decode(OnboardingPrefs.lastResultJson(this))
        if (summary == null) {
            tvLastScanBody.text = getString(R.string.last_scan_empty)
            return
        }
        val sb = StringBuilder()
        sb.append(formatDateTime(summary.atMillis)).append(" · ").append(summary.headline).append("\n")
        sb.append(summary.countsLine())
        if (summary.steps.isNotEmpty()) {
            sb.append("\n")
            for (s in summary.steps) sb.append("· ").append(s).append("\n")
        }
        if (summary.flagged.isNotEmpty()) {
            sb.append("\n")
            for (f in summary.flagged) {
                val tag = if (f.threat) "확인된 위협" else "주의"
                sb.append("· [").append(tag).append("] ").append(f.title).append(" — ").append(f.verdict).append("\n")
            }
        } else {
            sb.append("\n확인된 위협·주의 항목이 없습니다.")
        }
        tvLastScanBody.text = sb.toString().trimEnd()
    }

    /** 기기에서 읽은 실제 Wi-Fi 연결 정보로 점검 결과를 갱신합니다. VPN 보호를 주장하지 않습니다. */
    private fun refreshWifiState(manual: Boolean) {
        val assessment = WifiSecurityEvaluator.assess(WifiSecuritySource.snapshot(this))
        lastWifiAssessment = assessment
        if (::tvTileWifiStatus.isInitialized) tvTileWifiStatus.text = assessment.shortLabel
        if (manual) {
            val now = System.currentTimeMillis()
            GuardianHistoryStore.setLastWifiCheck(this, assessment.headline, now)
            GuardianHistoryStore.addEvent(
                this,
                ActivityEvent(
                    now,
                    ActivityKind.WIFI,
                    "Wi-Fi 암호화 점검",
                    "${assessment.networkName} · ${assessment.headline}"
                )
            )
            toast(getString(R.string.wifi_check_toast, assessment.networkName, assessment.headline))
        }
    }

    private fun runWifiCheck() {
        refreshWifiState(manual = true)
        updateDashStatus()
        renderTimeline()
    }

    private fun updateDashStatus() {
        val wifi = lastWifiAssessment ?: WifiSecurityEvaluator.assess(WifiSnapshot(WifiTransport.OFFLINE))
        val lastLabel = if (lastScanAt > 0L) formatDateTime(lastScanAt) else "-"
        val copy = GuardianMessages.homeCopy(
            GuardianHomeState(dashScanned, dashThreats, dashCautions, wifi, smsAlert = false),
            lastLabel
        )
        val c = pal()
        val isDarkTheme = ThemeColorsProvider.readableOn(c.bg) == android.graphics.Color.WHITE
        val pillBg = when (copy.state) {
            ProtectionState.PROTECTED -> c.accent
            ProtectionState.CAUTION -> if (isDarkTheme) c.caution else 0xFFB86A0B.toInt()
            ProtectionState.NEEDS_SCAN -> if (isDarkTheme) 0xFF2A425E.toInt() else 0xFF5E7186.toInt()
        }
        val onPill = ThemeColorsProvider.readableOn(pillBg)
        statusPill.backgroundTintList = ColorStateList.valueOf(pillBg)
        tvPillTitle.setTextColor(onPill)
        tvPillWifi.setTextColor(ThemeColorsProvider.withAlpha(onPill, 0xD9))
        tvPillMark.setTextColor(onPill)
        tvPillTitle.text = copy.pillTitle
        tvPillWifi.text = copy.pillWifiLine
        tvPillCipher.text = wifi.headline
        tvSpeechBubble.text = copy.speech
        tvHeroBadge.text = copy.heroBadge
    }

    private fun updateMedalCard() {
        val history = GuardianHistoryStore.load(this)
        val days = ProtectionMedal.daysBetween(history.firstScanAtMillis, System.currentTimeMillis())
        val medal = ProtectionMedal.evaluate(history.totalScans, days)
        tvMedalTier.text = medal.tier.label
        tvMedalSymbol.text = medal.tier.symbol
        tvMedalProgress.text = medal.progressLine
        tvMedalNext.text = medal.nextLine
        progressMedal.progress = (medal.fraction * 1000f).toInt().coerceIn(0, 1000)
    }

    private fun updateTrendCard() {
        val history = GuardianHistoryStore.load(this)
        val today = ScanTrendAggregator.epochDayOf(System.currentTimeMillis())
        val trend = ScanTrendAggregator.aggregate(history.daily, today)
        scanTrendView.setEmptyHint(getString(R.string.trend_empty_hint))
        scanTrendView.setTrend(trend, pal())
        tvTrendSummary.text = getString(R.string.trend_summary, trend.totalScans, trend.totalDetections)
    }

    private fun renderTimeline() {
        timelineBox.removeAllViews()
        val events = ActivityTimeline.todayEvents(GuardianHistoryStore.load(this), System.currentTimeMillis())
        if (events.isEmpty()) {
            addTimelineEmptyRow()
            return
        }
        for (e in events.take(8)) timelineBox.addView(buildTimelineRow(e))
        if (events.size > 8) {
            val more = TextView(this).apply {
                text = getString(R.string.timeline_more, events.size - 8)
                textSize = 11f
                setTextColor(pal().muted)
                setPadding(0, dp(6), 0, 0)
            }
            timelineBox.addView(more)
        }
    }

    private fun addTimelineEmptyRow() {
        val c = pal()
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, dp(4))
        }
        val iv = ImageView(this).apply {
            setImageResource(R.drawable.guardian_kirin_badge)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = getString(R.string.heal_badge_desc)
        }
        row.addView(iv, LinearLayout.LayoutParams(dp(56), dp(56)))
        val tv = TextView(this).apply {
            text = ActivityTimeline.emptyMessage()
            textSize = 12f
            setTextColor(c.muted)
            setLineSpacing(0f, 1.2f)
            setPadding(dp(8), 0, 0, 0)
        }
        row.addView(tv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        timelineBox.addView(row)
    }

    private fun buildTimelineRow(e: ActivityEvent): View {
        val c = pal()
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            isBaselineAligned = false
        }
        val time = TextView(this).apply {
            text = ActivityTimeline.timeLabel(e.atMillis)
            textSize = 11f
            setTextColor(c.muted)
            setPadding(0, dp(4), 0, 0)
        }
        row.addView(time, LinearLayout.LayoutParams(dp(38), LinearLayout.LayoutParams.WRAP_CONTENT))
        val rail = FrameLayout(this)
        val line = View(this).apply {
            setBackgroundResource(R.drawable.bg_timeline_line)
            layoutParams = FrameLayout.LayoutParams(dp(2), FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER_HORIZONTAL)
        }
        rail.addView(line)
        val dot = View(this).apply {
            setBackgroundResource(R.drawable.bg_timeline_dot)
            layoutParams = FrameLayout.LayoutParams(dp(10), dp(10), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = dp(7)
            }
        }
        rail.addView(dot)
        row.addView(rail, LinearLayout.LayoutParams(dp(16), LinearLayout.LayoutParams.MATCH_PARENT))
        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(1), 0, dp(8))
        }
        val title = TextView(this).apply {
            text = "[${e.kind.label}] ${e.title}"
            textSize = 13f
            setTextColor(c.navy)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        textCol.addView(title)
        if (e.detail.isNotBlank()) {
            val detail = TextView(this).apply {
                text = e.detail
                textSize = 11f
                setTextColor(c.muted)
                setLineSpacing(0f, 1.15f)
            }
            textCol.addView(detail)
        }
        row.addView(textCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        return row
    }

    /**
     * 검사 중 가디언 키리니 애니메이션입니다.
     * V5의 등간격 진동 대신 GuardianHeroView가 호흡·떠오름·눈 깜빡임·스캔 호를 완만한 사인 곡선으로 그립니다.
     */
    private fun startHealAnimation() {
        healFound = false
        tvProgressHeal.text = GuardianMessages.HEAL_SCANNING
        progressHero.setStage(KiriniPrefs.load(this).stage)
        progressHero.bindArtwork()
        progressHero.setAccent(pal().accent, pal().accentSoft)
        progressHero.setState(GuardianAnimState.SCANNING)
    }

    private fun stopHealAnimation() {
        if (::progressHero.isInitialized) progressHero.setState(GuardianAnimState.IDLE)
    }

    private fun updateStorageGauge() {
        try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.blockCountLong * stat.blockSizeLong
            val free = stat.availableBlocksLong * stat.blockSizeLong
            val used = (total - free).coerceAtLeast(0L)
            val pct = if (total > 0) (used * 100 / total).toInt() else 0
            tvDashStorageFree.text = getString(R.string.dash_storage_free, formatByteSize(free))
            tvDashStoragePct.text = "$pct%"
            tvDashStorageTotal.text = getString(R.string.dash_storage_total, formatByteSize(total), formatByteSize(used))
            progressStorage.progress = (pct * 10).coerceIn(0, 1000)
        } catch (_: Exception) {
            tvDashStorageFree.text = getString(R.string.dash_storage_loading)
        }
    }

    // ---------- 의도(알림 탭으로 들어온 경우) ----------

    private fun handleIntent(i: Intent?) {
        val it = i ?: return
        if (!it.getBooleanExtra(Notifications.EXTRA_OPEN_LINK_VERDICT, false)) return
        val host = it.getStringExtra(Notifications.EXTRA_LINK_HOST) ?: ""
        val path = it.getStringExtra(Notifications.EXTRA_LINK_PATH) ?: ""
        val type = it.getStringExtra(Notifications.EXTRA_LINK_TYPE) ?: "UNKNOWN"
        val basis = it.getStringExtra(Notifications.EXTRA_LINK_BASIS) ?: ""
        val reason = it.getStringExtra(Notifications.EXTRA_LINK_REASON) ?: ""
        it.removeExtra(Notifications.EXTRA_OPEN_LINK_VERDICT)
        showLinkVerdictDialog(host, path, type, basis, reason)
    }

    private fun showLinkVerdictDialog(host: String, path: String, type: String, basis: String, reason: String) {
        if (type == LinkVerdictType.LISTED.name || type == LinkVerdictType.AI_CAUTION.name || type == LinkVerdictType.REPUTATION_CAUTION.name ||
            type == LinkVerdictType.ON_DEVICE_CAUTION.name || type == LinkVerdictType.IP_CAUTION.name) {
            showSmsRiskWarningDialog(SmsWarning(host, path, type, basis, reason))
            return
        }
        val display = if (path.isEmpty()) host else "$host$path"
        val verdict = when (type) {
            LinkVerdictType.WHITELISTED.name -> "정상 도메인 목록에 있는 주소입니다."
            else -> "확인 안 됨 · 알려진 목록에서 찾지 못했습니다."
        }
        val sb = StringBuilder()
        sb.append("주소: ").append(display).append("\n")
        sb.append("판정: ").append(verdict).append("\n")
        sb.append("근거: ").append(basis)
        if (reason.isNotBlank()) sb.append(" — ").append(reason)
        sb.append("\n\n").append(getString(R.string.link_not_open_note))
        AlertDialog.Builder(this)
            .setTitle(R.string.link_dialog_title)
            .setMessage(sb.toString())
            .setPositiveButton(R.string.dialog_close, null)
            .show()
    }

    /** Avast 스타일 고가시성 경고 대화상자: 위험한 문자 링크를 크게 알립니다. */
    private fun showSmsRiskWarningDialog(w: SmsWarning) {
        val view = layoutInflater.inflate(R.layout.dialog_sms_warning, null)
        val display = if (w.path.isEmpty()) w.host else "${w.host}${w.path}"
        view.findViewById<TextView>(R.id.tvWarningLink).text = display
        val verdict = when (w.type) {
            LinkVerdictType.LISTED.name -> "알려진 피싱 도메인 목록과 일치합니다."
            LinkVerdictType.REPUTATION_CAUTION.name -> "링크 평판에서 위험 단서가 나왔습니다. ${w.reason}"
            LinkVerdictType.AI_CAUTION.name -> "AI 추정입니다. ${w.reason}"
            LinkVerdictType.ON_DEVICE_CAUTION.name -> "AI 보조 판정(오프라인) 추정입니다. ${w.reason}"
            LinkVerdictType.IP_CAUTION.name -> "IP 주소로 연결되는 링크입니다. ${w.reason}"
            else -> w.reason
        }
        val detail = buildString {
            append("판정: ").append(verdict).append("\n")
            append("근거: ").append(w.basis)
            if (w.reason.isNotBlank() && w.type != LinkVerdictType.AI_CAUTION.name && w.type != LinkVerdictType.REPUTATION_CAUTION.name && w.type != LinkVerdictType.ON_DEVICE_CAUTION.name) append(" — ").append(w.reason)
            if (w.type == LinkVerdictType.AI_CAUTION.name) append("\n").append(getString(R.string.link_ai_scope))
            if (w.type == LinkVerdictType.REPUTATION_CAUTION.name) append("\n").append(getString(R.string.link_reputation_scope))
            if (w.type == LinkVerdictType.ON_DEVICE_CAUTION.name) append("\n").append(getString(R.string.link_ondevice_scope))
        }
        view.findViewById<TextView>(R.id.tvWarningDetail).text = detail
        val builder = AlertDialog.Builder(this)
            .setView(view)
            .setPositiveButton(R.string.dialog_confirm, null)
        // V7.0: '주의'(AI 추정 · 링크 평판)만 '이 주소는 안전해요(다시 안 띄우기)'로 무시할 수 있습니다.
        //       피싱 도메인 목록 일치(LISTED — 확인된 위협)에는 이 버튼을 보여 주지 않습니다.
        val verdictType = LinkVerdictType.entries.firstOrNull { it.name == w.type }
        if (verdictType != null && SafeExemption.isExemptibleLinkType(verdictType)) {
            builder.setNeutralButton(R.string.exemption_action_link) { _, _ ->
                SafeExemptionStore.add(this, ExemptionKind.LINK, SafeExemption.linkKey(w.host), w.host)
                toast(getString(R.string.exemption_saved, w.host))
            }
        }
        builder.show()
    }

    // ---------- 시그니처 목록 ----------

    private fun loadSignature() {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) { repository?.load() }
            sigSet = loaded?.set
            sigFromActive = loaded?.fromActive == true
            if (loaded == null) {
                tvSigStatus.text = "알려진 악성코드 목록을 불러오지 못했습니다."
            } else {
                updateSigTexts()
            }
            updateIntroSigText()
            if (repository?.isDue(System.currentTimeMillis()) == true) refreshSignature(auto = true)
        }
    }

    private fun updateSigTexts() {
        val s = sigSet ?: return
        tvSigStatus.text = getString(R.string.start_sig_format, formatCount(s.count))
        val gen = prettyIso(s.generatedAt)
        tvSigMeta.text = if (sigFromActive) {
            val whenStr = repository?.lastSuccessMillis?.let { if (it > 0) formatDateTime(it) else gen } ?: gen
            getString(R.string.start_sig_meta, gen, whenStr)
        } else {
            getString(R.string.start_sig_meta_asset, gen)
        }
        updateIntroSigText()
    }

    /** V6.8: 인트로의 ‘해시 시그니처 DB 대조’ 묶음 — 현재 시그니처 N개(실제 개수, 로딩 중에는 안내 문구). */
    private fun updateIntroSigText() {
        val tv = introSigText ?: return
        val s = sigSet
        tv.text = if (s != null) {
            getString(R.string.intro_sig_count, formatCount(s.count))
        } else {
            getString(R.string.intro_sig_loading)
        }
    }

    private fun refreshSignature(auto: Boolean) {
        if (!auto) tvSigNote.text = getString(R.string.sig_checking)
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    repository?.checkForUpdate()
                } catch (e: Exception) {
                    SignatureRepository.UpdateResult.Failed(e.message ?: "error")
                }
            }
            when (result) {
                is SignatureRepository.UpdateResult.Updated -> {
                    sigSet = result.set
                    sigFromActive = true
                    updateSigTexts()
                    tvSigNote.text = getString(R.string.sig_updated, formatCount(result.set.count))
                }

                is SignatureRepository.UpdateResult.UpToDate -> {
                    if (!auto) tvSigNote.text = getString(R.string.sig_up_to_date)
                }

                is SignatureRepository.UpdateResult.Failed -> {
                    tvSigNote.text = getString(R.string.sig_failed, formatCount(sigSet?.count ?: 0))
                }

                null -> Unit
            }
        }
    }

    private fun loadPhishingAsync() {
        scope.launch {
            withContext(Dispatchers.IO) {
                try {
                    phishingRepository?.load()
                    if (phishingRepository?.isDue(System.currentTimeMillis()) == true) {
                        phishingRepository?.checkForUpdate()
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    // ---------- 감시 토글 ----------

    private fun isNotificationListenerEnabled(): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)

    private fun refreshWatchUi() {
        // V6.3: 실시간 감시 24시간 유지 먹이(24시간을 채우면 먹이 1개, 감시를 끄면 타이머 초기화).
        tickWatchGrant()
        suppressWatchToggle = true
        val rt = WatchPrefs.realtimeEnabled(this)
        val running = RealtimeWatchService.isRunning
        switchRealtime.isChecked = rt
        switchHomeRealtime.isChecked = rt
        tvRealtimeStatus.text = BackgroundWatch.realtimeLine(rt, running)
        tvHomeRealtimeStatus.text = BackgroundWatch.realtimeLine(rt, running)

        val p = WatchPrefs.periodicScanEnabled(this)
        switchPeriodicWatch.isChecked = p
        switchHomePeriodic.isChecked = p
        tvPeriodicStatus.text = getString(if (p) R.string.watch_periodic_on else R.string.watch_periodic_off)
        tvHomePeriodicStatus.text = BackgroundWatch.periodicLine(p, WatchPrefs.periodicLastRunAt(this))

        val smsOn = WatchPrefs.smsWatchEnabled(this) && isNotificationListenerEnabled()
        switchSmsWatch.isChecked = smsOn
        tvSmsWatchStatus.text = when {
            smsOn -> getString(R.string.watch_sms_on)
            WatchPrefs.smsWatchEnabled(this) -> getString(R.string.watch_sms_need_access)
            else -> getString(R.string.watch_sms_off)
        }
        tvSmsWatchShortcut.text = when {
            smsOn -> getString(R.string.home_btn_sms_on)
            WatchPrefs.smsWatchEnabled(this) -> getString(R.string.home_btn_sms_need_access)
            else -> getString(R.string.home_btn_sms_off)
        }
        suppressWatchToggle = false
        updateNotifPermChip()
    }

    /** V6.3: 실시간 감시가 실제로 돌고 있을 때만 24시간 타이머를 진행합니다. */
    private fun tickWatchGrant() {
        val cur = KiriniPrefs.load(this)
        val active = WatchPrefs.realtimeEnabled(this) && RealtimeWatchService.isRunning
        val g = KiriniGrowth.tickWatch(cur, active, System.currentTimeMillis())
        if (g.state != cur) {
            KiriniPrefs.save(this, g.state)
            if (g.granted) toast(g.message)
            if (::tvKiriniLine.isInitialized) updateKiriniHome()
        }
    }

    private fun onPeriodicToggled(checked: Boolean) {
        BackgroundScan.setEnabled(this, checked)
        if (checked && !Notifications.canPost(this)) {
            toast(getString(R.string.watch_periodic_no_notif))
        }
        refreshWatchUi()
    }

    private fun onRealtimeToggled(checked: Boolean) {
        if (checked) {
            if (!Notifications.canPost(this)) {
                pendingRealtimeEnable = true
                markPermAsked(OnboardingPermission.POST_NOTIFICATIONS)
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                refreshWatchUi()
                return
            }
            WatchPrefs.setRealtimeEnabled(this, true)
            RealtimeWatchService.start(this)
            refreshWatchUi()
            // 서비스가 실제로 뜬 뒤 상태 표시와 24시간 타이머를 맞춥니다.
            scope.launch {
                delay(600)
                if (isFinishing || isDestroyed) return@launch
                refreshWatchUi()
                if (currentScreen == Screen.DASHBOARD) refreshDashboard()
            }
        } else {
            RealtimeWatchService.stop(this)
            refreshWatchUi()
        }
    }

    private fun onSmsToggled(checked: Boolean) {
        if (checked) {
            if (!Notifications.canPost(this)) {
                pendingSmsEnable = true
                markPermAsked(OnboardingPermission.POST_NOTIFICATIONS)
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                refreshWatchUi()
                return
            }
            proceedSmsEnable()
        } else {
            WatchPrefs.setSmsWatchEnabled(this, false)
            refreshWatchUi()
        }
    }

    private fun proceedSmsEnable() {
        if (isNotificationListenerEnabled()) {
            WatchPrefs.setSmsWatchEnabled(this, true)
            refreshWatchUi()
        } else {
            WatchPrefs.setSmsWatchEnabled(this, false)
            refreshWatchUi()
            // V6.3: 설정 화면으로 바로 튕기지 않고, 왜 필요한지 한 줄 설명을 먼저 보여 드립니다.
            AlertDialog.Builder(this)
                .setTitle(R.string.sms_need_access_title)
                .setMessage(R.string.sms_need_access_msg)
                .setPositiveButton(R.string.sms_need_access_open) { _, _ ->
                    pendingSmsSettings = true
                    if (!openNotificationListenerSettings()) {
                        pendingSmsSettings = false
                        toast("알림 접근 설정을 열지 못했습니다.")
                    }
                }
                .setNegativeButton(R.string.dialog_close, null)
                .show()
        }
    }

    /** V6.5: API 30+는 브린가드 전용 알림 접근 상세 화면을 바로 열고, 그 아래는 목록 화면으로 엽니다. */
    private fun openNotificationListenerSettings(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val component = ComponentName(this, SmsLinkListenerService::class.java).flattenToString()
                startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                        .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component)
                )
            } else {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
            true
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    /** V6.5: 홈 ‘문자 감시’ 카드에서 한 번의 대화상자로 알림 접근 설정까지 바로 갑니다. */
    private fun openSmsListenerSettingsFromHome() {
        pendingSmsSettings = true
        if (!openNotificationListenerSettings()) {
            pendingSmsSettings = false
            toast("알림 접근 설정을 열지 못했습니다.")
        }
    }

    /** V6.5: 홈 ‘백그라운드 감시’ 카드의 알림 권한 칩을 눌렀을 때. */
    private fun requestNotifFromHomeChip() {
        when (onboardingPermState(OnboardingPermission.POST_NOTIFICATIONS)) {
            PermState.GRANTED -> return
            PermState.PERMANENT -> showPermBlockedDialog(OnboardingPermission.POST_NOTIFICATIONS)
            PermState.RESTRICTED -> openPermAppDetails(OnboardingPermission.POST_NOTIFICATIONS)
            PermState.REQUESTABLE -> {
                pendingNotifFromChip = true
                markPermAsked(OnboardingPermission.POST_NOTIFICATIONS)
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    /** V6.5: 알림 권한 요청 결과. 영구 거부면 토스트에서 끝내지 않고 ‘앱 정보 열기’로 안내합니다. */
    private fun onNotificationPermissionResult(granted: Boolean) {
        val notifPermanent = onboardingPermState(OnboardingPermission.POST_NOTIFICATIONS) == PermState.PERMANENT
        if (pendingNotifFromChip) {
            pendingNotifFromChip = false
            if (!granted) {
                if (notifPermanent) showPermBlockedDialog(OnboardingPermission.POST_NOTIFICATIONS)
                else toast(getString(R.string.perm_notif_denied_toast))
            }
            refreshWatchUi()
            if (currentScreen == Screen.DASHBOARD) refreshDashboard()
        }
        if (pendingRealtimeEnable) {
            pendingRealtimeEnable = false
            if (granted) {
                WatchPrefs.setRealtimeEnabled(this, true)
                RealtimeWatchService.start(this)
            } else {
                WatchPrefs.setRealtimeEnabled(this, false)
                if (notifPermanent) showPermBlockedDialog(OnboardingPermission.POST_NOTIFICATIONS)
                else toast(getString(R.string.watch_realtime_denied))
            }
            refreshWatchUi()
        }
        if (pendingSmsEnable) {
            pendingSmsEnable = false
            if (granted) {
                proceedSmsEnable()
            } else {
                WatchPrefs.setSmsWatchEnabled(this, false)
                if (notifPermanent) showPermBlockedDialog(OnboardingPermission.POST_NOTIFICATIONS)
                else toast(getString(R.string.watch_sms_notif_denied))
                refreshWatchUi()
            }
        }
        if (currentScreen == Screen.ONBOARDING) refreshOnboardingStates()
    }

    // ---------- 검사 시작 공통 ----------

    private suspend fun ensureSignatureSet(): SignatureSet? {
        val cur = sigSet
        if (cur != null) return cur
        val loaded = withContext(Dispatchers.IO) {
            try {
                repository?.load()
            } catch (_: Exception) {
                null
            }
        }
        if (loaded != null) {
            sigSet = loaded.set
            sigFromActive = loaded.fromActive
        }
        return sigSet
    }

    private fun beginProgress(stepTotal: Int, firstTitle: String) {
        scanJob?.cancel()
        uiTickerJob?.cancel()
        progressAnimator?.cancel()
        val cancel = AtomicCancellation()
        activeCancel = cancel
        synchronized(uiLock) {
            uiCount = 0
            uiCountLabel = ""
            uiFraction = 0f
            uiBase = 0f
            uiSpan = 1f
            uiTarget = ""
            uiPath = ""
            uiBytes = ""
            uiPhase = if (stepTotal > 1) getString(R.string.progress_step_of, 1, stepTotal, firstTitle) else firstTitle
            uiStream.clear()
            uiFound.clear()
        }
        lastPhaseText = ""
        lastTargetText = ""
        lastPathText = ""
        foundCardViews.clear()
        foundBox.removeAllViews()
        streamBox.removeAllViews()
        streamBox.alpha = 1f
        foundBox.alpha = 1f
        tvProgressCount.text = "0"
        tvProgressCountLabel.text = ""
        tvProgressPercent.text = "0%"
        tvProgressTarget.text = ""
        tvProgressPath.text = ""
        tvProgressBytes.text = ""
        progressBar.progress = 0
        btnCancel.isEnabled = true
        btnCancel.text = getString(R.string.progress_cancel)
        pendingSmsWarning = null
        showScreen(Screen.PROGRESS)
        startHealAnimation()
        startUiTicker()
    }

    private fun setStepHeader(index: Int, total: Int, title: String) {
        val text = if (total > 1) getString(R.string.progress_step_of, index, total, title) else title
        synchronized(uiLock) {
            uiPhase = text
            uiBase = if (total > 0) (index - 1).toFloat() / total else 0f
            uiSpan = if (total > 0) 1f / total else 1f
            uiFraction = 0f
            uiCount = 0
        }
    }

    private fun setPhase(text: String) {
        synchronized(uiLock) { uiPhase = text }
    }

    private fun updateUi(
        count: Int? = null,
        countLabel: String? = null,
        fraction: Float? = null,
        target: String? = null,
        path: String? = null,
        bytes: String? = null
    ) {
        synchronized(uiLock) {
            if (count != null) uiCount = count
            if (countLabel != null) uiCountLabel = countLabel
            if (fraction != null) uiFraction = fraction.coerceIn(0f, 1f)
            if (target != null) uiTarget = target
            if (path != null) uiPath = path
            if (bytes != null) uiBytes = bytes
        }
    }

    private fun pushStream(name: String) {
        if (name.isBlank()) return
        synchronized(uiLock) {
            if (uiStream.size >= 48) uiStream.removeFirst()
            uiStream.addLast(name)
        }
    }

    private fun pushFound(card: FoundCard) {
        synchronized(uiLock) { uiFound.addLast(card) }
    }

    private fun startUiTicker() {
        uiTickerJob?.cancel()
        uiTickerJob = scope.launch {
            while (isActive && currentScreen == Screen.PROGRESS) {
                drainProgressUi()
                delay(130)
            }
        }
    }

    private fun drainProgressUi() {
        val count: Int
        val countLabel: String
        val overall: Float
        val target: String
        val path: String
        val bytes: String
        val phase: String
        val names: List<String>
        val cards: List<FoundCard>
        synchronized(uiLock) {
            count = uiCount
            countLabel = uiCountLabel
            overall = (uiBase + uiSpan * uiFraction).coerceIn(0f, 1f)
            target = uiTarget
            path = uiPath
            bytes = uiBytes
            phase = uiPhase
            val nl = ArrayList<String>(6)
            while (uiStream.isNotEmpty() && nl.size < 6) nl.add(uiStream.removeFirst())
            names = nl
            val cl = ArrayList<FoundCard>()
            while (uiFound.isNotEmpty()) cl.add(uiFound.removeFirst())
            cards = cl
        }
        if (phase != lastPhaseText) {
            tvProgressPhase.text = phase
            lastPhaseText = phase
        }
        val countStr = formatCount(count)
        if (tvProgressCount.text.toString() != countStr) tvProgressCount.text = countStr
        if (countLabel.isNotEmpty() && tvProgressCountLabel.text.toString() != countLabel) {
            tvProgressCountLabel.text = countLabel
        }
        val pct = (overall * 100).toInt().coerceIn(0, 100)
        tvProgressPercent.text = "$pct%"
        animateProgressTo((overall * 1000).toInt())
        if (target != lastTargetText) {
            tvProgressTarget.text = target
            lastTargetText = target
        }
        if (path != lastPathText) {
            tvProgressPath.text = path
            lastPathText = path
        }
        if (tvProgressBytes.text.toString() != bytes) tvProgressBytes.text = bytes
        for (n in names) appendStreamLine(n)
        for (c in cards) addFoundCard(c)
        if (cards.isNotEmpty() && !healFound) {
            healFound = true
            tvProgressHeal.text = GuardianMessages.healingLine(true)
        }
    }

    private fun animateProgressTo(target: Int) {
        val clamped = target.coerceIn(0, 1000)
        if (progressBar.progress == clamped) return
        progressAnimator?.cancel()
        val a = ValueAnimator.ofInt(progressBar.progress, clamped)
        a.duration = 180
        a.interpolator = DecelerateInterpolator()
        a.addUpdateListener { progressBar.progress = (it.animatedValue as Int) }
        progressAnimator = a
        a.start()
    }

    private fun appendStreamLine(name: String) {
        val tv = TextView(this)
        tv.text = "· $name"
        tv.textSize = 12f
        tv.setTextColor(pal().muted)
        tv.maxLines = 1
        tv.ellipsize = TextUtils.TruncateAt.MIDDLE
        tv.includeFontPadding = false
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.topMargin = dp(1)
        tv.layoutParams = lp
        tv.alpha = 0f
        tv.translationY = dp(4).toFloat()
        streamBox.addView(tv)
        tv.animate().alpha(1f).translationY(0f).setDuration(120).start()
        while (streamBox.childCount > 24) streamBox.removeViewAt(0)
    }

    private fun addFoundCard(c: FoundCard) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_card)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        }
        val tag = TextView(this).apply {
            text = c.tag
            textSize = 11f
            setTextColor(if (c.threat) pal().navy else pal().caution)
        }
        val title = TextView(this).apply {
            text = c.title
            textSize = 13f
            setTextColor(pal().textPrimary)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val reason = TextView(this).apply {
            text = c.reason
            textSize = 12f
            setTextColor(pal().muted)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        card.addView(tag)
        card.addView(title)
        card.addView(reason)
        foundBox.addView(card)
        foundCardViews.add(card)
        Anim.popIn(card)
        while (foundCardViews.size > 3) {
            val old = foundCardViews.removeAt(0)
            foundBox.removeView(old)
        }
    }

    private fun cancelScan() {
        activeCancel?.isCancelled = true
        btnCancel.isEnabled = false
        btnCancel.text = getString(R.string.progress_canceling)
        tvProgressHeal.text = GuardianMessages.HEAL_CANCELLING
    }

    private fun rescanLast() {
        when (lastScanMode) {
            ScanMode.FULL -> startFullScan()
            ScanMode.APP -> startAppScan()
            ScanMode.APK -> apkPicker.launch(arrayOf("*/*"))
            ScanMode.SMS -> showSmsDialog()
            ScanMode.FOLDER -> {
                val u = lastFolderUri
                if (u != null) startFolderScan(u) else openFolderPicker()
            }
        }
    }

    // ---------- 전체 검사 / 단독 검사 ----------

    private fun startFullScan() {
        lastScanMode = ScanMode.FULL
        beginProgress(3, StepKind.APP.title)
        val cancel = activeCancel!!
        scanJob = scope.launch {
            val list = ArrayList<StepOutcome>()
            var inc: List<PermissionIncrease> = emptyList()

            // 1) 어플 검사
            val appPair = try {
                performAppStep(1, 3, cancel)
            } catch (_: Exception) {
                Pair(
                    StepOutcome(StepKind.APP, executed = false, skippedNote = "어플 검사를 실행하지 못했습니다."),
                    emptyList<PermissionIncrease>()
                )
            }
            list.add(appPair.first)
            inc = appPair.second

            // 2) APK 검사 — 저장된 APK가 없으면 건너뛴다.
            if (!cancel.isCancelled) {
                setStepHeader(2, 3, StepKind.APK.title)
                updateUi(count = 0, countLabel = "확인한 APK", fraction = 0f, target = "", path = "", bytes = "")
                val saved = WatchPrefs.lastApkUri(this@MainActivity)
                if (saved != null) {
                    val o = performApkStep(Uri.parse(saved), 2, 3, cancel, savePick = false)
                    if (!o.executed && !cancel.isCancelled) {
                        list.add(StepOutcome(StepKind.APK, executed = false, skippedNote = getString(R.string.step_skipped_apk)))
                    } else {
                        list.add(o)
                    }
                } else {
                    list.add(StepOutcome(StepKind.APK, executed = false, skippedNote = getString(R.string.step_skipped_apk)))
                }
            } else {
                list.add(StepOutcome(StepKind.APK, executed = false, skippedNote = getString(R.string.step_skipped_cancelled)))
            }

            // 3) 문자 감시 — 권한이 없으면 건너뛴다.
            if (!cancel.isCancelled) {
                setStepHeader(3, 3, StepKind.LINK.title)
                if (hasReadSms()) {
                    val o = performRecentSmsStep(3, 3, cancel)
                    list.add(o)
                } else {
                    list.add(StepOutcome(StepKind.LINK, executed = false, skippedNote = getString(R.string.step_skipped_sms)))
                }
            } else {
                list.add(StepOutcome(StepKind.LINK, executed = false, skippedNote = getString(R.string.step_skipped_cancelled)))
            }

            finishScan(list, inc, cancelled = cancel.isCancelled)
        }
    }

    private fun startAppScan() {
        lastScanMode = ScanMode.APP
        beginProgress(1, StepKind.APP.title)
        val cancel = activeCancel!!
        scanJob = scope.launch {
            val appPair = try {
                performAppStep(1, 1, cancel)
            } catch (_: Exception) {
                Pair(
                    StepOutcome(StepKind.APP, executed = false, skippedNote = "어플 검사를 실행하지 못했습니다."),
                    emptyList<PermissionIncrease>()
                )
            }
            finishScan(listOf(appPair.first), appPair.second, cancelled = cancel.isCancelled)
        }
    }

    // ---------- V4 클리너 (뮤린 엔진 배선) ----------

    private fun runCleanerScan(treeUri: Uri) {
        if (cleanerBusy) return
        cleanerBusy = true
        cleanerMode = CleanerMode.SAF
        cleanerFullRoot = ""
        cleanerFullCancelRequested = false
        cleanerSelected.clear()
        cleanerChecks.clear()
        cleanerEntries = emptyList()
        cleanerDocByPath = emptyMap()
        cleanerList.removeAllViews()
        btnCleanerDelete.visibility = View.GONE
        btnCleanerCancel.visibility = View.GONE
        tvCleanerNote.text = getString(R.string.cleaner_scanning)
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val entries = SafFileOps.listEntries(this@MainActivity, treeUri)
                    val docByPath = entries.associate { it.first.path to it.second }
                    val now = System.currentTimeMillis()
                    val junk = JunkScanner.scan(entries.map { it.first }, now)
                    val dup = DuplicateFinder.find(entries.map { it.first }) { path ->
                        docByPath[path]?.let { SafFileOps.sha256(this@MainActivity, treeUri, it) }
                    }
                    Triple(entries, junk, dup)
                } catch (_: Exception) {
                    null
                }
            }
            cleanerBusy = false
            if (result == null) {
                tvCleanerNote.text = getString(R.string.cleaner_scan_failed)
                return@launch
            }
            cleanerEntries = result.first.map { it.first }
            cleanerDocByPath = result.first.associate { it.first.path to it.second }
            renderCleaner(result.second.items, result.third.groups)
            GuardianHistoryStore.addEvent(
                this@MainActivity,
                ActivityEvent(
                    System.currentTimeMillis(),
                    ActivityKind.CLEANER,
                    "정리 후보 확인",
                    "정리 후보 ${result.second.items.size}개 · 중복 ${result.third.groups.size}묶음"
                )
            )
            if (currentScreen == Screen.LOG) renderTimeline()
        }
    }

    // ---------- V6.6 전체 폴더 정리 후보 찾기 (모든 파일 액세스) ----------

    /**
     * V6.7: 클리너 탭 메인 「정리 후보 찾기」 — 진짜 원클릭.
     *  - 모든 파일 액세스 허용됨: 대화상자 없이 그 자리에서 바로 전체 폴더 스캔.
     *  - 미허용(첫 1회): 안내 대화상자 없이 시스템 「모든 파일에 대한 액세스」 설정 화면으로 바로 이동.
     *  - 이미 한 번 거부하고 돌아온 경우: 설정 화면으로 또 보내지 않고 SAF 폴더 선택을 제안(반복 루프 방지).
     */
    private fun onFullCleanerClicked() {
        if (cleanerBusy) return
        if (AllFilesAccess.isGranted(this)) {
            setFullCleanerDenied(false)
            runFullCleanerScan()
            return
        }
        if (isFullCleanerDenied()) {
            toast(getString(R.string.cleaner_full_suggest_pick))
            return
        }
        requestAllFilesForCleaner(fromCleanerButton = true)
    }

    /** 「정리 후보 찾기」의 첫 권한 요청: Android 11+는 모든 파일 액세스 설정, 이하는 저장소 읽기 권한 요청입니다. */
    private fun requestAllFilesForCleaner(fromCleanerButton: Boolean) {
        pendingFullCleanerScan = true
        pendingFromCleanerButton = fromCleanerButton
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!AllFilesAccess.openSettings(this)) {
                pendingFullCleanerScan = false
                pendingFromCleanerButton = false
                toast(getString(R.string.cleaner_full_suggest_pick))
            }
        } else {
            storagePermLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    /** V6.7: 설정 화면에서 돌아왔을 때의 공통 처리 — 허용됐으면 즉시 전체 폴더 스캔, 아니면 토스트 1회. */
    private fun handleFullCleanerPermissionReturn(granted: Boolean, fromCleanerButton: Boolean) {
        if (granted || AllFilesAccess.isGranted(this)) {
            setFullCleanerDenied(false)
            if (currentScreen != Screen.CLEANER) {
                if (!OnboardingPrefs.isDone(this) && !onboardingFromSettings) {
                    // 첫 실행 온보딩 도중이면 화면을 가로채지 않고 검사만 뒤에서 시작합니다.
                    toast(getString(R.string.cleaner_full_auto_start))
                } else {
                    showScreen(Screen.CLEANER)
                }
            }
            runFullCleanerScan()
        } else {
            if (fromCleanerButton) setFullCleanerDenied(true)
            toast(getString(R.string.cleaner_full_permission_denied))
        }
    }

    private fun isFullCleanerDenied(): Boolean = permPrefs().getBoolean("full_cleaner_denied", false)

    private fun setFullCleanerDenied(denied: Boolean) {
        if (isFullCleanerDenied() != denied) {
            permPrefs().edit().putBoolean("full_cleaner_denied", denied).apply()
        }
        applyFullCleanerButtonLabel()
    }

    /** V6.7: 완전히 거부하고 돌아온 경우에만 메인 버튼 라벨에 ‘폴더 선택’을 살짝 덧붙입니다. */
    private fun applyFullCleanerButtonLabel() {
        if (!::btnCleanerFullScan.isInitialized) return
        val denied = isFullCleanerDenied() && !AllFilesAccess.isGranted(this)
        btnCleanerFullScan.text = getString(if (denied) R.string.cleaner_btn_full_denied else R.string.cleaner_btn_full)
    }

    /** V6.7: 검사 중에는 메인·보조 버튼을 잠가 중복 탭과 이중 스캔을 막습니다. */
    private fun setCleanerButtonsEnabled(enabled: Boolean) {
        if (!::btnCleanerFullScan.isInitialized) return
        btnCleanerFullScan.isEnabled = enabled
        btnCleanerPick.isEnabled = enabled
        btnCleanerFullScan.alpha = if (enabled) 1f else 0.55f
        btnCleanerPick.alpha = if (enabled) 1f else 0.55f
    }

    private fun cancelFullCleanerScan() {
        if (cleanerBusy && cleanerMode == CleanerMode.FULL) {
            cleanerFullCancelRequested = true
            tvCleanerNote.text = getString(R.string.cleaner_full_cancelling)
            btnCleanerCancel.visibility = View.GONE
        }
    }

    /** 저장소 전체(/storage/emulated/0)를 백그라운드 코루틴으로 읽기 전용 스캔합니다. */
    private fun runFullCleanerScan() {
        if (cleanerBusy) return
        val root = Environment.getExternalStorageDirectory()
        if (root == null || !root.exists() || !root.isDirectory) {
            toast(getString(R.string.cleaner_scan_failed))
            return
        }
        cleanerBusy = true
        cleanerMode = CleanerMode.FULL
        setCleanerButtonsEnabled(false)
        cleanerFullRoot = root.absolutePath
        cleanerFullCancelRequested = false
        cleanerTreeUri = null
        cleanerSelected.clear()
        cleanerChecks.clear()
        cleanerEntries = emptyList()
        cleanerDocByPath = emptyMap()
        cleanerList.removeAllViews()
        btnCleanerSelectAll.visibility = View.GONE
        btnCleanerDelete.visibility = View.GONE
        btnCleanerCancel.visibility = View.VISIBLE
        tvCleanerNote.text = getString(R.string.cleaner_full_scanning, 0)
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                FullFolderScanner.scan(
                    rootPath = root.absolutePath,
                    nowMillis = System.currentTimeMillis(),
                    isCancelled = { cleanerFullCancelRequested },
                    onProgress = { count ->
                        runOnUiThread {
                            if (cleanerBusy && cleanerMode == CleanerMode.FULL && !cleanerFullCancelRequested) {
                                tvCleanerNote.text = getString(R.string.cleaner_full_scanning, count)
                            }
                        }
                    }
                )
            }
            cleanerBusy = false
            cleanerFullCancelRequested = false
            setCleanerButtonsEnabled(true)
            btnCleanerCancel.visibility = View.GONE
            if (result.cancelled) {
                tvCleanerNote.text = getString(R.string.cleaner_full_cancelled)
                return@launch
            }
            cleanerEntries = result.entries
            cleanerDocByPath = emptyMap()
            renderCleaner(result.junk.items, result.duplicates.groups)
            val count = result.visitedFiles
            tvCleanerNote.append(
                " " + getString(
                    R.string.cleaner_full_summary,
                    count,
                    getString(R.string.cleaner_full_safety_note)
                )
            )
            if (result.truncated) {
                tvCleanerNote.append(" " + getString(R.string.cleaner_full_truncated))
            }
            GuardianHistoryStore.addEvent(
                this@MainActivity,
                ActivityEvent(
                    System.currentTimeMillis(),
                    ActivityKind.CLEANER,
                    "전체 폴더 정리 후보 확인",
                    "파일 ${result.visitedFiles}개 확인 · 정리 후보 ${result.junk.items.size}개 · 중복 ${result.duplicates.groups.size}묶음"
                )
            )
            if (currentScreen == Screen.LOG) renderTimeline()
        }
    }

    private fun renderCleaner(junk: List<JunkItem>, dups: List<com.brinworks.filecheck.engine.DuplicateGroup>) {
        cleanerList.removeAllViews()
        cleanerChecks.clear()
        cleanerSelected.clear()
        cleanerAllSelected = false
        btnCleanerSelectAll.visibility = View.GONE
        btnCleanerSelectAll.text = getString(R.string.cleaner_select_all)
        btnCleanerDelete.visibility = View.GONE
        if (junk.isEmpty() && dups.isEmpty()) {
            tvCleanerNote.text = getString(R.string.cleaner_none_found)
            return
        }
        val parts = ArrayList<String>()
        if (junk.isNotEmpty()) {
            parts.add(
                getString(
                    R.string.cleaner_summary_junk,
                    junk.size,
                    ByteFormat.human(junk.sumOf { it.entry.sizeBytes })
                )
            )
        }
        if (dups.isNotEmpty()) {
            parts.add(
                getString(
                    R.string.cleaner_summary_dup,
                    dups.size,
                    ByteFormat.human(dups.sumOf { it.reclaimableBytes })
                )
            )
        }
        tvCleanerNote.text = parts.joinToString(" · ") + getString(R.string.cleaner_summary_tail)

        if (junk.isNotEmpty()) {
            cleanerList.addView(cleanerHeader(getString(R.string.cleaner_junk_header)))
            for (item in junk) addCleanerRow(item.entry, item.sentence)
        }
        if (dups.isNotEmpty()) {
            cleanerList.addView(cleanerHeader(getString(R.string.cleaner_dup_header)))
            val keepNote = TextView(this)
            keepNote.text = getString(R.string.cleaner_dup_keep_note)
            keepNote.textSize = 12f
            keepNote.setTextColor(pal().muted)
            keepNote.setPadding(0, 0, 0, dpCleaner(4))
            cleanerList.addView(keepNote)
            for (g in dups) {
                for (f in g.files) {
                    if (f.path == g.suggestedKeep.path) continue
                    addCleanerRow(f, g.sentence)
                }
            }
        }
        btnCleanerSelectAll.visibility = View.VISIBLE
        btnCleanerDelete.visibility = View.VISIBLE
        btnCleanerDelete.text = getString(R.string.cleaner_btn_delete)
    }

    private fun cleanerHeader(title: String): TextView {
        val tv = TextView(this)
        tv.text = title
        tv.setTextColor(pal().navy)
        tv.textSize = 14f
        tv.setTypeface(null, android.graphics.Typeface.BOLD)
        tv.setPadding(0, dpCleaner(14), 0, dpCleaner(6))
        return tv
    }

    private fun dpCleaner(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun addCleanerRow(entry: FileEntry, sentence: String) {
        val key = entry.path
        if (key.isBlank()) return
        val row = LinearLayout(this)
        row.orientation = LinearLayout.VERTICAL
        row.setPadding(0, dpCleaner(4), 0, dpCleaner(4))
        val cb = CheckBox(this)
        cb.text = "${entry.name} · ${ByteFormat.human(entry.sizeBytes)}"
        cb.textSize = 14f
        cb.setTextColor(pal().navy)
        cb.setOnCheckedChangeListener { _, checked ->
            if (checked) cleanerSelected.add(key) else cleanerSelected.remove(key)
            if (!checked && cleanerAllSelected) {
                cleanerAllSelected = false
                btnCleanerSelectAll.text = getString(R.string.cleaner_select_all)
            }
        }
        val sub = TextView(this)
        sub.text = sentence
        sub.textSize = 12f
        sub.setTextColor(pal().muted)
        sub.setPadding(dpCleaner(32), 0, 0, dpCleaner(4))
        row.addView(cb)
        row.addView(sub)
        cleanerChecks[key] = cb
        cleanerList.addView(row)
    }

    private fun toggleCleanerSelectAll() {
        if (cleanerChecks.isEmpty()) return
        cleanerAllSelected = !cleanerAllSelected
        val target = cleanerAllSelected
        for (cb in cleanerChecks.values) cb.isChecked = target
        if (target) cleanerSelected.addAll(cleanerChecks.keys) else cleanerSelected.clear()
        btnCleanerSelectAll.text =
            getString(if (target) R.string.cleaner_select_none else R.string.cleaner_select_all)
    }

    private fun confirmCleanerDelete() {
        if (cleanerSelected.isEmpty()) {
            toast(getString(R.string.cleaner_none_selected))
            return
        }
        val selected = cleanerEntries.filter { it.path in cleanerSelected }
        if (selected.isEmpty()) {
            toast(getString(R.string.cleaner_none_selected))
            return
        }
        val total = selected.sumOf { it.sizeBytes }
        AlertDialog.Builder(this)
            .setTitle(R.string.cleaner_confirm_title)
            .setMessage(getString(R.string.cleaner_confirm_msg, selected.size, ByteFormat.human(total)))
            .setPositiveButton(R.string.cleaner_delete_btn) { _, _ -> executeCleanerDelete(selected) }
            .setNegativeButton(R.string.dialog_close, null)
            .show()
    }

    private fun executeCleanerDelete(selected: List<FileEntry>) {
        if (cleanerBusy) return
        cleanerBusy = true
        val mode = cleanerMode
        val treeUri = cleanerTreeUri
        val fullRoot = cleanerFullRoot
        val docByPath = cleanerDocByPath
        scope.launch {
            val sentence = withContext(Dispatchers.IO) {
                when (mode) {
                    CleanerMode.SAF -> {
                        val uri = treeUri
                        if (uri == null) {
                            getString(R.string.cleaner_scan_failed)
                        } else {
                            val plan = FileManagerBackend.planDelete(
                                selected,
                                allowedRoots = listOf(SafFileOps.rootPath(uri)),
                                allowDirectories = false
                            )
                            val res = FileManagerBackend.executeDeletePlan(plan, userConfirmed = true) { path ->
                                val doc = docByPath[path] ?: return@executeDeletePlan false
                                SafFileOps.delete(this@MainActivity, uri, doc)
                            }
                            res.sentence
                        }
                    }
                    CleanerMode.FULL -> {
                        val plan = FileManagerBackend.planDelete(
                            selected,
                            allowedRoots = listOf(fullRoot),
                            allowDirectories = false
                        )
                        val res = FileManagerBackend.executeDeletePlan(plan, userConfirmed = true) { path ->
                            directDeleteFile(path, fullRoot)
                        }
                        res.sentence
                    }
                }
            }
            cleanerBusy = false
            toast(sentence)
            GuardianHistoryStore.addEvent(
                this@MainActivity,
                ActivityEvent(System.currentTimeMillis(), ActivityKind.CLEANER, "파일 정리", sentence)
            )
            cleanerSelected.clear()
            when (mode) {
                CleanerMode.SAF -> if (treeUri != null) runCleanerScan(treeUri)
                CleanerMode.FULL -> runFullCleanerScan()
            }
        }
    }

    /** 전체 폴더 검사 결과의 파일 하나를 직접 지웁니다. 보호 경로는 다시 한 번 막습니다. */
    private fun directDeleteFile(path: String, fullRoot: String): Boolean {
        return try {
            if (FullFolderScanner.isProtectedPath(path, fullRoot)) return false
            val f = File(path)
            if (!f.isFile) return false
            f.delete()
        } catch (_: Exception) {
            false
        }
    }

    // ---------- V4 미사용 앱 ----------

    private fun onFindUnusedClicked() {
        if (cleanerUnusedBusy) return
        if (!UsageStatsSource.hasUsageAccess(this)) {
            pendingUsageAccess = true
            AlertDialog.Builder(this)
                .setTitle(R.string.cleaner_unused_access_title)
                .setMessage(R.string.cleaner_unused_access_msg)
                .setPositiveButton(R.string.cleaner_unused_access_open) { _, _ -> openUsageAccessSettings() }
                .setNegativeButton(R.string.dialog_close) { _, _ -> pendingUsageAccess = false }
                .show()
            return
        }
        runUnusedScan()
    }

    private fun openUsageAccessSettings(): Boolean {
        return try {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:$packageName")))
            true
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                true
            } catch (_: Exception) {
                toast(getString(R.string.cleaner_unused_access_denied))
                false
            }
        }
    }

    private fun runUnusedScan() {
        if (cleanerUnusedBusy) return
        cleanerUnusedBusy = true
        cleanerUnusedList.removeAllViews()
        tvCleanerUnusedNote.visibility = View.VISIBLE
        tvCleanerUnusedNote.text = getString(R.string.cleaner_unused_scanning)
        scope.launch {
            val found = withContext(Dispatchers.IO) {
                try {
                    val entries: List<AppUsageEntry> =
                        UsageStatsSource.collectAppUsage(this@MainActivity)
                    UnusedAppHelper.findUnused(entries, System.currentTimeMillis())
                } catch (_: Exception) {
                    null
                }
            }
            cleanerUnusedBusy = false
            if (found == null) {
                tvCleanerUnusedNote.text = getString(R.string.cleaner_unused_access_denied)
                return@launch
            }
            renderUnusedApps(found)
            GuardianHistoryStore.addEvent(
                this@MainActivity,
                ActivityEvent(
                    System.currentTimeMillis(),
                    ActivityKind.CLEANER,
                    "미사용 앱 확인",
                    "90일 넘게 사용하지 않은 앱 ${found.size}개"
                )
            )
            if (currentScreen == Screen.LOG) renderTimeline()
        }
    }

    private fun renderUnusedApps(items: List<com.brinworks.filecheck.engine.UnusedAppItem>) {
        cleanerUnusedList.removeAllViews()
        tvCleanerUnusedNote.visibility = View.VISIBLE
        if (items.isEmpty()) {
            tvCleanerUnusedNote.text = getString(R.string.cleaner_unused_none)
            return
        }
        tvCleanerUnusedNote.text = getString(R.string.cleaner_unused_summary, items.size)
        for (item in items) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.VERTICAL
            row.setPadding(0, dpCleaner(8), 0, dpCleaner(8))
            val title = TextView(this)
            title.text = item.app.label
            title.textSize = 15f
            title.setTextColor(pal().navy)
            title.setTypeface(null, android.graphics.Typeface.BOLD)
            val sub = TextView(this)
            sub.text = getString(
                R.string.cleaner_unused_item,
                item.unusedDays.toInt(),
                if (item.app.installedAtMillis > 0) formatDate(item.app.installedAtMillis) else "-"
            )
            sub.textSize = 12f
            sub.setTextColor(pal().muted)

            val btnRow = LinearLayout(this)
            btnRow.orientation = LinearLayout.HORIZONTAL
            btnRow.setPadding(0, dpCleaner(4), 0, 0)
            val btnInfo = smallOutlineButton(getString(R.string.cleaner_unused_btn_info)) {
                openAppInfo(item.app.packageName)
            }
            val btnUninstall = smallOutlineButton(getString(R.string.cleaner_unused_btn_uninstall)) {
                openUninstall(item.app.packageName)
            }
            val lp1 = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            val lp2 = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            lp2.marginStart = dpCleaner(8)
            btnRow.addView(btnInfo, lp1)
            btnRow.addView(btnUninstall, lp2)

            row.addView(title)
            row.addView(sub)
            row.addView(btnRow)
            cleanerUnusedList.addView(row)
        }
    }

    private fun smallOutlineButton(label: String, onClick: () -> Unit): MaterialButton {
        return MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = label
            textSize = 13f
            isAllCaps = false
            minWidth = 0
            insetTop = 0
            insetBottom = 0
            cornerRadius = dpCleaner(12)
            setOnClickListener { onClick() }
        }
    }

    private fun openAppInfo(pkg: String) {
        pendingUnusedRefresh = true
        val spec = UnusedAppHelper.appSettingsIntent(pkg)
        try {
            startActivity(Intent(spec.action).setData(Uri.parse(spec.dataUri)))
        } catch (_: Exception) {
            toast(getString(R.string.cleaner_unused_uninstall_failed))
        }
    }

    private fun openUninstall(pkg: String) {
        pendingUnusedRefresh = true
        val spec = UnusedAppHelper.uninstallIntent(pkg)
        try {
            startActivity(Intent(spec.action).setData(Uri.parse(spec.dataUri)))
        } catch (_: Exception) {
            toast(getString(R.string.cleaner_unused_uninstall_failed))
            openAppInfo(pkg)
        }
    }

    // ---------- V4 파일 관리 ----------

    private fun openFilesTreePicker() {
        if (filesBusy) return
        try {
            filesTreeLauncher.launch(
                Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                        Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                )
            )
        } catch (_: Exception) {
            toast(getString(R.string.files_pick_cancelled))
        }
    }

    private fun onFilesSearchChanged(text: String) {
        if (filesTreeUri == null || filesBrowserBox.visibility != View.VISIBLE) return
        filesSearchJob?.cancel()
        filesSearchJob = scope.launch {
            delay(300)
            if (etFilesSearch.text.toString().trim() == text.trim()) refreshFilesBrowser()
        }
    }

    private fun refreshFilesBrowser() {
        val tree = filesTreeUri ?: return
        if (filesDirStack.isEmpty() || filesBusy) return
        filesBusy = true
        val dirId = filesDirStack.last().first
        val query = etFilesSearch.text.toString().trim()
        val searching = query.isNotEmpty()
        filesSearchResults = searching
        scope.launch {
            val nodes = withContext(Dispatchers.IO) {
                try {
                    if (searching) {
                        SafFileOps.listEntries(this@MainActivity, tree, startDocId = dirId)
                    } else {
                        SafFileOps.listChildren(this@MainActivity, tree, dirId)
                    }
                } catch (_: Exception) {
                    null
                }
            }
            filesBusy = false
            if (nodes == null) {
                filesNodes = emptyList()
                renderFiles(searching, query, null)
                return@launch
            }
            filesNodes = nodes
            val alive = nodes.filter { !it.first.isDirectory }.map { it.second }.toSet()
            filesSelected.retainAll(alive)
            renderFiles(searching, query, nodes)
        }
    }

    private fun renderFiles(
        searching: Boolean,
        query: String,
        raw: List<Pair<FileEntry, String>>?
    ) {
        filesList.removeAllViews()
        val nodes = raw ?: filesNodes
        tvFilesPath.text = filesDirStack.joinToString(" › ") { it.second }
        val canUp = filesDirStack.size > 1
        btnFilesUp.isEnabled = canUp
        btnFilesUp.alpha = if (canUp) 1f else 0.35f
        btnFilesSort.text = getString(R.string.files_sort, filesSort.label)

        val sortedEntries = FileManagerBackend.sort(nodes.map { it.first }, filesSort)
        val byPath = nodes.associateBy { it.first.path }
        val sorted = sortedEntries.mapNotNull { byPath[it.path] }
        val dirs = sorted.count { it.first.isDirectory }
        val files = sorted.filter { !it.first.isDirectory }
        val totalBytes = files.sumOf { it.first.sizeBytes }
        tvFilesSummary.text = if (searching) {
            getString(R.string.files_summary_search, query, files.size, ByteFormat.human(totalBytes))
        } else {
            getString(R.string.files_summary, dirs, files.size, ByteFormat.human(totalBytes))
        }

        if (sorted.isEmpty()) {
            tvFilesEmpty.visibility = View.VISIBLE
            tvFilesEmpty.text = getString(if (searching) R.string.files_empty_search else R.string.files_empty)
        } else {
            tvFilesEmpty.visibility = View.GONE
        }

        for ((entry, docId) in sorted) {
            if (entry.isDirectory) {
                val row = TextView(this)
                row.text = "📁 ${entry.name}"
                row.textSize = 15f
                row.setTextColor(pal().navy)
                row.setPadding(dpCleaner(4), dpCleaner(12), dpCleaner(4), dpCleaner(12))
                row.isClickable = true
                row.setBackgroundResource(android.R.drawable.list_selector_background)
                row.setOnClickListener {
                    filesDirStack.addLast(docId to entry.name)
                    filesSelected.clear()
                    etFilesSearch.setText("")
                    refreshFilesBrowser()
                }
                filesList.addView(row)
            } else {
                val row = LinearLayout(this)
                row.orientation = LinearLayout.VERTICAL
                val cb = CheckBox(this)
                cb.text = "${entry.name} · ${ByteFormat.human(entry.sizeBytes)}"
                cb.textSize = 14f
                cb.setTextColor(pal().navy)
                cb.isChecked = docId in filesSelected
                cb.setOnCheckedChangeListener { _, checked ->
                    if (checked) filesSelected.add(docId) else filesSelected.remove(docId)
                    updateFilesSelectionUi()
                }
                val sub = TextView(this)
                sub.text = getString(
                    R.string.files_modified,
                    FileManagerBackend.kindOf(entry).label,
                    if (entry.modifiedAtMillis > 0) formatDate(entry.modifiedAtMillis) else "-"
                )
                sub.textSize = 12f
                sub.setTextColor(pal().muted)
                sub.setPadding(dpCleaner(32), 0, 0, dpCleaner(4))
                row.addView(cb)
                row.addView(sub)
                filesList.addView(row)
            }
        }
        updateFilesSelectionUi()
    }

    private fun updateFilesSelectionUi() {
        val visibleFileIds = filesNodes.filter { !it.first.isDirectory }.map { it.second }.toSet()
        val allSelected = visibleFileIds.isNotEmpty() && filesSelected.containsAll(visibleFileIds)
        btnFilesSelectAll.text =
            getString(if (allSelected) R.string.files_select_none else R.string.files_select_all)
        btnFilesSelectAll.visibility = if (visibleFileIds.isEmpty()) View.GONE else View.VISIBLE
        btnFilesDelete.visibility = if (visibleFileIds.isEmpty()) View.GONE else View.VISIBLE
        btnFilesDelete.text = if (filesSelected.isEmpty()) {
            getString(R.string.files_delete)
        } else {
            getString(R.string.files_delete) + " (${filesSelected.size})"
        }
    }

    private fun filesGoUp() {
        if (filesDirStack.size <= 1) return
        filesDirStack.removeLast()
        filesSelected.clear()
        etFilesSearch.setText("")
        refreshFilesBrowser()
    }

    private fun cycleFilesSort() {
        filesSort = filesSort.next()
        renderFiles(filesSearchResults, etFilesSearch.text.toString().trim(), filesNodes)
    }

    private fun toggleFilesSelectAll() {
        val visible = filesNodes.filter { !it.first.isDirectory }.map { it.second }
        if (visible.isEmpty()) return
        if (filesSelected.containsAll(visible)) {
            filesSelected.removeAll(visible.toSet())
        } else {
            filesSelected.addAll(visible)
        }
        renderFiles(filesSearchResults, etFilesSearch.text.toString().trim(), filesNodes)
    }

    private fun confirmFilesDelete() {
        val tree = filesTreeUri ?: return
        if (filesSelected.isEmpty()) {
            toast(getString(R.string.files_none_selected))
            return
        }
        val selected = filesNodes.filter { !it.first.isDirectory && it.second in filesSelected }.map { it.first }
        if (selected.isEmpty()) {
            toast(getString(R.string.files_none_selected))
            return
        }
        val total = selected.sumOf { it.sizeBytes }
        AlertDialog.Builder(this)
            .setTitle(R.string.files_confirm_title)
            .setMessage(getString(R.string.files_confirm_msg, selected.size, ByteFormat.human(total)))
            .setPositiveButton(R.string.cleaner_delete_btn) { _, _ -> executeFilesDelete(tree, selected) }
            .setNegativeButton(R.string.dialog_close, null)
            .show()
    }

    private fun executeFilesDelete(tree: Uri, selected: List<FileEntry>) {
        if (filesBusy) return
        filesBusy = true
        val docByPath = filesNodes.associate { it.first.path to it.second }
        scope.launch {
            val sentence = withContext(Dispatchers.IO) {
                val plan = FileManagerBackend.planDelete(
                    selected,
                    allowedRoots = listOf(SafFileOps.rootPath(tree)),
                    allowDirectories = false
                )
                val res = FileManagerBackend.executeDeletePlan(plan, userConfirmed = true) { path ->
                    val doc = docByPath[path] ?: return@executeDeletePlan false
                    SafFileOps.delete(this@MainActivity, tree, doc)
                }
                res.sentence
            }
            filesBusy = false
            toast(sentence)
            filesSelected.clear()
            refreshFilesBrowser()
        }
    }

    private fun openFolderPicker() {
        AlertDialog.Builder(this)
            .setMessage(R.string.saf_note_11)
            .setPositiveButton("폴더 선택") { _, _ ->
                try {
                    folderLauncher.launch(null)
                } catch (_: Exception) {
                    toast("폴더 선택기를 열 수 없습니다.")
                }
            }
            .setNegativeButton(R.string.dialog_close, null)
            .show()
    }

    private fun startFolderScan(uri: Uri) {
        lastScanMode = ScanMode.FOLDER
        beginProgress(1, StepKind.FILE.title)
        val cancel = activeCancel!!
        scanJob = scope.launch {
            val sigSnapshot = ensureSignatureSet()
            setPhase(StepKind.FILE.title)
            updateUi(countLabel = getString(R.string.progress_count_file), target = "저장소 폴더", path = "", bytes = "")
            val report = withContext(Dispatchers.IO) {
                try {
                    val source = SafSource(applicationContext, uri)
                    ScanEngine.scan(
                        source = source,
                        limits = Limits(maxNodes = 10_000),
                        cancel = cancel,
                        signatures = sigSnapshot,
                        onProgress = { p -> onFileProgress(p) },
                        onFileResult = { f ->
                            if (f.signatureMatch) {
                                pushFound(FoundCard("확인된 위협", f.fileName, "알려진 악성코드 목록의 해시와 일치합니다.", true))
                            } else if (f.isApkUnsigned) {
                                pushFound(FoundCard("주의", f.fileName, "APK에 서명 정보가 없습니다.", false))
                            }
                        }
                    )
                } catch (e: Exception) {
                    ScanReport(
                        status = ScanStatus.FAILED,
                        coverage = com.brinworks.filecheck.engine.Coverage(0, 0, 0, 0, false),
                        files = emptyList(),
                        issues = listOf(Issue("ROOT_UNAVAILABLE", "검사를 실행하지 못했습니다.")),
                        startedAtMillis = System.currentTimeMillis(),
                        finishedAtMillis = System.currentTimeMillis(),
                        rootLabels = emptyList(),
                        signatureVersion = sigSnapshot?.version,
                        signatureGeneratedAt = sigSnapshot?.generatedAt,
                        signatureCount = sigSnapshot?.count ?: 0,
                        skippedByReason = emptyMap(),
                        limits = Limits(maxNodes = 10_000)
                    )
                }
            }
            val incomplete = report.status == ScanStatus.FAILED || report.status == ScanStatus.CANCELLED || report.status == ScanStatus.PARTIAL
            val outcome = StepOutcome(
                kind = StepKind.FILE,
                executed = true,
                items = buildFileItems(report.files),
                incomplete = incomplete
            )
            finishScan(listOf(outcome), emptyList(), cancelled = cancel.isCancelled)
        }
    }

    private fun onFileProgress(p: ScanProgress) {
        val name = p.currentPath?.substringAfterLast('/') ?: ""
        if (p.phase == "FILES" && name.isNotEmpty()) pushStream(name)
        val frac = if (p.checked <= 0) 0.02f else min(0.95f, 0.05f + 0.9f * (1 - exp(-p.checked / 300.0)).toFloat())
        updateUi(
            count = p.checked,
            countLabel = getString(R.string.progress_count_file),
            fraction = frac,
            target = name,
            path = p.currentPath ?: "",
            bytes = if (p.phase == "HASHING") "SHA-256 계산 중 · ${formatByteSize(p.currentBytes)}" else ""
        )
    }

    private suspend fun performAppStep(stepIndex: Int, stepTotal: Int, cancel: AtomicCancellation): Pair<StepOutcome, List<PermissionIncrease>> {
        val now = System.currentTimeMillis()
        val sigSnapshot = ensureSignatureSet()
        setStepHeader(stepIndex, stepTotal, StepKind.APP.title)
        updateUi(
            count = 0,
            countLabel = getString(R.string.progress_count_app),
            fraction = 0f,
            target = "설치된 어플을 확인하는 중",
            path = "",
            bytes = ""
        )
        val inventory = AppInventory(applicationContext)
        // V8.0 온디바이스 APK 권한 모델(오프라인 · assets/ai/model_apk_v1.json). 로드에 실패하면 null → 기존 규칙만으로 판정한다.
        val apkModel = try {
            OnDeviceModelRepository(applicationContext).apkModel()
        } catch (_: Exception) {
            null
        }

        // 1) PackageManager 메타데이터(설치 시각·설치 경로·권한·서명)
        val records = withContext(Dispatchers.IO) {
            val list = ArrayList<AppRecord>()
            inventory.collect { rec ->
                list.add(rec)
                pushStream(rec.label)
                synchronized(uiLock) {
                    uiCount = list.size
                    uiTarget = rec.label
                    uiPath = rec.packageName
                    uiFraction = min(0.10f, 0.02f + list.size * 0.0015f)
                }
            }
            list
        }

        // 2) 설치된 APK 해시 대조(앱별)
        val enriched = withContext(Dispatchers.IO) {
            val out = ArrayList<AppRecord>(records.size)
            val third = records.count { !it.isSystem }.coerceAtLeast(1)
            var done = 0
            var stopped = false
            for (r in records) {
                if (r.isSystem) {
                    out.add(r)
                    continue
                }
                if (stopped || cancel.isCancelled) {
                    stopped = true
                    out.add(r)
                    continue
                }
                done++
                pushStream(r.label)
                updateUi(
                    count = done,
                    target = r.label,
                    path = r.packageName,
                    fraction = 0.10f + 0.86f * (done.toFloat() / third)
                )
                var hash: String? = null
                val dir = r.sourceDir
                if (!dir.isNullOrBlank() && sigSnapshot != null) {
                    hash = FileHashing.sha256File(
                        File(dir),
                        maxBytes = 200L * 1024 * 1024,
                        cancel = { cancel.isCancelled }
                    )
                }
                if (cancel.isCancelled && hash == null) {
                    stopped = true
                    out.add(r)
                    continue
                }
                val match = hash != null && sigSnapshot != null && sigSnapshot.contains(hash)
                val rec = r.copy(
                    apkSha256 = hash,
                    hashChecked = hash != null,
                    hashMatch = match,
                    apkSizeBytes = dir?.let { runCatching { File(it).length() }.getOrNull() }
                )
                out.add(rec)
                val j = AppJudge.judge(rec, now, apkModel)
                if (match) {
                    pushFound(FoundCard("확인된 위협", j.label, "알려진 악성코드 목록의 해시와 일치합니다.", true))
                } else if (j.flagged) {
                    pushFound(FoundCard("주의", j.label, j.reasonSentence, false))
                } else if (j.aiCaution != null) {
                    pushFound(FoundCard("주의(AI 보조 판정 · 오프라인)", j.label, "${AppJudge.BASIS_ON_DEVICE} 추정: ${j.aiCaution}", false))
                }
            }
            out
        }
        val incomplete = cancel.isCancelled

        // 3) 판정 + 권한 스냅샷 비교
        val appReport: AppReport = withContext(Dispatchers.IO) { AppJudge.assess(enriched, now, apkModel) }
        val pair = withContext(Dispatchers.IO) {
            val prev = permissionStore?.load()
            if (permissionStore == null) {
                Pair(emptyList<PermissionIncrease>(), false)
            } else {
                val (inc, snap) = PermissionWatch.compareAndUpdate(prev, enriched, now)
                permissionStore!!.save(snap)
                Pair(inc, prev == null)
            }
        }
        var finalFindings: List<AppFinding> = appReport.findings
        val incList = pair.first
        val firstRun = pair.second

        // 4) AI 추정(키가 있을 때만, 실패해도 계속)
        val ai = aiAdvisor
        if (ai != null && ai.isConfigured() && !cancel.isCancelled) {
            setPhase(getString(R.string.progress_phase_ai))
            val built = buildAppAiCandidates(finalFindings)
            val candidates = built.first
            val keyToPkg = built.second
            if (candidates.isNotEmpty()) {
                val res = withContext(Dispatchers.IO) {
                    try {
                        ai.evaluate(candidates)
                    } catch (e: Exception) {
                        AiAdvisor.Result.Failed(e.message ?: "error")
                    }
                }
                if (res is AiAdvisor.Result.Ok && res.cautions.isNotEmpty()) {
                    val pkgToKey = keyToPkg.entries.associate { it.value to it.key }
                    finalFindings = finalFindings.map { a ->
                        val k = pkgToKey[a.packageName]
                        val reason = if (k != null) res.cautions[k] else null
                        if (reason != null) a.copy(aiCaution = reason, aiCautionBasis = "", aiCautionReasons = emptyList()) else a
                    }
                    for (a in finalFindings) {
                        if (a.aiCaution != null) pushFound(FoundCard("주의(AI 추정)", a.label, "AI 추정: ${a.aiCaution}", false))
                    }
                }
            }
        }
        updateUi(fraction = 1f)
        val items = AppJudge.toResultItems(finalFindings, incList)
        return Pair(
            StepOutcome(
                kind = StepKind.APP,
                executed = true,
                items = items,
                incomplete = incomplete,
                firstRunSnapshot = firstRun
            ),
            incList
        )
    }

    private fun buildAppAiCandidates(findings: List<AppFinding>): Pair<List<AiCandidate>, Map<String, String>> {
        val candidates = ArrayList<AiCandidate>()
        val keyToPkg = HashMap<String, String>()
        for (a in findings.filter { it.flagged }) {
            if (candidates.size >= 25) break
            val clue = a.evidence.joinToString("; ") { it.text }
            val payload = JSONObject()
                .put("type", "app")
                .put("package", a.packageName)
                .put("install_path", a.installPathLabel)
                .put("has_signature", a.hasSignature)
                .put("first_install", if (a.firstInstallTime > 0) formatDate(a.firstInstallTime) else "unknown")
                .put("requested_permissions", JSONArray(a.requestedPermissions))
                .put("clue", clue)
            val canonical = "app|${a.packageName}|${a.installPathLabel}|${a.firstInstallTime}|${a.hasSignature}|${a.requestedPermissions.joinToString(",")}|${a.evidence.joinToString(";") { it.code }}"
            val key = sha256HexText(canonical)
            candidates.add(AiCandidate(key, "app", a.label, payload))
            keyToPkg[key] = a.packageName
        }
        return Pair(candidates, keyToPkg)
    }

    // ---------- APK 검사 ----------

    private fun onApkPicked(uri: Uri) {
        lastScanMode = ScanMode.APK
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Exception) {
        }
        val isSingle = currentScreen == Screen.LOG || currentScreen == Screen.FILES || currentScreen == Screen.RESULT
        if (isSingle) {
            WatchPrefs.setLastApkUri(this, uri.toString())
            lastScanMode = ScanMode.APK
            beginProgress(1, StepKind.APK.title)
            val cancel = activeCancel!!
            scanJob = scope.launch {
                val o = performApkStep(uri, 1, 1, cancel, savePick = true)
                if (!o.executed && o.skippedNote == getString(R.string.apk_not_apk)) {
                    showScreen(Screen.LOG)
                    toast(getString(R.string.apk_not_apk))
                } else {
                    finishScan(listOf(o), emptyList(), cancelled = cancel.isCancelled)
                }
            }
        } else {
            // 전체 검사 중 파일을 고른 경우: APK 단계로 바로 반영하기 어려우므로 저장만 해 두고 안내한다.
            WatchPrefs.setLastApkUri(this, uri.toString())
            toast("APK를 저장했습니다. 다음 전체 검사에서 확인합니다.")
        }
    }

    private suspend fun performApkStep(
        uri: Uri,
        stepIndex: Int,
        stepTotal: Int,
        cancel: AtomicCancellation,
        savePick: Boolean
    ): StepOutcome {
        setStepHeader(stepIndex, stepTotal, StepKind.APK.title)
        updateUi(count = 0, countLabel = "확인한 APK", fraction = 0.02f, target = getString(R.string.apk_inspecting), path = "", bytes = "")
        val sigSnapshot = ensureSignatureSet()
        var lastBytes = 0L
        val result = withContext(Dispatchers.IO) {
            try {
                ApkFileInspector(applicationContext).inspectUri(
                    uri = uri,
                    sigSet = sigSnapshot,
                    onBytes = { b ->
                        lastBytes = b
                        val frac = min(0.90f, 0.05f + 0.85f * (b / (30L * 1024 * 1024)).toFloat())
                        updateUi(fraction = frac, bytes = formatByteSize(b))
                    },
                    cancel = { cancel.isCancelled }
                )
            } catch (_: Exception) {
                null
            }
        }
        if (cancel.isCancelled) {
            return StepOutcome(StepKind.APK, executed = false, skippedNote = getString(R.string.step_skipped_cancelled), incomplete = true)
        }
        if (result == null) {
            return StepOutcome(StepKind.APK, executed = false, skippedNote = getString(R.string.apk_not_apk))
        }
        if (savePick) WatchPrefs.setLastApkUri(this, uri.toString())
        val j = result.judgement
        val title = result.label?.takeIf { it.isNotBlank() } ?: result.fileName
        pushStream(title)
        updateUi(count = 1, target = title, path = result.packageName ?: result.fileName, fraction = 1f, bytes = formatByteSize(result.sizeBytes))
        if (j.threat) {
            pushFound(FoundCard("확인된 위협", title, "알려진 악성코드 목록의 해시와 일치합니다.", true))
        } else if (j.caution) {
            pushFound(FoundCard("주의", title, j.reasonSentence, false))
        }
        val item = apkResultItem(result)
        return StepOutcome(StepKind.APK, executed = true, items = listOf(item))
    }

    private fun apkResultItem(res: ApkFileInspector.Result): ResultItem {
        val j = res.judgement
        val title = res.label?.takeIf { it.isNotBlank() } ?: res.fileName
        val subtitle = buildString {
            append(res.fileName)
            append(" · ").append(formatByteSize(res.sizeBytes))
            res.versionName?.let { append(" · v").append(it) }
            res.packageName?.let { append(" · ").append(it) }
        }
        val lines = ArrayList<ResultLine>()
        lines.add(ResultLine("파일 이름", res.fileName))
        res.packageName?.let { lines.add(ResultLine("패키지", it)) }
        res.versionName?.let { lines.add(ResultLine("버전", it)) }
        lines.addAll(j.details)
        val info = j.info || res.packageName == null
        return ResultItem(
            id = "apk:" + (res.apkSha256 ?: res.fileName),
            kind = StepKind.APK,
            title = title,
            subtitle = subtitle,
            verdictShort = j.verdictShort,
            threat = j.threat,
            caution = j.caution,
            info = info,
            details = lines
        )
    }

    // ---------- 문자 감시 ----------

    private fun hasReadSms(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    /** 홈의 「문자 감시」 보조 버튼. V6.5: 알림 접근이 없으면 한 번의 대화상자에서 바로 설정으로 갑니다.
     *  V6.8: 「피싱 알림 자동 가리기」 토글(기본 ON · 알림 접근이 허용됐을 때만 실제 동작)을 함께 보여 줍니다. */
    private fun showSmsWatchDialog() {
        val smsOn = WatchPrefs.smsWatchEnabled(this) && isNotificationListenerEnabled()
        val listenerReady = isNotificationListenerEnabled()
        val c = pal()

        // V6.8: 피싱 알림 자동 가리기 토글
        val ll = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(4), dp(20), 0)
        }
        val tvBlockStatus = TextView(this).apply {
            textSize = 12f
            setTextColor(c.muted)
            setLineSpacing(0f, 1.2f)
            setPadding(0, dp(2), 0, 0)
        }
        fun blockStatusText(): String = when {
            !WatchPrefs.phishingBlockEnabled(this) -> getString(R.string.phishing_block_off)
            !listenerReady -> getString(R.string.phishing_block_need_access)
            !WatchPrefs.smsWatchEnabled(this) -> getString(R.string.phishing_block_need_watch)
            else -> getString(R.string.phishing_block_on)
        }
        tvBlockStatus.text = blockStatusText()
        val swBlock = MaterialSwitch(this).apply {
            isChecked = WatchPrefs.phishingBlockEnabled(this@MainActivity)
            setOnCheckedChangeListener { _, checked ->
                WatchPrefs.setPhishingBlockEnabled(this@MainActivity, checked)
                tvBlockStatus.text = blockStatusText()
            }
        }
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(12), 0, 0)
        }
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(TextView(this).apply {
            text = getString(R.string.phishing_block_title)
            textSize = 14f
            setTextColor(c.navy)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        texts.addView(tvBlockStatus)
        headerRow.addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        headerRow.addView(
            swBlock,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(10) }
        )
        ll.addView(headerRow)
        ll.addView(TextView(this).apply {
            text = getString(R.string.phishing_block_scope_note)
            textSize = 11f
            setTextColor(c.muted)
            setLineSpacing(0f, 1.2f)
            setPadding(0, dp(8), 0, 0)
        })

        val b = AlertDialog.Builder(this)
            .setTitle(R.string.sms_watch_dialog_title)
            .setMessage(getString(if (smsOn) R.string.sms_watch_dialog_on else R.string.sms_watch_dialog_off))
            .setView(ll)
            .setNeutralButton(R.string.sms_watch_dialog_scan) { _, _ ->
                lastScanMode = ScanMode.SMS
                showSmsDialog()
            }
            .setNegativeButton(R.string.dialog_close, null)
        when {
            smsOn -> b.setPositiveButton(R.string.sms_watch_dialog_turn_off) { _, _ -> onSmsToggled(false) }
            !listenerReady -> b.setPositiveButton(R.string.sms_need_access_open) { _, _ -> openSmsListenerSettingsFromHome() }
            else -> b.setPositiveButton(R.string.sms_watch_dialog_turn_on) { _, _ -> onSmsToggled(true) }
        }
        b.show()
    }

    private fun showSmsDialog() {
        val ll = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val info = TextView(this).apply {
            text = getString(R.string.sms_dialog_info)
            textSize = 12f
            setLineSpacing(0f, 1.2f)
            setTextColor(pal().muted)
        }
        val et = EditText(this).apply {
            hint = getString(R.string.sms_paste_hint)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 4
            maxLines = 8
            gravity = Gravity.START or Gravity.TOP
        }
        ll.addView(info)
        ll.addView(et)

        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.sms_dialog_title)
            .setView(ll)
            .setPositiveButton(R.string.sms_btn_check, null)
            .setNeutralButton(R.string.sms_btn_recent, null)
            .setNegativeButton(R.string.dialog_close, null)
            .show()

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val text = et.text?.toString().orEmpty()
            if (text.isBlank()) {
                toast(getString(R.string.sms_empty))
                return@setOnClickListener
            }
            val links = LinkGuard.extractLinks(text)
            et.setText("") // 원문은 남기지 않는다.
            dialog.dismiss()
            if (links.isEmpty()) {
                toast(getString(R.string.sms_no_links))
                return@setOnClickListener
            }
            lastScanMode = ScanMode.SMS
            startLinkScan(links)
        }
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            dialog.dismiss()
            requestRecentSmsScan()
        }
    }

    private fun requestRecentSmsScan() {
        if (hasReadSms()) {
            lastScanMode = ScanMode.SMS
            startRecentSmsScan()
        } else {
            markPermAsked(OnboardingPermission.READ_SMS)
            pendingSmsRecent = true
            smsPermLauncher.launch(Manifest.permission.READ_SMS)
        }
    }

    private fun startLinkScan(links: List<ExtractedLink>) {
        beginProgress(1, StepKind.LINK.title)
        val cancel = activeCancel!!
        scanJob = scope.launch {
            val outcome = performLinkStep(links, "붙여넣은 문자")
            finishScan(listOf(outcome), emptyList(), cancelled = cancel.isCancelled)
        }
    }

    private fun startRecentSmsScan() {
        beginProgress(1, StepKind.LINK.title)
        val cancel = activeCancel!!
        scanJob = scope.launch {
            val outcome = performRecentSmsStep(1, 1, cancel)
            finishScan(listOf(outcome), emptyList(), cancelled = cancel.isCancelled)
        }
    }

    private suspend fun performRecentSmsStep(stepIndex: Int, stepTotal: Int, cancel: AtomicCancellation): StepOutcome {
        setStepHeader(stepIndex, stepTotal, StepKind.LINK.title)
        updateUi(count = 0, countLabel = getString(R.string.progress_count_link), fraction = 0.02f, target = "최근 문자를 확인하는 중", path = "", bytes = "")
        val links = withContext(Dispatchers.IO) {
            val out = ArrayList<ExtractedLink>()
            val seen = HashSet<String>()
            val bodies = readRecentSmsBodies(50, cancel)
            for (b in bodies) {
                if (cancel.isCancelled) break
                for (l in LinkGuard.extractLinks(b)) {
                    if (seen.add(l.host + l.path.lowercase())) out.add(l)
                }
            }
            bodies.clear()
            out
        }
        if (cancel.isCancelled) {
            return StepOutcome(StepKind.LINK, executed = true, items = emptyList(), incomplete = true)
        }
        if (links.isEmpty()) {
            updateUi(fraction = 1f, target = "링크를 찾지 못했습니다", count = 0)
            return StepOutcome(StepKind.LINK, executed = true, items = emptyList())
        }
        return performLinkStep(links, "최근 문자", stepIndex, stepTotal)
    }

    private fun readRecentSmsBodies(limit: Int, cancel: AtomicCancellation): MutableList<String> {
        val out = ArrayList<String>()
        try {
            val uri = Telephony.Sms.Inbox.CONTENT_URI
            contentResolver.query(uri, arrayOf(Telephony.Sms.BODY), null, null, "date DESC")?.use { c ->
                val idx = c.getColumnIndex(Telephony.Sms.BODY)
                if (idx < 0) return out
                while (c.moveToNext() && out.size < limit) {
                    if (cancel.isCancelled) break
                    val b = c.getString(idx)
                    if (!b.isNullOrBlank()) out.add(b)
                }
            }
        } catch (_: Exception) {
        }
        return out
    }

    private suspend fun performLinkStep(
        links: List<ExtractedLink>,
        sourceLabel: String,
        stepIndex: Int = 1,
        stepTotal: Int = 1
    ): StepOutcome {
        setStepHeader(stepIndex, stepTotal, StepKind.LINK.title)
        updateUi(count = 0, countLabel = getString(R.string.progress_count_link), fraction = 0.1f, target = "링크를 확인하는 중", path = sourceLabel, bytes = "")
        for (l in links) pushStream(l.display())
        val results = withContext(Dispatchers.IO) {
            try {
                LinkCheckService(applicationContext).checkAll(links)
            } catch (_: Exception) {
                emptyList()
            }
        }
        updateUi(count = results.size, fraction = 1f, target = "${results.size}개 링크 확인", path = sourceLabel)
        val warnedList = results.filter { it.verdict.shouldWarn }
            .sortedBy {
                when (it.verdict.type) {
                    LinkVerdictType.LISTED -> 0
                    LinkVerdictType.REPUTATION_CAUTION -> 1
                    LinkVerdictType.ON_DEVICE_CAUTION -> 2
                    LinkVerdictType.IP_CAUTION -> 3
                    else -> 4
                }
            }
        val firstWarned = warnedList.firstOrNull()
        pendingSmsWarning = firstWarned?.let {
            SmsWarning(it.link.host, it.link.path, it.verdict.type.name, it.verdict.basis, it.verdict.reasonWithReference)
        }
        withContext(Dispatchers.IO) {
            GuardianHistoryStore.addEvent(
                this@MainActivity,
                ActivityEvent(
                    System.currentTimeMillis(),
                    ActivityKind.LINK,
                    "문자 링크 ${results.size}개 확인",
                    if (firstWarned != null) "주의 ${warnedList.size}개 · 열기 전에 확인하시면 됩니다." else "위험 요소 없음"
                )
            )
        }
        val items = ArrayList<ResultItem>()
        for (r in results) {
            val v = r.verdict
            val l = r.link
            // 링크 판정은 "확인된 위협"(해시 일치)이 아니라 "주의"로 둔다. 단정하지 않고 근거를 보여 준다.
            val threat = false
            val caution = v.shouldWarn
            val info = !caution
            if (v.type == LinkVerdictType.LISTED) {
                pushFound(FoundCard("주의(목록 일치)", l.display(), "알려진 피싱 도메인 목록에 있습니다.", false))
            } else if (v.type == LinkVerdictType.REPUTATION_CAUTION) {
                pushFound(FoundCard("주의(링크 평판)", l.display(), v.reason, false))
            } else if (v.type == LinkVerdictType.AI_CAUTION) {
                pushFound(FoundCard("주의(AI 추정)", l.display(), v.reason, false))
            } else if (v.type == LinkVerdictType.ON_DEVICE_CAUTION) {
                pushFound(FoundCard("주의(AI 보조 판정 · 오프라인)", l.display(), v.reason, false))
            } else if (v.type == LinkVerdictType.IP_CAUTION) {
                pushFound(FoundCard("주의(IP 주소 연결)", l.display(), v.reason, false))
            }
            val short = when (v.type) {
                LinkVerdictType.LISTED -> "주의 · 알려진 피싱 도메인 목록에 있습니다."
                LinkVerdictType.REPUTATION_CAUTION -> "주의 · ${v.reason}"
                LinkVerdictType.AI_CAUTION -> "주의 · ${v.reason}"
                LinkVerdictType.ON_DEVICE_CAUTION -> "주의 · ${v.reason}"
                LinkVerdictType.IP_CAUTION -> "주의 · ${v.reason}"
                LinkVerdictType.WHITELISTED -> "참고 · 정상 도메인 목록에 있는 주소입니다."
                LinkVerdictType.UNKNOWN -> "참고 · 확인 안 됨 · 알려진 목록에서 찾지 못했습니다."
            }
            val subtitle = buildString {
                append(v.basis)
                if (l.isShortener) append(" · 단축 링크")
            }
            val lines = ArrayList<ResultLine>()
            lines.add(ResultLine("호스트", l.host))
            if (l.path.isNotEmpty()) lines.add(ResultLine("경로", l.path))
            lines.add(ResultLine("판정", "${v.basis} — ${v.reason}"))
            if (v.reference.isNotBlank()) lines.add(ResultLine("참고", v.reference))
            lines.add(ResultLine("확인 방법", "① 알려진 피싱 도메인 목록 대조 ② 링크 평판 조회(도메인 등록 나이·Safe Browsing·URLhaus — 설정된 것만) ③ AI 보조 판정(오프라인 — 기기 안에서만 계산) ④ AI 추정(무료 API 키가 있을 때만)"))
            lines.add(ResultLine("주의", "쿼리스트링·발신번호·문자 본문은 확인에 쓰지 않았고 저장하지 않았습니다."))
            items.add(
                ResultItem(
                    id = "link:" + l.host + l.path,
                    kind = StepKind.LINK,
                    title = l.display(),
                    subtitle = subtitle,
                    verdictShort = short,
                    threat = threat,
                    caution = caution,
                    info = info,
                    details = lines,
                    // V7.0: 링크 '주의'(AI 추정 · 링크 평판)만 '이 주소는 안전해요' 예외 대상입니다.
                    // 피싱 도메인 목록 일치(LISTED — 확인된 위협)는 예외로 둘 수 없습니다.
                    exemptionKind = if (caution && SafeExemption.isExemptibleLinkType(v.type)) ExemptionKind.LINK else null,
                    exemptionKey = if (caution && SafeExemption.isExemptibleLinkType(v.type)) SafeExemption.linkKey(l.host) else null
                )
            )
        }
        return StepOutcome(StepKind.LINK, executed = true, items = items)
    }

    // ---------- 파일(폴더) 검사 결과 항목 ----------

    private fun buildFileItems(files: List<FileResult>): List<ResultItem> {
        return files.map { f ->
            val threat = f.signatureMatch
            val caution = !threat && (f.isApkUnsigned || f.aiCaution != null)
            val info = !threat && !caution && (
                f.hasMismatch || f.hasUnknownFormat || f.isEmptyFile ||
                    f.state != FileState.CHECKED ||
                    f.evidence.any { it.code == Ev.SIGNATURE_SKIPPED_SIZE }
                )
            val lines = ArrayList<ResultLine>()
            lines.add(ResultLine("파일 이름", f.fileName))
            lines.add(ResultLine("크기", f.sizeBytes?.let { formatByteSize(it) } ?: "알 수 없음"))
            lines.add(ResultLine("상태", UiLabels.stateLabel(f.state)))
            if (f.evidence.isNotEmpty()) {
                lines.add(ResultLine("근거 목록", f.evidence.joinToString("\n    ") { e -> "· ${e.detail ?: UiLabels.evidenceLabel(e.code)}" }))
            }
            if (f.aiCaution != null) lines.add(ResultLine("AI 추정", f.aiCaution))
            lines.add(
                ResultLine(
                    "해시 대조",
                    when {
                        f.isEmptyFile -> "빈 파일이라 하지 않았습니다."
                        f.evidence.any { it.code == Ev.SIGNATURE_SKIPPED_SIZE } -> "건너뜀(큰 파일)"
                        f.signatureMatch -> "알려진 악성코드 목록의 해시와 일치합니다."
                        f.hashChecked -> "SHA-256 계산함 · 목록에서 일치 없음"
                        else -> "하지 않음"
                    }
                )
            )
            lines.add(
                ResultLine(
                    "APK 서명",
                    when (f.apkSigned) {
                        true -> "서명 정보 있음(유효성 검증은 하지 않음)"
                        false -> "서명 정보 없음"
                        null -> "해당 없음"
                    }
                )
            )
            val subtitle = buildString {
                append(formatByteSize(f.sizeBytes ?: 0))
                if (f.state != FileState.CHECKED) append(" · ").append(UiLabels.stateLabel(f.state))
            }
            ResultItem(
                id = "file:" + f.rowId,
                kind = StepKind.FILE,
                title = f.fileName,
                subtitle = subtitle,
                verdictShort = ReasonText.fileVerdictShort(f),
                threat = threat,
                caution = caution,
                info = info,
                details = lines
            )
        }
    }

    // ---------- 결과 화면 ----------

    private suspend fun finishScan(
        list: List<StepOutcome>,
        inc: List<PermissionIncrease>,
        cancelled: Boolean
    ) {
        uiTickerJob?.cancel()
        uiTickerJob = null
        progressAnimator?.cancel()
        // 마지막 진행 상태를 한 번 더 반영하고, 스트림이 자연스럽게 걷힌 뒤 결과를 보여 준다.
        drainProgressUi()
        updateUi(fraction = 1f)
        tvProgressPercent.text = "100%"
        animateProgressTo(1000)
        if (!cancelled) tvProgressHeal.text = GuardianMessages.HEAL_FINISHING
        streamBox.animate().alpha(0f).setDuration(170).start()
        foundBox.animate().alpha(0f).setDuration(170).start()
        delay(190)
        activeCancel = null
        renderResult(list, inc, cancelled)
    }

    private fun renderResult(list: List<StepOutcome>, inc: List<PermissionIncrease>, cancelled: Boolean) {
        // V7.0: 예외 목록('이 앱은 안전해요')을 불러와 주의 항목에 적용합니다(확인된 위협은 그대로).
        exemptionEntries = SafeExemptionStore.load(this)
        outcomes = list.map { o -> o.copy(items = o.items.map { withExemption(it) }) }
        increases = inc
        allItems = outcomes.flatMap { it.items }
        resultFilter = ResultFilter.ALL
        suppressFilter = true
        filterGroup.check(R.id.chipAll)
        suppressFilter = false
        selectedStep = list.firstOrNull { it.executed }?.kind ?: list.firstOrNull()?.kind

        val totalThreats = allItems.count { it.threat }
        val totalCautions = allItems.count { it.category == ResultCategory.CAUTION }
        val infoCount = allItems.count { it.category == ResultCategory.INFO }
        val incompleteAny = cancelled || list.any { it.incomplete }
        val skippedAny = list.any { !it.executed }
        val dominantKind = list.firstOrNull { it.executed }?.kind ?: list.firstOrNull()?.kind ?: StepKind.APP

        dashThreats = totalThreats
        dashCautions = totalCautions
        dashScanned = true
        lastScanAt = System.currentTimeMillis()
        WatchPrefs.setLastScan(this, lastScanAt, totalThreats, totalCautions)
        resultHeadline = ResultSummary.headline(totalThreats, incompleteAny)
        val summaryKind = if (list.count { it.executed } > 1) StepKind.APK else dominantKind
        resultIncomplete = incompleteAny
        resultSkippedAny = skippedAny
        resultSummaryKind = summaryKind
        resultSecondary = if (incompleteAny) {
            "검사가 끝까지 이어지지 않아 일부만 확인했습니다." +
                if (totalCautions > 0) " 주의 ${totalCautions}개." else ""
        } else {
            ResultSummary.secondary(totalCautions, summaryKind, skippedAny)
        }
        resultNotes = list.filter { !it.executed }.mapNotNull { s ->
            s.skippedNote?.let { "${s.kind.title}: $it" }
        }

        tvVerdict.text = resultHeadline
        tvVerdictNote.text = resultSecondary
        tvFunLine.text = Tone.pick(
            System.currentTimeMillis() / 1000 + totalThreats * 3L + totalCautions * 5L,
            totalThreats + totalCautions
        )
        tvSummaryNums.text = "확인된 위협 $totalThreats\n주의 $totalCautions\n참고 $infoCount\n전체 ${allItems.size}개"
        tvPartialNote.visibility = if (incompleteAny) View.VISIBLE else View.GONE

        // V6.3: 마지막 검사 요약을 기기에 저장해 ‘로그 보기’에서 다시 보여 줍니다(건수 + 어떤 항목이었는지).
        OnboardingPrefs.setLastResultJson(
            this,
            LastScanCodec.encode(LastScanSummary.from(lastScanAt, outcomes, allItems, cancelled))
        )
        // V6.3: 키리니 먹이 지급(전체 3개 · 부분 1개, 각 하루 1회) + 깨끗한 검사 가챠(약 10% 황금 먹이)
        applyFoodReward(list, totalThreats, cancelled)
        ivResultKirini.setImageResource(GuardianKirinArt.resFor(KiriniPrefs.load(this).stage))
        // V6.3: 건너뛴 단계가 있으면 결과에서 바로 권한 주기 · APK 고르기로 이어집니다.
        buildSkippedActions(list, cancelled)

        buildStepChips()
        updateIncreaseLine()
        updateFilterChips()
        applyResultFilter()
        updateHero(animate = true)

        showScreen(Screen.RESULT)
        pendingCelebrate = !cancelled
        // 실제 검사 기록을 기기에만 쌓습니다(보호 메달 · 최근 7일 막대 · 오늘의 활동).
        GuardianHistoryStore.recordScan(
            this,
            lastScanAt,
            totalThreats,
            totalCautions,
            "위협 $totalThreats · 주의 $totalCautions"
        )
        val warned = pendingSmsWarning
        if (warned != null && list.any { it.kind == StepKind.LINK && it.executed }) {
            pendingSmsWarning = null
            showSmsRiskWarningDialog(warned)
        }
        resultScroll.scrollTo(0, 0)
        resultScroll.post { if (!isDestroyed) resultScroll.scrollTo(0, 0) }
        rvResults.scrollToPosition(0)
        Anim.fadeInUp(tvVerdict, 0, 8f, 240)
        Anim.fadeInUp(tvVerdictNote, 35, 8f, 240)
        Anim.fadeInUp(tvFunLine, 70, 8f, 240)
        Anim.fadeInUp(tvHeroNum, 100, 8f, 240)
        Anim.fadeInUp(tvSummaryNums, 110, 8f, 240)
        Anim.fadeInUp(stepBox, 140, 6f, 240)
        if (tvIncreaseLine.visibility == View.VISIBLE) Anim.fadeInUp(tvIncreaseLine, 170, 6f, 240)
        Anim.fadeInUp(filterGroup, 190, 6f, 240)
    }

    private fun stepItems(kind: StepKind?): List<ResultItem> =
        outcomes.firstOrNull { it.kind == kind }?.items ?: emptyList()

    // ---------- V7.0 '이 앱은 안전해요(다시 안 띄우기)' 예외 ----------

    /**
     * V7.0: 예외 목록을 결과 항목 하나에 적용합니다.
     * - 예외 대상(주의)이고 예외 목록에 같은 키가 있으면 주의에서 참고로 내립니다(무시됨 표시).
     * - 확인된 위협(해시 일치 등)과 예외 대상이 아닌 항목은 절대 바꾸지 않습니다.
     */
    private fun withExemption(item: ResultItem): ResultItem {
        val kind = item.exemptionKind
        val key = item.exemptionKey
        if (kind == null || key.isNullOrEmpty()) return item.copy(exempted = false)
        val exempt = !item.threat && SafeExemption.isExemptible(ResultCategory.CAUTION) &&
            SafeExemption.isExempt(exemptionEntries, kind, key)
        return item.copy(exempted = exempt)
    }

    /** 결과 카드의 「이 앱은 안전해요(다시 안 띄우기)」 / 「무시 해제」를 누르셨을 때. */
    private fun onResultExemptToggled(item: ResultItem) {
        val kind = item.exemptionKind ?: return
        val key = item.exemptionKey ?: return
        if (item.exempted) {
            SafeExemptionStore.remove(this, kind, key)
            toast(getString(R.string.exemption_removed))
        } else {
            SafeExemptionStore.add(this, kind, key, item.title)
            toast(getString(R.string.exemption_saved, item.title))
        }
        refreshResultAfterExemption()
    }

    /** 예외 목록이 바뀌면 결과 화면의 분류·건수·칩·목록을 다시 그립니다. */
    private fun refreshResultAfterExemption() {
        exemptionEntries = SafeExemptionStore.load(this)
        outcomes = outcomes.map { o -> o.copy(items = o.items.map { withExemption(it) }) }
        allItems = outcomes.flatMap { it.items }
        val totalThreats = allItems.count { it.threat }
        val totalCautions = allItems.count { it.category == ResultCategory.CAUTION }
        val infoCount = allItems.count { it.category == ResultCategory.INFO }
        resultHeadline = ResultSummary.headline(totalThreats, resultIncomplete)
        resultSecondary = if (resultIncomplete) {
            "검사가 끝까지 이어지지 않아 일부만 확인했습니다." +
                if (totalCautions > 0) " 주의 ${totalCautions}개." else ""
        } else {
            ResultSummary.secondary(totalCautions, resultSummaryKind ?: StepKind.APP, resultSkippedAny)
        }
        tvVerdict.text = resultHeadline
        tvVerdictNote.text = resultSecondary
        tvSummaryNums.text = "확인된 위협 $totalThreats\n주의 $totalCautions\n참고 $infoCount\n전체 ${allItems.size}개"
        buildStepChips()
        updateFilterChips()
        applyResultFilter()
    }

    /** V6.3: 검사 완료 먹이 지급과 가챠. 결과 화면 아래 한 줄로만 보여 줍니다(확률·수치 비노출). */
    private fun applyFoodReward(list: List<StepOutcome>, threats: Int, cancelled: Boolean) {
        val executed = list.count { it.executed }
        if (cancelled || executed <= 0) {
            tvFoodGrant.visibility = View.GONE
            tvFoodGrant.text = ""
            return
        }
        val cur = KiriniPrefs.load(this)
        val roll = kotlin.random.Random.nextFloat()
        val pair = KiriniGrowth.grantForScan(
            state = cur,
            isFullScan = lastScanMode == ScanMode.FULL,
            executedSteps = executed,
            threats = threats,
            cancelled = cancelled,
            todayEpochDay = ScanTrendAggregator.epochDayOf(System.currentTimeMillis()),
            roll = roll
        )
        val next = pair.first
        val reward: ScanReward = pair.second
        if (reward.granted) KiriniPrefs.save(this, next)
        if (reward.message.isBlank()) {
            tvFoodGrant.visibility = View.GONE
            tvFoodGrant.text = ""
        } else {
            tvFoodGrant.visibility = View.VISIBLE
            tvFoodGrant.text = reward.message
            Anim.fadeInUp(tvFoodGrant, 60, 6f, 240)
        }
        if (::tvKiriniLine.isInitialized) updateKiriniHome()
    }

    /** V6.3: 건너뛴 단계에 ‘APK 고르기’ · ‘문자 권한 주기’ 바로가기 버튼을 붙입니다. */
    private fun buildSkippedActions(list: List<StepOutcome>, cancelled: Boolean) {
        skippedBox.removeAllViews()
        if (cancelled) {
            skippedBox.visibility = View.GONE
            return
        }
        var shown = false
        for (o in list) {
            if (o.executed) continue
            val note = o.skippedNote ?: continue
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(2), 0, dp(2))
            }
            val tv = TextView(this).apply {
                text = "${o.kind.title}: $note"
                textSize = 12f
                setTextColor(pal().muted)
                setLineSpacing(0f, 1.15f)
            }
            row.addView(tv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            val action: (() -> Unit)? = when {
                o.kind == StepKind.APK -> ({ lastScanMode = ScanMode.APK; apkPicker.launch(arrayOf("*/*")) })
                o.kind == StepKind.LINK && !hasReadSms() -> ({ askReadSmsFromResult() })
                else -> null
            }
            if (action != null) {
                val label = if (o.kind == StepKind.APK) getString(R.string.skipped_apk_action) else getString(R.string.skipped_sms_action)
                val b = smallOutlineButton(label) { action() }
                val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(40))
                lp.marginStart = dp(8)
                row.addView(b, lp)
                shown = true
                skippedBox.addView(row)
            }
        }
        skippedBox.visibility = if (shown) View.VISIBLE else View.GONE
    }

    private fun askReadSmsFromResult() {
        AlertDialog.Builder(this)
            .setTitle(R.string.skipped_sms_rationale_title)
            .setMessage(R.string.read_sms_rationale)
            .setPositiveButton(GuardianOnboarding.ALLOW) { _, _ ->
                markPermAsked(OnboardingPermission.READ_SMS)
                skippedSmsPermLauncher.launch(Manifest.permission.READ_SMS)
            }
            .setNegativeButton(R.string.dialog_close, null)
            .show()
    }

    private fun updateHero(animate: Boolean) {
        val outcome = outcomes.firstOrNull { it.kind == selectedStep }
        val kind = selectedStep
        val count = if (outcome?.executed == true) outcome.items.size else 0
        val label = when (kind) {
            StepKind.APP -> "검사한 어플"
            StepKind.APK -> "확인한 APK"
            StepKind.LINK -> "찾은 링크"
            StepKind.FILE -> "검사한 파일"
            null -> "검사한 항목"
        }
        tvHeroLabel.text = label
        if (animate) {
            Anim.countUp(tvHeroNum, 0, count, 650) { formatCount(it) }
        } else {
            tvHeroNum.text = formatCount(count)
        }
    }

    private fun buildStepChips() {
        stepBox.removeAllViews()
        for (o in outcomes) {
            val b = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle)
            b.text = o.summaryLine()
            b.textSize = 12f
            b.isAllCaps = false
            b.minWidth = 0
            b.setPadding(dp(14), 0, dp(14), 0)
            b.cornerRadius = dp(12)
            b.insetTop = 0
            b.insetBottom = 0
            val lp = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)
            )
            lp.marginEnd = dp(8)
            b.layoutParams = lp
            styleStepChip(b, o.kind == selectedStep)
            b.setOnClickListener {
                if (selectedStep != o.kind) {
                    selectedStep = o.kind
                    buildStepChips()
                    updateHero(animate = false)
                    updateFilterChips()
                    applyResultFilter()
                }
            }
            stepBox.addView(b)
        }
    }

    private fun styleStepChip(b: MaterialButton, selected: Boolean) {
        if (selected) {
            b.backgroundTintList = ColorStateList.valueOf(pal().accentSoft)
            b.setTextColor(pal().accentDeep)
            b.strokeColor = ColorStateList.valueOf(pal().accent)
        } else {
            b.backgroundTintList = ColorStateList.valueOf(android.graphics.Color.TRANSPARENT)
            b.setTextColor(pal().muted)
            b.strokeColor = ColorStateList.valueOf(pal().divider)
        }
    }

    private fun updateFilterChips() {
        val items = stepItems(selectedStep)
        chipThreat.text = getString(R.string.filter_with_count, getString(R.string.tab_threat), items.count { it.category == ResultCategory.THREAT })
        chipCaution.text = getString(R.string.filter_with_count, getString(R.string.tab_caution), items.count { it.category == ResultCategory.CAUTION })
        chipInfo.text = getString(R.string.filter_with_count, getString(R.string.tab_info), items.count { it.category == ResultCategory.INFO })
        chipAll.text = getString(R.string.filter_with_count, getString(R.string.tab_all), items.size)
    }

    private fun applyResultFilter() {
        val outcome = outcomes.firstOrNull { it.kind == selectedStep }
        val items = outcome?.items ?: emptyList()
        val filtered = when (resultFilter) {
            ResultFilter.THREAT -> items.filter { it.category == ResultCategory.THREAT }
            ResultFilter.CAUTION -> items.filter { it.category == ResultCategory.CAUTION }
            ResultFilter.INFO -> items.filter { it.category == ResultCategory.INFO }
            ResultFilter.ALL -> items
        }
        resultAdapter.submit(filtered)
        if (filtered.isEmpty()) {
            tvResultEmpty.visibility = View.VISIBLE
            tvResultEmpty.text = when {
                outcome == null -> getString(R.string.verdict_list_empty)
                !outcome.executed -> outcome.skippedNote ?: getString(R.string.verdict_list_empty)
                else -> getString(R.string.verdict_list_empty)
            }
        } else {
            tvResultEmpty.visibility = View.GONE
        }
    }

    private fun updateIncreaseLine() {
        val appOutcome = outcomes.firstOrNull { it.kind == StepKind.APP && it.executed }
        if (appOutcome == null) {
            tvIncreaseLine.visibility = View.GONE
            return
        }
        tvIncreaseLine.visibility = View.VISIBLE
        when {
            increases.isNotEmpty() -> {
                val first = increases.first()
                val more = if (increases.size > 1) " 외 ${increases.size - 1}개" else ""
                tvIncreaseLine.text = getString(R.string.increase_line, increases.size) + "\n" +
                    "${first.label}: ${first.sentence}$more"
                tvIncreaseLine.setOnClickListener { showIncreasesDialog() }
            }
            appOutcome.firstRunSnapshot -> {
                tvIncreaseLine.text = getString(R.string.increase_first_run)
                tvIncreaseLine.setOnClickListener(null)
            }
            else -> {
                tvIncreaseLine.text = getString(R.string.increase_none)
                tvIncreaseLine.setOnClickListener(null)
            }
        }
    }

    private fun showIncreasesDialog() {
        if (increases.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle(R.string.increase_dialog_title)
                .setMessage(R.string.increase_none_dialog)
                .setPositiveButton(R.string.dialog_close, null)
                .show()
            return
        }
        val sb = StringBuilder()
        for (inc in increases) {
            sb.append("· ").append(inc.label).append(" (").append(inc.packageName).append(")\n")
            sb.append("  ").append(inc.sentence).append("\n")
            sb.append("  늘어난 권한: ").append(inc.addedPermissions.joinToString(", ") { p ->
                "${PermissionLabels.label(p)}(${p.removePrefix("android.permission.")})"
            }).append("\n")
            if (inc.lastUpdateTime > 0) {
                sb.append("  최근 업데이트: ").append(formatDateTime(inc.lastUpdateTime)).append("\n")
            }
            sb.append("\n")
        }
        sb.append("이 정보는 이 기기 안에만 저장되며 외부로 보내지 않습니다.")
        AlertDialog.Builder(this)
            .setTitle(R.string.increase_dialog_title)
            .setMessage(sb.toString().trimEnd())
            .setPositiveButton(R.string.dialog_close, null)
            .show()
    }

    // ---------- 내보내기 ----------

    private fun buildExportText(): String = ReportExporter.build(
        title = getString(R.string.export_share_title),
        generatedAt = formatDateTime(System.currentTimeMillis()),
        headline = resultHeadline,
        secondary = resultSecondary,
        steps = outcomes,
        items = allItems,
        increases = increases,
        notes = resultNotes
    )

    private fun showExportDialog() {
        if (outcomes.isEmpty()) {
            toast("내보낼 결과가 없습니다.")
            return
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.export_choice_title)
            .setItems(arrayOf(getString(R.string.export_btn_save), getString(R.string.export_btn_share))) { _, which ->
                val text = buildExportText()
                if (which == 0) {
                    pendingExportText = text
                    val name = getString(R.string.export_file_name, SimpleDateFormat("yyyyMMdd_HHmmss", Locale.KOREA).format(Date()))
                    try {
                        exportLauncher.launch(name)
                    } catch (_: Exception) {
                        toast(getString(R.string.export_failed))
                    }
                } else {
                    shareText(text)
                }
            }
            .setNegativeButton(R.string.dialog_close, null)
            .show()
    }

    private fun shareText(text: String) {
        val capped = if (text.length > 400_000) text.take(400_000) + "\n…(이하 생략)" else text
        try {
            val i = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, getString(R.string.export_share_title))
                putExtra(Intent.EXTRA_TEXT, capped)
            }
            startActivity(Intent.createChooser(i, getString(R.string.export_btn_share)))
        } catch (_: Exception) {
            toast(getString(R.string.export_failed))
        }
    }

    private fun onExportUri(uri: Uri?) {
        if (uri == null) return
        try {
            contentResolver.openOutputStream(uri)?.use { out ->
                out.write(pendingExportText.toByteArray(Charsets.UTF_8))
            } ?: throw IllegalStateException("open failed")
            toast(getString(R.string.export_saved))
        } catch (_: Exception) {
            toast(getString(R.string.export_failed))
        } finally {
            pendingExportText = ""
        }
    }

    // ---------- 설정 ----------

    private fun showSettingsDialog() {
        val s = sigSet
        val sb = StringBuilder()
        sb.append("앱: ${getString(R.string.app_name)} (${getString(R.string.app_name_en)}) · ${getString(R.string.app_subtitle)} (v${getString(R.string.app_version)})\n")
        if (s != null) {
            sb.append("악성코드 목록: ${formatCount(s.count)}건 · 버전 ${s.version} · 생성 ${prettyIso(s.generatedAt)}\n")
            sb.append("알려진 악성코드 해시 ${formatCount(s.count)}건 대조 · 미탐 가능 있음\n")
        } else {
            sb.append("악성코드 목록을 불러오지 못했습니다.\n")
        }
        val ph = phishingRepository?.load()?.set
        if (ph != null) {
            sb.append(getString(R.string.link_phishing_version, ph.version, formatCount(ph.hosts.size)) + "\n")
        }
        val ai = aiAdvisor
        sb.append("AI 추정: ${if (ai?.isConfigured() == true) ai.providerLabel(ai.provider) + " · 모델 " + ai.model else "사용 안 함"}\n")
        val rep = linkReputationService
        sb.append("링크 평판: ${rep?.summary() ?: "사용 안 함"}\n")
        sb.append("실시간 감시: ${if (WatchPrefs.realtimeEnabled(this)) "켜짐" else "꺼짐"} · 문자 감시: ${if (WatchPrefs.smsWatchEnabled(this) && isNotificationListenerEnabled()) "켜짐" else "꺼짐"}\n")
        sb.append("목록만 받아오며 파일 내용·해시·경로·문자 본문은 외부로 보내지 않습니다.\n")
        sb.append("해시 목록에 없는 앱은 ‘위험’으로 단정하지 않습니다. 확정은 알려진 악성코드 해시와 일치할 때만입니다.")

        val ll = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val msg = TextView(this).apply {
            text = sb.toString()
            textSize = 13f
            setLineSpacing(0f, 1.25f)
            setTextColor(pal().textPrimary)
        }
        var settingsDialog: AlertDialog? = null
        ll.addView(msg)
        ll.addView(settingsButton(getString(R.string.settings_btn_guardian)) { showGuardianSettingsDialog() })
        ll.addView(settingsButton(getString(R.string.settings_btn_permissions)) {
            // V6.5: 온보딩 화면으로 바꾸기 전에 설정 대화상자를 먼저 닫아야 뒤에 가려지지 않습니다.
            settingsDialog?.dismiss()
            onboardingFromSettings = true
            showScreen(Screen.ONBOARDING)
        })
        // V7.0: 안전 예외 목록(다시 안 띄우기) — 목록 보기 · 해제
        ll.addView(settingsButton(getString(R.string.settings_btn_exemptions)) { showExemptionListDialog() })
        ll.addView(settingsButton(getString(R.string.settings_btn_ai)) { showAiSettingsDialog() })
        ll.addView(settingsButton(getString(R.string.settings_btn_link_reputation)) { showLinkReputationSettingsDialog() })
        ll.addView(settingsButton(getString(R.string.settings_btn_sig_refresh)) { refreshSignature(auto = false) })
        ll.addView(settingsButton(getString(R.string.settings_btn_phishing_refresh)) { refreshPhishing() })
        ll.addView(settingsButton(getString(R.string.settings_btn_folder)) { openFolderPicker() })

        settingsDialog = AlertDialog.Builder(this)
            .setTitle(R.string.settings_title)
            .setView(ll)
            .setPositiveButton(R.string.settings_btn_close, null)
            .show()
    }

    /** V7.0: '이 앱은 안전해요(다시 안 띄우기)' 예외 목록 — 목록 보기 · 해제.
     *  해시 일치처럼 '확인된 위협'은 예외로 둘 수 없어 여기에도 오를 수 없습니다. */
    private fun showExemptionListDialog() {
        val entries = SafeExemptionStore.load(this)
        if (entries.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle(R.string.exemption_list_title)
                .setMessage(R.string.exemption_list_empty)
                .setPositiveButton(R.string.dialog_close, null)
                .show()
            return
        }
        val labels = entries.map { e ->
            "${SafeExemption.rowLabel(e)}\n${formatDateTime(e.addedAtMillis)} 저장"
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(R.string.exemption_list_title)
            .setMessage(R.string.exemption_list_note)
            .setItems(labels) { _, index ->
                val e = entries.getOrNull(index) ?: return@setItems
                confirmRemoveExemption(e)
            }
            .setNeutralButton(R.string.exemption_clear_all) { _, _ -> confirmClearAllExemptions() }
            .setPositiveButton(R.string.dialog_close, null)
            .show()
    }

    private fun confirmRemoveExemption(e: ExemptionEntry) {
        AlertDialog.Builder(this)
            .setTitle(R.string.exemption_remove_title)
            .setMessage(getString(R.string.exemption_remove_msg, SafeExemption.rowLabel(e)))
            .setPositiveButton(R.string.exemption_remove_confirm) { _, _ ->
                SafeExemptionStore.remove(this, e.kind, e.key)
                toast(getString(R.string.exemption_removed))
                showExemptionListDialog()
            }
            .setNegativeButton(R.string.dialog_close, null)
            .show()
    }

    private fun confirmClearAllExemptions() {
        AlertDialog.Builder(this)
            .setTitle(R.string.exemption_clear_all)
            .setMessage(R.string.exemption_clear_all_msg)
            .setPositiveButton(R.string.exemption_clear_all) { _, _ ->
                SafeExemptionStore.clear(this)
                toast(getString(R.string.exemption_removed))
                showExemptionListDialog()
            }
            .setNegativeButton(R.string.dialog_close, null)
            .show()
    }

    /** V6 테마 설정: 테마 색상 네 가지(기본 민트 · 다크 네이비 · 오렌지 · 스카이 블루)를 고릅니다. */
    private fun showGuardianSettingsDialog() {
        val c = pal()
        val ll = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(6), dp(20), dp(4))
        }
        var dialog: AlertDialog? = null

        val note = { label: String ->
            TextView(this).apply {
                text = label
                textSize = 12f
                setTextColor(c.muted)
                setLineSpacing(0f, 1.2f)
            }
        }

        ll.addView(
            TextView(this).apply {
                text = getString(R.string.guardian_theme_section)
                textSize = 14f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setTextColor(pal().navy)
                setPadding(0, dp(10), 0, dp(4))
            }
        )
        ll.addView(note(getString(R.string.guardian_theme_note)))
        val selectedTheme = ThemePrefs.theme(this)
        val themeCards = LinkedHashMap<GuardianTheme, LinearLayout>()
        val themeGrid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(10), 0, 0)
        }
        for (rowThemes in GuardianTheme.entries.chunked(2)) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }
            for ((index, theme) in rowThemes.withIndex()) {
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(10), dp(10), dp(10), dp(10))
                    isClickable = true
                    isFocusable = true
                    clipToOutline = true
                }
                val swatch = View(this).apply {
                    background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_swatch)
                    backgroundTintList = ColorStateList.valueOf(theme.swatchArgb.toInt())
                }
                card.addView(swatch, LinearLayout.LayoutParams(dp(22), dp(22)))
                val tv = TextView(this).apply {
                    text = theme.label
                    textSize = 13f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    setTextColor(pal().navy)
                    setPadding(dp(8), 0, 0, 0)
                }
                card.addView(tv)
                card.setOnClickListener {
                    if (theme != ThemePrefs.theme(this)) {
                        ThemePrefs.setTheme(this, theme)
                        toast("${theme.label} 테마를 적용했습니다.")
                        dialog?.dismiss()
                        recreate()
                    }
                }
                val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                if (index == 1) lp.marginStart = dp(8)
                row.addView(card, lp)
                themeCards[theme] = card
            }
            if (rowThemes.size == 1) {
                row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f).apply { marginStart = dp(8) })
            }
            themeGrid.addView(row)
        }
        for ((k, v) in themeCards) {
            v.background = ContextCompat.getDrawable(
                this,
                if (k == selectedTheme) R.drawable.bg_choice_selected else R.drawable.bg_card
            )
        }
        ll.addView(themeGrid)

        ll.addView(
            TextView(this).apply {
                text = getString(R.string.guardian_settings_info)
                textSize = 11f
                setTextColor(c.muted)
                setLineSpacing(0f, 1.2f)
                setPadding(0, dp(6), 0, 0)
            }
        )

        val scroll = ScrollView(this).apply { addView(ll) }
        dialog = AlertDialog.Builder(this)
            .setTitle(R.string.guardian_settings_title)
            .setView(scroll)
            .setPositiveButton(R.string.settings_btn_close, null)
            .show()
    }

    private fun refreshPhishing() {
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                try {
                    phishingRepository?.checkForUpdate()
                } catch (e: Exception) {
                    PhishingRepository.UpdateResult.Failed(e.message ?: "error")
                }
            }
            val msg = when (res) {
                is PhishingRepository.UpdateResult.Updated -> "피싱 도메인 목록을 갱신했습니다. ${formatCount(res.set.hosts.size)}개"
                is PhishingRepository.UpdateResult.UpToDate -> "피싱 도메인 목록이 최신입니다. ${formatCount(res.set.hosts.size)}개"
                is PhishingRepository.UpdateResult.Failed -> "피싱 도메인 목록을 갱신하지 못했습니다(${res.message}). 저장된 목록으로 계속합니다."
                null -> "피싱 도메인 목록을 갱신하지 못했습니다."
            }
            toast(msg)
        }
    }

    private fun settingsButton(label: String, onClick: () -> Unit): MaterialButton {
        return MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = label
            textSize = 14f
            isAllCaps = false
            setOnClickListener { onClick() }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.topMargin = dp(8)
            layoutParams = lp
        }
    }

    /** V6.9 링크 평판 조회 설정 — 도메인 등록 나이(RDAP, 키 불필요) · Safe Browsing 키 · abuse.ch URLhaus 키. */
    private fun showLinkReputationSettingsDialog() {
        val rep = linkReputationService ?: return
        val ll = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val info = TextView(this).apply {
            text = "링크 평판은 화이트리스트·피싱 목록에 없는 링크에만 쓰고, 단서가 있으면 ‘주의’로 보여 드립니다(단정 아님).\n" +
                "· 도메인 등록 나이(RDAP): 키 불필요. 등록한 지 30일이 안 된 도메인이면 주의. 도메인 이름만 rdap.org에 묻습니다.\n" +
                "· Google Safe Browsing: 무료 API 키가 있을 때만. 호스트와 정제된 경로만 보냅니다(쿼리스트링 제외).\n" +
                "· abuse.ch URLhaus: 무료 Auth-Key가 있을 때만. 호스트만 보냅니다.\n" +
                "키는 이 기기에만 저장하며 GitHub나 브린웍스로 보내지 않습니다. 조회가 실패하면 조용히 기존 판정만으로 동작합니다."
            textSize = 12f
            setLineSpacing(0f, 1.2f)
            setTextColor(pal().muted)
        }
        val cbAge = CheckBox(this).apply {
            text = "도메인 등록 나이 조회 (키 불필요)"
            isChecked = rep.domainAgeEnabled
        }
        val etSb = EditText(this).apply {
            hint = "Safe Browsing API 키 (선택 · 기기 내부에만 저장)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(rep.safeBrowsingKey)
        }
        val etUh = EditText(this).apply {
            hint = "abuse.ch Auth-Key (선택 · URLhaus · 기기 내부에만 저장)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(rep.abuseChKey)
        }
        ll.addView(info)
        ll.addView(cbAge)
        ll.addView(etSb)
        ll.addView(etUh)

        AlertDialog.Builder(this)
            .setTitle("링크 평판 설정 (선택)")
            .setView(ll)
            .setPositiveButton("저장") { _, _ ->
                rep.domainAgeEnabled = cbAge.isChecked
                rep.safeBrowsingKey = etSb.text.toString()
                rep.abuseChKey = etUh.text.toString()
                val on = listOfNotNull(
                    "도메인 나이".takeIf { rep.domainAgeEnabled },
                    "Safe Browsing".takeIf { rep.isSafeBrowsingConfigured() },
                    "URLhaus".takeIf { rep.isUrlhausConfigured() }
                )
                toast(if (on.isEmpty()) "링크 평판 조회를 사용하지 않습니다." else "저장했습니다. 다음 링크 확인부터 적용됩니다(${on.joinToString(" · ")}).")
            }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun showAiSettingsDialog() {
        val ai = aiAdvisor ?: return
        val providers = arrayOf(
            AiAdvisor.PROVIDER_NONE, AiAdvisor.PROVIDER_GEMINI,
            AiAdvisor.PROVIDER_GROQ, AiAdvisor.PROVIDER_OPENROUTER
        )
        val labels = providers.map { ai.providerLabel(it) }.toTypedArray()
        val current = providers.indexOf(ai.provider).coerceAtLeast(0)

        val ll = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val info = TextView(this).apply {
            text = "AI 추정은 두 곳에만 씁니다.\n" +
                "· 어플 검사: 접근성 서비스 사용 중인 앱의 메타데이터(패키지명·설치 경로 이름·요청 권한·최초 설치일)\n" +
                "· 문자 감시: 링크의 호스트와 경로만(쿼리스트링·발신번호·문자 본문 제외)\n" +
                "파일 내용·문자 본문·파일 경로는 보내지 않습니다. AI 판정은 항상 추정이며 단정이 아닙니다.\n\n" +
                "무료 한도가 있는 API 키를 직접 발급받아 넣어 주세요. 유료 가입은 하지 마세요. 키는 이 기기에만 저장되며 GitHub나 브린웍스로 보내지 않습니다. 비워 두면 AI 추정 없이 규칙 판정만 합니다."
            textSize = 12f
            setLineSpacing(0f, 1.2f)
            setTextColor(pal().muted)
        }
        val sp = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, labels)
            setSelection(current)
        }
        val etKey = EditText(this).apply {
            hint = "API 키 (기기 내부에만 저장)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(ai.apiKey)
        }
        val etModel = EditText(this).apply {
            hint = "모델명 (비우면 기본값: ${ai.defaultModel(providers[current])})"
            val savedModel = if (ai.provider == providers[current] && ai.model != ai.defaultModel(providers[current])) ai.model else ""
            setText(savedModel)
        }
        ll.addView(info)
        ll.addView(sp)
        ll.addView(etKey)
        ll.addView(etModel)

        AlertDialog.Builder(this)
            .setTitle("AI 판정 설정 (추정)")
            .setView(ll)
            .setPositiveButton("저장") { _, _ ->
                val p = providers[sp.selectedItemPosition]
                ai.provider = p
                if (p != AiAdvisor.PROVIDER_NONE) {
                    ai.apiKey = etKey.text.toString()
                    val m = etModel.text.toString().trim()
                    ai.model = if (m.isBlank()) ai.defaultModel(p) else m
                    if (ai.apiKey.isBlank()) toast("API 키가 비어 있어 AI 추정은 꺼진 상태로 동작합니다.")
                    else toast("저장했습니다. 다음 검사부터 AI 추정이 켜집니다.")
                } else {
                    toast("AI 추정을 사용하지 않습니다.")
                }
            }
            .setNegativeButton("취소", null)
            .show()
    }

    // ---------- V6.3 가디언 키리니 키우기 · 키리니 방 ----------

    /** 홈의 키리니를 누르면 반짝·바운스 반응과 안심 한 줄을 보여 주고 키리니 방을 엽니다. */
    private fun onKiriniTapped() {
        val line = KiriniGrowth.reassureLine((System.currentTimeMillis() / 1000L).toInt())
        tvSpeechBubble.text = line
        ivHero.playDone(GuardianAnimState.IDLE)
        heroCard.postDelayed({
            if (!isFinishing && !isDestroyed) showKiriniRoom()
        }, 380)
    }

    /** V6.4: 결과 화면의 작은 키리니를 누르면 반짝·바운스 반응 뒤 키리니 방을 엽니다. */
    private fun onResultKiriniTapped() {
        ivResultKirini.animate().cancel()
        ivResultKirini.scaleX = 1f
        ivResultKirini.scaleY = 1f
        Anim.popIn(ivResultKirini)
        ivResultKirini.postDelayed({
            if (!isFinishing && !isDestroyed) showKiriniRoom()
        }, 220)
    }

    /** 키리니 방: 현재 단계 그림 · “성장 중” · 숫자 없는 성장 막대 · 보유 먹이 · 먹이 주기. */
    private fun showKiriniRoom() {
        val c = pal()
        val ll = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(10), dp(20), 0)
        }
        val iv = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = getString(R.string.kirini_room_desc)
        }
        ll.addView(iv, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(150)))

        val tvStage = TextView(this).apply {
            text = getString(R.string.kirini_room_heading)
            textSize = 15f
            setTextColor(c.accentDeep)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER_HORIZONTAL
        }
        ll.addView(tvStage, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) })

        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            progressDrawable = ContextCompat.getDrawable(this@MainActivity, R.drawable.progress_bar)
        }
        ll.addView(bar, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(8)).apply { topMargin = dp(8) })

        val tvFood = TextView(this).apply {
            textSize = 13f
            setTextColor(c.navy)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER_HORIZONTAL
        }
        ll.addView(tvFood, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })

        val tvGoldenNote = TextView(this).apply {
            text = getString(R.string.kirini_room_golden_note)
            textSize = 11f
            setTextColor(c.accentDeep)
            gravity = Gravity.CENTER_HORIZONTAL
            setLineSpacing(0f, 1.15f)
        }
        ll.addView(tvGoldenNote, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(4) })

        val tvMsg = TextView(this).apply {
            text = getString(R.string.kirini_room_hint)
            textSize = 12f
            setTextColor(c.muted)
            gravity = Gravity.CENTER_HORIZONTAL
            setLineSpacing(0f, 1.2f)
        }
        ll.addView(tvMsg, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })

        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.kirini_room_title)
            .setView(ll)
            .setPositiveButton(R.string.kirini_feed_normal, null)
            .setNeutralButton(R.string.kirini_feed_golden, null)
            .setNegativeButton(R.string.dialog_close, null)
            .create()

        fun render() {
            val st = KiriniPrefs.load(this)
            iv.setImageResource(GuardianKirinArt.resFor(st.stage))
            bar.progress = (KiriniGrowth.progressFraction(st) * 1000f).toInt().coerceIn(0, 1000)
            tvFood.text = KiriniGrowth.foodLine(st)
            tvGoldenNote.visibility = if (st.goldenFood > 0) View.VISIBLE else View.GONE
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.isEnabled = KiriniGrowth.canFeed(st)
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.visibility = if (KiriniGrowth.canFeedGolden(st)) View.VISIBLE else View.GONE
            if (::tvKiriniLine.isInitialized) updateKiriniHome()
        }

        fun feed(golden: Boolean) {
            val out = KiriniGrowth.feed(KiriniPrefs.load(this), golden)
            KiriniPrefs.save(this, out.state)
            tvMsg.text = out.message
            render()
            if (out.fed) {
                ivHero.playDone(GuardianAnimState.IDLE)
                Anim.popIn(iv)
            }
        }

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setOnClickListener { feed(false) }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.setOnClickListener { feed(true) }
            render()
        }
        dialog.show()
    }

    // ---------- V6.3 정리 · 첫 실행 온보딩 ----------

    private fun launchCleanerTreePicker() {
        try {
            cleanerTreeLauncher.launch(
                Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                        Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                )
            )
        } catch (_: Exception) {
            toast(getString(R.string.cleaner_pick_cancelled))
        }
    }

    /** 정리 폴더 선택기로 바로 넘기지 않고, 무엇을 고르는지 먼저 짧게 설명합니다. */
    private fun showCleanerPickIntro(viewCleaner: Boolean) {
        val b = AlertDialog.Builder(this)
            .setTitle(R.string.cleaner_pick_intro_title)
            .setMessage(R.string.cleaner_pick_intro_msg)
            .setPositiveButton(R.string.cleaner_pick_intro_btn) { _, _ ->
                if (viewCleaner) showScreen(Screen.CLEANER)
                if (!cleanerBusy) launchCleanerTreePicker()
            }
            .setNegativeButton(R.string.dialog_close, null)
        // V6.5: 클리너 탭에서 열면 중립 버튼이 ‘닫기’와 겹쳐 좌측에 버튼이 두 개 보이던 문제를 고칩니다.
        if (viewCleaner) {
            b.setNeutralButton(R.string.cleaner_pick_intro_view) { _, _ ->
                showScreen(Screen.CLEANER)
            }
        }
        b.show()
    }

    // ---------- V6.5 권한 상태 머신 · 온보딩 ----------

    private fun permPrefs() = getSharedPreferences("filecheck_perm", MODE_PRIVATE)

    private fun isPermAsked(permission: OnboardingPermission): Boolean =
        permPrefs().getBoolean("perm_asked_${permission.key}", false)

    /** 권한 요청을 launch하기 전에 기록합니다(요청 전과 2차 거부를 구분). */
    private fun markPermAsked(permission: OnboardingPermission) {
        permPrefs().edit().putBoolean("perm_asked_${permission.key}", true).apply()
    }

    private fun isPermSettingsOpened(permission: OnboardingPermission): Boolean =
        permPrefs().getBoolean("perm_settings_${permission.key}", false)

    private fun markPermSettingsOpened(permission: OnboardingPermission) {
        permPrefs().edit().putBoolean("perm_settings_${permission.key}", true).apply()
    }

    private fun isPermGranted(permission: OnboardingPermission): Boolean = when (permission) {
        OnboardingPermission.POST_NOTIFICATIONS -> Notifications.canPost(this)
        OnboardingPermission.READ_SMS -> hasReadSms()
        OnboardingPermission.NOTIFICATION_LISTENER -> isNotificationListenerEnabled()
        OnboardingPermission.USAGE_ACCESS -> UsageStatsSource.hasUsageAccess(this)
        OnboardingPermission.ALL_FILES_ACCESS -> AllFilesAccess.isGranted(this)
    }

    /**
     * V6.5: 허용 여부 · asked 플래그 · shouldShowRequestPermissionRationale · 설정 다녀옴 여부로
     * GRANTED / REQUESTABLE / PERMANENT / RESTRICTED를 정합니다.
     * V6.6: '모든 파일 액세스'는 Android 11+에서 허용 여부만 보고(제한된 설정에 막히지 않음),
     * Android 10 이하에서는 READ_EXTERNAL_STORAGE 런타임 권한으로 판정합니다.
     */
    private fun onboardingPermState(permission: OnboardingPermission): PermState {
        val granted = isPermGranted(permission)
        val asked = isPermAsked(permission)
        if (permission == OnboardingPermission.ALL_FILES_ACCESS) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                return GuardianOnboarding.settingsOnlyState(granted = granted, settingsOpened = false)
            }
            return GuardianOnboarding.runtimeState(
                granted = granted,
                asked = asked,
                showRationale = shouldShowRequestPermissionRationale(Manifest.permission.READ_EXTERNAL_STORAGE),
                settingsOpened = isPermSettingsOpened(permission)
            )
        }
        val rationale = when (permission) {
            OnboardingPermission.POST_NOTIFICATIONS ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    false
                }
            OnboardingPermission.READ_SMS ->
                shouldShowRequestPermissionRationale(Manifest.permission.READ_SMS)
            else -> false
        }
        return GuardianOnboarding.stateFor(permission, granted, asked, rationale, isPermSettingsOpened(permission))
    }

    /** 온보딩 런타임 권한 결과. 2차 거부(영구 차단)이면 즉시 토스트로 알리고 배지를 ‘설정 열기’로 바꿉니다. */
    private fun onOnboardingPermResult(permission: OnboardingPermission, granted: Boolean) {
        if (!granted && onboardingPermState(permission) == PermState.PERMANENT) {
            toast(getString(R.string.perm_denied_toast))
        }
        refreshOnboardingStates()
    }

    /** V6.5: 결과 화면 · 최근 문자에서 문자 권한이 거부되면 토스트 대신 설정 열기를 안내합니다. */
    private fun onSmsPermissionDenied() {
        val state = onboardingPermState(OnboardingPermission.READ_SMS)
        val msg = if (state == PermState.PERMANENT) {
            GuardianOnboarding.DENIED_NOTE + "\n" + GuardianOnboarding.RESTRICTED_ONELINE
        } else {
            getString(R.string.read_sms_rationale)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.skipped_sms_rationale_title)
            .setMessage(msg)
            .setPositiveButton(R.string.perm_open_app_info) { _, _ -> openPermAppDetails(OnboardingPermission.READ_SMS) }
            .setNegativeButton(R.string.dialog_close, null)
            .show()
    }

    /** V6.5: 영구 거부(PERMANENT)에서 ‘제한된 설정’ 한 줄 안내와 함께 「앱 정보 열기」로 유도합니다. */
    private fun showPermBlockedDialog(permission: OnboardingPermission) {
        AlertDialog.Builder(this)
            .setTitle(GuardianOnboarding.row(permission).title)
            .setMessage(GuardianOnboarding.DENIED_NOTE + "\n" + GuardianOnboarding.RESTRICTED_ONELINE)
            .setPositiveButton(R.string.perm_open_app_info) { _, _ -> openPermAppDetails(permission) }
            .setNegativeButton(R.string.dialog_close, null)
            .show()
    }

    /** V6.5: 앱 정보 화면(ACTION_APPLICATION_DETAILS_SETTINGS)으로 열고, 다녀온 것을 기록합니다. */
    private fun openPermAppDetails(permission: OnboardingPermission) {
        try {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            markPermSettingsOpened(permission)
        } catch (_: Exception) {
            toast(getString(R.string.perm_denied_toast))
        }
    }

    private fun openOnboardingListenerSettings() {
        // 온보딩에서는 문자 감시 스위치를 자동으로 켜지 않습니다(기능 스위치는 홈에서 직접 켭니다).
        if (openNotificationListenerSettings()) {
            markPermSettingsOpened(OnboardingPermission.NOTIFICATION_LISTENER)
        } else {
            toast("알림 접근 설정을 열지 못했습니다.")
        }
    }

    private fun openOnboardingUsageSettings() {
        if (openUsageAccessSettings()) markPermSettingsOpened(OnboardingPermission.USAGE_ACCESS)
    }

    /**
     * V6.6: '모든 파일 액세스' 행. Android 11+는 앱 전용 설정 화면, 이하는 저장소 읽기 권한 요청입니다.
     * V6.7: 이 경로로 설정에서 켜고 돌아와도 pendingFullCleanerScan으로 자동 전체 폴더 검사가 시작됩니다.
     */
    private fun openOnboardingAllFilesSettings() {
        pendingFullCleanerScan = true
        pendingFromCleanerButton = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!AllFilesAccess.openSettings(this)) {
                pendingFullCleanerScan = false
                openPermAppDetails(OnboardingPermission.ALL_FILES_ACCESS)
            }
        } else {
            markPermAsked(OnboardingPermission.ALL_FILES_ACCESS)
            onboardStorageLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    /** 배지 탭 동작: 상태에 따라 권한 요청 · 설정 열기 · 앱 정보 열기로 나갑니다. */
    private fun onPermRowClicked(permission: OnboardingPermission) {
        // V6.6: '모든 파일 액세스'는 전용 설정 화면으로 바로 갑니다.
        if (permission == OnboardingPermission.ALL_FILES_ACCESS) {
            when (onboardingPermState(permission)) {
                PermState.GRANTED -> return
                PermState.REQUESTABLE -> openOnboardingAllFilesSettings()
                PermState.PERMANENT, PermState.RESTRICTED -> openPermAppDetails(permission)
            }
            return
        }
        when (onboardingPermState(permission)) {
            PermState.GRANTED -> return
            PermState.REQUESTABLE -> when (permission) {
                OnboardingPermission.POST_NOTIFICATIONS -> {
                    markPermAsked(permission)
                    onboardNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                OnboardingPermission.READ_SMS -> {
                    markPermAsked(permission)
                    onboardSmsLauncher.launch(Manifest.permission.READ_SMS)
                }
                OnboardingPermission.NOTIFICATION_LISTENER -> openOnboardingListenerSettings()
                OnboardingPermission.USAGE_ACCESS -> openOnboardingUsageSettings()
                OnboardingPermission.ALL_FILES_ACCESS -> openOnboardingAllFilesSettings()
            }
            PermState.PERMANENT -> showPermBlockedDialog(permission)
            PermState.RESTRICTED -> when (permission) {
                OnboardingPermission.NOTIFICATION_LISTENER -> openOnboardingListenerSettings()
                OnboardingPermission.USAGE_ACCESS -> openOnboardingUsageSettings()
                else -> openPermAppDetails(permission)
            }
        }
    }

    private fun pillBackground(fill: Int, stroke: Int?): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(22).toFloat()
            setColor(fill)
            if (stroke != null) setStroke(dp(1), stroke)
        }

    /**
     * V6.8 1단계 인트로(처음 실행에만): 로고 · 가디언 키리니 · ‘브린가드 — AI 바이러스 체크’ ·
     * 실제 기술(해시 시그니처 DB 대조 · 현재 시그니처 N개 · 3단 판정 · 원클릭 파일 검사 · 문자 피싱 감시 · 클리너) ·
     * 광고·계정·구독 없음 · 민감한 본문 외부 전송 없음 안내.
     * 하단 버튼: [나중에 둘러보기](바로 홈) · [시작하기](2단계 권한 안내로 이동).
     */
    private fun buildOnboardingIntro() {
        if (onboardingIntroBuilt) return
        onboardingIntroBuilt = true
        val c = pal()
        val box = onboardingIntroBox ?: return
        box.removeAllViews()

        fun label(text: String, size: Float, color: Int, bold: Boolean = false, top: Int = 0): TextView =
            TextView(this).apply {
                this.text = text
                textSize = size
                setTextColor(color)
                if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
                setLineSpacing(0f, 1.25f)
                if (top > 0) setPadding(0, dp(top), 0, 0)
            }

        // 로고 · 마스코트: 가디언 키리니
        val mascot = ImageView(this).apply {
            setImageResource(R.drawable.guardian_kirin_badge)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = getString(R.string.intro_mascot_desc)
        }
        box.addView(mascot, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(176)).apply { topMargin = dp(2) })

        box.addView(label(getString(R.string.intro_badge), 11f, c.accentDeep, bold = true, top = 4).apply { gravity = Gravity.CENTER_HORIZONTAL })
        box.addView(label(getString(R.string.intro_headline), 24f, c.navy, bold = true, top = 4).apply { gravity = Gravity.CENTER_HORIZONTAL })
        box.addView(label(getString(R.string.intro_lead), 13f, c.muted, top = 6).apply { gravity = Gravity.CENTER_HORIZONTAL })

        // V7.0: 자사 포지셔닝 — 광고 없는 모바일 백신 (사실만)
        val positioning = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_accent_card)
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        positioning.addView(TextView(this).apply {
            text = getString(R.string.intro_positioning_title)
            textSize = 14f
            setTextColor(c.accentDeep)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        positioning.addView(TextView(this).apply {
            text = getString(R.string.intro_positioning_body)
            textSize = 12f
            setTextColor(c.navy)
            setLineSpacing(0f, 1.25f)
            setPadding(0, dp(3), 0, 0)
        })
        box.addView(
            positioning,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
        )

        // 브린가드의 기술(실제 구현 범위)
        box.addView(label(getString(R.string.intro_tech_title), 12f, c.accentDeep, bold = true, top = 16))
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_card)
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        fun feature(title: String, desc: String, extra: TextView? = null) {
            card.addView(TextView(this).apply {
                text = title
                textSize = 14f
                setTextColor(c.navy)
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setPadding(0, dp(8), 0, 0)
            })
            card.addView(TextView(this).apply {
                text = desc
                textSize = 12f
                setTextColor(c.muted)
                setLineSpacing(0f, 1.2f)
                setPadding(0, dp(2), 0, 0)
            })
            if (extra != null) card.addView(extra)
        }

        val sig = label("", 12f, c.accentDeep, bold = true, top = 3)
        introSigText = sig
        feature(getString(R.string.intro_feature_sig_title), getString(R.string.intro_feature_sig_desc), sig)
        feature(getString(R.string.intro_feature_ai_title), getString(R.string.intro_feature_ai_desc))
        feature(getString(R.string.intro_feature_tools_title), getString(R.string.intro_feature_tools_desc))
        box.addView(
            card,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) }
        )

        // 약속 두 줄 (광고·계정·구독 없음 / 민감한 본문 외부 전송 없음)
        box.addView(label("✓ " + getString(R.string.intro_promise_no_ads), 12f, c.accentDeep, bold = true, top = 10))
        box.addView(label("✓ " + getString(R.string.intro_promise_no_upload), 12f, c.accentDeep, bold = true, top = 4))
        box.addView(label(getString(R.string.intro_honest_note), 11f, c.muted, top = 8))

        // 하단 고정 버튼줄(인트로): [나중에 둘러보기] [시작하기]
        val bar = onboardingIntroCtaBar
        bar?.removeAllViews()
        val lookAround = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = getString(R.string.intro_btn_look_around)
            isAllCaps = false
            textSize = 14f
            setTextColor(c.navy)
            cornerRadius = dp(16)
            setOnClickListener { finishOnboarding(skipped = true) }
        }
        val start = MaterialButton(this).apply {
            text = getString(R.string.intro_btn_start)
            isAllCaps = false
            textSize = 15f
            setTextColor(c.onAccent)
            backgroundTintList = ColorStateList.valueOf(c.accent)
            cornerRadius = dp(16)
            setOnClickListener { showOnboardingStage(OnboardingStage.PERMISSIONS) }
        }
        val h = dp(52)
        bar?.addView(lookAround, LinearLayout.LayoutParams(0, h, 1f))
        bar?.addView(start, LinearLayout.LayoutParams(0, h, 1f).apply { marginStart = dp(10) })
        updateIntroSigText()
    }

    /** V6.8: 온보딩 1단계 인트로 ↔ 2단계 권한 안내 전환. 설정에서 열면 곧바로 권한 안내(2단계)만 보여 줍니다. */
    private fun showOnboardingStage(stage: OnboardingStage) {
        val showIntro = stage == OnboardingStage.INTRO && !onboardingFromSettings
        onboardingStage = if (showIntro) OnboardingStage.INTRO else OnboardingStage.PERMISSIONS
        onboardingIntroScroll?.visibility = if (showIntro) View.VISIBLE else View.GONE
        onboardingIntroCtaBar?.visibility = if (showIntro) View.VISIBLE else View.GONE
        onboardingPermScroll?.visibility = if (showIntro) View.GONE else View.VISIBLE
        onboardingCtaBar?.visibility = if (showIntro) View.GONE else View.VISIBLE
        if (showIntro) updateIntroSigText() else refreshOnboardingStates()
    }

    /** V6.6: 헤더 + 권한 행 5개(제목 · 한 줄 설명 · 배지 · ⓘ) + footer로 온보딩 화면을 채웁니다. */
    private fun buildOnboarding() {
        if (onboardingBuilt) return
        onboardingBuilt = true
        val c = pal()
        onboardingBox.removeAllViews()
        permRowViews.clear()

        fun label(text: String, size: Float, color: Int, bold: Boolean = false, top: Int = 0): TextView =
            TextView(this).apply {
                this.text = text
                textSize = size
                setTextColor(color)
                if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
                setLineSpacing(0f, 1.22f)
                if (top > 0) setPadding(0, dp(top), 0, 0)
            }

        // 1화면 · 1핵심 헤더: 제목 + 허용한 항목 N/4 + 진행 막대 + 한 줄 안내
        tvOnboardLocation = label(GuardianOnboarding.LOCATION_FIRST, 11f, c.accentDeep, bold = true)
        onboardingBox.addView(tvOnboardLocation)
        tvOnboardTitle = label(GuardianOnboarding.TITLE_FIRST, 22f, c.navy, bold = true, top = 4)
        onboardingBox.addView(tvOnboardTitle)
        onboardingBox.addView(label(GuardianOnboarding.HEADER, 18f, c.navy, bold = true, top = 10))
        // V6.8: 각 권한이 ‘왜 필요한지’ 먼저 안내하고 리스트로 보여 드립니다.
        onboardingBox.addView(label(GuardianOnboarding.WHY_LEAD, 12f, c.muted, top = 4))
        tvOnboardCount = label("", 13f, c.accentDeep, bold = true, top = 2)
        onboardingBox.addView(tvOnboardCount)
        progressOnboard = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            progressDrawable = ContextCompat.getDrawable(this@MainActivity, R.drawable.progress_bar)
            progress = 0
        }
        onboardingBox.addView(
            progressOnboard,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(6)).apply { topMargin = dp(6) }
        )
        onboardingBox.addView(label(GuardianOnboarding.HEADER_NOTE, 12f, c.muted, top = 5))

        onboardingBox.addView(label(GuardianOnboarding.GROUP, 12f, c.accentDeep, bold = true, top = 14))

        val listCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_card)
            setPadding(0, dp(2), 0, dp(2))
        }
        GuardianOnboarding.rows.forEachIndexed { index, row ->
            if (index > 0) {
                listCard.addView(
                    View(this).apply { setBackgroundColor(c.divider) },
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).apply {
                        setMargins(dp(14), 0, dp(14), 0)
                    }
                )
            }
            listCard.addView(buildPermRow(row))
        }
        onboardingBox.addView(
            listCard,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) }
        )

        // 권한 없이 바로 되는 기능은 footer 한 줄로만 표시
        onboardingBox.addView(label(GuardianOnboarding.FOOTER, 12f, c.accentDeep, bold = true, top = 10))

        // 하단 고정 버튼줄: 처음 실행 [나중에 설정하기][시작하기], 설정에서 열면 [닫기]만
        val bar = onboardingCtaBar
        bar?.removeAllViews()
        val skip = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = GuardianOnboarding.SKIP
            isAllCaps = false
            textSize = 14f
            setTextColor(c.navy)
            cornerRadius = dp(16)
            setOnClickListener { finishOnboarding(skipped = true) }
        }
        val start = MaterialButton(this).apply {
            text = GuardianOnboarding.START
            isAllCaps = false
            textSize = 15f
            setTextColor(c.onAccent)
            backgroundTintList = ColorStateList.valueOf(c.accent)
            cornerRadius = dp(16)
            setOnClickListener { finishOnboarding(skipped = false) }
        }
        val close = MaterialButton(this).apply {
            text = GuardianOnboarding.CLOSE
            isAllCaps = false
            textSize = 15f
            setTextColor(c.onAccent)
            backgroundTintList = ColorStateList.valueOf(c.accent)
            cornerRadius = dp(16)
            setOnClickListener { showScreen(Screen.DASHBOARD) }
        }
        onboardSkipBtn = skip
        onboardStartBtn = start
        onboardCloseBtn = close
        val h = dp(52)
        bar?.addView(skip, LinearLayout.LayoutParams(0, h, 1f))
        bar?.addView(start, LinearLayout.LayoutParams(0, h, 1f).apply { marginStart = dp(10) })
        bar?.addView(close, LinearLayout.LayoutParams(0, h, 1f))
    }

    /** 온보딩 행 하나: 왼쪽에 제목·한 줄 설명·보조 안내·「앱 정보 열기」, 오른쪽에 ⓘ와 상태 배지. */
    private fun buildPermRow(row: PermissionRow): View {
        val c = pal()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(9), dp(8), dp(9))
        }
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(TextView(this).apply {
            text = row.title
            textSize = 15f
            setTextColor(c.navy)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        texts.addView(TextView(this).apply {
            text = row.desc
            textSize = 12f
            setTextColor(c.muted)
            setLineSpacing(0f, 1.15f)
            setPadding(0, dp(1), 0, 0)
        })
        val note = TextView(this).apply {
            textSize = 11f
            setTextColor(c.caution)
            setLineSpacing(0f, 1.2f)
            setPadding(0, dp(4), 0, 0)
            visibility = View.GONE
        }
        texts.addView(note)
        val appInfo = smallOutlineButton(getString(R.string.perm_open_app_info)) {
            openPermAppDetails(row.permission)
        }.apply {
            textSize = 12f
            minHeight = 0
            minimumHeight = 0
            visibility = View.GONE
        }
        texts.addView(
            appInfo,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(40)).apply { topMargin = dp(4) }
        )
        line.addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        // ⓘ: 긴 설명은 탭했을 때만 짧은 대화상자로 보여 줍니다.
        val info = TextView(this).apply {
            text = "ⓘ"
            textSize = 18f
            setTextColor(c.accentDeep)
            gravity = Gravity.CENTER
            contentDescription = getString(R.string.perm_info_desc) + " · " + row.title
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle(row.title)
                    .setMessage(row.detail)
                    .setPositiveButton(R.string.dialog_close, null)
                    .show()
            }
        }
        line.addView(info, LinearLayout.LayoutParams(dp(36), dp(44)).apply { marginStart = dp(2) })

        val badge = TextView(this).apply {
            textSize = 12f
            gravity = Gravity.CENTER
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            minWidth = dp(76)
            setPadding(dp(10), 0, dp(10), 0)
            setOnClickListener { onPermRowClicked(row.permission) }
        }
        line.addView(
            badge,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(44)).apply { marginStart = dp(4) }
        )

        container.addView(line)
        permRowViews[row.permission] = PermRowViews(badge, note, appInfo)
        return container
    }

    /** V6.5: 헤더 제목·진행률(N/5)·각 행 배지(✓ 허용됨 / 허용 / 설정 열기)·보조 안내를 현재 상태로 갱신합니다. */
    private fun refreshOnboardingStates() {
        val c = pal()
        if (onboardingFromSettings) {
            tvOnboardLocation?.text = GuardianOnboarding.LOCATION_SETTINGS
            tvOnboardTitle?.text = GuardianOnboarding.TITLE_SETTINGS
        } else {
            tvOnboardLocation?.text = GuardianOnboarding.LOCATION_FIRST
            tvOnboardTitle?.text = GuardianOnboarding.TITLE_FIRST
        }
        val grantedCount = OnboardingPermission.entries.count { onboardingPermState(it) == PermState.GRANTED }
        tvOnboardCount?.text = getString(
            R.string.perm_header_count,
            OnboardingPermission.entries.count { onboardingPermState(it) == PermState.GRANTED },
            OnboardingPermission.entries.size
        )
        progressOnboard?.progress = (grantedCount * 1000 / OnboardingPermission.entries.size).coerceIn(0, 1000)

        for (row in GuardianOnboarding.rows) {
            val views = permRowViews[row.permission] ?: continue
            val state = onboardingPermState(row.permission)
            views.badge.text = GuardianOnboarding.badgeLabel(state)
            views.badge.contentDescription = GuardianOnboarding.badgeContentDescription(row.title, state)
            views.badge.isClickable = GuardianOnboarding.isActionable(state)
            views.badge.isFocusable = GuardianOnboarding.isActionable(state)
            when (state) {
                PermState.GRANTED -> {
                    views.badge.background = pillBackground(c.accentSoft, null)
                    views.badge.setTextColor(c.accentDeep)
                }
                PermState.REQUESTABLE -> {
                    views.badge.background = pillBackground(c.surface, c.accent)
                    views.badge.setTextColor(c.accentDeep)
                }
                PermState.PERMANENT, PermState.RESTRICTED -> {
                    views.badge.background = pillBackground(c.cautionBg, null)
                    views.badge.setTextColor(c.caution)
                }
            }
            val note = GuardianOnboarding.stateNote(state)
            views.note.text = note.orEmpty()
            views.note.visibility = if (note == null) View.GONE else View.VISIBLE
            views.appInfo.visibility = if (GuardianOnboarding.showsAppInfoButton(state)) View.VISIBLE else View.GONE
        }

        if (onboardingFromSettings) {
            onboardSkipBtn?.visibility = View.GONE
            onboardStartBtn?.visibility = View.GONE
            onboardCloseBtn?.visibility = View.VISIBLE
        } else {
            onboardSkipBtn?.visibility = View.VISIBLE
            onboardStartBtn?.visibility = View.VISIBLE
            onboardCloseBtn?.visibility = View.GONE
        }
    }

    /** 온보딩을 마치거나 ‘나중에 설정하기’를 누르면 플래그를 저장하고 홈으로 넘어갑니다. */
    private fun finishOnboarding(skipped: Boolean) {
        val firstTime = !OnboardingPrefs.isDone(this)
        OnboardingPrefs.setDone(this, true)
        if (skipped && firstTime) toast(getString(R.string.onboarding_skip_toast))
        onboardingFromSettings = false
        showScreen(Screen.DASHBOARD)
        refreshWatchUi()
    }

    // ---------- 도우미 ----------

    private fun sha256HexText(text: String): String {
        val d = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        val chars = "0123456789abcdef".toCharArray()
        val sb = StringBuilder(d.size * 2)
        for (b in d) {
            val v = b.toInt() and 0xFF
            sb.append(chars[v ushr 4]).append(chars[v and 0x0F])
        }
        return sb.toString()
    }

    private fun prettyIso(iso: String?): String {
        if (iso.isNullOrBlank()) return "-"
        val t = iso.replace('T', ' ').substringBefore('Z').substringBefore('.')
        return if (t.length >= 16) t.substring(0, 16) + " UTC" else t
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
