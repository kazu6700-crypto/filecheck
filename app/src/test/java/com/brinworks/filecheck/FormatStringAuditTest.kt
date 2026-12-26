package com.brinworks.filecheck

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * V6.4 — `getString(R.string.이름, 인자…)` 포맷 문자열 타입 불일치 전수 검사.
 *
 * V6.3 실기기 QA에서 「설정」 버튼을 누르면 `IllegalFormatConversionException: d != java.lang.String` 으로
 * 앱이 100% 강제 종료됐습니다(`link_phishing_version` = "… %2$d개" 인데 `formatCount(...)` 문자열을 넘김).
 *
 * 이 테스트는 strings.xml 에서 `%d` · `%s` 같은 변환 지정자를 가진 문자열을 모두 뽑아,
 * 소스 전체의 `getString(R.string.이름, …)` 호출 지점마다
 *   1) 인자 개수가 지정자 개수와 맞는지
 *   2) `%d` 자리에 문자열을 돌려주는 식(`formatCount(...)` · `getString(...)` · 문자열 리터럴 등)이 오지 않았는지
 *   3) 실제로 String.format 으로 샘플 값을 넣어 예외가 나지 않는지
 * 를 확인합니다.
 */
class FormatStringAuditTest {

    private val stringsXml = File("src/main/res/values/strings.xml").readText()
    private val sourcesDir = File("src/main/java")

    private data class Spec(val index: Int, val conversion: Char)
    private data class CallSite(val file: String, val line: Int, val name: String, val args: List<String>)

    // ---- strings.xml ----

    private fun stringValues(): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        val re = Regex("<string name=\"([a-z0-9_]+)\">([^<]*)</string>")
        for (m in re.findAll(stringsXml)) {
            out[m.groupValues[1]] = unescape(m.groupValues[2])
        }
        return out
    }

    /** Android 문자열 리소스의 이스케이프(\\n · \\' · \\" · \\\\ · \\uXXXX)를 풀어 줍니다. */
    private fun unescape(v: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < v.length) {
            val c = v[i]
            if (c == '\\' && i + 1 < v.length) {
                when (val n = v[i + 1]) {
                    'n' -> sb.append('\n')
                    't' -> sb.append('\t')
                    '\'' -> sb.append('\'')
                    '"' -> sb.append('"')
                    '\\' -> sb.append('\\')
                    'u' -> {
                        if (i + 5 < v.length) {
                            sb.append(v.substring(i + 2, i + 6).toInt(16).toChar())
                            i += 4
                        }
                    }
                    else -> sb.append(n)
                }
                i += 2
            } else {
                sb.append(c)
                i++
            }
        }
        return sb.toString()
    }

    /** "%1$s · %2$d개" 같은 포맷 지정자를 (번호, 변환문자) 목록으로 뽑습니다. %% 는 건너뜁니다. */
    private val specRegex = Regex("%(\\d+\\$)?[-#+ 0,(<]*?(\\d+)?(?:\\.\\d+)?([a-zA-Z])")

    private fun specsOf(format: String): List<Spec> {
        val out = ArrayList<Spec>()
        var next = 1
        for (m in specRegex.findAll(format.replace("%%", "  "))) {
            val pos = m.groupValues[1].removeSuffix("$").toIntOrNull() ?: next
            val conv = m.groupValues[3][0]
            out.add(Spec(pos, conv))
            next = pos + 1
        }
        return out
    }

    // ---- 소스 스캔 ----

    private fun splitTopLevel(inner: String): List<String> {
        val out = ArrayList<String>()
        val cur = StringBuilder()
        var depth = 0
        var i = 0
        var inStr = false
        var inChar = false
        while (i < inner.length) {
            val c = inner[i]
            if (inStr) {
                cur.append(c)
                if (c == '\\' && i + 1 < inner.length) { cur.append(inner[i + 1]); i += 2; continue }
                if (c == '"') inStr = false
                i++
                continue
            }
            if (inChar) {
                cur.append(c)
                if (c == '\\' && i + 1 < inner.length) { cur.append(inner[i + 1]); i += 2; continue }
                if (c == '\'') inChar = false
                i++
                continue
            }
            when (c) {
                '"' -> { inStr = true; cur.append(c) }
                '\'' -> { inChar = true; cur.append(c) }
                '(', '[', '{' -> { depth++; cur.append(c) }
                ')', ']', '}' -> { depth--; cur.append(c) }
                ',' -> if (depth == 0) { out.add(cur.toString().trim()); cur.setLength(0) } else cur.append(c)
                else -> cur.append(c)
            }
            i++
        }
        if (cur.isNotBlank()) out.add(cur.toString().trim())
        return out
    }

    /** 소스 전체에서 `getString(R.string.이름, …)` 호출을 모두 찾습니다(여러 줄 호출 포함). */
    private fun callSites(): List<CallSite> {
        val out = ArrayList<CallSite>()
        val files = sourcesDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .sortedBy { it.path }
            .toList()
        for (f in files) {
            val src = f.readText()
            var idx = 0
            while (true) {
                val j = src.indexOf("getString(", idx)
                if (j < 0) break
                var k = j + "getString(".length
                while (k < src.length && src[k].isWhitespace()) k++
                if (src.startsWith("R.string.", k)) {
                    val open = j + "getString".length
                    var depth = 0
                    var i = open
                    var inStr = false
                    var inChar = false
                    while (i < src.length) {
                        val c = src[i]
                        if (inStr) {
                            if (c == '\\') { i += 2; continue }
                            if (c == '"') inStr = false
                        } else if (inChar) {
                            if (c == '\\') { i += 2; continue }
                            if (c == '\'') inChar = false
                        } else {
                            when (c) {
                                '"' -> inStr = true
                                '\'' -> inChar = true
                                '(' -> depth++
                                ')' -> {
                                    depth--
                                    if (depth == 0) break
                                }
                            }
                        }
                        i++
                    }
                    val inner = src.substring(open + 1, i)
                    val parts = splitTopLevel(inner)
                    val name = parts.first().removePrefix("R.string.").trim()
                    val line = src.substring(0, j).count { it == '\n' } + 1
                    out.add(CallSite(f.relativeTo(sourcesDir).path, line, name, parts.drop(1)))
                }
                idx = j + "getString(".length
            }
        }
        return out
    }

    /** `%d` 자리에 들어가면 IllegalFormatConversionException 이 나는 ‘문자열 타입’ 식인지 봅니다. */
    private fun looksLikeStringExpr(arg: String): Boolean {
        val a = arg.trim()
        if (a.startsWith("\"")) return true
        for (marker in listOf(
            "formatCount(", "formatByteSize(", "ByteFormat.human(", "getString(",
            "formatDate(", "formatDateTime(", "prettyIso(", "SimpleDateFormat("
        )) {
            if (a.contains(marker)) return true
        }
        if (a.endsWith(".label")) return true
        if (a.endsWith(".name")) return true
        return false
    }

    /** `%d` 자리에 안전한 정수 식인지 봅니다. 목록에 없는 모양이면 테스트가 이름을 알려 주며 멈춥니다. */
    private fun isIntExpr(arg: String): Boolean {
        val a = arg.trim()
        if (Regex("^-?\\d+$").matches(a)) return true
        if (a.endsWith(".size") || a.endsWith("Size")) return true
        if (a.endsWith(".toInt()") || a.endsWith(".toLong()")) return true
        if (a.contains(".count {") || a.contains(".count{")) return true
        if (Regex("^[A-Za-z_][A-Za-z0-9_]*\\.size\\s*-\\s*\\d+$").matches(a)) return true
        if (Regex("^[A-Za-z_][A-Za-z0-9_]*\\.(totalScans|totalDetections|count|size)$").matches(a)) return true
        if (Regex("^(stepTotal|index|total|dirs|count|n|size|items|selected)$").matches(a)) return true
        return false
    }

    @Test
    fun everyFormattedGetStringCallMatchesSpecifierTypes() {
        val values = stringValues()
        val numericConvs = setOf('d', 'x', 'X', 'o', 'c')
        val sites = callSites()
        assertTrue("getString 호출을 찾지 못했습니다", sites.size > 50)
        var formattedChecked = 0
        val problems = ArrayList<String>()
        for (site in sites) {
            val where = "${site.file}:${site.line} R.string.${site.name}"
            val fmt = values[site.name]
            if (fmt == null) {
                problems.add("$where — strings.xml에 없는 문자열 리소스입니다")
                continue
            }
            val specs = specsOf(fmt)
            if (specs.isEmpty()) {
                if (site.args.isNotEmpty()) problems.add("$where — 포맷 지정자가 없는데 인자를 넘깁니다")
                continue
            }
            formattedChecked++
            if (site.args.isEmpty()) {
                problems.add("$where — 포맷 지정자(${specs.size}개)가 있는데 인자 없이 불렀습니다 → \"$fmt\"")
                continue
            }
            val expected = specs.maxOf { it.index }
            if (site.args.size != expected) {
                problems.add("$where — 지정자 ${expected}개($fmt) vs 인자 ${site.args.size}개")
                continue
            }
            val samples = arrayOfNulls<Any>(expected)
            for (spec in specs) {
                val arg = site.args[spec.index - 1]
                if (spec.conversion in numericConvs) {
                    if (looksLikeStringExpr(arg)) {
                        problems.add(
                            "$where — %${spec.index}\$${spec.conversion} 자리에 문자열 식 `$arg` → " +
                                "IllegalFormatConversionException (\"$fmt\")"
                        )
                        continue
                    }
                    if (!isIntExpr(arg)) {
                        problems.add("$where — %${spec.index}\$${spec.conversion} 자리 `$arg` 의 타입을 판별하지 못했습니다(isIntExpr 규칙 확인)")
                        continue
                    }
                    samples[spec.index - 1] = 1234
                } else {
                    samples[spec.index - 1] = "샘플"
                }
            }
            if (samples.any { it == null }) continue
            try {
                String.format(Locale.KOREA, fmt, *samples)
            } catch (e: Exception) {
                problems.add("$where — 실제 포맷 실패: ${e.javaClass.simpleName}: ${e.message} (\"$fmt\")")
            }
        }
        assertTrue("포맷 문자열 호출을 충분히 검사하지 못했습니다: $formattedChecked", formattedChecked >= 20)
        if (problems.isNotEmpty()) fail("getString 포맷 불일치:\n" + problems.joinToString("\n"))
    }

    @Test
    fun phishingVersionString_acceptsFormattedCountString() {
        // V6.3 실기기 크래시의 직접 원인. "%2$d" 를 "%2$s" 로 고쳐 formatCount(...) 문자열이 그대로 들어갑니다.
        val values = stringValues()
        val fmt = values["link_phishing_version"]!!
        assertTrue("피싱 도메인 목록 문구: $fmt", fmt.contains("%1\$s") && fmt.contains("%2\$s"))
        assertFalse("숫자 지정자 %d 가 남으면 안 됩니다: $fmt", fmt.contains("%d"))
        val specs = specsOf(fmt)
        assertTrue(specs.size == 2 && specs.all { it.conversion == 's' })
        // 실제 호출 지점: 두 번째 인자가 formatCount(...) 문자열입니다.
        val call = callSites().firstOrNull { it.name == "link_phishing_version" }
        assertTrue("link_phishing_version 호출이 있어야 합니다", call != null)
        assertTrue(call!!.args.size == 2)
        assertTrue(call.args[0].contains("ph.version"))
        assertTrue(call.args[1].startsWith("formatCount("))
        // 실제로 String.format 을 돌려 봅니다(크래시가 나지 않아야 합니다).
        val rendered = String.format(Locale.KOREA, fmt, "v3", String.format(Locale.US, "%,d", 4213))
        assertTrue(rendered, rendered.contains("4,213"))
    }

    @Test
    fun formatCountNeverFeedsNumericSpecifier() {
        // 전수 검색: `%d`·`%x`·`%o` 지정자를 가진 문자열에 formatCount/formatByteSize/getString/ByteFormat.human 이
        // 들어가는 호출이 하나도 없어야 합니다.
        val values = stringValues()
        val numericConvs = setOf('d', 'x', 'X', 'o', 'c')
        val offenders = ArrayList<String>()
        for (site in callSites()) {
            val fmt = values[site.name] ?: continue
            for (spec in specsOf(fmt)) {
                if (spec.conversion !in numericConvs) continue
                val arg = site.args.getOrNull(spec.index - 1) ?: continue
                if (looksLikeStringExpr(arg)) offenders.add("${site.file}:${site.line} R.string.${site.name} → $arg")
            }
        }
        assertTrue("숫자 지정자 자리에 문자열을 넘기는 호출:\n" + offenders.joinToString("\n"), offenders.isEmpty())
    }

    @Test
    fun noFormatStringMixesPositionalAndPlainSpecifiers() {
        // Android aapt 는 위치 지정자(%1$s)와 일반 지정자(%s)를 섞으면 빌드 오류를 냅니다. 여기서 먼저 잡아 둡니다.
        val values = stringValues()
        for ((name, fmt) in values) {
            val matches = specRegex.findAll(fmt.replace("%%", "  ")).toList()
            if (matches.isEmpty()) continue
            val withIndex = matches.count { it.groupValues[1].isNotEmpty() }
            assertTrue(
                "$name — 위치 지정자와 일반 지정자를 섞으면 aapt 빌드 오류가 납니다: $fmt",
                withIndex == 0 || withIndex == matches.size
            )
        }
    }
}
