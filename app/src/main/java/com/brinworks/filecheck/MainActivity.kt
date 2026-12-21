package com.brinworks.filecheck

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.SystemClock
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.brinworks.filecheck.engine.AiCandidate
import com.brinworks.filecheck.engine.AppFinding
import com.brinworks.filecheck.engine.AppJudge
import com.brinworks.filecheck.engine.AppReport
import com.brinworks.filecheck.engine.AtomicCancellation
import com.brinworks.filecheck.engine.Ev
import com.brinworks.filecheck.engine.FileResult
import com.brinworks.filecheck.engine.FileState
import com.brinworks.filecheck.engine.FormatDetector
import com.brinworks.filecheck.engine.Issue
import com.brinworks.filecheck.engine.Limits
import com.brinworks.filecheck.engine.ScanProgress
import com.brinworks.filecheck.engine.ScanReport
import com.brinworks.filecheck.engine.ScanEngine
import com.brinworks.filecheck.engine.ScanStatus
import com.brinworks.filecheck.engine.SignatureSet
import com.brinworks.filecheck.engine.formatByteSize
import com.brinworks.filecheck.engine.formatCount
import com.brinworks.filecheck.engine.formatDate
import com.brinworks.filecheck.engine.formatDateTime
import com.brinworks.filecheck.engine.formatDuration
import com.brinworks.filecheck.platform.AiAdvisor
import com.brinworks.filecheck.platform.AppInventory
import com.brinworks.filecheck.platform.SafSource
import com.brinworks.filecheck.platform.SignatureRepository
import com.brinworks.filecheck.platform.StorageSource
import com.brinworks.filecheck.ui.AppAdapter
import com.brinworks.filecheck.ui.FileAdapter
import com.brinworks.filecheck.ui.Labels
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.security.MessageDigest

class MainActivity : AppCompatActivity() {

    private enum class Screen { START, PROGRESS, RESULT }
    private enum class FileFilter { ALL, MISMATCH, SIG, NOT_CHECKED }

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var scanJob: Job? = null
    private var activeCancel: AtomicCancellation? = null
    private var repository: SignatureRepository? = null
    private var aiAdvisor: AiAdvisor? = null
    private var sigSet: SignatureSet? = null
    private var sigFromActive = false
    private var lastReport: ScanReport? = null
    private var lastAppReport: AppReport? = null
    private var sortedFiles: List<FileResult> = emptyList()
    private var currentScreen = Screen.START
    private var fileFilter = FileFilter.ALL
    private var lastProgressPost = 0L
    private var lastProgressPhase = ""
    private var aiStatusLine = ""

    private lateinit var sectionStart: ScrollView
    private lateinit var sectionProgress: LinearLayout
    private lateinit var sectionResult: LinearLayout
    private lateinit var btnSettings: TextView
    private lateinit var btnScan: MaterialButton
    private lateinit var permBox: LinearLayout
    private lateinit var tvPermNote: TextView
    private lateinit var btnOpenSettings: MaterialButton
    private lateinit var tvSigStatus: TextView
    private lateinit var tvSigMeta: TextView
    private lateinit var tvSigNote: TextView
    private lateinit var tvProgressCounts: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvProgressPath: TextView
    private lateinit var tvProgressBytes: TextView
    private lateinit var btnCancel: MaterialButton
    private lateinit var tvVerdict: TextView
    private lateinit var tvVerdictNote: TextView
    private lateinit var flaggedBox: LinearLayout
    private lateinit var tvSummaryNums: TextView
    private lateinit var tvPartialNote: TextView
    private lateinit var tabGroup: MaterialButtonToggleGroup
    private lateinit var tabFiles: MaterialButton
    private lateinit var tabApps: MaterialButton
    private lateinit var tabSummary: MaterialButton
    private lateinit var paneFiles: LinearLayout
    private lateinit var paneApps: LinearLayout
    private lateinit var paneSummary: ScrollView
    private lateinit var chipGroup: ChipGroup
    private lateinit var rvFiles: RecyclerView
    private lateinit var rvApps: RecyclerView
    private lateinit var tvAppSummary: TextView
    private lateinit var tvSummaryFull: TextView
    private lateinit var btnRescan: MaterialButton
    private lateinit var btnHome: MaterialButton
    private lateinit var fileAdapter: FileAdapter
    private lateinit var appAdapter: AppAdapter

    private val legacyPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { refreshStartScreen() }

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
            startScan({ SafSource(applicationContext, uri) }, Limits(maxNodes = 10_000))
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        bindViews()
        repository = SignatureRepository(applicationContext)
        aiAdvisor = AiAdvisor(applicationContext)

        fileAdapter = FileAdapter { showFileDetail(it) }
        appAdapter = AppAdapter { showAppDetail(it) }
        rvFiles.layoutManager = LinearLayoutManager(this)
        rvFiles.adapter = fileAdapter
        rvApps.layoutManager = LinearLayoutManager(this)
        rvApps.adapter = appAdapter

        btnSettings.setOnClickListener { showSettingsDialog() }
        btnScan.setOnClickListener { onScanClicked() }
        btnOpenSettings.setOnClickListener { openStorageSettings() }
        btnCancel.setOnClickListener { cancelScan() }
        btnRescan.setOnClickListener { onScanClicked() }
        btnHome.setOnClickListener {
            showScreen(Screen.START)
            refreshStartScreen()
        }
        tabGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) showTab(checkedId)
        }
        chipGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            fileFilter = when (checkedIds.firstOrNull()) {
                R.id.chipMismatch -> FileFilter.MISMATCH
                R.id.chipSig -> FileFilter.SIG
                R.id.chipNotChecked -> FileFilter.NOT_CHECKED
                else -> FileFilter.ALL
            }
            applyFileFilter()
        }

        showScreen(Screen.START)
        refreshStartScreen()
        loadSignature()
    }

    override fun onResume() {
        super.onResume()
        if (currentScreen == Screen.START) refreshStartScreen()
    }

    override fun onDestroy() {
        scanJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    private fun bindViews() {
        sectionStart = findViewById(R.id.sectionStart)
        sectionProgress = findViewById(R.id.sectionProgress)
        sectionResult = findViewById(R.id.sectionResult)
        btnSettings = findViewById(R.id.btnSettings)
        btnScan = findViewById(R.id.btnScan)
        permBox = findViewById(R.id.permBox)
        tvPermNote = findViewById(R.id.tvPermNote)
        btnOpenSettings = findViewById(R.id.btnOpenSettings)
        tvSigStatus = findViewById(R.id.tvSigStatus)
        tvSigMeta = findViewById(R.id.tvSigMeta)
        tvSigNote = findViewById(R.id.tvSigNote)
        tvProgressCounts = findViewById(R.id.tvProgressCounts)
        progressBar = findViewById(R.id.progressBar)
        tvProgressPath = findViewById(R.id.tvProgressPath)
        tvProgressBytes = findViewById(R.id.tvProgressBytes)
        btnCancel = findViewById(R.id.btnCancel)
        tvVerdict = findViewById(R.id.tvVerdict)
        tvVerdictNote = findViewById(R.id.tvVerdictNote)
        flaggedBox = findViewById(R.id.flaggedBox)
        tvSummaryNums = findViewById(R.id.tvSummaryNums)
        tvPartialNote = findViewById(R.id.tvPartialNote)
        tabGroup = findViewById(R.id.tabGroup)
        tabFiles = findViewById(R.id.tabFiles)
        tabApps = findViewById(R.id.tabApps)
        tabSummary = findViewById(R.id.tabSummary)
        paneFiles = findViewById(R.id.paneFiles)
        paneApps = findViewById(R.id.paneApps)
        paneSummary = findViewById(R.id.paneSummary)
        chipGroup = findViewById(R.id.chipGroup)
        rvFiles = findViewById(R.id.rvFiles)
        rvApps = findViewById(R.id.rvApps)
        tvAppSummary = findViewById(R.id.tvAppSummary)
        tvSummaryFull = findViewById(R.id.tvSummaryFull)
        btnRescan = findViewById(R.id.btnRescan)
        btnHome = findViewById(R.id.btnHome)
    }

    private fun showScreen(screen: Screen) {
        currentScreen = screen
        sectionStart.visibility = if (screen == Screen.START) View.VISIBLE else View.GONE
        sectionProgress.visibility = if (screen == Screen.PROGRESS) View.VISIBLE else View.GONE
        sectionResult.visibility = if (screen == Screen.RESULT) View.VISIBLE else View.GONE
    }

    private fun showTab(id: Int) {
        paneFiles.visibility = if (id == R.id.tabFiles) View.VISIBLE else View.GONE
        paneApps.visibility = if (id == R.id.tabApps) View.VISIBLE else View.GONE
        paneSummary.visibility = if (id == R.id.tabSummary) View.VISIBLE else View.GONE
    }

    // ---------- 시그니처 목록 ----------

    private fun loadSignature() {
        scope.launch {
            val loaded = withContext(Dispatchers.IO) { repository?.load() }
            sigSet = loaded?.set
            sigFromActive = loaded?.fromActive == true
            if (loaded == null) {
                tvSigStatus.text = "알려진 위협 목록을 불러오지 못했습니다."
            } else {
                updateSigTexts()
            }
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

    // ---------- 권한 ----------

    private fun hasStorageAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    private fun refreshStartScreen() {
        val ok = hasStorageAccess()
        permBox.visibility = if (ok) View.GONE else View.VISIBLE
        if (ok) {
            tvPermNote.text = getString(R.string.permission_ok)
        } else {
            tvPermNote.text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) getString(R.string.permission_note)
            else getString(R.string.permission_needed_generic)
            btnOpenSettings.text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) getString(R.string.permission_btn)
            else getString(R.string.permission_btn_generic)
        }
    }

    private fun openStorageSettings() {
        try {
            val i = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName"))
            } else {
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            }
            startActivity(i)
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            } catch (_: Exception) {
            }
        }
    }

    private fun onScanClicked() {
        if (!hasStorageAccess()) {
            refreshStartScreen()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                openStorageSettings()
            } else {
                legacyPermLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            return
        }
        startScan({ StorageSource(applicationContext) }, Limits())
    }

    private fun cancelScan() {
        activeCancel?.isCancelled = true
        btnCancel.isEnabled = false
        btnCancel.text = "중단하는 중…"
    }

    // ---------- 검사 ----------

    private fun startScan(sourceFactory: () -> com.brinworks.filecheck.engine.ScanSource, limits: Limits) {
        scanJob?.cancel()
        val cancel = AtomicCancellation()
        activeCancel = cancel
        lastProgressPost = 0L
        lastProgressPhase = ""
        aiStatusLine = ""
        showScreen(Screen.PROGRESS)
        tvProgressCounts.text = getString(R.string.progress_starting)
        tvProgressPath.text = ""
        tvProgressBytes.text = ""
        btnCancel.isEnabled = true
        btnCancel.text = getString(R.string.progress_cancel)
        val sigSnapshot = sigSet

        scanJob = scope.launch {
            val startedAt = System.currentTimeMillis()
            val report: ScanReport = try {
                withContext(Dispatchers.IO) {
                    ScanEngine.scan(sourceFactory(), limits, cancel, sigSnapshot, onProgress = { p -> postProgress(p) })
                }
            } catch (e: Exception) {
                ScanReport(
                    status = ScanStatus.FAILED,
                    coverage = com.brinworks.filecheck.engine.Coverage(0, 0, 0, 0, false),
                    files = emptyList(),
                    issues = listOf(Issue("ROOT_UNAVAILABLE", "검사를 실행하지 못했습니다.")),
                    startedAtMillis = startedAt,
                    finishedAtMillis = System.currentTimeMillis(),
                    rootLabels = emptyList(),
                    signatureVersion = sigSnapshot?.version,
                    signatureGeneratedAt = sigSnapshot?.generatedAt,
                    signatureCount = sigSnapshot?.count ?: 0,
                    skippedByReason = emptyMap(),
                    limits = limits
                )
            }

            if (!isActive()) return@launch

            withContext(Dispatchers.Main) {
                tvProgressCounts.text = "설치된 앱 정보를 확인하는 중입니다."
                tvProgressPath.text = ""
                tvProgressBytes.text = ""
            }
            val appReport = withContext(Dispatchers.IO) {
                val records = try {
                    AppInventory(applicationContext).collect()
                } catch (_: Exception) {
                    emptyList()
                }
                AppJudge.assess(records, System.currentTimeMillis())
            }

            if (!isActive()) return@launch

            // AI 추정(설정된 경우에만, 실패해도 계속)
            var finalReport = report
            var finalApp = appReport
            val ai = aiAdvisor
            if (ai != null && ai.isConfigured()) {
                withContext(Dispatchers.Main) {
                    tvProgressCounts.text = "AI 추정 판정을 확인하는 중입니다."
                    tvProgressPath.text = ""
                }
                val built = buildAiCandidates(report, appReport)
                val candidates = built.first
                val keyToRef = built.second
                if (candidates.isEmpty()) {
                    aiStatusLine = "AI 추정: 검토할 후보가 없습니다."
                } else {
                    val res = withContext(Dispatchers.IO) {
                        try {
                            ai.evaluate(candidates)
                        } catch (e: Exception) {
                            AiAdvisor.Result.Failed(e.message ?: "error")
                        }
                    }
                    when (res) {
                        is AiAdvisor.Result.Ok -> {
                            val refCaution = HashMap<String, String>()
                            for ((k, reason) in res.cautions) {
                                val ref = keyToRef[k] ?: continue
                                refCaution[ref] = reason
                            }
                            if (refCaution.isEmpty()) {
                                aiStatusLine = "AI 추정: 후보 ${candidates.size}건 중 주의 항목이 없습니다."
                            } else {
                                finalReport = report.copy(files = report.files.map { f ->
                                    val r = refCaution["file:" + f.rowId]
                                    if (r != null) f.copy(aiCaution = r) else f
                                })
                                finalApp = appReport.copy(findings = appReport.findings.map { a ->
                                    val r = refCaution["app:" + a.packageName]
                                    if (r != null) a.copy(aiCaution = r) else a
                                })
                                aiStatusLine = "AI 추정: 후보 ${candidates.size}건 중 주의 ${refCaution.size}건."
                            }
                        }

                        is AiAdvisor.Result.Failed -> {
                            aiStatusLine = "AI 추정: 호출하지 못해(${res.message}) 1·3단계 판정만 표시합니다."
                        }

                        AiAdvisor.Result.NotConfigured -> Unit
                    }
                }
            } else {
                aiStatusLine = "사용하지 않음. 설정에서 무료 API 키를 넣으면 메타데이터만으로 AI 추정이 켜집니다."
            }

            if (isFinishing || isDestroyed) return@launch
            activeCancel = null
            lastReport = finalReport
            lastAppReport = finalApp
            renderResult(finalReport, finalApp)
        }
    }

    private fun isActive(): Boolean = scanJob?.isActive ?: true

    private fun postProgress(p: ScanProgress) {
        val now = SystemClock.uptimeMillis()
        if (p.phase == lastProgressPhase && now - lastProgressPost < 100) return
        lastProgressPost = now
        lastProgressPhase = p.phase
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            tvProgressCounts.text = getString(
                R.string.progress_counts,
                formatCount(p.discovered), formatCount(p.checked), formatCount(p.skipped)
            )
            tvProgressPath.text = p.currentPath ?: ""
            tvProgressBytes.text = if (p.phase == "HASHING") "SHA-256 계산 중 · ${formatByteSize(p.currentBytes)}" else ""
        }
    }

    // ---------- 결과 화면 ----------

    private fun renderResult(report: ScanReport, appReport: AppReport) {
        val flaggedApps = appReport.findings.filter { it.flagged || it.aiCaution != null }
        val flaggedFiles = report.files.filter { it.signatureMatch || it.isApkUnsigned || it.aiCaution != null }
        val flaggedTotal = flaggedApps.size + flaggedFiles.size
        val aiCautionCount = appReport.findings.count { it.aiCaution != null } + report.files.count { it.aiCaution != null }
        val incomplete = report.status == ScanStatus.FAILED || report.status == ScanStatus.CANCELLED || report.status == ScanStatus.PARTIAL

        when {
            flaggedTotal > 0 -> {
                tvVerdict.text = getString(R.string.verdict_some, flaggedTotal)
                tvVerdictNote.text = buildString {
                    append(getString(if (incomplete) R.string.verdict_note_partial_some else R.string.verdict_note_some))
                    if (aiCautionCount > 0) append(" AI 추정 주의 ${aiCautionCount}건이 포함되어 있습니다.")
                }
            }

            incomplete -> {
                tvVerdict.text = getString(R.string.verdict_incomplete)
                tvVerdictNote.text = incompleteNote(report)
            }

            else -> {
                tvVerdict.text = getString(R.string.verdict_none)
                tvVerdictNote.text = getString(R.string.verdict_note_none)
            }
        }

        flaggedBox.removeAllViews()
        if (flaggedTotal > 0) {
            flaggedBox.visibility = View.VISIBLE
            var shown = 0
            for (a in flaggedApps) {
                if (shown >= 4) break
                flaggedBox.addView(flagLine(appFlagSummary(a)))
                shown++
            }
            for (f in flaggedFiles) {
                if (shown >= 6) break
                flaggedBox.addView(flagLine(fileFlagSummary(f)))
                shown++
            }
            val rest = flaggedTotal - shown
            if (rest > 0) flaggedBox.addView(flagLine("그 밖에 ${rest}개 항목이 있습니다. 탭에서 목록을 확인해 주세요."))
            flaggedBox.addView(flagLine("앱이 대신 삭제하거나 옮기지 않습니다. 궁금한 항목은 직접 확인해 보세요."))
        } else {
            flaggedBox.visibility = View.GONE
        }

        val mismatchCount = report.files.count { it.hasMismatch }
        val sigMatchCount = report.files.count { it.signatureMatch }
        tvSummaryNums.text = getString(
            R.string.summary_nums,
            formatCount(report.coverage.checked), mismatchCount, sigMatchCount, appReport.thirdPartyCount
        )
        tvPartialNote.visibility = if (!report.coverage.enumerationComplete) View.VISIBLE else View.GONE

        sortedFiles = report.files.sortedWith(
            compareBy<FileResult> { filePriority(it) }.thenBy { it.displayPath.lowercase() }
        )
        applyFileFilter()

        appAdapter.submit(appReport.findings)
        tvAppSummary.text = getString(
            R.string.apps_summary,
            appReport.thirdPartyCount, appReport.flaggedCount, appReport.systemSkippedCount
        ) + "\n" + getString(
            R.string.apps_vp_summary,
            appReport.vp.accessibilityEnabled, appReport.vp.screenCapture,
            appReport.vp.recentSideload, appReport.vp.sensitiveCombo
        )

        tvSummaryFull.text = buildSummaryText(report, appReport)

        tabGroup.check(R.id.tabFiles)
        showTab(R.id.tabFiles)
        showScreen(Screen.RESULT)
    }

    private fun filePriority(f: FileResult): Int = when {
        f.signatureMatch -> 0
        f.isApkUnsigned -> 1
        f.hasMismatch -> 2
        f.aiCaution != null -> 3
        f.state != FileState.CHECKED -> 4
        else -> 5
    }

    private fun applyFileFilter() {
        val list = when (fileFilter) {
            FileFilter.ALL -> sortedFiles
            FileFilter.MISMATCH -> sortedFiles.filter { it.hasMismatch }
            FileFilter.SIG -> sortedFiles.filter { it.signatureMatch }
            FileFilter.NOT_CHECKED -> sortedFiles.filter { it.state != FileState.CHECKED }
        }
        fileAdapter.submit(list)
    }

    private fun appFlagSummary(a: AppFinding): String {
        val parts = ArrayList<String>()
        a.aiCaution?.let { parts.add("AI 추정: $it") }
        a.evidence.forEach { parts.add(it.text) }
        return a.label + " — " + parts.joinToString(" · ")
    }

    private fun fileFlagSummary(f: FileResult): String {
        val parts = ArrayList<String>()
        if (f.signatureMatch) parts.add("알려진 위협 목록과 일치")
        if (f.isApkUnsigned) parts.add("APK 서명 정보 없음")
        f.aiCaution?.let { parts.add("AI 추정: $it") }
        return f.fileName + " — " + parts.joinToString(" · ")
    }

    private fun incompleteNote(report: ScanReport): String = when (report.status) {
        ScanStatus.FAILED -> "저장소를 열지 못해 검사를 시작하지 못했습니다. 권한을 확인한 뒤 다시 시도해 주세요."
        ScanStatus.CANCELLED -> "검사가 중단되어 남은 범위를 확인하지 못했습니다. 다시 검사해 주세요."
        ScanStatus.PARTIAL -> "일부 폴더·파일을 확인하지 못했습니다. 요약 탭의 ‘확인하지 못한 항목’을 참고해 주세요."
        else -> "검사가 끝까지 이어지지 않았습니다."
    }

    private fun buildSummaryText(report: ScanReport, appReport: AppReport): String {
        val sb = StringBuilder()
        val cov = report.coverage
        sb.append("■ 검사 요약\n\n")
        sb.append("판정: ").append(tvVerdict.text).append("\n")
        sb.append("검사 시작: ").append(formatDateTime(report.startedAtMillis)).append("\n")
        sb.append("검사 종료: ").append(formatDateTime(report.finishedAtMillis)).append("\n")
        sb.append("소요: ").append(formatDuration(report.finishedAtMillis - report.startedAtMillis)).append("\n")
        sb.append("검사 범위: ").append(report.rootLabels.joinToString(", ").ifBlank { "없음" }).append("\n\n")

        sb.append("■ 파일\n")
        sb.append("훑은 파일: ${formatCount(cov.discovered)}개 (확인 ${formatCount(cov.checked)} · 확인 못함 ${formatCount(cov.notChecked)} · 미처리 ${formatCount(cov.pending)})\n")
        if (report.status == ScanStatus.EMPTY) {
            sb.append("검사한 파일이 없습니다(읽을 수 있는 파일이 없는 상태입니다).\n")
        } else if (cov.checked == 0) {
            sb.append("확인한 파일이 없습니다.\n")
        } else {
            val mismatch = report.files.count { it.hasMismatch }
            val sigMatch = report.files.count { it.signatureMatch }
            sb.append("확인한 파일 ${formatCount(cov.checked)}개 중 형식 불일치 ${mismatch}건 · 목록 일치 ${sigMatch}건.\n")
        }
        sb.append(
            "형식 일치 ${report.files.count { it.evidence.any { e -> e.code == Ev.FORMAT_MATCH } }}건 · " +
                "형식 불일치 ${report.files.count { it.hasMismatch }}건 · " +
                "형식 식별 안 됨 ${report.files.count { it.hasUnknownFormat }}건 · " +
                "빈 파일 ${report.files.count { it.isEmptyFile }}건\n"
        )
        sb.append("알려진 위협 목록 일치: ${report.files.count { it.signatureMatch }}건\n")
        sb.append("상태: ${statusLabel(report.status)}\n")
        val skipTotal = report.skippedByReason.values.sum()
        sb.append("건너뜀: ${formatCount(skipTotal)}건")
        if (skipTotal > 0) {
            sb.append(" — ").append(
                report.skippedByReason.entries.joinToString(", ") { "${Labels.skipReasonLabel(it.key)} ${it.value}" }
            )
        }
        sb.append("\n\n")

        sb.append("■ 시그니처 목록\n")
        sb.append("버전: ${report.signatureVersion ?: "없음"} · 생성: ${prettyIso(report.signatureGeneratedAt)} · ${formatCount(report.signatureCount)}건\n")
        sigSet?.sources?.forEach { s -> sb.append("· ${s.name} (${s.license}) ${s.url}\n") }
        sb.append("알려진 위협 ${formatCount(report.signatureCount)}건 대조 · 미탐 가능 있음\n\n")

        sb.append("■ 설치 앱\n")
        sb.append("설치 앱(서드파티): ${appReport.thirdPartyCount}개 · 점검 근거 있는 앱: ${appReport.flaggedCount}개 · 시스템 앱 ${appReport.systemSkippedCount}개 제외\n")
        sb.append("보이스피싱 관련 점검: 접근성 사용 중 ${appReport.vp.accessibilityEnabled} · 화면 캡처 단서 ${appReport.vp.screenCapture} · 최근 출처 불명 설치 ${appReport.vp.recentSideload} · 민감 권한 조합 ${appReport.vp.sensitiveCombo}\n")
        sb.append("근거는 PackageManager 정보(패키지명·서명 유무·요청 권한·설치 출처·최초 설치 시각·접근성 서비스 목록)만 사용했습니다. 앱 내부 파일이나 APK 내용은 읽지 않았습니다.\n\n")

        if (report.issues.isNotEmpty()) {
            sb.append("■ 확인하지 못한 항목·생략\n")
            report.issues.forEach { sb.append("· ${it.message} — ${it.count}건\n") }
            sb.append("\n")
        }

        sb.append("■ AI 추정\n")
        sb.append(aiStatusLine.ifBlank { "사용하지 않음. 설정에서 무료 API 키를 넣으면 켜집니다." }).append("\n")
        sb.append("AI는 해시로 결론이 난 항목을 제외한 메타데이터(경로 제외)만 보고 ‘주의’ 여부를 추정합니다. AI 판단은 추정이며 단정이 아닙니다.\n\n")

        sb.append("■ 한계\n")
        sb.append("파일 앞 4 KiB의 형식 서명과 파일 전체 SHA-256(${formatByteSize(report.limits.maxHashBytes)} 이하)을 목록과 대조했습니다. 파일 내용과 해시는 외부로 보내지 않습니다.\n")
        sb.append("APK 서명은 서명 정보의 존재만 확인하며 유효성 검증은 하지 않습니다.\n")
        sb.append("알려진 위협 ${formatCount(report.signatureCount)}건 대조 · 미탐 가능 있음. 이 보고서는 읽기 전용이며 파일을 삭제·이동하지 않습니다.\n")
        return sb.toString()
    }

    private fun statusLabel(status: ScanStatus): String = when (status) {
        ScanStatus.COMPLETED -> "전체 범위 확인"
        ScanStatus.PARTIAL -> "일부 범위 확인(누락·한도 있음)"
        ScanStatus.EMPTY -> "파일 없음"
        ScanStatus.CANCELLED -> "사용자 중단"
        ScanStatus.FAILED -> "시작 불가"
    }

    // ---------- 상세 보기 ----------

    private fun showFileDetail(f: FileResult) {
        val sb = StringBuilder()
        sb.append("경로: ").append(f.displayPath).append("\n")
        sb.append("크기: ").append(f.sizeBytes?.let { formatByteSize(it) } ?: "알 수 없음").append("\n")
        sb.append("상태: ").append(Labels.stateLabel(f.state)).append("\n")
        if (f.state == FileState.CHECKED) {
            sb.append("앞부분 확인: ${f.bytesExamined}바이트\n")
        }
        if (f.state == FileState.NOT_CHECKED) {
            sb.append("사유: ").append(Labels.reasonLabel(f.reasonCode)).append("\n")
        }
        sb.append("\n근거:\n")
        if (f.evidence.isEmpty()) sb.append("· 없음\n")
        f.evidence.forEach { e -> sb.append("· ").append(e.detail ?: Labels.evidenceLabel(e.code)).append("\n") }
        if (f.aiCaution != null) sb.append("· AI 추정 주의: ").append(f.aiCaution).append("\n")

        sb.append("\n해시 대조: ")
        sb.append(
            when {
                f.isEmptyFile -> "빈 파일이라 하지 않았습니다."
                f.evidence.any { it.code == Ev.SIGNATURE_SKIPPED_SIZE } -> "건너뜀(큰 파일)"
                f.signatureMatch -> "SHA-256 ${f.matchedHashPrefix}… 목록(${sigSet?.version ?: "-"})과 일치"
                f.hashChecked -> "SHA-256 계산함 · 목록 ${formatCount(sigSet?.count ?: 0)}건 중 일치 없음"
                else -> "하지 않음"
            }
        ).append("\n")
        sb.append("APK 서명: ").append(
            when (f.apkSigned) {
                true -> "서명 정보 있음(유효성 검증은 하지 않음)"
                false -> "서명 정보 없음"
                null -> "해당 없음"
            }
        )
        AlertDialog.Builder(this).setTitle(f.fileName).setMessage(sb.toString())
            .setPositiveButton(R.string.dialog_close, null).show()
    }

    private fun showAppDetail(a: AppFinding) {
        val sb = StringBuilder()
        sb.append("패키지: ").append(a.packageName).append("\n")
        sb.append("출처: ").append(a.installerLabel).append("\n")
        sb.append("최초 설치: ").append(if (a.firstInstallTime > 0) formatDateTime(a.firstInstallTime) else "알 수 없음").append("\n")
        sb.append("서명 정보: ").append(if (a.hasSignature) "있음" else "없음").append("\n")
        sb.append("\n판정 근거:\n")
        if (a.evidence.isEmpty()) sb.append("· 없음\n")
        a.evidence.forEach { e -> sb.append("· ").append(e.text).append("\n") }
        if (a.aiCaution != null) sb.append("· AI 추정 주의: ").append(a.aiCaution).append("\n")
        if (a.requestedPermissions.isNotEmpty()) {
            sb.append("\n요청 권한(").append(a.requestedPermissions.size).append("개):\n")
            a.requestedPermissions.forEach { p -> sb.append("· ").append(p.removePrefix("android.permission.")).append("\n") }
        }
        AlertDialog.Builder(this).setTitle(a.label).setMessage(sb.toString())
            .setPositiveButton(R.string.dialog_close, null).show()
    }

    // ---------- 설정 ----------

    private fun showSettingsDialog() {
        val s = sigSet
        val sb = StringBuilder()
        sb.append("앱: ${getString(R.string.app_name)} (${getString(R.string.app_name_en)}) · ${getString(R.string.app_subtitle)} (v${getString(R.string.app_version)})\n")
        if (s != null) {
            sb.append("알려진 위협 목록: ${formatCount(s.count)}건 · 버전 ${s.version} · 생성 ${prettyIso(s.generatedAt)}\n")
            sb.append("목록 주소: ${repository?.remoteUrl}\n")
            sb.append("알려진 위협 ${formatCount(s.count)}건 대조 · 미탐 가능 있음\n")
        } else {
            sb.append("알려진 위협 목록을 불러오지 못했습니다.\n")
        }
        val ai = aiAdvisor
        sb.append("AI 추정: ${if (ai?.isConfigured() == true) ai.providerLabel(ai.provider) + " · 모델 " + ai.model else "사용 안 함"}\n")
        sb.append("목록만 받아오며 파일 내용·해시·경로는 외부로 보내지 않습니다.")

        val ll = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
        }
        val msg = TextView(this).apply {
            text = sb.toString()
            textSize = 13f
            setLineSpacing(0f, 1.25f)
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_primary))
        }
        ll.addView(msg)
        ll.addView(settingsButton("AI 판정 설정 (무료 API 키)") { showAiSettingsDialog() })
        ll.addView(settingsButton("목록 지금 갱신") { refreshSignature(auto = false) })
        ll.addView(settingsButton("특정 폴더만 검사") { confirmFolderScan() })

        AlertDialog.Builder(this)
            .setTitle(R.string.settings_title)
            .setView(ll)
            .setPositiveButton(R.string.settings_btn_close, null)
            .show()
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

    private fun confirmFolderScan() {
        AlertDialog.Builder(this)
            .setMessage(R.string.saf_note_11)
            .setPositiveButton("폴더 선택") { _, _ ->
                try {
                    folderLauncher.launch(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE))
                } catch (_: Exception) {
                    toast("폴더 선택기를 열 수 없습니다.")
                }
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
            text = "해시로 결론이 나지 않은 항목만 AI에 보내 ‘주의(추정)’와 한 줄 이유를 받습니다. 보내는 값은 파일 이름(경로 제외)·확장자·크기·앞 4 KiB 서명 종류, 앱은 패키지명·요청 권한·설치 출처·서명 유무·최초 설치 시각뿐입니다. 파일 내용은 보내지 않습니다.\n\n무료 한도가 있는 API 키를 직접 발급받아 넣어 주세요. 유료 가입은 하지 마세요. 키는 이 기기에만 저장되며 GitHub나 브린웍스로 보내지 않습니다. 비워 두면 AI 추정 없이 검사합니다."
            textSize = 12f
            setLineSpacing(0f, 1.2f)
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.muted))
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

    // ---------- AI 후보 ----------

    private fun buildAiCandidates(report: ScanReport, appReport: AppReport): Pair<List<AiCandidate>, Map<String, String>> {
        val candidates = ArrayList<AiCandidate>()
        val keyToRef = HashMap<String, String>()

        val files = report.files
            .filter { it.state == FileState.CHECKED && !it.signatureMatch && (it.hasMismatch || it.isApkUnsigned) }
            .sortedWith(compareBy<FileResult> { if (it.hasMismatch) 0 else 1 }.thenBy { it.displayPath })
        for (f in files) {
            if (candidates.size >= 25) break
            val clue = fileAiClue(f)
            val payload = JSONObject()
                .put("type", "file")
                .put("name", f.fileName) // 경로 성분 없이 파일 이름만
                .put("extension", FormatDetector.extensionOf(f.fileName) ?: "")
                .put("size_bytes", f.sizeBytes ?: JSONObject.NULL)
                .put("magic_kind", f.detectedLabel ?: "식별 안 됨")
                .put("extension_kind", f.expectedLabel ?: "미지원")
                .put("clue", clue)
            val key = sha256HexText(fileAiCanonical(f))
            candidates.add(AiCandidate(key, "file", f.fileName, payload))
            keyToRef[key] = "file:" + f.rowId
        }

        val apps = appReport.findings.filter { it.flagged }
        for (a in apps) {
            if (candidates.size >= 40) break
            val payload = JSONObject()
                .put("type", "app")
                .put("package", a.packageName)
                .put("installer", a.installerLabel)
                .put("has_signature", a.hasSignature)
                .put("first_install", if (a.firstInstallTime > 0) formatDate(a.firstInstallTime) else "unknown")
                .put("requested_permissions", org.json.JSONArray(a.requestedPermissions))
                .put("clue", appAiClue(a))
            val key = sha256HexText(appAiCanonical(a))
            candidates.add(AiCandidate(key, "app", a.label, payload))
            keyToRef[key] = "app:" + a.packageName
        }
        return Pair(candidates, keyToRef)
    }

    private fun fileAiClue(f: FileResult): String =
        f.evidence.filter { it.code == Ev.FORMAT_MISMATCH || it.code == Ev.APK_UNSIGNED }
            .joinToString("; ") { it.detail ?: it.code }

    private fun fileAiCanonical(f: FileResult): String =
        "file|${f.fileName}|${FormatDetector.extensionOf(f.fileName) ?: ""}|${f.sizeBytes ?: -1L}|${f.detectedLabel ?: ""}|${f.expectedLabel ?: ""}|${fileAiClue(f)}"

    private fun appAiClue(a: AppFinding): String = a.evidence.joinToString("; ") { it.text }

    private fun appAiCanonical(a: AppFinding): String =
        "app|${a.packageName}|${a.installerLabel}|${a.firstInstallTime}|${a.hasSignature}|${a.requestedPermissions.joinToString(",")}|${a.evidence.joinToString(";") { it.code }}"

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

    // ---------- 도우미 ----------

    private fun prettyIso(iso: String?): String {
        if (iso.isNullOrBlank()) return "-"
        val t = iso.replace('T', ' ').substringBefore('Z').substringBefore('.')
        return if (t.length >= 16) t.substring(0, 16) + " UTC" else t
    }

    private fun flagLine(text: String): TextView {
        val tv = TextView(this)
        tv.text = "· $text"
        tv.textSize = 13f
        tv.setTextColor(ContextCompat.getColor(this, R.color.text_primary))
        tv.setLineSpacing(0f, 1.2f)
        val lp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.bottomMargin = dp(4)
        tv.layoutParams = lp
        return tv
    }


    private fun dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
