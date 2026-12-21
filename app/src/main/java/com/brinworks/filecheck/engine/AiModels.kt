package com.brinworks.filecheck.engine

import org.json.JSONObject

/** AI에 보내는 항목. payload에는 경로 성분 없이 메타데이터만 담는다. */
data class AiCandidate(
    val key: String,
    val kind: String,        // "file" | "app"
    val displayName: String,
    val payload: JSONObject
)
