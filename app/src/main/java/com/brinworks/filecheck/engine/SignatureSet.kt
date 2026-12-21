package com.brinworks.filecheck.engine

import org.json.JSONObject

data class SignatureSource(val name: String, val url: String, val license: String)

/** signatures.json (schema brinworks.signatures/1)을 담는 로컬 목록. */
class SignatureSet(
    val schema: String,
    val version: String,
    val generatedAt: String,
    val count: Int,
    val hashes: Set<String>,
    val sources: List<SignatureSource>
) {
    fun contains(sha256Hex: String): Boolean = hashes.contains(sha256Hex.lowercase())

    companion object {
        const val SCHEMA = "brinworks.signatures/1"
        private val HEX64 = Regex("^[0-9a-fA-F]{64}$")

        /** 잘못된 JSON이면 IllegalArgumentException을 던진다. */
        fun parse(json: String): SignatureSet {
            val root = JSONObject(json)
            val schema = root.optString("schema", "")
            require(schema == SCHEMA) { "지원하지 않는 목록 형식입니다: $schema" }
            val version = root.optString("version", "").trim()
            require(version.isNotEmpty()) { "version이 없습니다." }
            val generatedAt = root.optString("generated_at", "").trim()
            require(generatedAt.isNotEmpty()) { "generated_at이 없습니다." }
            val arr = root.optJSONArray("sha256") ?: throw IllegalArgumentException("sha256 배열이 없습니다.")
            val set = LinkedHashSet<String>(arr.length() * 4 / 3 + 16)
            for (i in 0 until arr.length()) {
                val h = arr.optString(i, "").trim().lowercase()
                if (!HEX64.matches(h)) throw IllegalArgumentException("SHA-256 형식이 아닌 항목이 있습니다(인덱스 $i).")
                set.add(h)
            }
            val declared = root.optInt("count", set.size)
            require(declared == set.size) { "count($declared)와 실제 항목 수(${set.size})가 다릅니다." }
            val sources = mutableListOf<SignatureSource>()
            root.optJSONArray("sources")?.let { sa ->
                for (i in 0 until sa.length()) {
                    val o = sa.optJSONObject(i) ?: continue
                    sources.add(
                        SignatureSource(
                            name = o.optString("name", ""),
                            url = o.optString("url", ""),
                            license = o.optString("license", "")
                        )
                    )
                }
            }
            return SignatureSet(schema, version, generatedAt, set.size, set, sources)
        }
    }
}
