package com.brinworks.filecheck.engine

/**
 * V6.8 첫 화면(1단계 인트로) 문구.
 *
 * 대표님 지시(2026-12-27 04:39 통화):
 * “처음에는 로고 같은 게 필요해. 이 어플이 뭐 하는 어플인지가 궁금한 거야 … 이거 백신이다. 바이러스 백신이다 …
 *  우리 기술력이 이렇게 돼 있다. 다른 어플이랑 차별점인 걸 자랑을 해야지. AI 바이러스 체크 시스템 느낌이 들게.”
 *
 * 모든 문구는 실제 구현 범위 안에서만 씁니다(허풍 금지).
 * - 해시 시그니처 DB 대조: SignatureSet(SHA-256) — 기기 안에서 대조
 * - 3단 판정: 확인된 위협(해시 일치) · 주의(규칙 · AI 추정) · 확인 안 됨
 * - AI 추정은 무료 API 키를 직접 넣으셨을 때만 동작하며, 링크의 호스트·경로와 앱 메타데이터만 보냅니다.
 * - 원클릭 파일 검사(전체 검사) · 문자 피싱 감시 · 클리너
 */
object GuardianIntro {

    const val LOCATION = "처음 시작"
    const val BADGE = "모바일 시큐리티 · BRINGUARD"
    const val HEADLINE = "브린가드 — AI 바이러스 체크"
    const val LEAD = "가디언 키리니가 기기 안의 어플·APK·문자 링크를 살펴보는 모바일 백신입니다."
    const val MASCOT_NAME = "가디언 키리니"

    const val TECH_TITLE = "브린가드의 기술"

    const val FEATURE_SIG_TITLE = "해시 시그니처 DB 대조"
    const val FEATURE_SIG_DESC = "알려진 악성코드의 SHA-256 해시와 기기의 어플·APK를 기기 안에서 대조합니다."
    const val SIG_COUNT_FORMAT = "현재 시그니처 %1\$s개"
    const val SIG_COUNT_LOADING = "시그니처 목록을 불러오는 중입니다."

    const val FEATURE_AI_TITLE = "AI 추정 3단 판정"
    const val FEATURE_AI_DESC = "기기 안에서 해시 대조와 규칙으로 먼저 판정하고, 도메인·권한 문자열은 기기 안의 AI 보조 판정(오프라인)으로 한 번 더 살펴봅니다. 확인된 위협 · 주의 · 확인 안 됨 세 단계로 나누어 보여 드립니다."

    const val FEATURE_TOOLS_TITLE = "원클릭 파일 검사 · 문자 피싱 감시 · 클리너"
    const val FEATURE_TOOLS_DESC = "전체 검사 한 번, 문자로 온 링크 확인, 저장공간 정리까지 한 앱에서 다룹니다."

    const val PROMISE_NO_ADS = "광고 · 계정 · 유료 구독이 없습니다."
    const val PROMISE_NO_UPLOAD = "민감한 파일 내용 · 문자 본문은 외부로 보내지 않습니다."

    /**
     * V7.0 자사 포지셔닝 — “광고 없는 모바일 백신”.
     * 사실에 근거한 범위로만 쓴다: 광고 0(광고를 넣지 않음) · 자동 삭제 0(읽기 전용, 사용자가 고른 항목만 삭제) ·
     * 3단 판정과 근거 표시. 과장·‘자체 연구소’ 같은 허풍 금지.
     */
    const val POSITIONING_TITLE = "광고 없는 모바일 백신"
    const val POSITIONING_BODY = "광고가 없습니다. 남의 앱을 멋대로 지우지 않습니다. 왜 의심되는지 근거를 보여 드립니다."
    const val HOME_POSITIONING = "광고 없는 모바일 백신 · 자동 삭제 없음 · 근거를 보여 드립니다"

    const val HONEST_NOTE = "해시 목록에 없는 어플은 ‘위험’으로 단정하지 않습니다. 확정은 알려진 악성코드 해시와 일치할 때만입니다. AI 보조 판정(오프라인)은 기기 안에서 도메인·권한 문자열만으로 계산하는 참고용 추정이고, 온라인 AI 추정은 무료 API 키를 직접 넣으셨을 때만 동작하며 링크의 호스트·경로와 앱 메타데이터만 보냅니다."

    const val START = "시작하기"
    const val LOOK_AROUND = "나중에 둘러보기"
}
