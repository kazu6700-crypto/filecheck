# 백신온 (VACCINE ON) — 모바일 시큐리티

브린웍스(BRINWORKS) 안드로이드 앱. 패키지명 `com.brinworks.filecheck`.

폰 전체 저장소를 읽기 전용으로 훑어 **형식 단서**(파일 앞 4 KiB 매직 바이트 vs 확장자)와 **알려진 위협 해시 목록(SHA-256)** 대조 결과를 담백하게 보여 주고, 설치된 앱의 출처·요청 권한·접근성 서비스·서명 유무로 판정 근거를 만든다. 파일·앱을 삭제·격리·치료하지 않는다.

- 앱 이름/부제는 `app/src/main/res/values/strings.xml`의 `app_name` / `app_name_en` / `app_subtitle` 한 곳에서만 바꾼다.
- 표시 이름은 `백신온`, 부제는 `모바일 시큐리티`, 영문 표기는 `VACCINE ON`.
- 이 앱은 일반 백신 제품이 아니다. 화면에 "안전", "감염", "치료", "검사 완료" 같은 보장성·공포성 문구를 쓰지 않는다. "알려진 위협 N건 대조 · 미탐 가능 있음"을 항상 함께 표시한다.

## 설치 (GitHub Pages)

- 설치 페이지: https://kazu6700-crypto.github.io/filecheck/
- APK: https://kazu6700-crypto.github.io/filecheck/filecheck.apk
- 시그니처 목록: https://kazu6700-crypto.github.io/filecheck/signatures.json

## 검사 항목

### 1) 저장소 전체 파일
- 접근: `MANAGE_EXTERNAL_STORAGE`(API 30+) / `READ_EXTERNAL_STORAGE`(API 29 이하). 첫 화면에서 한 줄 설명 뒤 설정 화면으로 안내한다.
- 보조 옵션: 설정 → "특정 폴더만 검사" (SAF `ACTION_OPEN_DOCUMENT_TREE`). 첫 화면에는 노출하지 않는다.
- 형식 판별: 파일 앞 **4 KiB**만 읽어 PDF·PNG·JPEG·ZIP 계열(Office OOXML·APK·HWPX 단서 구분)·구형 Office/HWP(OLE2)·MP4·MP3·WEBP·GIF·PE·ELF 매직 바이트를 판별하고 확장자와 비교한다.
- 해시 대조: 파일 전체를 스트리밍으로 읽어 SHA-256을 계산해 시그니처 목록과 대조한다(파일당 200 MiB 이하, 내용은 저장·전송하지 않음).
- APK 서명: `.apk` 파일은 서명 블록(v2+)·v1 서명 파일의 **존재만** 확인한다(유효성 검증은 하지 않음).
- 한계: 항목(파일+폴더) 최대 50,000개, 깊이 64단계. `Android/data`, `Android/obb`는 시스템 제한 영역으로 건너뛰고 기록을 남긴다.
- 제외: 쓰기·삭제·이동 없음.

### 2) 설치 앱 (PackageManager 정보만)
- 출처(설치자), 최초 설치 시각, 요청 권한, 서명 유무, 접근성 서비스 선언/사용 여부, 다른 앱 위에 표시 권한.
- 판정 근거 예: 접근성 서비스 사용 중, 다른 앱 위에 표시 권한, 화면 캡처(MediaProjection) 권한, 문자·통화 권한 조합, 최근 30일 내 알 수 없는 출처 설치.
- 앱 내부 파일·APK 바이트는 읽지 않는다. 문자·통화 내용을 읽는 권한은 요구하지 않는다.
- 화면에 **보이스피싱 관련 점검**으로 묶어 보여 준다.

### 3) AI 추정 (선택)
- 해시로 결론이 난 항목(일치)은 AI에 보내지 않는다. 형식 불일치·서명 없는 APK·규칙상 걸린 앱의 **메타데이터만**(경로 제외: 파일 이름·확장자·크기·매직 종류, 앱은 패키지명·권한·출처·서명 유무·최초 설치 시각) 보내 "주의 + 한 줄 이유"를 받는다.
- AI 판정은 **추정**이며 "위험/감염" 단정을 하지 않는다.
- 무료 한도 API 키만 사용한다(유료 가입 없음). 키는 기기 내부 SharedPreferences에만 저장한다. 키가 없거나 호출이 실패해도 검사는 1·3단계 판정으로 끝까지 동작한다.
- 같은 메타데이터는 로컬 `ai_cache.json`에 결과를 저장해 다시 호출하지 않는다.
- 지원 제공자(무료 한도): Google Gemini API, Groq API, OpenRouter 무료 모델.
- 기본 모델(2026-12 기준, 설정에서 변경 가능): Gemini `gemini-3.5-flash-lite`, Groq `openai/gpt-oss-20b`, OpenRouter `openrouter/free`.

#### 무료 AI 경로 조사 메모 (2026-12-21 확인)

| 경로 | 비용 | 한도(확인된 값) | 비고 |
| --- | --- | --- | --- |
| Google Gemini API 무료 티어 | 무료(카드 불필요) | 모델별 RPM/TPM/RPD, AI Studio에서 프로젝트별 확인. 2026-10 사용자 보고로 Flash 모델당 **20 RPD** 수준. `gemini-2.0-flash`는 2026-06-01 종료, `gemini-2.5-flash`는 2026-12-01부터 3.5 Flash-Lite로 라우팅 | 무료 티어 입력은 제품 개선에 사용됨. 무료 모델 예: `gemini-3.5-flash-lite`, `gemini-3.1-flash-lite`, `gemini-3.8-flash` |
| Groq API 무료 티어 | 무료(카드 불필요) | `openai/gpt-oss-20b`·`gpt-oss-120b`·`qwen/qwen3.8-27b`: 약 30 RPM · 8,000 TPM · 200,000 TPD, RPD는 100~1,000(문서 변동). `llama-3.1-8b-instant` 등 Llama 계열은 2026-08-16 종료 | 가장 넉넉한 토큰 한도 |
| OpenRouter 무료 모델(`:free`, `openrouter/free`) | 무료 | 20 RPM · **50 RPD** (누적 $10 충전 시 1,000 RPD) | 제공자 풀에서 429가 잦음 |
| Gemini Nano (ML Kit `genai-prompt`, AICore) | 무료(온디바이스) | 지원 기기 한정(Pixel 9+/Galaxy S25·S26 일부 등), 포그라운드 전용, 앱별 추론 쿼터, 컨텍스트 약 4K 토큰, Kotlin 2.0+ 필요 | 네트워크·키·비용 0. V1에는 미탑재 |
| LiteRT-LM (Google AI Edge, Apache-2.0) | 무료(온디바이스) | 모델(수백 MB~GB)을 같이 배포하거나 내려받음, 중급기에서 1B급 모델이 수 토큰/초 | V1에는 미탑재 |
| llama.cpp (MIT, GGUF) | 무료(온디바이스) | NDK/JNI 직접 빌드, 수백 MB 모델, 메모리·발열 부담 | V1에는 미탑재 |

한도 때문에 AI 호출이 실패해도 검사는 1·3단계 판정과 화면이 정상 동작한다(요약 탭에 실패 사유 표시). 같은 메타데이터는 `ai_cache.json`에 저장해 다시 호출하지 않는다.

### 판정 3단계
1. **확인된 위협** — 시그니처 해시 목록 일치.
2. **주의 (AI 추정)** — 해시에 없어 결론이 안 난 항목에 AI가 붙이는 한 줄 이유.
3. **확인 안 됨** — 그 밖의 항목.

결과 화면 맨 위 한 줄: `위험 앱 없음` / `위험 앱 N개` / `검사 못 함`.

## 시그니처 목록 (무료 공개 피드)

`tools/update_signatures.py`가 매일 두 피드에서 SHA-256 해시를 받아 `signatures.json`(schema `brinworks.signatures/1`)을 만든다.

| 피드 | 라이선스 | 내용 |
| --- | --- | --- |
| [malicious-hash (romainmarcoux)](https://github.com/romainmarcoux/malicious-hash) | MIT | abuse.ch MalwareBazaar·URLhaus, AlienVault OTX 집계, 매시간 갱신 |
| [TweetFeed SHA-256 blocklist](https://tweetfeed.live/feeds/) | CC0-1.0 | 최근 30일 창, 15분 갱신, API 키 불필요 |

- abuse.ch MalwareBazaar/ThreatFox/URLhaus 직접 export는 2026-10-21부터 Auth-Key가 필요해 사용하지 않는다.
- VirusTotal API는 사용하지 않는다(무료 한도 분당 4회·하루 500회).

## 매일 자동 갱신 (GitHub Actions)

`.github/workflows/build-and-signatures.yml`이 하루 한 번:
1. 피드에서 해시 목록을 받아 `docs/signatures.json` + `app/src/main/assets/signatures.json` 생성
2. 단위 테스트 + debug APK 빌드
3. `docs/filecheck.apk`·`docs/filecheck.apk.sha256` 갱신 후 커밋(`[skip ci]`) → GitHub Pages 자동 배포

> GitHub App 권한(`workflows`) 제약으로 이 파일은 저장소의 `.github/workflows/`에 직접 푸시할 수 없어 `workflow/build-and-signatures.yml`에 템플릿으로 두었다. GitHub 웹에서 `Add file → Create new file`로 경로 `.github/workflows/build-and-signatures.yml`을 만들고 이 파일 내용을 그대로 붙여넣으면 된다.

## 빌드

```bash
./gradlew testDebugUnitTest assembleDebug
# 산출물: app/build/outputs/apk/debug/app-debug.apk
```

- Kotlin, AGP 8.5.2, Gradle 8.9, compileSdk/targetSdk 34, minSdk 26, JDK 17.
- debug 서명은 저장소의 `debug.keystore`(공개용 Android debug key)를 사용한다.

## 권한

- `INTERNET` — 시그니처 목록(HTTPS)과 선택한 AI 판정 호출에만 사용.
- `MANAGE_EXTERNAL_STORAGE` — 폰 전체 저장소 읽기(검사 전용).
- `READ_EXTERNAL_STORAGE` (maxSdk 29) — Android 10 이하 저장소 읽기.
- `QUERY_ALL_PACKAGES` — 설치된 앱 목록·요청 권한·서명 유무 조회.
- 그 외 저장소·미디어·문자·통화·위치 권한 없음.
