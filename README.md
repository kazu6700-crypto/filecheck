# 브린가드 (BRINGUARD) — 모바일 시큐리티

브린웍스(BRINWORKS) 안드로이드 앱. 패키지명 `com.brinworks.filecheck` · **V4 (versionCode 5, versionName 4.0.0)**. 옛 이름 `백신온 (VACCINE ON)`.

- 설치 페이지: https://kazu6700-crypto.github.io/filecheck/
- APK: https://kazu6700-crypto.github.io/filecheck/filecheck.apk
- 악성코드 해시 목록: https://kazu6700-crypto.github.io/filecheck/signatures.json
- 피싱 도메인 목록: https://kazu6700-crypto.github.io/filecheck/phishing.json

폰의 어플·APK 파일·문자 속 링크를 **읽기 전용**으로 확인해 3단 판정으로 담백하게 보여 준다.
백신 검사는 무엇도 삭제·격리·이동·치료·차단하지 않으며, 링크를 자동으로 열거나 문자에 답장하지 않는다.
V4의 클리너·파일 탭은 사용자가 고른 항목·파일만 확인 대화상자를 거쳐 지운다.

- 앱 이름/부제는 `app/src/main/res/values/strings.xml`의 `app_name` / `app_name_en` / `app_subtitle`에서만 바꾼다.
- 표시 이름은 `브린가드`, 부제는 `모바일 시큐리티`, 영문 표기는 `BRINGUARD`.
- 이 앱은 일반 백신 제품이 아니다. "안전", "감염", "치료" 같은 보장성·공포성 문구를 쓰지 않는다. "알려진 악성코드 해시 N건 대조 · 미탐 가능 있음"을 함께 표시한다.
- 모든 문구는 `~입니다 / ~습니다` 체.
- VPN은 넣지 않는다(서버 비용 0원 원칙).

## V4에서 바뀐 점

0. **하단 탭 4개(홈 · 클리너 · 백신 · 파일)** — 첫 화면을 홈 대시보드로 바꿨다.
   - **홈 대시보드**: 보호 상태(아직 검사하지 않음 / 확인된 위협 없음 + 마지막 검사 시각 / 확인된 위협 N개 / 주의 N개), 저장공간 게이지(StatFs), `지금 검사` 원터치 전체 검사, 기능 카드 3장(클리너·백신·파일). 마지막 검사 결과는 기기 내부 SharedPreferences에 저장해 앱을 다시 열어도 유지한다.
   - **클리너**: `폴더 골라 정리 후보 찾기` → SAF로 고른 폴더 안을 재귀 탐색해 `JunkScanner`(임시 · 오래된 다운로드 · 대용량 · 오래된 파일 · 빈 파일 · 설치 파일)와 `DuplicateFinder`(크기 + SHA-256 해시, 가장 먼저 만든 파일을 남기는 권장안) 후보를 보여 준다. 항목별 체크 · `전체 선택/해제` → `고른 항목 삭제`는 `FileManagerBackend.planDelete`(시스템 경로 · 고른 폴더 밖 차단) → `executeDeletePlan`(사용자 확인 필수) → `SafFileOps.delete` 순으로만 실행한다.
   - **미사용 앱**: `미사용 앱 찾기` → `사용 정보 접근`(PACKAGE_USAGE_STATS, 사용자가 설정에서 직접 허용)이 있으면 `UsageStatsSource`가 앱별 마지막 사용 시각을 모아 `UnusedAppHelper.findUnused`(90일 이상 미사용 · 설치 14일 미만 · 시스템 앱 제외)로 목록을 만들고, 항목마다 `앱 정보`(APPLICATION_DETAILS_SETTINGS) · `제거`(ACTION_DELETE `package:`) 인텐트를 실제로 연다. 시스템 확인 화면에서 사용자가 직접 결정한다. 권한이 없으면 설명 대화상자에서 설정 화면으로 보낸다.
   - **파일**: `폴더 열어 파일 보기` → SAF 폴더 선택 → 현재 폴더의 폴더/파일 목록, 빨간 경로 표시, `↑ 위 폴더`, 정렬 6단계 순환(`이름 ↑↓ · 크기 ↓↑ · 수정 최신/오래됨`), 이 폴더 아래 파일 이름 검색, `전체 선택/해제`, `고른 파일 삭제`(확인 대화상자 → `planDelete` → `executeDeletePlan` → SAF 삭제). 기존 `폴더 검사`(폴더 악성코드 해시 검사)와 `APK 검사`도 그대로 남았다.
   - **백신**: V3.1의 전체/어플/APK/문자 검사 · 실시간 감시 · 문자 링크 감시 · AI 추정을 그대로 옮겼다. 뮤린의 최신 `LinkSanitizer`(22 테스트) 포함.
1. **문구 톤 점검** — `~해 주세요 / ~하지 마세요`를 `~하시면 됩니다` 꼴로 통일하고, `Tone.kt`의 안심 단정 문구와 문자 링크 경고의 공포 표현을 사실 서술로 바꿨다.
2. **뒤로가기** — 클리너 · 파일 · 백신 · 결과 화면에서 뒤로가기 → 홈 대시보드, 검사 진행 중 뒤로가기 → 중단.
3. **버전** — `versionCode 5` / `versionName 4.0.0`. 패키지명(`com.brinworks.filecheck`) · 앱 이름(`브린가드`) · V3.1 초록 방패 로고 · 서명 키(debug.keystore, SHA-256 `d9eb63cd…2466`)는 그대로라 V3.1 위에 덮어 설치된다.
4. **테스트** — JVM 단위 테스트 129개(뮤린 엔진 `CleanerBackendTest` 13개 포함). 실기기 SAF 선택 · 삭제 · 사용 정보 접근 화면은 아직 현장 확인 전이다.

## V3.1에서 바뀐 점

0. **새 로고 적용** — 승인된 초록 리본 방패+B, 아래 ‘ANTI VIRUS’ 문구 로고(`docs/logo.png`, 원본 `bringuard_logo_big_text.png`)를 앱 런처 아이콘과 설치 페이지에 반영했다.
   - 어댑티브 아이콘: 흰 배경(`#FFFFFF`) + `mipmap-*dpi/ic_launcher_foreground.png`(108dp 캔버스). 로고 내용 높이 52dp(48.1%)로 배치해 66dp 안전원·72dp 원형/스쿼클/라운드 사각 마스크에서 방패 꼭대기와 ‘ANTI VIRUS’ 글자가 잘리지 않는다.
   - 레거시 아이콘: `ic_launcher.png`(흰 사각) · `ic_launcher_round.png`(흰 원, 원 밖 투명), 내용 68%.
   - 패키지명·앱 이름(`브린가드`)·서명 키(`debug.keystore`, SHA-256 `d9eb63cd…2466`)는 V3와 같은 그대로라 V3 위에 덮어 설치된다.

## V3에서 바뀐 점

0. **이름을 브린가드(BRINGUARD)로 바꿨다** — 백신온(VACCINE ON) V2에서 이어서 개발한다. 패키지명 `com.brinworks.filecheck`는 그대로다.
1. **보조 근거 모듈 두 가지 연결 (뮤린 제출분)** — 새 모듈은 판정의 주인이 아니라 참고 근거로만 붙는다.
   - **TrustGuard(`engine/TrustGuard.kt` + `engine/TrustGuardBridge.kt`)** — `TrustedSigners`에 이미 있는 브린웍스 자사 서명 두 개(출근온 `eee6d0fe…9d82` / 브린가드 `d9eb63cd…2466`)만 기준으로 게시자·패키지·서명 해시를 함께 대조한다. 결과는 `AppEvidence`(`TRUST_GUARD`)의 `(참고)` 한 줄로만 붙는다. 신뢰 목록에 없는 외부 서명 앱은 아무 근거도 붙이지 않고, `flagged`·`confirmedThreat`·`category`는 V2 규칙 그대로다. 자사 패키지 이름을 쓰는 다른 서명의 앱은 “서명이 신뢰 목록과 다릅니다(참고)”로 보여 주되 주의로 올리지 않는다.
   - **LinkSanitizer(`engine/LinkSanitizer.kt`)** — `LinkGuard.extractLinks`는 그대로 두고, 정제된 주소(호스트·경로만, userinfo·쿼리·프래그먼트·전화번호 제거)와 휴리스틱(단축 URL·IP 직접 호출·유사 도메인·APK 경로)을 `LinkVerdict.reference`(“참고(LinkSanitizer): …”)에만 붙인다. **단축 URL만으로 `AI_CAUTION`이나 위협으로 올리지 않는다.** `LinkCheckService`는 AI에 보내기 전 호스트·경로를 LinkSanitizer로 한 번 더 정제해 보낸다.
   - **권한 증가** — 기준선 스냅샷 감시는 계속 `PermissionWatch`가 맡는다. `TrustGuard.detectAddedPermissions`로 같은 결과가 나오는지 교차 확인(`PermissionIncrease.crossChecked`)만 추가했다.
   - 통합 테스트: `BringuardV3IntegrationTest` 13개 — 자사 서명 참고 근거, 패키지 사칭 참고 처리(주의 아님), 외부 앱 무근거, 접근성 규칙 유지, PermissionWatch 교차 확인, 단축 URL·IP·APK·유사 도메인 무승격, 정제 시 쿼리·전화번호 제거.

## V2에서 바뀐 점

1. **3단 판정 정리** — 큰 제목의 "위험 앱 N개"를 없앴다. 맨 앞 줄은 `확인된 위협 N개`(알려진 악성코드 해시 일치만) / `확인된 위협 없음` / `검사 못 함`이고, `주의 앱 N개`는 그 아래 한 줄로 안내한다.
   - 권한 보유·오버레이·화면 캡처·민감 권한 조합·스토어 밖 설치는 **참고 근거**로만 보여 주고 "위험"으로 판정하지 않는다.
   - `주의`는 접근성 서비스가 켜진 어플(특히 문자·통화 권한 조합 — 목록 맨 위)에만 붙인다.
   - 삼성(`com.sec.*`, `com.samsung.*`), 구글(`com.google.*`, `com.android.*`), 카카오(`com.kakao.*`), 네이버(`com.nhn.*`, `com.naver.*`), 브린웍스(`com.brinworks.*`, `com.lintrio.*`) 등 신뢰 게시자 패키지와 그 앱이 설치자인 경우를 신뢰로 처리한다.
   - 브린웍스 자사 서명(출근온 `eee6d0fe…9d82`, 브린가드 `d9eb63cd…2466`)은 자사 앱으로 표시하고 주의에서 제외한다.
   - 단위 테스트로 고정: Galaxy Watch6 Manager·Galaxy Wearable·YouTube Morphe·출근온이 주의로 잡히지 않고 `확인된 위협 없음`으로 나온다. 해시 일치 더미만 `확인된 위협`이 된다.
2. **설치 시각·설치 경로·권한 증가 감시** — 어플마다 최초 설치 시각·최근 업데이트·설치 경로(`PackageManager.getInstallSourceInfo`의 initiating/installing/originating → 스토어·브라우저·파일 관리자·개발 도구·알 수 없는 앱)를 표시한다. 출처를 알 수 없으면 "출처 확인 불가", 읽지 못하면 "확인 불가". 처음 검사 때 권한 스냅샷을 기기 내부(SharedPreferences)에만 저장하고, 뒤에 권한이 늘어난 어플을 "권한이 늘어난 앱" 카드로 알려 준다.
3. **라이브 검사 화면** — 큰 카운트 숫자, 현재 대상(이름 크게 + 경로 작게), 부드러운 진행 바, 최근 항목이 아래에서 위로 흐르는 스트림(최대 24줄), 발견 순간 카드가 튀어나오듯 추가. UI 갱신은 130ms 간격으로 모아 처리하고 스캔은 IO 스레드에서 돌린다.
4. **결과 화면** — 고정 요약 헤더 + 스크롤되는 가상화 목록(RecyclerView). 상단 필터 탭 `확인된 위협 / 주의 / 참고 / 전체`(개수 표시), 항목은 기본 접힘(이름·한 줄 판정)이고 탭하면 근거 전문이 펼쳐진다. 전체 결과를 텍스트 파일로 저장하거나 공유할 수 있다(파일 경로·문자 본문 제외, 패키지명·앱 이름·근거만).
5. **세 가지 검사 + 전체 검사** — 주 버튼 `전체 검사`(어플 → APK → 문자를 한 번에, 통합 결과, 단계별 요약 탭) 아래에 보조 칩 `어플 검사` / `APK 검사` / `문자 검사`.
   - `전체 검사`: 하나의 진행 화면에서 3단계를 이어서 실행. 검사할 APK 파일이 없으면 "검사할 APK 파일이 없어 건너뛰었습니다", 문자 읽기 권한이 없으면 "문자 검사 권한이 없어 붙여넣기 검사만 가능합니다"로 정직하게 남기고 건너뛴다. 중단하면 그때까지의 결과를 남긴다.
   - `어플 검사`: 설치 어플 메타데이터 + 설치된 APK SHA-256 대조 + 권한 스냅샷 비교 + (키가 있으면) AI 추정.
   - `APK 검사`: SAF 파일 선택 → `PackageManager.getPackageArchiveInfo`로 패키지명·앱 이름·버전·요청 권한·서명 인증서 SHA-256을 읽고 파일 SHA-256을 목록과 대조. 설치하지 않는다.
   - `문자 검사`: (가) 문자 내용을 붙여넣어 링크 검사(권한 불필요) (나) `최근 문자 훑기`(READ_SMS 허용 시에만 최근 50개에서 링크 추출). 문자 본문은 저장하지 않고 링크의 호스트·경로만 판정에 쓴다.
6. **실시간 감시 토글(기본 꺼짐)** — 켜는 순간 알림 권한을 요청하고, 허용하면 포그라운드 서비스가 시작된다. 알림창에 "실시간 감시 중" 한 줄 + `끄기` 액션. `PACKAGE_ADDED`/`PACKAGE_REPLACED` 순간 그 앱만 확인(APK 해시 대조, 접근성 사용, 권한 증가)하고 확인할 항목이 있을 때만 담백한 알림 하나를 띄운다. 상시 전체 재검사 루프 없음. 배터리 최적화 예외·자동 시작 등록 없음.
7. **문자 링크 감시 토글(기본 꺼짐, 별도)** — `NotificationListenerService`로 문자 앱(SMS/MMS 패키지)의 메시지 알림만 읽어 본문에서 링크를 뽑는다. ① 정상 도메인 화이트리스트(네이버·카카오·정부24·은행·통신사 등)를 먼저 거르고 ② 무료 피싱 도메인 목록(OpenPhish, 내장 스냅샷 + 하루 한 번 갱신) ③ AI 추정(키가 있을 때만, 호스트와 경로만 전송) 순으로 판정한다. 확신 없으면 `확인 안 됨`으로 두고 경고하지 않는다. 경고 알림은 한 줄 + 근거 한 줄이며 탭하면 앱에서 판정 근거를 보여 준다.
8. **미적 요소** — 남색 기반 + 라일락 액센트 한 색, 다크 테마 지원(`values-night`), 결과 숫자 0→업 카운트, 항목 페이드, 발견 카드 팝인, 검사 종료 시 스트림 페이드. 검사 후 담백한 한 줄(`Tone`). 사운드·진동 없음. 알약식 3×2 타일 그리드·온백신 3색 반원 게이지·등급 없음.

## 판정 3단

1. **확인된 위협** — 알려진 악성코드 목록의 SHA-256 해시와 일치(어플 APK 해시, APK 파일 해시).
2. **주의** — 접근성 서비스가 켜진 어플(특히 접근성 + 문자·통화 권한 조합), 서명 정보 없는 APK, AI 추정(어플 메타데이터), 피싱 도메인 목록 일치 링크·AI 추정 링크. **단정이 아니다.**
3. **확인 안 됨** — 그 밖의 항목.

LinkSanitizer 휴리스틱(단축 URL·IP 직접 호출·유사 도메인·APK 경로)과 TrustGuard 교차 확인은 **참고 근거**로만 표시하며 판정 단계를 올리지 않는다.

결과 맨 위 큰 제목: `확인된 위협 N개` / `확인된 위협 없음` / `검사 못 함`. 해시 일치가 없으면 언제나 `확인된 위협 없음`이 맨 앞에 온다.

## 목록(무료 공개 소스)

| 목록 | 스키마 | 파일 | 출처 | 갱신 |
| --- | --- | --- | --- | --- |
| 악성코드 SHA-256 | `brinworks.signatures/1` | `signatures.json` | [malicious-hash (MIT)](https://github.com/romainmarcoux/malicious-hash) · [TweetFeed SHA-256 blocklist (CC0-1.0)](https://tweetfeed.live/feeds/) — 69,386건 | 앱 시작 시 하루 한 번 HTTPS, `tools/update_signatures.py` |
| 피싱 도메인 | `brinworks.phishing/1` | `phishing.json` | [OpenPhish free feed](https://openphish.com/feed.txt) — 2026-12-21 스냅샷 270개 호스트 | 앱 내장 스냅샷 + 앱이 하루 한 번 직접 갱신, `tools/update_phishing.py` |

- abuse.ch MalwareBazaar/ThreatFox/URLhaus 직접 export는 Auth-Key가 필요해 사용하지 않는다. VirusTotal API는 사용하지 않는다.
- 피싱 목록은 호스트 단위로만 저장한다(경로·쿼리·문자 내용 저장 없음). 공동 호스팅 최상위 도메인(`pages.dev` 등)만 단독으로 있는 항목은 오탐 방지를 위해 버린다.

## AI 추정 (선택)

- 해시로 결론이 난 항목(일치)과 화이트리스트 도메인은 AI에 보내지 않는다.
- **어플 검사**: 접근성 사용 중인 어플의 메타데이터(패키지명·설치 경로 이름·서명 유무·최초 설치일·요청 권한·근거 코드)만 보낸다. 파일 경로는 보내지 않는다.
- **문자 링크**: 링크의 **호스트와 경로만** 보낸다. 쿼리스트링·발신번호·문자 본문은 보내지 않는다.
- AI 판정은 항상 **추정**이며 "위험/감염" 단정을 하지 않는다.
- 무료 한도 API 키만 사용한다(유료 가입 없음). 키는 기기 내부 SharedPreferences에만 저장한다. 키가 없거나 호출이 실패해도 규칙 판정만으로 끝까지 동작한다.
- 지원 제공자(무료 한도): Google Gemini API, Groq API, OpenRouter 무료 모델.
- 기본 모델(2026-12 기준): Gemini `gemini-3.5-flash-lite`, Groq `openai/gpt-oss-20b`, OpenRouter `openrouter/free`.

## 권한

| 권한 | 쓰임 | 요청 시점 |
| --- | --- | --- |
| `INTERNET` | 시그니처·피싱 목록(HTTPS) 갱신과 선택한 AI 호출 | 설치 시 |
| `QUERY_ALL_PACKAGES` | 설치된 어플 목록·권한·서명·설치 출처 조회 | 설치 시 |
| `POST_NOTIFICATIONS` | 실시간 감시 상태 1줄, 문자 링크 경고 알림 | 감시 토글을 켤 때 |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | 실시간 감시 포그라운드 서비스(targetSdk 34 `specialUse`) | 설치 시 |
| `READ_SMS` | `최근 문자 훑기`(사용자가 직접 선택) | 최근 문자 훑기를 누를 때 |
| `PACKAGE_USAGE_STATS` | 클리너 > 미사용 앱 찾기(사용 정보 접근 — 사용자가 설정에서 직접 허용) | 미사용 앱 찾기를 누를 때 |
| 알림 접근(`BIND_NOTIFICATION_LISTENER_SERVICE`) | 문자 링크 감시 | 설정 화면에서 직접 허용 |

- 저장소 전체 접근(`MANAGE_EXTERNAL_STORAGE`)·`READ_EXTERNAL_STORAGE`는 V2에서 쓰지 않는다(제거). APK·폴더는 SAF로 고른 것만 읽는다.
- `READ_SMS`는 문자 알림 감시에 필요하지 않다(알림 접근은 별도 권한). 문자 내용을 저장하거나 외부로 보내지 않는다.

## 화면 흐름

- **홈 대시보드**: 보호 상태 · 저장공간 게이지 · `지금 검사` · 기능 카드 3장 · 하단 탭(홈/클리너/백신/파일).
- **클리너**: 폴더 선택 → 정리 후보(정크 · 중복) 목록 · 선택/전체 선택 · 고른 항목 삭제 / 미사용 앱 찾기(90일) · 앱 정보 · 제거.
- **파일**: 폴더 열어 파일 보기(폴더 이동 · 정렬 · 검색 · 선택/전체 선택 · 삭제) / 폴더 검사 / APK 검사.
- **백신(V3.1 첫 화면)**: 주 버튼 `전체 검사` + 보조 칩 `어플 검사` / `APK 검사` / `문자 검사`, 아래 감시 토글 2개(`실시간 감시`, `문자 링크 감시`, 기본 꺼짐)와 각 설명, 악성코드 목록 상태.
- **진행 화면**: 단계 표시(예 `1/3 · 어플 검사`), 큰 카운트 숫자, 현재 대상 이름·경로, 진행 바, 발견 카드(최대 3), 최근 항목 스트림(24줄), `중단`.
- **결과 화면**: 고정 헤더(큰 제목, 설명, 담백한 한 줄, 큰 숫자, 요약 숫자, 단계별 요약 칩, 권한이 늘어난 앱 카드, 필터 탭) + 스크롤 목록(접기/펼치기) + `내보내기` / `다시 검사` / `처음으로`.

## 빌드·테스트

```bash
./gradlew testDebugUnitTest assembleDebug
# 산출물: app/build/outputs/apk/debug/app-debug.apk
```

- Kotlin, AGP 8.5.2, Gradle 8.9, compileSdk/targetSdk 34, minSdk 26, JDK 17.
- debug 서명은 저장소의 `debug.keystore`(공개용 Android debug key)를 사용한다.
- JVM 단위 테스트 **129개**: 판정(화이트리스트·사이드로드·접근성·해시 일치), 설치 경로 변환, 권한 스냅샷 비교/JSON, 링크 추출·화이트리스트·쿼리스트링 제거·피싱 목록 일치, APK 사전 판정, 결과 요약·내보내기, 기존 형식·해시·스캔 엔진 테스트, 뮤린 모듈 테스트(TrustGuard 11 · LinkSanitizer 22 · V4 클리너 엔진 13), V3 통합 테스트(13).

## 매일 자동 갱신 (GitHub Actions 템플릿)

`workflow/build-and-signatures.yml`이 하루 한 번: 악성코드 목록·피싱 목록 갱신 → 단위 테스트 + debug APK 빌드 → `docs/filecheck.apk`·`docs/filecheck.apk.sha256` 갱신 → 커밋.

> GitHub App 권한(`workflows`) 제약으로 이 파일은 저장소의 `.github/workflows/`에 직접 푸시할 수 없어 `workflow/build-and-signatures.yml`에 템플릿으로 두었다. GitHub 웹에서 `Add file → Create new file`로 경로 `.github/workflows/build-and-signatures.yml`을 만들고 이 파일 내용을 그대로 붙여넣으면 된다.
