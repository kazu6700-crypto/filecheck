package com.brinworks.filecheck.engine

/** 검사가 끝난 뒤 결과 아래에 한 줄로 남기는 담백한 문구. 겁주는 말은 쓰지 않는다. */
object Tone {
    val calmLines = listOf(
        "오늘 폰은 조용합니다.",
        "밤사이 새로 깔린 앱은 없습니다.",
        "눈에 띄는 변화가 없습니다.",
        "파일들이 제자리에 잘 있습니다.",
        "한 번 훑어보니 평온합니다.",
        "기록해 둘 만한 일이 없습니다.",
        "오늘도 별탈 없이 지나갑니다.",
        "잠시 숨을 고르기 좋은 상태입니다."
    )

    val attentionLines = listOf(
        "확인해 볼 항목이 있습니다. 근거를 천천히 살펴보세요.",
        "아래 목록의 근거만 보면 됩니다. 겁낼 일은 아닙니다.",
        "몇 가지 근거를 함께 적어 두었습니다.",
        "한 번 더 들여다볼 항목이 있습니다.",
        "아래 근거를 보고 직접 판단해 주세요."
    )

    /** flagged 수에 따라 문구 묶음을 고르고, seed로 회차마다 다르게 고른다. */
    fun pick(seed: Long, flagged: Int): String {
        val pool = if (flagged > 0) attentionLines else calmLines
        val idx = ((seed % pool.size) + pool.size).toInt() % pool.size
        return pool[idx]
    }
}
