package com.brinworks.filecheck.platform

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * V6.6 클리너 '전체 폴더 정리 후보 찾기'의 모든 파일 액세스(MANAGE_EXTERNAL_STORAGE) 도우미입니다.
 *
 * - Android 11+(API 30+): Environment.isExternalStorageManager()로 허용 여부를 확인하고,
 *   Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION(package:<패키지명>)으로 설정 화면을 엽니다.
 *   이 화면이 없는 기기에서는 ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION(전체 목록)으로 폴백합니다.
 * - Android 10 이하(API 29 이하): 모든 파일 액세스가 없으므로 READ_EXTERNAL_STORAGE 런타임 권한을 폴백으로 씁니다.
 *
 * 이 권한은 읽기 전용 검사에만 쓰며, 삭제는 사용자가 고른 항목만 확인 후 진행합니다.
 */
object AllFilesAccess {

    /** 모든 파일 액세스(또는 API 29 이하 저장소 읽기)가 허용되었는지 확인합니다. */
    fun isGranted(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    /**
     * Android 11+ 모든 파일 액세스 설정 화면을 엽니다.
     * ① 앱 전용 화면(ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION · package:<packageName>)
     * ② 실패하면 전체 목록(ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)으로 폴백
     * 둘 다 열지 못하면 false를 돌려줍니다(호출 쪽에서 앱 정보 화면으로 폴백).
     */
    fun openSettings(activity: Activity): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val appUri = Uri.parse("package:${activity.packageName}")
        val candidates = listOf(
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, appUri),
            Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
        )
        for (intent in candidates) {
            try {
                activity.startActivity(intent)
                return true
            } catch (_: Exception) {
                // 이 기기에 해당 화면이 없으면 다음 후보로 넘어갑니다.
            }
        }
        return false
    }
}
