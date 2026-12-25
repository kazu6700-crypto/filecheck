package com.brinworks.filecheck.engine

/** 검사가 끝난 뒤 결과 아래에 한 줄로 남기는 담백한 문구. 겁주는 말은 쓰지 않는다. */
object Tone {
    val calmLines = listOf(
        "이번 검사에서 확인된 위협이 없습니다.",
        "확인한 항목에서 알려진 악성코드 해시와 일치한 항목이 없습니다.",
        "눈에 띄는 항목이 없었습니다.",
        "확인한 목록에서 별도로 살펴볼 항목이 없었습니다.",
        "검사를 마쳤습니다. 확인된 위협은 없습니다.",
        "기록해 둘 만한 항목이 없었습니다.",
        "이번 검사에서는 주의 항목도 나오지 않았습니다.",
        "검사 결과를 정리해 두었습니다."
    )

    val attentionLines = listOf(
        "확인해 볼 항목이 있습니다. 근거를 천천히 살펴보시면 됩니다.",
        "아래 목록의 근거만 보시면 됩니다.",
        "몇 가지 근거를 함께 적어 두었습니다.",
        "한 번 더 들여다볼 항목이 있습니다.",
        "아래 근거를 보고 직접 판단하시면 됩니다."
    )

    /** flagged 수에 따라 문구 묶음을 고르고, seed로 회차마다 다르게 고른다. */
    fun pick(seed: Long, flagged: Int): String {
        val pool = if (flagged > 0) attentionLines else calmLines
        val idx = ((seed % pool.size) + pool.size).toInt() % pool.size
        return pool[idx]
    }
}
