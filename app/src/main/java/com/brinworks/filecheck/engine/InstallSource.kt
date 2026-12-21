package com.brinworks.filecheck.engine

/**
 * PackageManager.getInstallSourceInfo에서 읽은 설치 출처(패키지명 3종).
 * readable=false는 권한 부족 등으로 읽지 못한 경우다.
 */
data class InstallSourceInfo(
    val initiatingPackageName: String? = null,
    val installingPackageName: String? = null,
    val originatingPackageName: String? = null,
    val readable: Boolean = true
)

data class InstallPath(
    /** 목록·상세에 짧게 보여 줄 이름. 예: "Google Play 스토어", "Chrome 브라우저", "출처 확인 불가" */
    val label: String,
    /** STORE / BROWSER / FILE_MANAGER / PACKAGE_INSTALLER / DEVELOPER / OTHER_APP / UNKNOWN / UNAVAILABLE */
    val kind: String,
    /** 사람이 읽는 한 문장. */
    val sentence: String,
    /** 원본 패키지명(있을 때). */
    val sourcePackage: String? = null
)

/**
 * 설치 경로(출처) 패키지명을 사람이 읽을 수 있는 말로 바꾼다.
 * 순수 Kotlin이라 JVM 단위 테스트로 검증한다.
 */
object InstallSourceResolver {
    const val KIND_STORE = "STORE"
    const val KIND_BROWSER = "BROWSER"
    const val KIND_FILE_MANAGER = "FILE_MANAGER"
    const val KIND_PACKAGE_INSTALLER = "PACKAGE_INSTALLER"
    const val KIND_DEVELOPER = "DEVELOPER"
    const val KIND_OTHER_APP = "OTHER_APP"
    const val KIND_UNKNOWN = "UNKNOWN"
    const val KIND_UNAVAILABLE = "UNAVAILABLE"

    private val STORES = mapOf(
        "com.android.vending" to "Google Play 스토어",
        "com.sec.android.app.samsungapps" to "Galaxy Store",
        "com.amazon.venezia" to "Amazon Appstore",
        "com.huawei.appmarket" to "HUAWEI AppGallery",
        "com.xiaomi.market" to "Xiaomi GetApps",
        "com.oneplus.appstore" to "OnePlus Store",
        "com.oppo.market" to "OPPO 소프트웨어 스토어",
        "com.heytap.market" to "OPPO 소프트웨어 스토어",
        "com.vivo.appstore" to "vivo 앱 스토어",
        "com.tencent.android.qqdownloader" to "Tencent MyApp",
        "com.aurora.store" to "Aurora Store",
        "org.fdroid.fdroid" to "F-Droid"
    )

    private val BROWSERS = mapOf(
        "com.android.chrome" to "Chrome 브라우저",
        "com.chrome.beta" to "Chrome 베타",
        "com.chrome.dev" to "Chrome 개발자 버전",
        "com.sec.android.app.sbrowser" to "Samsung Internet",
        "com.sec.android.app.sbrowser.beta" to "Samsung Internet 베타",
        "org.mozilla.firefox" to "Firefox 브라우저",
        "org.mozilla.firefox_beta" to "Firefox 베타",
        "com.microsoft.emmx" to "Edge 브라우저",
        "com.brave.browser" to "Brave 브라우저",
        "com.opera.browser" to "Opera 브라우저",
        "com.opera.mini.native" to "Opera Mini",
        "com.kiwi.browser" to "Kiwi 브라우저",
        "com.ecosia.android" to "Ecosia 브라우저",
        "com.duckduckgo.mobile.android" to "DuckDuckGo 브라우저"
    )

    private val FILE_MANAGERS = mapOf(
        "com.google.android.documentsui" to "기기의 파일 관리자",
        "com.android.documentsui" to "기기의 파일 관리자",
        "com.sec.android.app.myfiles" to "내 파일(파일 관리자)",
        "com.mi.android.globalFileexplorer" to "파일 관리자",
        "com.miui.fileexplorer" to "파일 관리자",
        "com.coloros.filemanager" to "파일 관리자",
        "com.oplus.filemanager" to "파일 관리자",
        "com.oneplus.filemanager" to "파일 관리자",
        "com.huawei.filemanager" to "파일 관리자"
    )

    private val PACKAGE_INSTALLERS = setOf(
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller.v2",
        "com.sec.android.app.packageinstaller",
        "com.samsung.android.packageinstaller"
    )

    private val KNOWN_APPS = mapOf(
        "com.kakao.talk" to "카카오톡",
        "com.whatsapp" to "WhatsApp",
        "org.telegram.messenger" to "Telegram",
        "com.discord" to "Discord",
        "com.Slack" to "Slack",
        "com.slack" to "Slack",
        "com.dropbox.android" to "Dropbox",
        "com.google.android.apps.docs" to "Google Drive",
        "com.naver.nid" to "네이버",
        "com.nhn.android.search" to "네이버",
        "com.instagram.android" to "Instagram",
        "com.facebook.katana" to "Facebook",
        "com.google.android.gm" to "Gmail",
        "com.microsoft.office.outlook" to "Outlook",
        "com.android.shell" to "개발 도구(ADB)",
        "com.android.vending" to "Google Play 스토어",
        "com.sec.android.app.samsungapps" to "Galaxy Store",
        "com.google.android.apps.photos" to "Google 포토",
        "com.google.android.youtube" to "YouTube",
        "com.zhiliaoapp.musically" to "TikTok",
        "com.ss.android.ugc.trill" to "TikTok"
    )

    /** 출처를 사람이 읽는 말로 바꾼다. 알 수 없으면 정직하게 "출처 확인 불가". */
    fun resolve(source: InstallSourceInfo?): InstallPath {
        if (source == null) return unknown("출처 확인 불가", "출처를 확인할 수 없습니다.", null)
        if (!source.readable) {
            return InstallPath(
                label = "확인 불가",
                kind = KIND_UNAVAILABLE,
                sentence = "권한이 부족해 설치 출처를 확인할 수 없습니다.",
                sourcePackage = null
            )
        }
        val init = source.initiatingPackageName?.trim()?.takeIf { it.isNotEmpty() }
        val inst = source.installingPackageName?.trim()?.takeIf { it.isNotEmpty() }
        val orig = source.originatingPackageName?.trim()?.takeIf { it.isNotEmpty() }

        // 스토어가 하나라도 보이면 스토어로 본다.
        for (p in listOf(init, inst, orig)) {
            if (p != null && STORES.containsKey(p)) return store(p)
        }
        // 브라우저를 통해 받은 경우.
        for (p in listOf(init, orig, inst)) {
            if (p != null && BROWSERS.containsKey(p)) return browser(p)
        }
        // 파일 관리자에서 고른 경우.
        for (p in listOf(init, orig)) {
            if (p != null && FILE_MANAGERS.containsKey(p)) return fileManager(p)
        }
        // 개발 도구(ADB).
        for (p in listOf(init, inst, orig)) {
            if (p == "com.android.shell") {
                return InstallPath("개발 도구(ADB)", KIND_DEVELOPER, "개발 도구(ADB)로 설치되었습니다.", p)
            }
        }
        // 일반 앱(카카오톡·메신저 등)에서 받은 경우.
        for (p in listOf(init, orig)) {
            if (p != null && !PACKAGE_INSTALLERS.contains(p)) return otherApp(p)
        }
        // 패키지 설치 관리자만 남은 경우: 어느 앱에서 왔는지는 알 수 없다.
        val installer = listOf(init, inst, orig).firstOrNull { it != null && PACKAGE_INSTALLERS.contains(it) }
        if (installer != null) {
            return InstallPath(
                label = "출처 확인 불가",
                kind = KIND_UNKNOWN,
                sentence = "출처를 확인할 수 없습니다. 기기의 설치 관리자를 통해 설치되었습니다.",
                sourcePackage = installer
            )
        }
        if (inst != null) return otherApp(inst)
        return unknown("출처 확인 불가", "출처를 확인할 수 없습니다.", null)
    }

    /** 기존(legacy) installerPackageName만 있을 때의 변환. */
    fun resolveLegacy(installer: String?): InstallPath {
        val p = installer?.trim()?.takeIf { it.isNotEmpty() } ?: return unknown("출처 확인 불가", "출처를 확인할 수 없습니다.", null)
        return when {
            STORES.containsKey(p) -> store(p)
            BROWSERS.containsKey(p) -> browser(p)
            FILE_MANAGERS.containsKey(p) -> fileManager(p)
            p == "com.android.shell" -> InstallPath("개발 도구(ADB)", KIND_DEVELOPER, "개발 도구(ADB)로 설치되었습니다.", p)
            PACKAGE_INSTALLERS.contains(p) -> InstallPath(
                "출처 확인 불가", KIND_UNKNOWN,
                "출처를 확인할 수 없습니다. 기기의 설치 관리자를 통해 설치되었습니다.", p
            )
            else -> otherApp(p)
        }
    }

    private fun store(p: String): InstallPath {
        val name = STORES.getValue(p)
        return InstallPath(name, KIND_STORE, "${name}에서 설치되었습니다.", p)
    }

    private fun browser(p: String): InstallPath {
        val name = BROWSERS.getValue(p)
        return InstallPath(name, KIND_BROWSER, "${name}를 통해 설치되었습니다.", p)
    }

    private fun fileManager(p: String): InstallPath {
        val name = FILE_MANAGERS.getValue(p)
        return InstallPath(name, KIND_FILE_MANAGER, "${name}에서 설치되었습니다.", p)
    }

    private fun otherApp(p: String): InstallPath {
        val known = KNOWN_APPS[p]
        return if (known != null) {
            InstallPath(known, KIND_OTHER_APP, "${known}에서 설치되었습니다.", p)
        } else {
            InstallPath("알 수 없는 앱($p)", KIND_OTHER_APP, "알 수 없는 앱($p)에서 설치되었습니다.", p)
        }
    }

    private fun unknown(label: String, sentence: String, pkg: String?): InstallPath =
        InstallPath(label, KIND_UNKNOWN, sentence, pkg)
}
