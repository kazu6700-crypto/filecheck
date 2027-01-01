# 브린가드 (BRINGUARD) — 모바일 시큐리티

브린웍스(BRINWORKS) 안드로이드 앱. 패키지명 `com.brinworks.filecheck` · **V8.1 (versionCode 19, versionName 8.0.1)**. 옛 이름 `백신온 (VACCINE ON)`.

**광고 없는 모바일 백신.** 광고가 없고, 남의 앱을 멋대로 지우지 않으며, 왜 의심되는지 근거를 보여 준다.

- 설치 페이지: https://kazu6700-crypto.github.io/filecheck/
- APK: https://kazu6700-crypto.github.io/filecheck/filecheck.apk
- 악성코드 해시 목록: https://kazu6700-crypto.github.io/filecheck/signatures.json
- 피싱 도메인 목록: https://kazu6700-crypto.github.io/filecheck/phishing.json

폰의 어플·APK 파일·문자 속 링크를 **읽기 전용**으로 확인해 3단 판정으로 담백하게 보여 준다.
백신 검사는 파일을 삭제·격리·이동하지 않으며, 링크를 자동으로 열거나 문자에 답장하지 않는다.
V6.8 피싱 문자 차단은 위험 판정된 문자 **알림만** 가리고 경고하며, 문자 원본은 지우지 않는다(안드로이드 정책상 기본 문자 앱만 문자를 삭제할 수 있다).
V4의 클리너·파일 탭은 사용자가 고른 항목·파일만 확인 대화상자를 거쳐 지운다.

- 앱 이름/부제는 `app/src/main/res/values/strings.xml`의 `app_name` / `app_name_en` / `app_subtitle`에서만 바꾼다.
- 표시 이름은 `브린가드`, 부제는 `모바일 시큐리티`, 영문 표기는 `BRINGUARD`.
- 이 앱은 일반 백신 제품이 아니다. "안전", "감염", "치료" 같은 보장성·공포성 문구를 쓰지 않는다. "알려진 악성코드 해시 N건 대조 · 미탐 가능 있음"을 함께 표시한다.
- 모든 문구는 `~입니다 / ~습니다` 체.
- VPN은 넣지 않는다(서버 비용 0원 원칙).

## V8.1에서 바뀐 점 (가디언 키리니 정본 루프 반영 · '치료'→'보호' 문구)

대표님 승인("통합+보호 진행", 2027-01-01)으로 뮤린이 공유한 가디언 키리니 정본 루프를 앱 자산에 반영하고, 대표님 확인 대기였던 '치료' 문구 3곳을 '보호'로 바꿨다. 로컬 구현·단위 테스트·디버그 APK 빌드·로컬 커밋까지만 했고 `git push`·GitHub Pages 배포·슬랙 보고는 하지 않았다.

1. **가디언 키리니 정본 루프 반영** — `app/src/main/assets/guardian3d/idle/loop.webp`를 2026-12-29에 보관한 정본 `staging/guardian3d/idle/loop.webp`(1,952,644 B · 720×720 · 72프레임 · 3,000ms · Animated WebP · SHA-256 `c36ab12a4dda768c0788d22f71d35973d9d9ed9809af51bdb640d81f0942572f`, 커밋 `cea1e024`)으로 교체했다. 뮤린이 2027-01-01 12:18 KST에 다시 공유한 링크는 기존 정본과 같은 파일이라 별도 재다운로드 없이 보관본을 그대로 썼다. 이전 파일(1,984,574 B · SHA-256 `40025e10…5fb1`)은 대체됐다.
2. **'치료' → '보호' 문구 3곳** — ① 홈 원형 검사 버튼 아래 한 줄 `dash_heal_note`: "버튼 하나로 어플·APK·문자 링크를 한 번에 살펴보고 보호합니다." ② 검사 중 문구 `heal_scanning` · `GuardianMessages.HEAL_SCANNING`: "가디언 키리니가 기기를 꼼꼼히 살피고 보호하는 중입니다." ③ 마무리 문구 `GuardianMessages.HEAL_FINISHING`: "기기 보호를 마무리하는 중입니다." — 사용자에게 보이는 문구에서 '치료'를 없앴다(엔진 주석의 "삭제·격리·치료 동작은 포함하지 않는다"는 동작 설명은 그대로).
3. **테스트** — 354개 기준선에 신규 `V81ContentTest` 4개(정본 자산 크기·SHA-256·바이트 일치·Animated WebP, 보호 문구 3문장, 사용자 문구 '치료' 0건, 버전·문서)를 더해 **358/358 통과**. 기존 V63~V70 문구 검사를 새 문구로 갱신하고 `V63ContentTest`의 루프 크기 단언을 1,952,644 B로 고쳤다.
4. **버전 · 서명** — `versionCode 19` / `versionName 8.0.1`(`app_version` 8.0.1). 패키지명 · 앱 이름 · 서명 키(`debug.keystore`, SHA-256 `d9eb63cd…2466`)는 그대로라 V8.0 위에 덮어 설치된다. `docs/index.html`은 V8.1·`?v=81`로 갱신했으나 **미배포**다(라이브는 V8.0 그대로).
5. **실기기 확인 필요(V8.1)** — 브린폰(SM-A336N)에서 어른 키리니 3D 루프가 새 정본으로 끊김·깨짐 없이 재생되는지(투명 배경·루프 이음), 홈 원형 검사 버튼 아래 "…살펴보고 보호합니다.", 검사 진행 중 "…살피고 보호하는 중입니다." / 마무리 "기기 보호를 마무리하는 중입니다."가 보이는지. 이 환경엔 기기가 없어 JVM 단위 테스트·APK 정적으로만 확인했다.
6. **아직 안 한 것(승인 후)** — `git push` · GitHub Pages 사이트/APK 갱신 · 슬랙 `#브린가드개발` 결과 보고.

## V8.0에서 바뀐 점 (온디바이스 AI 보조 판정 · IP 호스트 링크 수정 · 자사 앱 오탐 수정)

대표님 승인(2026-12-28): “브린가드 V8.0 온디바이스 AI 통합을 로컬 빌드·테스트까지 진행해 줘. 배포·슬랙은 끝나고 다시 승인받을게.” — 로컬 구현·단위 테스트·디버그 APK 빌드·로컬 커밋까지만 했다. `git push`·GitHub Pages 배포·슬랙 게시·브린폰 조작은 하지 않았다.

1. **모델 자산 내장** — `app/src/main/assets/ai/model_url_v1.json`(20,311 B) · `model_apk_v1.json`(11,685 B), 합계 31,996 B(약 31.2 KB · 목표 500 KB의 6.4%). 실행 코드가 없는 JSON 상수·가중치만 들어 있다. 불러오기 `platform/OnDeviceModelRepository.kt`가 스키마(`brinworks.ondevice.url/1` · `brinworks.ondevice.apk/1`) · 특징 버전(`url_v3_host` · `apk_perm_groups_v1`) · 크기 상한(URL 100KB · APK 50KB) · 임계값 범위(0.5~0.999) · 배열 길이(≤500)를 검증하고, 실패하면 null을 돌려 기존 규칙만으로 계속 동작한다.
2. **Kotlin 추론기 2개 이식** — `engine/OnDeviceUrlModel.kt`(특징 26개 · 로지스틱 회귀 · Top 3 근거 문장) · `engine/OnDeviceApkModel.kt`(권한 그룹 32특징). Python 학습 구현과 golden vector 일치를 `OnDeviceModelParityTest`가 검증한다 — URL 196건 · APK 46건, 최대 절대 오차 ≤ 0.0002(실측은 아래 테스트 절).
3. **LinkGuard V8.0** — `LinkVerdictType.ON_DEVICE_CAUTION` · `IP_CAUTION` 추가. `LinkGuard.parseSingleUrl`이 IP 호스트(`http://203.0.113.10/login` 등)를 링크로 채택하도록 수정(예전에는 마지막 라벨에 글자가 없어 통째로 누락). `LinkGuard.evaluate` 순서: ① 화이트리스트 → ② 피싱 목록 일치(LISTED — 확인된 위협, 모델 점수로 절대 낮추지 않음) → ③ 링크 평판(설정된 것만) → ④ IP 호스트 규칙(주의 · IP 주소 연결) → ⑤ 온디바이스 URL 모델 기본 임계값 이상(주의 · AI 보조 판정(오프라인) 추정 + 근거 Top 3) → ⑥ 온라인 AI 추정(무료 키가 있을 때만) → ⑦ 확인 안 됨. `SafeExemption`은 새 주의 두 종류도 ‘이 주소는 안전해요’ 예외 대상으로 두고, LISTED는 예외 불가 그대로다.
4. **AppJudge V8.0** — `AppJudge.aiCaution`이 **자사 서명(TrustedSigners · 출근온·브린가드)·신뢰 게시자(삼성·Google·카카오·네이버 등)·신뢰 게시자 앱이 설치·TrustGuard 신뢰·해시 일치·시스템 앱을 먼저 면제**하도록 수정. 이후 `OnDeviceApkModel`이 기본 임계값 이상이면 `aiCaution`(출처 `AI 보조 판정(오프라인)`)과 근거 Top 3를 ‘주의’ 보조 신호로 붙인다. ‘이 앱은 안전해요(다시 안 띄우기)’ 예외는 이 기기의 표시 억제에만 쓰고 자동 업로드하지 않는다(예외된 앱은 판정 문구가 `참고 · 사용자가 안전하다고 확인한 앱`, 근거 줄은 `사용자 확인으로 예외됨`으로 바뀐다). 실시간 감시·주기 검사·문자 감시 경로도 같은 모델을 쓴다.
5. **정직한 표기** — 화면·문자열·인트로에 `AI 보조 판정(오프라인)`·`추정`·`확인된 위협이 아님`을 적는다. 과장·보장 문구는 쓰지 않는다. 문자 링크 경고 대화상자에는 `link_ondevice_scope`("AI 보조 판정(오프라인)은 기기 안에서 도메인 문자열만으로 계산한 추정입니다…")를 붙인다.
6. **버전 · 테스트** — `versionCode 18` / `versionName 8.0.0`(`app_version` 8.0.0), `docs/index.html` `V8.0` · `8.0.0 (versionCode 18)` · `?v=80`. 서명 키(`debug.keystore`, SHA-256 `d9eb63cd…2466`) · 패키지명 · 앱 이름은 그대로라 V7.0 위에 덮어 설치된다. ‘치료’→‘보호’ 문구 3곳은 대표님 확인 대기라 이번에도 그대로 두었다.
7. **실기기 확인 필요(V8.0)** — 비행기 모드에서 첫 화면·어플 검사·문자 감시 동작 · 새 도메인 링크 `kb-secure-login.sbs/login` → ‘주의 · AI 보조 판정(오프라인) 추정’ + 근거 Top 3 · `http://203.0.113.10/login` → ‘주의 · IP 주소 연결’ · 피싱 목록 링크는 그대로 ‘목록 일치’ · 출근온·브린가드·삼성·카카오 앱에 AI 보조 판정 주의 없음 · 주의 카드 예외 버튼 → ‘참고 · 사용자가 안전하다고 확인한 앱’ / ‘사용자 확인으로 예외됨’. 이 환경엔 기기가 없어 JVM 단위 테스트·APK 정적으로만 확인했다.
8. **아직 안 한 것(승인 후)** — `git push` · GitHub Pages 사이트/APK 갱신 · 슬랙 `#브린가드개발` 보고. 설계서의 주간 재학습 GitHub Actions 잡·Pages 미러(`docs/ai/`) 갱신·사용자 설정 토글(엄격 모드)은 이번 범위 밖으로 남겼다.

## V7.0에서 바뀐 점 (광고 없는 모바일 백신 · 안전 예외 · 가족 알림 제거)

대표님이 2026-12-27 12:2x · 12:3x 통화에서 승인하신 세 가지를 반영했다 — ① V6.8에 넣었던 가족 위험 알림 번호를 뺀다(피싱 의심 문자는 그 폰 사용자 본인에게만 알린다) ② 경쟁사(안랩 V3)가 못 채운 **'이 앱은 안전해요(다시 안 띄우기)' 예외 버튼**을 넣는다 ③ 자사 포지셔닝 **“광고 없는 모바일 백신”** 문구를 첫 화면·README·설치 페이지에 넣는다.

1. **가족 위험 알림 제거** — V6.8에 넣었던 `가족 위험 알림 번호`(설정 UI · `WatchPrefs.familyAlertNumber` · `PhishingBlockText.familySmsDraft` · 경고 알림의 `ACTION_SENDTO` 문자 초안 동작 · 관련 문자열)를 모두 뺐다. 피싱 의심 문자를 가린 뒤에는 **그 폰 사용자 본인에게만** 알린다(「피싱 차단 경고」 알림 · 탭하면 경고 대화상자 · 「피싱 차단 기록」 · 오늘의 활동 한 줄). `SEND_SMS` 권한은 원래도 없고 그대로 없다.
2. **'이 앱은 안전해요(다시 안 띄우기)' 예외 버튼** — 순수 판정 로직 `engine/SafeExemption.kt`(어플은 패키지명, 링크는 호스트 단위 · 최대 100건 · JSON 코덱)와 기기 저장 `platform/SafeExemptionStore.kt`(`filecheck_safe_exemptions` SharedPreferences).
   - **무시할 수 있는 것은 '주의'뿐이다.** 해시 목록 일치(어플·APK)와 피싱 도메인 목록 일치(LISTED 링크) 같은 **'확인된 위협'은 예외 대상에서 뺀다** — 버튼이 보이지 않고, 예외 목록에 같은 키가 있어도 판정을 바꾸지 않는다(`SafeExemption.applyExemption`: `THREAT`는 절대 바꾸지 않음 · `isExemptibleLinkType(LISTED) = false`). 링크 쪽 예외 대상은 AI 추정 · 링크 평판 '주의'뿐이다.
   - **적용 범위** — ① 결과 카드(`item_result.xml`의 `btnExempt`): 주의 항목에 「이 앱은 안전해요(다시 안 띄우기)」/「이 주소는 안전해요(다시 안 띄우기)」 버튼, 누르면 예외 목록에 넣고 그 항목을 '참고'로 내리며 판정 줄에 **“무시됨(다시 안 띄우기) · …”** 표시, 사라진 주의 건수·칩·단계 요약을 바로 다시 그림(버튼이 「무시 해제」로 바뀜). ② 경고 대화상자(`showSmsRiskWarningDialog`): 주의 링크에 중립 버튼 「이 주소는 안전해요(다시 안 띄우기)」. ③ 차단 기록·알림: `SmsWatch.findThreat()`가 예외 목록에 있는 호스트의 '주의' 판정을 경고·알림 가리기·차단 기록에서 뺀다(목록 일치 LISTED는 그대로 경고·차단·기록). ④ 실시간 감시: `RealtimeWatchService`가 예외로 둔 앱의 '주의' 알림을 다시 띄우지 않는다(해시 일치 확인된 위협 알림은 그대로). ⑤ 주기 검사: `PeriodicScanWorker`가 예외 앱의 주의를 건수·목록에서 뺀다. 마지막 검사 요약(`LastScanSummary`)에도 무시된 항목은 주의에서 빠진다.
   - **설정에서 관리** — 설정 → **「안전 예외 목록 (다시 안 띄우기)」**(`showExemptionListDialog()`): 목록 보기 · 항목을 누르면 해제(확인 대화상자) · 「전체 해제」. 목록은 이 기기에만 저장한다.
3. **자사 포지셔닝 “광고 없는 모바일 백신”** — 알약M 최신 1★의 83%가 광고 불만, V3는 광고 제거 유료(월 1,500원), V3 Plus는 쿠팡 팝업 광고인 것과 달리 브린가드는 **광고 0 · 결제 0 · 자동 삭제 0**이 사실이다. 첫 화면 1단계 인트로에 `intro_positioning_title` = “광고 없는 모바일 백신” · `intro_positioning_body` = “광고가 없습니다. 남의 앱을 멋대로 지우지 않습니다. 왜 의심되는지 근거를 보여 드립니다.” 블록, 홈 상단에 `home_positioning` = “광고 없는 모바일 백신 · 자동 삭제 없음 · 근거를 보여 드립니다” 한 줄, README·설치 페이지 유입 문단에 같은 문구를 넣었다(`GuardianIntro.POSITIONING_*`). `~입니다/~습니다` 체 · 초록·네이비 톤 유지 · 과장·‘자체 연구소’ 같은 허풍 없음.
4. **버전 · 테스트** — `versionCode 17` / `versionName 7.0.0`(`app_version` 7.0.0), `docs/index.html` `V7.0` · `7.0.0 (versionCode 17)` · `?v=70`. 서명 키(`debug.keystore`, SHA-256 `d9eb63cd…2466`) · 패키지명 · 앱 이름은 그대로라 V6.9 위에 덮어 설치된다. ‘치료’→‘보호’ 문구 3곳은 대표님 확인 대기라 이번에도 그대로 두었다.
5. **실기기 확인 필요(V7.0)** — 첫 화면 인트로의 “광고 없는 모바일 백신” 블록 · 홈 상단 한 줄 · 설정에 「가족 위험 알림 번호」가 없어졌는지 · 피싱 차단 경고 알림에 「가족에게 알리기」 버튼이 없는지 · 결과 화면의 주의 앱 카드에 「이 앱은 안전해요(다시 안 띄우기)」 버튼 → 누르면 주의 건수가 줄고 카드가 “무시됨(다시 안 띄우기) · …”로 바뀌는지 · 설정 → 「안전 예외 목록」에서 보이고 해제되는지 · 해제 후 다시 검사하면 주의로 돌아오는지 · 해시 일치(확인된 위협) 카드에는 그 버튼이 없는지 · 주의 링크 경고 대화상자의 「이 주소는 안전해요(다시 안 띄우기)」 → 같은 링크 문자가 다시 와도 알림을 가리지 않는지(Listed 링크는 그래도 경고). 이 환경엔 기기가 없어 단위 테스트 · 리소스 · APK 정적으로만 확인했다.

## V6.9에서 바뀐 점 (해시 목록 확대 · 링크 평판)

대표님이 2026-12-27 낮 통화에서 “검사 기능(탐지력)이 밑바탕이 돼야 하는데”라며 무료 자원으로 해시 목록 확대와 링크 평판을 승인하셔서(“응, 그렇게 해 줘.”) 해시 시그니처 목록과 피싱 도메인 목록을 넓히고 링크 평판 조회를 붙였다.

1. **악성코드 해시 목록 69,386 → 206,041건 (약 3배)** — 무료 공개 피드 3곳. `tools/update_signatures.py`가 `malicious-hash`(MIT; MalwareBazaar·URLhaus·AlienVault OTX 집계)의 SHA-256 부품 파일을 `-aa`, `-ab`, … 404가 날 때까지 모두 합치고(이전에는 `-aa`만 받아 68,375건), `blackpot.io threat feed`(CC0-1.0, 허니팟 확인 악성코드, +13,340건)와 `TweetFeed SHA-256 blocklist`(CC0-1.0)를 더한다. `docs/signatures.json` = 13,806,183 bytes · 스크립트 실행 약 3.4초 · 상한 `--max-count` 400,000.
   - **과장 금지**: `abuse.ch` 공식 API·내보내기(MalwareBazaar·URLhaus·ThreatFox)는 2026-10-21부터 무료 Auth-Key가 필요해 401로 거절돼 넣지 않았다. ClamAV 서명 DB(`main.hsb`/`daily.hsb`)는 존재하지만 배포 CDN이 freshclam/cvdupdate 클라이언트만 허용해 스크립트 다운로드가 403이라 넣지 않았다. VirusTotal·유료 API는 쓰지 않는다.
2. **피싱 도메인 목록 270 → 17,594개** — OpenPhish free feed에 `URLhaus malicious domains`(malware-filter 배포 미러, URLhaus 데이터 CC0) 3,055개와 `Phishing Domains Blocklist`(malware-filter: OpenPhish·PhishTank·IPThreat, 필터 CC BY-SA 4.0) 14,413개를 합쳤다(IP 항목·공동 호스팅 최상위 도메인 단독 항목 제외). `docs/phishing.json` = 493,515 bytes. 앱은 하루 한 번 GitHub Pages 미러(합본 JSON)를 먼저 받고, 실패하면 OpenPhish를 직접 받는다(이전에는 직접 피드가 우선이라 합본이 240개짜리로 덮였다).
3. **링크 평판 조회 — 키 없이 되는 것과 무료 키로 되는 것** — 화이트리스트·목록 일치가 아닌 링크만, 회차당 최대 5개(`MAX_REPUTATION_PER_SCAN`). 단서가 있으면 `REPUTATION_CAUTION`(주의 · 링크 평판)으로 보여 주며 단정하지 않는다. 우선순위: 목록 일치 → 링크 평판 → AI 추정.
   - **도메인 등록 나이(RDAP)** — 키 불필요, 기본 켜짐. `rdap.org/domain/{등록 도메인}`에 묻고 등록한 지 30일 미만이면 주의(“등록한 지 N일 된 새 도메인입니다”). 도메인 이름만 보낸다.
   - **Google Safe Browsing v4 `threatMatches:find`** — 무료 API 키를 설정 → 「링크 평판 설정」에 넣으면 동작. 호스트와 정제된 경로만 보낸다(쿼리스트링 제외).
   - **abuse.ch URLhaus host 조회** — auth.abuse.ch 무료 Auth-Key를 넣으면 동작. 호스트만 보낸다. 키가 없으면 이 두 조회는 건너뛴다.
   - 어느 조회든 실패하면 조용히 null(오프라인 안전). 평판 단서가 붙은 링크는 AI 호출을 건너뛰어 무료 한도를 아낀다.
4. **화면** — 설정에 「링크 평판 설정 (선택 · Safe Browsing · URLhaus)」 버튼과 요약 한 줄. 경고 대화상자 · 결과 카드(`주의(링크 평판)`) · 차단 기록(`링크 평판 주의`) · 경고 알림에 평판 판정을 반영하고, 링크 경고 순서는 목록 일치 → 링크 평판 → AI 추정.
5. **버전 · 테스트** — `versionCode 16` / `versionName 6.9.0`(`app_version` 6.9.0). 서명 키(`debug.keystore`, SHA-256 `d9eb63cd…2466`) · 패키지명 · 앱 이름은 그대로다. JVM 단위 테스트 328개 통과. ‘치료’→‘보호’ 문구 3곳은 대표님 확인 대기라 이번에도 그대로 두었다.
6. **실기기 확인 필요(V6.9)** — 첫 화면 인트로 시그니처 개수가 206,000건대인지 · 목록 로딩 시간 · 설정 → 「악성코드 목록 지금 갱신」/「피싱 도메인 목록 지금 갱신」 후 206,041건/17,594개 표시 · 「링크 평판 설정」 저장 유지 · 도메인 나이 조회 켠 상태에서 새 도메인 링크 ‘주의’ 표시 · 오프라인에서 오류 없이 기존 판정만 동작 · 경고 대화상자·차단 기록의 ‘링크 평판’ 표시.

## V6.8에서 바뀐 점 (첫 화면 2단계 인트로 · 피싱 문자 차단)

대표님이 2026-12-27 04:39~04:49 통화에서 “처음에는 로고 같은 게 필요해. 이 어플이 무슨, 이게 뭐 하는 어플인지가 궁금한 거야 … 이거 백신이다. 바이러스 백신이다 … 우리 기술력이 이렇게 돼 있다 … AI 바이러스 체크 시스템 약간 그런 느낌이 들게”라며 첫 화면 개편을, 이어서 “그럼 피싱 문자 차단 기능 한번 넣어 봐.”라고 하셔서 **2단계 인트로**와 **피싱 문자 차단**을 넣었다.

1. **1단계 인트로(처음 실행에만)** — `MainActivity.buildOnboardingIntro()`가 브린가드 로고(마스코트 `guardian_kirin_badge` · 가디언 키리니), `모바일 시큐리티 · BRINGUARD`, 헤드라인 **`브린가드 — AI 바이러스 체크`**, 한 줄 소개를 보여 주고, 실제 구현 범위 안에서만 담백하게 소개한다 — **해시 시그니처 DB 대조**(SignatureSet · SHA-256, **현재 시그니처 N개** 실제 숫자: `intro_sig_count`를 `formatCount(s.count)`로 표시, 로딩 중에는 `intro_sig_loading`) · **3단 판정**(확인된 위협 · 주의 · 확인 안 됨) · **원클릭 파일 검사 · 문자 피싱 감시 · 클리너** · **광고 · 계정 · 유료 구독 없음** · **민감한 파일 내용 · 문자 본문 외부 전송 없음**. 하단 고정 버튼은 **`시작하기`**(2단계 권한 안내로) · **`나중에 둘러보기`**(바로 홈 진입). AI 추정은 무료 API 키를 직접 넣으셨을 때만 동작한다는 점도 정직하게 적었다(허풍 · ‘자체 연구소’ 같은 과장 없음).
2. **2단계 권한 안내 — 행마다 ‘왜 필요한지’ 기본 노출** — 「시작하기」를 누르면 기존 리스트형 권한 화면(`허용한 항목 N / 5`)으로 넘어간다. `GuardianOnboarding.rows`의 다섯 행 `desc`를 대표님이 정한 이유 한 줄로 바꿔 ⓘ 안이 아니라 **행에 바로** 보여 준다: 알림 “실시간 검사 결과와 위험 알림을 띄우기 위해 필요합니다.” · 문자 읽기 “스미싱·보이스피싱 문자 링크를 검사하기 위해 필요합니다.” · 알림 접근 “위험한 문자 알림이 뜨는 순간 가리고 경고하기 위해 필요합니다.” · 사용 정보 접근 “오래 안 쓴 앱을 찾아 정리하기 위해 필요합니다.” · 모든 파일 액세스 “저장공간 전체에서 임시·중복·설치 파일을 한 번에 찾기 위해 필요합니다.” 헤더 아래에 `WHY_LEAD`(“브린가드를 설치하고 검사를 하려면 아래 권한이 필요합니다. 각 권한이 왜 필요한지 먼저 알려 드립니다.”)를 더했다. `OnboardingStage { INTRO, PERMISSIONS }` · `showOnboardingStage()`로 1 ↔ 2단계를 전환하고, **설정 → 「권한 설정」은 인트로 없이 곧바로 2단계**로 들어간다. V6.5~V6.7의 상태 머신(`GRANTED/REQUESTABLE/PERMANENT/RESTRICTED`) · 「제한된 설정 허용(⋮)」 안내 · `onResume()` 즉시 갱신 · 「모든 파일 액세스」 허용 후 자동 전체 검사는 그대로다.
3. **피싱 문자 차단 — 정직한 범위** — 안드로이드 정책상 서드파티 앱은 기본 문자 앱이 아니면 문자 원본을 삭제할 수 없다. 그래서 `SmsLinkListenerService`(알림 접근)가 `SmsWatch.findThreat()`로 위험 판정(기존 `LinkGuard.extractLinks` · `LinkCheckService` · 피싱 도메인 목록 · `LinkSanitizer` 경유 AI 재사용)하면 ① `cancelNotification(sbn.key)`로 위험 판정된 **문자 알림을 즉시 가리기**(`hidden = true`) ② 자체 **「피싱 차단 경고」** 알림(`Notifications.postPhishingAlert`)을 띄우기(제목 `피싱 차단 경고`, 도메인 · 위험 근거만 표시, 원본 링크 자동 열기 없음, 탭하면 앱의 경고 대화상자) ③ `PhishingBlockStore`에 차단 기록 저장(위험 링크 host · path · 판정 · 근거만, **문자 본문 · 발신번호 없음**). 차단 기록은 「로그 보기」의 **피싱 차단 기록** 카드(`tvPhishingBlockLog`, 최근 10건)에 보이고 오늘의 활동 타임라인에도 한 줄 남는다.
4. **「피싱 알림 자동 가리기」 토글** — 홈 「문자 감시」 안내 대화상자에 `MaterialSwitch`를 넣었다. `WatchPrefs.phishingBlockEnabled` **기본 ON**(`getBoolean(KEY_PHISHING_BLOCK, true)`). 실제 동작은 **알림 접근 권한이 허용되고 문자 감시가 켜져 있을 때만**이며, 미허용이면 “알림 접근을 허용하시면 위험한 문자 알림을 자동으로 가립니다.”, 문자 감시가 꺼져 있으면 “문자 감시를 켜시면 위험한 문자 알림을 가립니다.”라고 안내한다. 대화상자 아래에 “안드로이드 정책상 문자 원본은 삭제할 수 없어(기본 문자 앱만 가능) 알림만 가리고 경고를 띄웁니다. 문자는 문자 앱에서 확인하실 수 있습니다.”를 적었다.
5. **V6.7 잔여 미세 관찰 수정** — 모든 파일 액세스를 거부한 뒤 두 번째 탭의 토스트를 두 줄 말줄임 없이 짧게 정리: `cleaner_full_suggest_pick` = “모든 파일 액세스가 꺼져 있어요. 아래 「폴더 골라 정리 후보 찾기」를 눌러 주세요.”
6. **유지** — V6.7 원클릭 클리너(`정리 후보 찾기` · 거부 루프 방지 · SAF 보조 버튼) · 키리니 성장 · 먹이 · 가챠 · 3D 루프 · `'치료'→'보호'` 3곳(대표님 확인 대기라 임의 수정 금지)은 그대로다. 시그니처 DB 자동 갱신은 저장소에 `.github/workflows/`가 없어(템플릿 `workflow/build-and-signatures.yml`만 있음) 이번에는 앱 기능 · 배포만 다뤘다.
7. **버전 · 테스트** — `versionCode 15` / `versionName 6.8.0`(`app_version` 6.8.0), `docs/index.html` `V6.8` · `6.8.0 (versionCode 15)` · `?v=68`. JVM 단위 테스트 **314개** 통과(V6.7 304개 − `V67ContentTest`의 버전 검사 1개를 V68ContentTest로 이동 + 신규 `V68ContentTest` 11개: 버전 · docs, 인트로 문구 · 정직성, 2단계 흐름 · 시그니처 개수, 권한 5행 이유 노출, `cancelNotification` 가리기 순서, 경고 알림 · 문자 초안 없음(본인에게만 알림), 토글 기본 ON, 차단 기록 · 코덱, `치료` 문구 유지, V6.7 클리너 · 토스트 유지). 서명 키(`debug.keystore`, SHA-256 `d9eb63cd…2466`) · 패키지명 · 앱 이름은 그대로라 V6.7 위에 덮어 설치된다.
8. **실기기 확인 필요** — 첫 실행 1단계 인트로(로고 · 키리니 · 헤드라인 · 현재 시그니처 숫자), 「나중에 둘러보기」 → 홈 · 「시작하기」 → 권한 5행 리스트, 각 행의 이유 한 줄 노출, 설정 → 권한 설정은 인트로 없이 바로 리스트. 피싱 차단: 문자 감시 + 알림 접근 + 토글 ON에서 피싱 링크 문자 알림이 알림창에서 가려지는지 · 「피싱 차단 경고」 · 「로그 보기」의 피싱 차단 기록 · 토글 OFF 시 가리지 않음 · 문자 원본이 문자 앱에 그대로 남는지. 이 환경엔 기기가 없어 단위 테스트 · 리소스 · APK 정적으로만 확인했다.

## V6.7에서 바뀐 점 (클리너 원클릭 검사)

대표님이 V6.6을 직접 써 보시고 “폴더 검사도 원클릭으로 되게 만들어야지”라고 하셔서, 클리너 탭의 「전체 폴더 정리 후보 찾기」를 **진짜 원클릭**으로 바꿨다. 앱 검사처럼 버튼 한 번에 그 자리에서 바로 검사가 돌고, 처음 한 번만 권한 설정 화면을 거친다.

1. **메인 버튼 하나 「정리 후보 찾기」** — `btnCleanerFullScan` 라벨을 `전체 폴더 정리 후보 찾기` → **`정리 후보 찾기`**(`cleaner_btn_full`)로 바꿨다. SAF 버튼 `btnCleanerPick`("폴더 골라 정리 후보 찾기")은 보조 아웃라인 버튼으로 그대로 유지한다. 클리너 탭 장문 설명(`cleaner_desc`)은 대표님이 정한 한 줄 “저장공간 전체에서 임시·오래된·대용량·설치 파일과 중복 파일을 찾습니다. 삭제는 고른 항목만 확인 후 진행합니다.”로 줄였다.
2. **허용돼 있으면 탭 한 번 = 즉시 스캔** — `onFullCleanerClicked()`가 `AllFilesAccess.isGranted(this)`를 가장 먼저 확인해 바로 `runFullCleanerScan()`을 호출한다. **안내 대화상자는 없다**(`cleaner_full_perm_title` · `cleaner_full_perm_msg` · `cleaner_full_perm_open` · `cleaner_full_perm_pick` 문자열과 대화상자 코드를 삭제). 한 번 허용한 뒤에는 어떤 경우에도 다시 묻지 않는다.
3. **미허용(첫 1회) → 대화상자 없이 시스템 설정 직행** — `requestAllFilesForCleaner(fromCleanerButton = true)`가 `pendingFullCleanerScan = true` · `pendingFromCleanerButton = true`를 세우고 곧바로 `AllFilesAccess.openSettings(this)`(Android 11+ 앱 전용 ‘모든 파일에 대한 액세스’ 화면, Android 10 이하 `READ_EXTERNAL_STORAGE` 요청)를 연다. 돌아오면 `onResume()`이 `handleFullCleanerPermissionReturn()`으로 — 허용이면 `setFullCleanerDenied(false)` 후 **자동으로 즉시 스캔**, 거부면 토스트 `모든 파일 액세스 없이 검사하려면 폴더를 골라 주세요.` 한 번.
4. **거부 후 반복 루프 방지** — 버튼에서 갔다가 허용 없이 돌아오면 `filecheck_perm` SharedPreferences `full_cleaner_denied`에 기록하고, 메인 버튼 라벨을 `정리 후보 찾기 · 폴더 선택`(`cleaner_btn_full_denied`)으로 살짝 바꾼다. 다시 탭하면 설정 화면으로 또 보내지 않고 `cleaner_full_suggest_pick` 토스트로 「폴더 골라 정리 후보 찾기」를 안내한다. 나중에 허용되면 라벨은 `정리 후보 찾기`로 돌아온다.
5. **권한 설정 5번째 행 경로도 동일한 원클릭** — `openOnboardingAllFilesSettings()`가 `pendingFullCleanerScan = true` · `pendingFromCleanerButton = false`를 세운다. 권한 설정의 「모든 파일 액세스」 배지를 눌러 허용하고 돌아와도 `onResume()`에서 자동 스캔이 시작된다(Android 10 이하 `onboardStorageLauncher` 콜백에서도 처리). 첫 실행 온보딩 중이면 화면을 가로채지 않고 토스트(`cleaner_full_auto_start`)만 띄우고 뒤에서 검사를 시작하고, 설정 → 권한 설정에서 들어온 경우에는 클리너 화면으로 넘어가 결과를 보여 준다.
6. **즉각 피드백 · 0건 안내** — `runFullCleanerScan()`은 코루틴을 띄우기 전에 `setCleanerButtonsEnabled(false)`로 메인·보조 버튼을 잠그고(비활성 · alpha 0.55) `정리 후보를 찾는 중입니다. N개 확인` 문구와 「중단」 버튼을 즉시 보여 준다. 끝나면(취소 포함) 버튼을 다시 푼다. 결과 0건이면 `cleaner_none_found` = **“정리할 파일을 찾지 못했습니다.”**를 보여 준다.
7. **유지** — `FullFolderScanner` 엔진 · 안전 제외(`Android/data` · `Android/obb` · `.thumbnails` · 숨김 · 시스템) · 최대 깊이 12 · 40,000개 상한 · `중단` · `directDeleteFile` + `planDelete/executeDeletePlan` 삭제 흐름 · 실패 건수 표시는 그대로다. `'치료'→'보호'` 3곳은 대표님 확인 대기로 이번에도 건드리지 않았다.
8. **버전 · 테스트** — `versionCode 14` / `versionName 6.7.0`(`app_version` 6.7.0), `docs/index.html` `V6.7` · `6.7.0 (versionCode 14)` · `?v=67`. JVM 단위 테스트 **304개** 통과(V6.6 296개 − `V66ContentTest`의 옛 대화상자 흐름·버전 검사 2개 제거 → 신규 `V67ContentTest` 10개: 버전·docs, 메인/보조 버튼·한 줄 설명, 허용 시 대화상자 없이 즉시 스캔, 미허용 시 설정 직행+`pending`, onResume 복귀 자동 스캔/토스트, 권한 행 경로 자동 스캔, 거부 재탭 SAF 제안·라벨 보조, 즉각 피드백·0건 문구, 옛 대화상자 문구 제거, `치료` 문구 유지). 서명 키(`debug.keystore`, SHA-256 `d9eb63cd…2466`) · 패키지명 · 앱 이름은 그대로라 V6.6 위에 덮어 설치된다.
9. **실기기 확인 필요** — 첫 탭(미허용)에서 대화상자 없이 시스템 ‘모든 파일에 대한 액세스’ 화면이 바로 뜨는지, 허용 후 돌아오면 자동 스캔, 거부 후 돌아오면 토스트 1회 + 라벨 보조, 재탭 시 SAF 안내 토스트, 이후 탭은 대화상자 없이 즉시 스캔, 권한 설정 5번째 행 경로 자동 스캔, 진행 문구·「중단」·버튼 비활성, 0건 문구, SAF·삭제 흐름 회귀. 이 환경엔 기기가 없어 단위 테스트 · 리소스 · APK 정적으로만 확인했다.

## V6.6에서 바뀐 점 (클리너 전체 폴더 검사 — 모든 파일 액세스)

대표님이 클리너 탭에서 “클리너도 전체 폴더 검사되게”라고 요청하셔서 `MANAGE_EXTERNAL_STORAGE`(모든 파일 액세스) 기반 **전체 폴더 정리 후보 검사**를 추가했다. 기존 SAF 폴더 선택 검사는 보조 버튼으로 그대로 남아 있다.

1. **매니페스트 · 권한 유틸** — `AndroidManifest.xml`에 `<uses-permission android:name="android.permission.MANAGE_EXTERNAL_STORAGE" tools:ignore="ScopedStorage" />`와 Android 10 이하 폴백용 `READ_EXTERNAL_STORAGE`(`maxSdkVersion="29"`)를 추가했다. `platform/AllFilesAccess.kt`의 `isGranted(context)`는 API 30+에서 `Environment.isExternalStorageManager()`, API 29 이하는 `READ_EXTERNAL_STORAGE` 런타임 권한으로 확인하고, `openSettings(activity)`는 `Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`(`package:${packageName}` URI)으로 앱 전용 설정을 열고 실패하면 `Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION`으로 폴백한다.
2. **권한 설정 5번째 행** — `GuardianOnboarding`의 `OnboardingPermission.ALL_FILES_ACCESS`(`all_files`, `MANAGE_EXTERNAL_STORAGE`) 행을 추가하고 진행률을 `N / 5`로 바꿨다. 행 제목은 **모든 파일 액세스**, ⓘ 설명은 “저장공간 전체에서 임시·오래된·중복 파일과 설치 파일을 찾습니다. 삭제는 고른 항목만 확인 후 진행합니다.” + “Android 11 이상의 보호 영역(Android/data, Android/obb)과 시스템·숨김 중요 파일은 건드리지 않습니다.”다. Android 11+에서는 허용 여부만 보고(`settingsOnlyState`), Android 10 이하는 `READ_EXTERNAL_STORAGE` 런타임 권한으로 판정한다.
3. **클리너 탭 UI** — 상단 메인 버튼 **「전체 폴더 정리 후보 찾기」**(`btnCleanerFullScan`), 아래 보조 아웃라인 버튼 「폴더 골라 정리 후보 찾기」(`btnCleanerPick`), 진행 중에만 보이는 **「중단」**(`btnCleanerCancel`). 권한이 없으면 안내 대화상자(“전체 폴더를 한 번에 검사하려면 '모든 파일 액세스' 권한이 필요합니다. 삭제는 직접 고른 항목만 진행합니다.”) → **「권한 설정 열기」** 또는 **「폴더 하나씩 고르기」**. 설정에서 허용하고 `onResume()`으로 돌아오면 `pendingFullCleanerScan`이 바로 전체 폴더 검사를 시작한다.
4. **전체 스캔 엔진** — 순수 Kotlin `engine/FullFolderScanner.kt`가 `Environment.getExternalStorageDirectory()`(`/storage/emulated/0`) 아래를 읽기 전용으로 훑는다. `Android/data` · `Android/obb` · `.thumbnails` · `.android_secure` · 숨김 폴더·숨김 파일(.nomedia 등) · 심볼릭 링크 · 읽지 못한 폴더는 건너뛰고, 최대 깊이 12 · 최대 파일 수 40,000 안전 상한과 진행 콜백(250개마다) · 취소 플래그를 지원한다. 기존 `JunkScanner`(임시·오래된 다운로드·대용량·오래된·빈·설치)와 `DuplicateFinder`(크기 1차 + SHA-256 2차)를 그대로 재사용한다.
5. **결과 · 삭제 흐름** — 기존 결과 목록·체크박스·전체 선택·확인 대화상자·`FileManagerBackend.planDelete/executeDeletePlan`을 그대로 연결했다. 전체 폴더 검사 결과는 `File.delete()`로 직접 지우고, `FullFolderScanner.isProtectedPath()`로 루트 밖 · 시스템 경로 · Android/data · Android/obb · 숨김 경로를 다시 막는다. 직접 삭제가 실패한 건수는 `executeDeletePlan` 문장(“N개를 삭제했습니다. M개는 삭제하지 못했습니다.”)으로 정직하게 표시한다.
6. **유지** — 대표님 확인 대기인 `'치료'→'보호'` 3곳(`dash_heal_note` · `heal_scanning` · `HEAL_FINISHING`)은 이번에도 그대로 두었다.
7. **버전 · 테스트** — `versionCode 13` / `versionName 6.6.0`(`app_version` 6.6.0), `docs/index.html` `V6.6` · `6.6.0 (versionCode 13)` · `?v=66`. JVM 단위 테스트 296개 통과(신규 `FullFolderScannerTest` 8개 — 분류 · 중복 · 제외 경로 · 보호 경로 · 안전 상한 · 취소/깊이 · 진행 · SHA-256, `V66ContentTest` 12개 — 버전 · 매니페스트 · 권한 유틸 · 클리너 UI · 5번째 행 · 삭제 안전 · 문서). 서명 키(`debug.keystore`, SHA-256 `d9eb63cd…2466`) · 패키지명 · 앱 이름은 그대로라 V6.5 위에 덮어 설치된다.
8. **실기기 확인 필요** — 클리너 탭 메인/보조 버튼 배치, 권한 미허용 안내 대화상자 → 「권한 설정 열기」 → 브린가드 ‘모든 파일 액세스’ 허용 후 복귀 자동 시작, 진행 파일 수와 「중단」, 전체 폴더 결과 목록 · 선택 삭제 · 실패 건수 표시, Android/data · Android/obb · 숨김 폴더 제외, 권한 설정 5번째 행과 N/5 갱신, Android 10 이하 저장소 읽기 폴백(기기 없음). 이 환경엔 기기가 없어 단위 테스트 · 리소스 · APK 정적으로만 확인했다.

> **Google Play 심사용 메모**: `MANAGE_EXTERNAL_STORAGE`(모든 파일 액세스)는 정식 스토어 등록 시 Play Console 권한 선언서(All files access permission declaration) 제출이 필요합니다.

## V6.5에서 바뀐 점 (권한 흐름 · 온보딩 전면 개편)

실기기 권한 감사(`work/bringuard/v64_permission_audit.md` — 브린폰 SM-A336N · Android 16)에서 재현된 “권한 설정이 잘 안 된다”의 원인을 모두 고치고 온보딩 UI를 리스트형으로 바꿨다. `치료`→`보호` 3곳은 대표님 확인 대기라 이번에도 그대로 두었다.

1. **P1-1 설정 → 「권한 설정」이 대화상자 뒤에 가려지던 문제** — `showSettingsDialog()`가 `AlertDialog`를 변수(`settingsDialog`)에 담아, 「권한 설정」을 누르면 `settingsDialog?.dismiss()`로 먼저 닫고 `onboardingFromSettings = true` 뒤 `showScreen(Screen.ONBOARDING)`으로 넘어간다. 설정에서 열면 상단이 `설정 › 권한 설정` / **“권한 설정”**, 처음 실행이면 `처음 시작 › 권한 설정` / **“권한 안내”**, 하단 버튼은 설정에서 열었을 때 「닫기」 하나다. 설정 버튼 라벨도 `권한 안내 다시 보기` → **`권한 설정`**으로 짧게 바꿨다.
2. **P1-2 `READ_SMS` 영구 거부 무반응 → 상태 머신** — `engine/GuardianOnboarding.kt`에 `PermState { GRANTED, REQUESTABLE, PERMANENT, RESTRICTED }`와 `runtimeState()` · `settingsOnlyState()` · `stateFor()`를 추가했다. 요청을 launch하기 전에 `filecheck_perm` SharedPreferences(`perm_asked_<key>`)에 `asked`를 저장하고 `shouldShowRequestPermissionRationale`과 조합해 요청 전·1차 거부(REQUESTABLE)와 2차 거부(PERMANENT)를 구분한다. 2차 거부 즉시 `onOnboardingPermResult()`가 토스트 **“앱 설정에서 허용하실 수 있습니다.”**를 띄우고 배지가 앰버 **「설정 열기」**로 바뀌며(`onPermRowClicked` → `showPermBlockedDialog`), 탭하면 `ACTION_APPLICATION_DETAILS_SETTINGS`(앱 정보)로 이동한다. 결과 화면 `skippedSmsPermLauncher` · 최근 문자 `smsPermLauncher`도 거부되면 토스트 대신 `onSmsPermissionDenied()` 대화상자(「앱 정보 열기」)를 보여 준다.
3. **P1-3 Android 13+ 사이드로딩 ‘제한된 설정’ 안내** — 영구 거부 대화상자와 설정에서 돌아온 뒤 `RESTRICTED` 행에 **“오른쪽 위 ⋮ → ‘제한된 설정 허용’을 먼저 누르신 뒤 허용해 주세요.”** 한 줄 안내 + **「앱 정보 열기」** 버튼(`openPermAppDetails` · `ACTION_APPLICATION_DETAILS_SETTINGS`)을 보여 준다. 설정 화면을 열었다 돌아왔는지는 `perm_settings_<key>` 플래그로 판별한다(`runtimeState(settingsOpened=true)` → RESTRICTED, `settingsOnlyState(settingsOpened=true)` → RESTRICTED).
4. **P1-4 온보딩 리스트형 전면 개편** — 카드 5장을 헤더(`기본 보호를 준비합니다` · `허용한 항목 N/4` · 진행 막대 · `허용하지 않으셔도 기본 검사는 바로 사용하실 수 있습니다.`)와 **권한 행 4개**(① 알림 `POST_NOTIFICATIONS` ② 문자 읽기 `READ_SMS` ③ 알림 접근 `NotificationListenerService` ④ 사용 정보 접근 `PACKAGE_USAGE_STATS`)로 바꿨다. 각 행은 제목 + 한 줄 설명 + 오른쪽 배지(`✓ 허용됨` 초록 / `허용` / `설정 열기` 앰버) + **ⓘ** 정보 버튼(긴 설명은 짧은 대화상자로 분리), `RESTRICTED`이면 안내와 「앱 정보 열기」가 행 아래에 나타난다. 하단 CTA `[나중에 설정하기][시작하기]`는 `onboardingCtaBar`로 스크롤 밖에 고정했고, 권한 없이 되는 기능은 footer 한 줄(`권한 없이 동작합니다: 어플 검사 · 폴더 정리 · 주기 백그라운드 검사`)로만 표시한다. 알림 접근은 API 30+에서 `ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS` + `EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME`(`SmsLinkListenerService`)으로 앱 전용 상세 화면을 바로 열고, 그 아래는 `ACTION_NOTIFICATION_LISTENER_SETTINGS` 목록으로 폴백한다. 온보딩에서 알림 접근을 허용해도 문자 감시 스위치는 자동으로 켜지 않는다(홈에서 들어온 흐름의 `pendingSmsSettings` 자동 ON은 그대로).
5. **P2-1 `onResume()` 즉시 갱신** — `onResume()`에 `if (currentScreen == Screen.ONBOARDING) refreshOnboardingStates()`를 추가해 시스템 설정에서 돌아오면 배지와 N/4·진행 막대가 바로 바뀐다. `onNotificationPermissionResult()`에서도 온보딩이면 갱신한다.
6. **P2-2 홈 정리** — 홈 ‘백그라운드 감시’ 카드(`homeWatchCard`)에 `tvHomeRealtimePermChip`(**“알림 권한 필요 · 허용”**)를 추가해 알림 권한이 없을 때만 보이고, 탭하면 요청·영구 거부 대화상자로 이어지게 했다(`requestNotifFromHomeChip` · `updateNotifPermChip`). 홈 ‘문자 감시’ 카드는 알림 접근이 없으면 두 단계 대화상자 대신 **한 번의 대화상자**에서 `설정 열기`로 바로 알림 접근 설정으로 간다(`showSmsWatchDialog` → `openSmsListenerSettingsFromHome`). 클리너 탭 안내 대화상자의 좌측 `닫기 / 닫기` 중복을 없애 `if (viewCleaner)`일 때만 중립 버튼「정리 화면 보기」를 붙인다.
7. **문구** — 새 문구는 모두 `~입니다/~습니다` 체. 사용자에게 보이는 긴 설명은 ⓘ 대화상자로 옮겼고, 목록 첫 줄은 한 줄 설명만 둔다. `치료`→`보호` 3곳은 대표님 확인 대기로 유지.
8. **버전 · 테스트** — `versionCode 12` / `versionName 6.5.0`(`app_version` 6.5.0). JVM 단위 테스트 **278개** 통과(264개 기준선에서 V64ContentTest 버전 검사 1개 제거 · `GuardianOnboardingTest` 12개로 개편 · 신규 `V65ContentTest` 9개 · `GuardianKirinAssetTest` 6.5.0 / versionCode 12 / `?v=65` 갱신). 서명 키(`debug.keystore`, SHA-256 `d9eb63cd…2466`) 그대로.
9. **실기기 확인 필요** — 첫 실행 온보딩 1화면(1080×2400 스크롤 없음), 설정 → 「권한 설정」 대화상자 닫힘, 문자 2차 거부 → 토스트·앰버 「설정 열기」, 사용 정보 접근 ‘제한된 설정’ 복귀 안내 + 「앱 정보 열기」, 알림 접근 허용 복귀 시 ✓·N/4 즉시 갱신, 홈 문자 감시 1단계 대화상자, 홈 백그라운드 감시 알림 권한 칩, 클리너 탭 대화상자 버튼 2개. 이 환경엔 기기가 없어 단위 테스트 · 리소스 · APK 정적으로만 확인했다.

## V6.4에서 바뀐 점 (브린폰 실기기 QA 결함 수정)

실기기 QA(`work/bringuard/v63_brinphone_qa_report.md`, 브린폰 SM-A336N · Android 16)에서 V6.3에 재현된 결함을 고쳤다. `치료`→`보호` 3곳은 대표님 확인 대기라 이번에도 그대로 두었다.

1. **P1-1 「설정」 버튼 100% 강제 종료 수정** — `MainActivity.showSettingsDialog()`의 `getString(R.string.link_phishing_version, ph.version, formatCount(ph.hosts.size))`가 `%2$d` 지정자에 `formatCount(...)` 문자열을 넘겨 `IllegalFormatConversionException: d != java.lang.String`이 났다. 문자열 리소스 `link_phishing_version`을 `"피싱 도메인 목록 %1$s · %2$s개"`로 고쳐 쉼표 구분 숫자(`formatCount`)를 그대로 받게 했다. 소스 전체의 `getString(R.string.이름, …)` 호출 지점마다 지정자 개수·타입·실제 `String.format` 실행을 검사하는 `FormatStringAuditTest`(4개)를 추가했다(같은 버그를 되돌리면 3개 테스트가 실패하는 것까지 확인). 전수 검사 결과 `%d`·`%x`·`%o` 자리에 문자열을 넘기는 다른 호출은 없었다.
2. **P1-2 / P2-1 / P2-3 결과 화면 목록 0높이 · 하단 버튼 가림 수정** — `activity_main.xml`의 `sectionResult`를 세로 `LinearLayout`으로 두고, `resultScroll`(`NestedScrollView`, `layout_height=0dp` · `weight=1`) 안에 헤더(`resultHeader`)·건너뜀 안내·필터 칩·목록(`rvResults`, `wrap_content` · `nestedScrollingEnabled=false` · `tvResultEmpty`를 담은 `FrameLayout`은 `minHeight=120dp`)을 넣어 함께 스크롤되게 했다. `내보내기 · 다시 검사 · 처음으로` 버튼 줄은 스크롤 밖 `resultActionBar`로 분리해 탭바 위에 항상 온전히 고정된다. `renderResult()`는 `resultScroll.scrollTo(0, 0)`으로 맨 위에서 시작한다. 목록이 다시 보이므로 로그 화면 안내(“다시 실행하시면 보실 수 있습니다”)도 사실과 맞아진다.
3. **P2-2 결과 화면 작은 키리니 탭 연결** — `ivResultKirini`에 `clickable`·터치 피드백을 주고 `setOnClickListener { onResultKiriniTapped() }` → `Anim.popIn(ivResultKirini)` 반짝 반응 뒤 `showKiriniRoom()`을 연다. 먹이를 준 뒤에는 `updateKiriniHome()`이 결과 화면의 작은 키리니 그림도 현재 성장 단계로 맞춘다.
4. **P2-4 홈 알약 ‘Wi-Fi · Wi-Fi 연결됨’ 중복 수정** — `WifiSecurityEvaluator.FALLBACK_WIFI_NAME`을 공개 상수로 두고 `GuardianMessages.pillWifiLine()`이 대체 이름일 때는 `Wi-Fi · ` 접두를 붙이지 않아 `"Wi-Fi 연결됨"` 한 번만 표시한다(실제 SSID는 예전처럼 `"Wi-Fi · Home_5G"`).
5. **P2-5 ‘문자 감시’ 대화상자 중립 버튼 라벨** — `sms_watch_dialog_scan`을 `"문자 감시"` → **`"문자 감시 화면 보기"`**로 바꿔 제목과 겹치지 않고 하는 일이 드러나게 했다.
6. **P3-1 온보딩 허용 뒤 버튼 문구** — `GuardianOnboarding.actionLabel(permission, granted)`을 추가해 허용 전에는 `알림 허용하기` · `문자 허용하기`, 허용 후에는 **`알림 허용됨` · `문자 허용됨`**으로 바뀌고 버튼을 비활성화한다(`refreshOnboardingStates()`).
7. **P3-2 클리너 탭 진입 안내 통일** — 클리너 탭의 `btnCleanerPick`(「폴더 골라 정리 후보 찾기」)도 홈 ‘정리’ 카드와 같은 `showCleanerPickIntro(viewCleaner = false)` 설명 대화상자를 거친 뒤 폴더 선택기를 연다.
8. **버전 · 테스트** — `versionCode 11` / `versionName 6.4.0`(`app_version` 6.4.0). JVM 단위 테스트 **264개** 통과(V6.3 251개 + V6.4 신규 13개: `FormatStringAuditTest` 4 · `V64ContentTest` 7 · `GuardianOnboardingTest` +1 · `GuardianMessagesTest` +1, `GuardianKirinAssetTest`는 6.4.0 / versionCode 11 / `?v=64`로 갱신). 서명 키(`debug.keystore`, SHA-256 `d9eb63cd…2466`) · 패키지명 · 앱 이름은 그대로라 V6.3 위에 덮어 설치된다.
9. **실기기 확인 필요** — 「설정」 대화상자 전체 항목 표시, 결과 화면 스크롤·하단 버튼 노출, 작은 키리니 탭 → 키리니 방, 홈 Wi-Fi 문구, 문자 감시 대화상자 라벨, 온보딩 허용 후 버튼 문구, 클리너 탭 설명 대화상자. 이 환경엔 기기가 없어 단위 테스트 · 리소스 · APK 정적으로만 확인했다.

## V6.3에서 바뀐 점 (키리니 키우기 · 권한 온보딩 · 백그라운드 감시)

1. **가디언 키리니 키우기(성장 · 먹이 · 가챠)** — `engine/KiriniGrowth.kt` · `platform/KiriniPrefs.kt`(SharedPreferences `filecheck_kirini`, 서버 없음 · 유지비 0원).
   - 3단계 그림: 베이비(`drawable-nodpi/guardian_kirin_baby.png`) → 청년기(`guardian_kirin_youth.png`) → 어른(`guardian_kirin_badge.png`). 앞의 두 장은 `downloads/bringuard_kirin_baby.png` · `downloads/bringuard_kirin_youth.png`에서 흰 배경을 제거하고 가운데로 맞춘 1024×1024 RGBA PNG다(`GuardianKirinArt.resFor(stage)` · `GuardianHeroView.setStage()`).
   - **레벨 숫자 · 등급명은 표시하지 않는다**. 화면 문구는 `성장 중` 하나와 숫자 없는 성장 막대(`progressKirini` · `progress_bar` Drawable)뿐이다. 홈 히어로 카드 아래에 `성장 중 · 먹이 N개`를 작게 표시하고, 히어로를 누르면 반짝·바운스 반응과 안심 한 줄(`KiriniGrowth.REASSURE_LINES`) 뒤 **키리니 방**(대화상자)이 열린다.
   - 먹이 지급(중복 파밍 방지 적용): 전체 검사 완료 **보통 먹이 3개 — 하루 1회**(`lastFullGrantDay`, 같은 날 다시 하면 0개 · `MSG_ALREADY_TODAY`) / 부분 검사 완료 **1개 — 하루 1회**(전체 검사를 한 날엔 따로 지급 안 함) / 실시간 감시 유지 **24시간마다 1개**(감시를 끄면 타이머 초기화, `tickWatch`). 지급 결과는 결과 화면의 `tvFoodGrant` 한 줄로만 보여 준다.
   - **가챠**: 위협 0으로 깨끗하게 끝난 검사에 먹이를 지급할 때만 `GOLDEN_CHANCE = 0.10f` 확률로 **황금 먹이 1개**가 함께 나온다(검사마다 한 번만 굴려 재시도 파밍 방지). 황금 먹이 1개 = 5칸(보통 1개 = 1칸 · 단계당 10칸, 2단계). 확률·수치는 화면에 적지 않고 `"어! 오늘은 큰 먹이가 나왔습니다!"` 문구와 반짝 연출로만 보여 준다. 유료 상자·과금 없음.
   - 뮤린 3D 루프 `downloads/kirini-loop.webp`(720×720 · 3초 · 1,984,574B)를 `assets/guardian3d/idle/loop.webp`에 넣었다. 어른 단계에서만 3D 루프를 그리고 베이비·청년기는 단계별 그림 + 예비 연출로 그린다(어른 그림의 눈 좌표인 `EYES`로 다른 단계에서 깜빡이지 않도록 `hasBlink(stage)`).
2. **홈 · 기능 안내 보강** — 홈 원형 버튼 아래에 말풍선 · 한 줄 설명을 두고(순서 변경), `정리` · `문자 감시` 카드에 하는 일을 `~입니다` 체 한 줄로 적었다(`home_btn_cleaner_sub` · `home_btn_sms_desc`). 홈에 **마지막 검사 시각 · 안전하게 지킨 기간(일)**(`tvHomeMeta` · `KiriniGrowth.safeDays`)을 작게 보여 준다. `정리`는 SAF 선택기로 바로 넘기지 않고 설명 대화상자(`cleaner_pick_intro_*`) 뒤 「폴더 고르기」로 이어지며, `문자 감시`도 알림 접근 설정으로 가기 전에 필요한 이유를 먼저 설명한다(`sms_need_access_*`) — 돌아오면 `onResume`에서 상태를 자동 갱신한다.
3. **첫 설치 · 첫 실행 권한 온보딩** — `engine/GuardianOnboarding.kt` · `platform/OnboardingPrefs.kt`(플래그 `filecheck_onboarding/done`). `sectionOnboarding`을 `MainActivity.buildOnboarding()`이 카드로 채운다: 어플 검사(권한 없음) · 알림(POST_NOTIFICATIONS) · 문자 감시(READ_SMS, `read_sms_rationale` 문구를 실제로 사용) · 정리·파일 접근(SAF로 고른 폴더만, 저장소 권한 요청 없음) · 실시간 감시·백그라운드 검사 설명. 허용하지 않거나 「나중에 설정하기」 · 뒤로가기를 눌러도 플래그를 저장하고 `나중에 설정에서 다시 허용하실 수 있습니다` 안내와 함께 홈으로 넘어간다. 설정 → `권한 안내 다시 보기`로 언제든 재요청 가능.
4. **백그라운드 검사 · 실시간 감시 강화** —
   - 홈에 **백그라운드 감시 카드**(`switchHomeRealtime` · `switchHomePeriodic` · 상태 문구)로 실시간 감시를 바로 켜고 끌 수 있다. `RealtimeWatchService.isRunning`으로 실제 포그라운드 서비스 상태를 함께 보고(`BackgroundWatch.realtimeLine`), 설정만 켜지고 서비스가 없으면 `켜는 중입니다…`로 표시한다. `onResume`의 `syncBackgroundState()`가 `realtimeEnabled && !isRunning`일 때 서비스를 다시 시작한다.
   - `platform/BootReceiver.kt` + `RECEIVE_BOOT_COMPLETED`: 재부팅(`BOOT_COMPLETED` · `LOCKED_BOOT_COMPLETED`)과 앱 업데이트(`MY_PACKAGE_REPLACED`) 뒤 **사용자가 켜 둔** 실시간 감시 · 주기 검사만 다시 연결한다.
   - **WorkManager 하루 1회 주기 백그라운드 검사** — `platform/PeriodicScanWorker.kt` · `platform/BackgroundScan.kt`(`androidx.work:work-runtime-ktx:2.9.0`, 24시간 주기 · `setRequiresBatteryNotLow(true)` · `ExistingPeriodicWorkPolicy.UPDATE`). 어플 목록과 설치된 APK 해시를 알려진 악성코드 목록과 대조하고, 결과를 `WatchPrefs` · `GuardianHistoryStore` · 마지막 검사 요약에 기록하며, 확인할 항목이 있을 때만 알림 채널 `주기 검사 결과`(`CHANNEL_SCAN_RESULT` · `Notifications.postScanResult`)로 알린다. 토글은 홈 카드와 로그 감시 카드(`switchPeriodicWatch`) 둘 다 있다.
   - 화면에 OS 제약을 정직하게 적는다(`home_watch_note` · `bg_limit_note` · `BackgroundWatch.OS_NOTE`): 안드로이드 절전·배터리 최적화·배터리 부족·강제 종료 상태에서는 주기 검사가 늦어지거나 건너뛸 수 있다.
5. **사용자 관점 후기(`review_bringuard_v62_user_feedback.md`) 반영** — 첫 「전체 검사」에서 건너뛴 단계(APK · 문자)가 있으면 결과 화면에 이유와 함께 「APK 파일 고르기」 · 「문자 권한 주기」 바로가기를 둔다(`buildSkippedActions` · `askReadSmsFromResult` — 권한을 허용하면 곧바로 전체 검사 재시작). 결과 화면에 작은 키리니(`ivResultKirini`)를 두고, ‘로그 보기’에 **마지막 검사** 카드(`LastScanSummary` · `LastScanCodec` · `OnboardingPrefs.lastResultJson` — 건수 + 어떤 항목이었는지)를 저장해 말풍선 안내(`‘로그 보기’의 ‘마지막 검사’`)와 실제 동선을 맞췄다. ‘활동 · 로그’ 상단에 **← 홈** 뒤로가기와 현재 위치(`홈 › 활동 · 로그`), 용어를 **「문자 감시」**로 통일(`문자 링크 감시` · `문자 검사` 제거). 히어로 272→176dp · 원형 버튼 208/172→176/148dp로 줄이고 말풍선을 버튼 아래로 옮겨 작은 폰 첫 화면 안에 핵심 버튼이 들어오게 했다.
6. **문구** — 새 문구는 모두 `~입니다/~습니다` 체. 키린 V3.1의 **`치료`→`보호` 복원은 대표님 확인 대기**라 이번에도 건드리지 않았다(`dash_heal_note` · `heal_scanning` · `HEAL_FINISHING` 그대로, 테스트로 고정).
7. **버전 · 테스트** — `versionCode 10` / `versionName 6.3.0`(`app_version` 6.3.0). JVM 단위 테스트 **251개** 통과(V6.2 210개 + V6.3 신규 41개: `KiriniGrowthTest` 13 · `GuardianOnboardingTest` 5 · `BackgroundWatchTest` 8 · `LastScanTest` 4 · `V63ContentTest` 11, `GuardianKirinAssetTest` 버전·설치 페이지 갱신 포함). 서명 키(`debug.keystore`, SHA-256 `d9eb63cd…2466`) · 패키지명 · 앱 이름은 그대로라 V6.2 위에 덮어 설치된다.
8. **실기기 확인 필요** — 베이비·청년기 그림의 투명 배경 처리와 단계 전환, 어른 단계 3D 루프(Animated WebP, Android 9+) 재생, 키리니 방 먹이 주기·가챠 문구·반짝 연출, 작은 폰(720×1600)에서 첫 화면에 원형 「전체 검사」 버튼이 보이는지, 첫 실행 온보딩 권한 허용·거부 후 홈 진입, 재부팅 직후 실시간 감시 재시작과 주기 검사 실행 시각(삼성 절전 정책 포함), 문자 감시 설정 이동 후 상태 갱신. 이 환경엔 기기가 없어 단위 테스트 · 리소스 · APK 정적으로만 확인했다.

## V6.2에서 바뀐 점 (공식 마스코트 가디언 키리니 적용)

1. **마스코트를 가디언 키리니로 교체** — 대표님이 확정한 공식 마스코트 **가디언 키리니**(전설의 동물 기린 기반 · 초록 갈기 · 날개 · 이마의 뿔 · 가슴의 B 방패 엠블럼, 원본 `downloads/bringuard_kirin_clean.png` 1024×1024)를 흰 배경에서 **배경 투명 PNG**(`drawable-nodpi/guardian_kirin_badge.png` · 1024×1024, 캐릭터를 화면 가운데로 재정렬)로 다듬어 기존 히어로 그림(`guardian_robot_dog_badge.jpg`, 삭제)을 대체했다. 설치 페이지 그림도 `docs/kirin_badge.png`(440×440) · `docs/bringuard_banner.jpg`(960×960 — 가디언 키리니 + `BRINGUARD` · `MOBILE SECURITY` 워드마크)로 새로 만들었다.
2. **코드 이름 정리** — `GuardianDogArt` → `GuardianKirinArt`(`ui/GuardianHeroView.kt`). 눈 깜빡임 좌표는 가디언 키리니의 두 눈(1024 기준 왼쪽 458,326 · 오른쪽 586,349 픽셀)에 맞춰 `EYES` = `(0.4472, 0.3187, 0.0500, 0.0480)` · `(0.5727, 0.3413, 0.0300, 0.0410)`으로 다시 계산했고, 눈꺼풀 색은 바이저 남회색 대신 눈가의 밝은 털색(`#F0EDF3`)을 쓴다. 반짝이 영역(`SPARKLE_*`)은 가슴의 B 방패 · 앞발 위(`0.41, 0.70, rx 0.27, ry 0.29`)로 옮겼다. 진동식 흔들기 없이 기존 사인 곡선 루프(`GuardianAnimSpec`)는 그대로다.
3. **문구를 가디언 키리니로 통일** — `GuardianMessages`(`GUARDIAN_NAME` · 말풍선 · 보호 상태 배지 · 검사 중 문구)와 `strings.xml`(`speech_default` · `hero_kirin_desc` · `heal_badge_desc` · `heal_scanning` · `sms_warning_guardian`), `GuardianTheme` 요약에서 ‘로봇 강아지 · 로봇 가디언 · 램프의 요정’ 표현을 모두 **가디언 키리니**로 정리했다(`~입니다/~습니다` 체 유지). 키린 V3.1의 `치료`→`보호` 문구 복원은 대표님 확인 전이라 이번에도 건드리지 않았다.
4. **3D 에셋 교체 지점 유지** — `assets/guardian3d/idle/loop.webp` 등 교체 지점(`Guardian3dAssetSpec`)은 바꾸지 않았다. 뮤린이 가디언 키리니 기준 3D 루프를 넣으면 코드 변경 없이 그대로 재생된다.
5. **버전 · 테스트** — `versionCode 9` / `versionName 6.2.0`(`app_version` 6.2.0). JVM 단위 테스트 **210개** 통과(기존 201개 중 그림 좌표 테스트 4개를 `GuardianKirinArtTest` 5개로 갱신 + 신규 `GuardianKirinAssetTest` 8개 — 투명 PNG 크기 · 귀퉁이 투명도 · 눈 좌표가 실제 눈동자 위인지 · 반짝이 위치 · 옛 마스코트 문구 잔존 검사 · 버전 6.2.0 · 설치 페이지). 서명 키(`debug.keystore`, SHA-256 `d9eb63cd…2466`) · 패키지명 · 앱 이름은 그대로라 V6.1 위에 덮어 설치된다.
6. **실기기 확인 필요** — 흰 카드 위 투명 PNG의 초록 갈기·날개 가장자리 처리, 가디언 키리니 눈 깜빡임 위치·자연스러움(시뮬레이션으로만 확인), 반짝이·발광 대비(테마 4종). 이 환경엔 기기가 없어 단위 테스트 · 리소스 정적으로만 확인했다.

## V6.1에서 바뀐 점 (가디언 강아지 시안 B 즉시 적용)

1. **가디언 그림을 시안 B로 교체** — 램프의 요정 그림 대신, 대표님이 고르신 **시안 B**(`downloads/bringuard_v7_dog_b.png`) — 네 발로 서서 큰 빛나는 방패를 앞에 세우고 발밑 스마트폰 위로 방패 빛이 번지는 흰색 로봇 강아지 — 를 앱 히어로 그림(`drawable-nodpi/guardian_robot_dog_badge.jpg` · 1024×1024, V6 440×440에서 해상도 상향)과 설치 페이지(`docs/robot_dog_badge.jpg` · `docs/bringuard_banner.jpg`)에 반영했다. `GuardianDogArt.RES_ID` · `GuardianHeroView` 구조는 그대로다.
2. **눈 깜빡임 좌표·크기 재조정** — 시안 B 바이저의 두 눈(1024 기준 왼쪽 377,266 · 오른쪽 476,266 픽셀 부근)에 맞춰 `GuardianDogArt.EYES`를 `(0.3680, 0.2600, 0.0215, 0.0215)` · `(0.4651, 0.2600, 0.0258, 0.0258)`로 다시 계산했다. 눈꺼풀 색(`LID_COLOR` `#374A5A`)은 시안 B 바이저와 같은 톤이다. 반짝이 영역(`SPARKLE_*`)도 얼굴을 가리지 않도록 방패·스마트폰 빛 위(`0.42, 0.62, rx 0.26, ry 0.30`)로 옮겼다.
3. **3D 에셋 교체 지점 유지** — `assets/guardian3d/idle/loop.webp`(뮤린 제작 중) 등 교체 지점은 바꾸지 않았다. 에셋이 들어오면 코드 변경 없이 그대로 재생된다.
4. **버전 · 테스트** — `versionCode 8` / `versionName 6.1.0`(`app_version` 6.1.0). JVM 단위 테스트 **201개**(V6 197개 + V6.1 신규 4개: `GuardianDogArtTest` — 눈 좌표가 그림 안·바이저 높이에 있는지, 좌우 눈 순서·높이, 눈꺼풀 색, 반짝이 영역이 눈 아래에 있는지). 서명 키(`debug.keystore`, SHA-256 `d9eb63cd…2466`) · 패키지명 · 앱 이름은 그대로라 V6 위에 덮어 설치된다.
5. **문구** — `~입니다/~습니다` 체 유지. 키린의 V3.1 문구 복원(`치료`→`보호`)은 보류 상태라 이번에도 건드리지 않았다. 앱의 "램프의 요정 로봇 가디언" 문구도 시안 B 그림과 함께 바꾸지 않고 그대로 두었다.
6. **실기기 확인 필요** — 새 그림에서의 눈 깜빡임 위치·자연스러움, 반짝이·발광 대비(테마 4종), 그림 해상도(1024) 체감. 이 환경엔 기기가 없어 단위 테스트 · 리소스 정적으로만 확인했다.

## V6에서 바뀐 점 (심플 UI 전면 재설계 + 강아지 가디언 애니메이션)

0. **홈 화면 — 버튼 세 개만** — 흰색 로봇 강아지 가디언(램프의 요정 지니) 히어로 아래에 **가운데 큰 원형 `전체 검사` 버튼** 하나와 보조 버튼 두 개(`정리` → 클리너, `문자 감시` → 상태 표시 · 누르면 켜기/끄기 · 문자 검사 대화상자)만 둔다. V5의 2×2 타일 · 토글 · 7일 차트 · Wi-Fi 카드 · 보호 메달 · 오늘의 활동 · 저장공간은 홈에서 모두 내렸다. 상단에는 상태 알약(`보호 중입니다` / `주의가 필요합니다` / `검사가 필요합니다` + 실제 Wi-Fi 이름·암호화 배지)과 말풍선만 남긴다.
1. **「로그 보기」 한 번으로 들어가는 활동 · 로그 화면** — 상단 바의 `로그 보기`를 누르면 개별 검사(`어플 검사` · `APK 검사` · `문자 검사`), 보호 메달, 최근 7일 막대그래프, 오늘의 활동, Wi-Fi 암호화 점검(`지금 점검`), 감시 설정(실시간 감시 · 문자 링크 감시), 저장공간, 악성코드 목록 · 진단(tvSig*)을 한 화면에 모아 보여 준다.
2. **하단 탭 3개 — 홈 · 클리너 · 파일.** V5의 `백신` 탭(sectionStart)은 없앴고 그 안의 개별 검사 · 감시 토글 · 목록 상태는 활동 · 로그 화면으로 옮겼다.
3. **강아지 가디언 하나로 단순화** — 사람 캐릭터(차니 · 라니) 선택과 상단 캐릭터 칩을 없앴다. 홈 히어로와 검사 중 화면 모두 흰색 로봇 강아지가 스마트폰(램프)에서 빛줄기와 함께 솟아오르는 그림(`drawable-nodpi/guardian_robot_dog_badge.jpg`; V6.1에서 시안 B로 교체) 하나로 통일했다(`ui/GuardianHeroView.kt` · `GuardianDogArt`). `GuardianProfile.kt` · `CharacterPrefs`와 사람 캐릭터 테스트는 지웠고, 테마 4종(`GuardianTheme.kt` · `ThemePrefs`)은 그대로다.
4. **진짜 애니메이션으로 교체(진동 금지)** — V5의 등간격 상하 진동(1400ms 왕복 ObjectAnimator)을 버리고 `GuardianHeroView` + `GuardianAnimSpec.kt`가 **서로 다른 주기의 완만한 사인 곡선**으로 그린다.
   - 대기(IDLE): 호흡 3.6초(scaleY ±1.6% · scaleX ∓0.6%) · 떠오름 2.9초(±5dp) · 좌우 기울기 5.2초(±0.7°) · 눈 깜빡임 4.4초마다 0.26초 · 발광 펄스 3.2초 · 반짝이 7개(2.8~3.9초, 위상 제각각).
   - 검사 중(SCAN): 호흡 2.4초 · 떠오름 1.9초(±8dp) · 발광 1.3초 · 눈 깜빡임 3.0초 · 스캔 호 두 가닥이 46°/초로 반대 방향 회전.
   - 완료(DONE): 결과 화면에서 홈으로 돌아올 때 한 번 반갑게 뛰는 동작(1.1초 · 16dp hop · 6% pop · 반짝이 링) 뒤 대기로 복귀(`playDone`).
   - 로봇 강아지 눈(바이저) 위치를 그림 기준 정규화 좌표로 계산해(`GuardianDogArt.EYES`) 눈꺼풀을 바이저 색으로 위에서 아래로 부드럽게 내렸다 올린다. View 한 개 + 1초 ValueAnimator 하나로 그리며 화면이 가려지면 스스로 멈춘다(배터리 · 메모리 부담 최소, 새 라이브러리 없음).
5. **뮤린 3D 렌더링 에셋 교체 지점** — ① `assets/guardian3d/<state>/frame_000.webp …` + 선택 `meta.json`(`{"fps":24,"frames":48,"loop":true}`) 프레임 시퀀스, 또는 ② 한 파일짜리 애니메이션 `assets/guardian3d/<state>/loop.webp`(Animated WebP) · `loop.png`(APNG)을 읽는다(②는 Android 9+ / API 28+ `ImageDecoder` → `AnimatedImageDrawable`). 둘 중 하나가 있으면 `GuardianHeroView`가 예비 ValueAnimator 연출 대신 그것을 그대로 재생한다. `<state>`는 `idle` · `scan` · `done`(=`GuardianAnimState.assetKey`)이며 경로 · 규칙 · 메타 파싱은 `engine/Guardian3dAssetSpec.kt` 한 곳에 모여 있다. 에셋이 없으면 자동으로 예비 연출이 돈다(`scan` · `done` 에셋이 없으면 `idle` 에셋으로 대체, 그것도 없으면 예비 연출).
6. **문구** — `~입니다/~습니다` 체 유지. 안내 문구를 `전체 검사` 버튼 · `로그 보기` 기준으로 맞췄다(`GuardianMessages.kt` · `ActivityTimeline.emptyMessage`). VPN 서버 · 유료 유출 DB 없음(0원 원칙 유지).
7. **버전 · 테스트** — `versionCode 7` / `versionName 6.0.0`. JVM 단위 테스트 **197개**(V5 182개에서 사람 캐릭터 테스트 8개 정리 → 176 + V6 신규 21개: GuardianAnimSpec 11 · Guardian3dAssetSpec 10). 서명 키(`debug.keystore`, SHA-256 `d9eb63cd…2466`) · 패키지명 · 앱 이름 · 초록 방패 앱 아이콘은 그대로라 V5 위에 덮어 설치된다.
8. **실기기 확인 필요** — 히어로 애니메이션의 실제 프레임 부드러움과 눈 깜빡임 위치(그림 좌표 기준), 테마별 발광 · 반짝이 대비, 원형 검사 버튼 크기, 활동 · 로그 화면 스크롤, Wi-Fi SSID · 보안 방식(Android 12+ `WifiInfo.currentSecurityType`), SAF 폴더 선택 · 삭제, 사용 정보 접근, 실제 어플 · APK 해시 검사, 문자 알림 접근. 이 환경엔 기기가 없어 단위 테스트 · 리소스 정적으로만 확인했다.

## V5에서 바뀐 점 (Phone Guardian × Avast + 램프의 요정 로봇 가디언)

0. **가디언 캐릭터 선택** — 남자 **차니**(기본)와 여자 **라니** 중에서 홈 화면 가디언을 고른다(`GuardianProfile.kt` · `CharacterPrefs`; V6에서 제거 — 강아지 가디언 하나로 단순화). 상단 칩 또는 설정 대화상자에서 바로 바꾸며, 선탁은 기기 내부 SharedPreferences에만 저장된다. 두 캐릭터 모두 같은 흰색·슬레이트 회색 로봇 강아지 가디언과 함께 있다(`drawable-nodpi/guardian_chani_dog.jpg` · `guardian_rani_dog.jpg` · `guardian_robot_dog_badge.jpg`).
1. **테마 네 가지** — 기본 민트 · 다크 네이비(Avast 스타일) · 오렌지 · 스카이 블루(`GuardianTheme.kt` · `ThemePrefs`). 색은 `values/themes.xml`의 테마 속성(`g_*`)으로 정의해 레이아웃·드로어블·코드가 같은 색을 쓰며, 설정에서 바꾸면 앱 전체에 적용된다.
2. **홈 화면** — 상단 상태 알약(`보호 중입니다` / `주의가 필요합니다` / `검사가 필요합니다` + 실제 Wi-Fi 이름·암호화 배지), 가디언 말풍선, 차니/라니 + 로봇 가디언 히어로, `스마트 검사 실행` 주 버튼, 2×2 기능 타일(앱·파일 검사 · 문자 링크 감시 스위치 · Wi-Fi 암호화 점검 · 클리너), 보호 메달, 최근 7일 미니 막대그래프(`ScanTrendView`), `오늘의 활동` 타임라인, 저장공간 게이지.
3. **Wi-Fi 암호화 점검** — 기기 안에서 읽은 연결 정보만으로 평가한다(`WifiSecurityEvaluator.kt` · `WifiSecuritySource`). WPA2/WPA3·개방형/WEP·확인 불가를 구분하고, SSID를 읽지 못하면 `Wi-Fi 연결됨`으로 표시한다. ACCESS_WIFI_STATE · ACCESS_NETWORK_STATE 일반 권한만 추가했다. **VPN 서버·유료 유출 DB 없음** — VPN 보호를 제공한다고 안내하지 않는다.
4. **보호 메달** — 기기에 저장된 실제 검사 횟수 · 첫 검사 이후 날짜만으로 브론즈 → 실버(검사 3회 · 3일) → 골드(검사 7회 · 7일)를 계산한다(`ProtectionMedal.kt`). `검사 1/3회 · 첫 검사 후 0/3일`처럼 실제 진행만 보여 준다.
5. **최근 7일 막대그래프 · 오늘의 활동** — `GuardianHistoryCodec`으로 기기에만 저장하는 하루 단위 검사/감지 기록과 활동 이벤트(최대 60건)를 `ScanTrendAggregator.kt` · `ActivityTimeline`으로 묶는다. 기록이 없으면 0 기준선만 그리며 감지 건수를 지어내지 않는다.
6. **치료하는 느낌의 검사 화면** — 진행 화면에 로봇 가디언 배지가 둥실 떠오르며 빛나는 애니메이션과 `로봇 가디언이 기기를 꼼꼼히 살피고 치료하는 중입니다.` 문구를 보여 준다. 항목을 발견하면 `의심 항목을 발견했습니다. 바로 정리하실 수 있습니다.`로 바뀐다.
7. **위험한 문자 링크 경고** — 피싱 목록 일치 · AI 추정 링크가 감지되면 Avast 스타일 큰 경고 대화상자(`위험한 문자 링크 감지`, 로봇 가디언 배지 포함)를 띄운다. 알림 제목도 `위험한 문자 링크 감지`로 바꿨다.
8. **버전 · 테스트** — `versionCode 6` / `versionName 5.0.0`. 단위 테스트 **182개**(기존 129 + V5 신규 53: GuardianProfile 8 · ProtectionMedal 9 · WifiSecurityEvaluator 10 · ScanTrendAggregator 7 · GuardianMessages 10 · GuardianActivity 9). 서명 키(`debug.keystore`, SHA-256 `d9eb63cd…2466`) · 패키지명 · 앱 이름 · 기존 초록 방패 앱 아이콘은 그대로라 V4 위에 덮어 설치된다.
9. **실기기 확인 필요** — 실제 Wi-Fi SSID·보안 방식(Android 12+ `WifiInfo.currentSecurityType`), SAF 폴더 선택·삭제, 사용 정보 접근, 실제 어플·APK 해시 검사, 문자 알림 접근, 테마별 글자 대비와 화면 배치. 이 환경엔 기기가 없어 단위 테스트·리소스 정적으로만 확인했다.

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
2. **주의** — 접근성 서비스가 켜진 어플(특히 접근성 + 문자·통화 권한 조합), 서명 정보 없는 APK, AI 보조 판정(오프라인 — 어플 권한·링크 도메인), 온라인 AI 추정(어플 메타데이터), 피싱 도메인 목록 일치 링크 · 링크 평판 조회(새 도메인·Safe Browsing·URLhaus) 단서가 있는 링크 · IP 주소로 연결되는 링크 · AI 추정 링크. **단정이 아니다.**
3. **확인 안 됨** — 그 밖의 항목.

LinkSanitizer 휴리스틱(단축 URL·IP 직접 호출·유사 도메인·APK 경로)과 TrustGuard 교차 확인은 **참고 근거**로만 표시하며 판정 단계를 올리지 않는다.

결과 맨 위 큰 제목: `확인된 위협 N개` / `확인된 위협 없음` / `검사 못 함`. 해시 일치가 없으면 언제나 `확인된 위협 없음`이 맨 앞에 온다.

## 목록(무료 공개 소스)

| 목록 | 스키마 | 파일 | 출처 | 갱신 |
| --- | --- | --- | --- | --- |
| 악성코드 SHA-256 | `brinworks.signatures/1` | `signatures.json` | [malicious-hash (MIT)](https://github.com/romainmarcoux/malicious-hash) — 192,145건(`-aa`·`-ab` 부품 합침) · [blackpot.io threat feed (CC0-1.0)](https://blackpot.io/threat-feed) — 13,485건 · [TweetFeed SHA-256 blocklist (CC0-1.0)](https://tweetfeed.live/feeds/) — 1,058건 → 중복 제거 **206,041건** (13.8MB) | 앱 시작 시 하루 한 번 HTTPS, `tools/update_signatures.py` |
| 피싱 도메인 | `brinworks.phishing/1` | `phishing.json` | [OpenPhish free feed](https://openphish.com/feed.txt) — 239 · URLhaus 악성 도메인([malware-filter 미러](https://gitlab.com/malware-filter/urlhaus-filter), CC0) — 3,055 · [Phishing Domains Blocklist](https://gitlab.com/malware-filter/phishing-filter)(OpenPhish·PhishTank·IPThreat, CC BY-SA 4.0) — 14,413 → 합본 **17,594개** (494KB) | 앱 내장 스냅샷 + 앱이 하루 한 번 GitHub Pages 미러 갱신(실패 시 OpenPhish 직접), `tools/update_phishing.py` |

- abuse.ch MalwareBazaar/ThreatFox/URLhaus 공식 API·내보내기는 2026-10-21부터 무료 Auth-Key가 필요해(401) 쓰지 않는다. ClamAV 서명 DB는 배포 CDN이 freshclam/cvdupdate 클라이언트만 허용해(스크립트 다운로드 403) 쓰지 않는다. VirusTotal API는 사용하지 않는다.
- 피싱 목록은 호스트 단위로만 저장한다(경로·쿼리·문자 내용 저장 없음). 공동 호스팅 최상위 도메인(`pages.dev` 등) 단독 항목은 오탐 방지를 위해 버린다. V8.0부터는 올바른 IPv4 주소 호스트도 목록에 넣는다(이전에는 앱이 IP 링크를 다루지 못해 버렸다).
- 라이선스: 합본 피싱 목록에는 CC BY-SA 4.0 필터(malware-filter phishing-filter)가 들어 있어 JSON의 `sources`·`license`에 출처를 적는다. `phishing.army`(개인 사용 한정)는 넣지 않았다.

## 온디바이스 AI 보조 판정 (V8.0 · 오프라인)

- 기기 안에 내장한 경량 로지스틱 회귀 모델 2개(`assets/ai/model_url_v1.json` 20,311 B · `model_apk_v1.json` 11,685 B)를 순수 Kotlin으로 추론한다. 네트워크·서버·요금 없음(유지비 0원).
- **URL 모델** — `LinkGuard`가 정제한 `host`·`path`만 입력(쿼리·문자 본문·발신번호 없음). 화이트리스트·피싱 목록 일치 링크에는 부르지 않는다. 기본 임계값 0.875032(검증 오탐률 0.5% 기준).
- **APK 권한 모델** — `AppRecord.requestedPermissions` 목록만 입력(패키지명·파일 내용 없음). 기본 임계값 0.946687. 시스템 앱·자사 서명·신뢰 게시자·신뢰 설치자·해시 일치·TrustGuard 신뢰 앱은 면제.
- 결과는 항상 **주의(AI 보조 판정 · 오프라인 추정)**이며 ‘확인된 위협’이 아니다. 근거 Top 3는 가중치×특징 기여도가 양(+)인 항목을 한국어 문장으로 보여 준다.
- 한계(정직한 고지): 내부 미등록 테스트 54,739건 AUC 0.808 · 기본 임계값 정밀도 96.2% / 재탐지율 27.6% / 오탐률 0.60%. 한국 실생활 정상 도메인 124건 오탐 0건. 한국 스미싱 외부 테스트 재탐지율 11.0%(단축 링크·앱 딥링크는 호스트 문자열 모델로 못 잡음). 유병률이 0.1%면 정밀도 약 4.4%로 떨어질 수 있다. APK 모델은 NATICUSdroid(2010~2019년 앱) 한계로 현대 권한(접근성·미디어 프로젝션·설치 요청 등)이 학습되지 않았다.
- 재현: `work/bringuard/ai_engine_v1_design.md` §3~§5, 학습 스크립트 `work/bringuard/ai_lab/`.

## AI 추정 (선택)

- 해시로 결론이 난 항목(일치)과 화이트리스트 도메인은 AI에 보내지 않는다.
- **어플 검사**: 접근성 사용 중인 어플의 메타데이터(패키지명·설치 경로 이름·서명 유무·최초 설치일·요청 권한·근거 코드)만 보낸다. 파일 경로는 보내지 않는다.
- **문자 링크**: 링크의 **호스트와 경로만** 보낸다. 쿼리스트링·발신번호·문자 본문은 보내지 않는다.
- AI 판정은 항상 **추정**이며 "위험/감염" 단정을 하지 않는다.
- 무료 한도 API 키만 사용한다(유료 가입 없음). 키는 기기 내부 SharedPreferences에만 저장한다. 키가 없거나 호출이 실패해도 규칙 판정만으로 끝까지 동작한다.
- 지원 제공자(무료 한도): Google Gemini API, Groq API, OpenRouter 무료 모델.
- 기본 모델(2026-12 기준): Gemini `gemini-3.5-flash-lite`, Groq `openai/gpt-oss-20b`, OpenRouter `openrouter/free`.

## 링크 평판 (V6.9 · 선택)

문자 링크가 화이트리스트·피싱 도메인 목록에 없을 때만, 회차당 최대 5개까지 세 가지 조회를 합니다. 하나라도 단서가 있으면 **주의(링크 평판)**로 보여 주며 ‘확인된 위협’으로 단정하지 않습니다.

| 조회 | 키 | 보내는 값 | 주의 조건 |
| --- | --- | --- | --- |
| 도메인 등록 나이(RDAP) | 불필요 (기본 켜짐) | 등록 도메인 이름 (`rdap.org/domain/{domain}`) | 등록한 지 30일 미만 |
| Google Safe Browsing v4 Lookup | 무료 API 키 (선택) | 호스트 + 정제된 경로 (쿼리스트링 제외) | `threatMatches` 일치 |
| abuse.ch URLhaus host 조회 | auth.abuse.ch 무료 Auth-Key (선택) | 호스트 | `query_status: is_malware` |

- 키는 설정 → 「링크 평판 설정」에서 넣고 기기 내부 SharedPreferences(`link_reputation`)에만 저장한다. 비어 있으면 해당 조회는 건너뛴다.
- 어느 조회든 시간 초과·오류면 조용히 null로 끝난다(오프라인 안전). 평판 단서가 붙은 링크는 AI 추정 호출을 건너뛴다.
- IP 주소 호스트는 RDAP 대상이 아니므로 조회하지 않는다.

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

- `MANAGE_EXTERNAL_STORAGE`(모든 파일 액세스)는 V6.6에서 클리너 전체 폴더 검사용으로 **선택 허용**이며, Android 10 이하만 `READ_EXTERNAL_STORAGE`로 폴백한다. APK·폴더는 여전히 SAF로 고른 것만 읽는다.
- `READ_SMS`는 문자 알림 감시에 필요하지 않다(알림 접근은 별도 권한). 문자 내용을 저장하거나 외부로 보내지 않는다.

## 화면 흐름

- **홈**: 상단 상태 알약(보호 상태 + 실제 Wi-Fi) · 말풍선 · 로봇 강아지 가디언 히어로(애니메이션) · 가운데 큰 원형 `전체 검사` 버튼 · 보조 버튼 `정리`(클리너) · `문자 감시`(상태 표시 — 누르면 켜기/끄기 · `문자 검사` 대화상자) · 상단 `로그 보기` · 하단 탭(홈 / 클리너 / 파일).
- **활동 · 로그**(상단 `로그 보기`): 개별 검사(어플 · APK · 문자) · 보호 메달 · 최근 7일 막대그래프 · 오늘의 활동 · Wi-Fi 암호화 점검 · 감시 설정 2개(실시간 감시 · 문자 링크 감시, 기본 꺼짐) · 저장공간 · 악성코드 목록 · 진단.
- **클리너**: 「정리 후보 찾기」(원클릭 전체 폴더 검사 · 모든 파일 액세스) · 「폴더 골라 정리 후보 찾기」(SAF) → 정리 후보(정크 · 중복) 목록 · 선택/전체 선택 · 고른 항목 삭제 / 미사용 앱 찾기(90일) · 앱 정보 · 제거.
- **파일**: 폴더 열어 파일 보기(폴더 이동 · 정렬 · 검색 · 선택/전체 선택 · 삭제) / 폴더 검사 / APK 검사.
- **진행 화면**: 로봇 강아지 가디언 검사 애니메이션(스캔 호 회전 · 빠른 호흡) · 단계 표시(예 `1/3 · 어플 검사`) · 큰 카운트 숫자 · 현재 대상 이름 · 경로 · 진행 바 · 발견 카드(최대 3) · 최근 항목 스트림(24줄) · `중단`.
- **결과 화면**: 고정 헤더(큰 제목, 설명, 담백한 한 줄, 큰 숫자, 요약 숫자, 단계별 요약 칩, 권한이 늘어난 앱 카드, 필터 탭) + 스크롤 목록(접기/펼치기) + `내보내기` / `다시 검사` / `처음으로`.

## 가디언 3D 에셋 교체 지점 (뮤린)

- 경로: `app/src/main/assets/guardian3d/<state>/` — `<state>`는 `idle` · `scan` · `done` (`GuardianAnimState.assetKey`)
- ① 프레임 시퀀스: `frame_000.webp`, `frame_001.webp`, … (`.png`도 허용, 투명 배경 권장, 최대 240프레임)
- ①-보조(선택): 같은 폴더의 `meta.json` — `{"fps":24,"frames":48,"loop":true}` (fps 1~60, 없으면 24)
- ② 한 파일짜리 애니메이션: `loop.webp`(Animated WebP) 또는 `loop.png`(APNG) — Android 9+(API 28+)에서 `ImageDecoder` → `AnimatedImageDrawable`로 재생. 뮤린 산출물(720×720 · 투명 · 3초 루프 · 24fps 72프레임 Animated WebP 1.4MB)을 `assets/guardian3d/idle/loop.webp`로 넣으면 그대로 동작합니다. ①과 ②가 모두 있으면 ①이 우선입니다.
- 코드 상수: `engine/Guardian3dAssetSpec.kt` (`ASSET_ROOT = "guardian3d"`, `FRAME_PREFIX = "frame_"`, `META_FILE = "meta.json"`, `EXT_WEBP` / `EXT_PNG`)
- 그리는 곳: `ui/GuardianHeroView.kt` — `resolve3d()` · `load3dFor()` · `loadAnimatedLoop()` · `onDraw()`. 프레임이 있으면 3D 시퀀스 재생(`isPlaying3dAsset == true`), 없으면 `GuardianAnimSpec.kt`의 예비 ValueAnimator 루프(호흡 · 떠오름 · 눈 깜빡임 · 스캔 호).
- `scan` · `done` 폴더가 없으면 `idle` 프레임으로 대체하고, `idle`도 없으면 예비 연출로 돈다.
- 예: 2~4초 루프는 24fps면 48~96프레임입니다. `idle` 폴더만 넣어도 홈 히어로가 그 시퀀스로 바뀝니다.

## 빌드·테스트

```bash
./gradlew testDebugUnitTest assembleDebug
# 산출물: app/build/outputs/apk/debug/app-debug.apk
```

- Kotlin, AGP 8.5.2, Gradle 8.9, compileSdk/targetSdk 34, minSdk 26, JDK 17.
- debug 서명은 저장소의 `debug.keystore`(공개용 Android debug key)를 사용한다.
- JVM 단위 테스트 **354개**(V8.0: 기존 336개 + `OnDeviceModelParityTest` 7개 · `V80ContentTest` 11개): **OnDeviceModelParityTest**(URL parity vector 196건 · APK 46건 score ≤ 0.0002, 모델 자산 크기·스키마·검증 거부, 예시 판정) · **V80ContentTest**(버전·docs, 정직한 표기, 모델 자산·로더, IP 호스트 링크 추출·규칙 주의, ON_DEVICE_CAUTION 순서·근거 Top 3·LISTED 불변, AppJudge 온디바이스 주의·자사 서명·신뢰 게시자·신뢰 설치자·해시 일치·시스템 앱 면제, 예외 시 표시 억제, 배선 검사) · V7.0 V70ContentTest(가족 알림 제거, SafeExemption 순수 로직, 결과 카드 예외 표시·해제, 경고 대화상자·차단 기록·실시간·주기 검사 적용, 설정 목록, 포지셔닝 문구, `치료` 문구 유지) · V6.9 V69ContentTest(해시 목록 확대 · 피싱 목록 합본 · 링크 평판 규칙 RDAP·Safe Browsing·URLhaus · 판정 우선순위 · 배선 · 개인정보) · V6.8 V68ContentTest(인트로 2단계 · 권한 5행 이유 · 피싱 차단 · 차단 기록 · 가족 알림 제거 · `치료` 문구 유지) · 그 밖의 V6.7 이하 테스트.
- V8.0 parity 최대 절대 오차 실측: URL 196건 **0.00004985** · APK 46건 **0.00004802**(허용 0.0002 이내, `expected_score`는 소수 4자리 반올림 값). flagged 일치 URL 25건 · APK 5건.

## 매일 자동 갱신 (GitHub Actions 템플릿)

`workflow/build-and-signatures.yml`이 하루 한 번: 악성코드 목록·피싱 목록 갱신 → 단위 테스트 + debug APK 빌드 → `docs/filecheck.apk`·`docs/filecheck.apk.sha256` 갱신 → 커밋.

> GitHub App 권한(`workflows`) 제약으로 이 파일은 저장소의 `.github/workflows/`에 직접 푸시할 수 없어 `workflow/build-and-signatures.yml`에 템플릿으로 두었다. GitHub 웹에서 `Add file → Create new file`로 경로 `.github/workflows/build-and-signatures.yml`을 만들고 이 파일 내용을 그대로 붙여넣으면 된다.
