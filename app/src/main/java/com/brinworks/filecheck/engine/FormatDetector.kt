package com.brinworks.filecheck.engine

/**
 * 파일 앞부분(최대 4 KiB)의 매직 바이트로 기본 형식을 식별하고,
 * 파일 이름의 확장자와 비교해 단서를 만든다.
 */
object FormatDetector {

    data class Detection(val family: String, val label: String)

    data class Assessment(
        val evidenceCode: String,
        val reasonCode: String,
        val detail: String,
        val detectedLabel: String?,
        val expectedLabel: String?,
        val matched: Boolean?
    )

    private val FAMILY_NAMES = mapOf(
        "PDF" to "PDF",
        "PNG" to "PNG",
        "JPEG" to "JPEG",
        "ZIP" to "ZIP 계열",
        "OLE2" to "OLE2 복합 문서",
        "PE" to "PE 실행 파일",
        "ELF" to "ELF 실행 파일",
        "MP4" to "MP4",
        "MP3" to "MP3",
        "WEBP" to "WEBP",
        "GIF" to "GIF"
    )

    private val EXT_FAMILY: Map<String, String> = mapOf(
        "pdf" to "PDF",
        "png" to "PNG",
        "jpg" to "JPEG",
        "jpeg" to "JPEG",
        "zip" to "ZIP",
        "apk" to "ZIP",
        "xapk" to "ZIP",
        "apks" to "ZIP",
        "docx" to "ZIP",
        "xlsx" to "ZIP",
        "pptx" to "ZIP",
        "hwpx" to "ZIP",
        "jar" to "ZIP",
        "doc" to "OLE2",
        "xls" to "OLE2",
        "ppt" to "OLE2",
        "hwp" to "OLE2",
        "mp4" to "MP4",
        "m4v" to "MP4",
        "mp3" to "MP3",
        "webp" to "WEBP",
        "gif" to "GIF",
        "exe" to "PE",
        "dll" to "PE"
    )

    fun supportedExtensions(): Set<String> = EXT_FAMILY.keys

    fun extensionOf(name: String): String? {
        val i = name.lastIndexOf('.')
        if (i <= 0 || i == name.length - 1) return null
        return name.substring(i + 1).lowercase()
    }

    fun expectedFor(name: String): String? = extensionOf(name)?.let { EXT_FAMILY[it] }

    fun detect(prefix: ByteArray): Detection? {
        if (prefix.isEmpty()) return null
        val n = prefix.size

        if (startsWith(prefix, "%PDF-")) return Detection("PDF", "PDF")
        if (n >= 8 && u(prefix, 0) == 0x89 && u(prefix, 1) == 0x50 && u(prefix, 2) == 0x4E && u(prefix, 3) == 0x47 &&
            u(prefix, 4) == 0x0D && u(prefix, 5) == 0x0A && u(prefix, 6) == 0x1A && u(prefix, 7) == 0x0A
        ) return Detection("PNG", "PNG")
        if (n >= 3 && u(prefix, 0) == 0xFF && u(prefix, 1) == 0xD8 && u(prefix, 2) == 0xFF) return Detection("JPEG", "JPEG")

        if (n >= 4 && u(prefix, 0) == 0x50 && u(prefix, 1) == 0x4B &&
            ((u(prefix, 2) == 0x03 && u(prefix, 3) == 0x04) || (u(prefix, 2) == 0x05 && u(prefix, 3) == 0x06) ||
                (u(prefix, 2) == 0x07 && u(prefix, 3) == 0x08))
        ) {
            val head = String(prefix, Charsets.ISO_8859_1)
            val label = when {
                head.contains("application/hwp+zip") -> "ZIP 계열(HWPX 단서)"
                head.contains("AndroidManifest.xml") -> "ZIP 계열(APK 단서)"
                head.contains("word/") -> "ZIP 계열(Word 문서 단서)"
                head.contains("xl/") -> "ZIP 계열(Excel 문서 단서)"
                head.contains("ppt/") -> "ZIP 계열(PowerPoint 문서 단서)"
                else -> "ZIP 계열"
            }
            return Detection("ZIP", label)
        }

        if (n >= 8 && u(prefix, 0) == 0xD0 && u(prefix, 1) == 0xCF && u(prefix, 2) == 0x11 && u(prefix, 3) == 0xE0 &&
            u(prefix, 4) == 0xA1 && u(prefix, 5) == 0xB1 && u(prefix, 6) == 0x1A && u(prefix, 7) == 0xE1
        ) return Detection("OLE2", "OLE2 복합 문서(구형 Office·HWP)")
        if (n >= 2 && u(prefix, 0) == 0x4D && u(prefix, 1) == 0x5A) return Detection("PE", "PE 실행 파일(Windows)")
        if (n >= 4 && u(prefix, 0) == 0x7F && u(prefix, 1) == 0x45 && u(prefix, 2) == 0x4C && u(prefix, 3) == 0x46) {
            return Detection("ELF", "ELF 실행 파일")
        }
        if (n >= 12 && ascii(prefix, 4, 4) == "ftyp") return Detection("MP4", "MP4 컨테이너")
        if (n >= 12 && ascii(prefix, 0, 4) == "RIFF" && ascii(prefix, 8, 4) == "WEBP") return Detection("WEBP", "WEBP 이미지")
        if (n >= 6) {
            val g = ascii(prefix, 0, 6)
            if (g == "GIF87a" || g == "GIF89a") return Detection("GIF", "GIF 이미지")
        }
        if (n >= 3 && ascii(prefix, 0, 3) == "ID3") return Detection("MP3", "MP3 오디오")
        if (n >= 4 && u(prefix, 0) == 0xFF && (u(prefix, 1) and 0xE0) == 0xE0) {
            val layer = (u(prefix, 1) shr 1) and 0x03
            val bitrate = (u(prefix, 2) shr 4) and 0x0F
            val sampleRate = (u(prefix, 2) shr 2) and 0x03
            if (layer != 0 && bitrate != 0x0F && sampleRate != 0x03) return Detection("MP3", "MP3 오디오")
        }
        return null
    }

    fun assess(fileName: String, prefix: ByteArray): Assessment {
        val ext = extensionOf(fileName)
        if (prefix.isEmpty()) {
            return Assessment(Ev.EMPTY_FILE, Reason.EMPTY_FILE, "빈 파일(0바이트)입니다.", null, null, null)
        }
        val det = detect(prefix)
        val expectedFamily = ext?.let { EXT_FAMILY[it] }
        val expectedLabel = expectedFamily?.let { FAMILY_NAMES[it] }
        return when {
            det != null && expectedFamily != null && det.family == expectedFamily ->
                Assessment(
                    Ev.FORMAT_MATCH, Reason.FORMAT_MATCH,
                    "앞 4 KiB 서명 = ${det.label}, 확장자 .$ext($expectedLabel)와 같은 계열입니다.",
                    det.label, expectedLabel, true
                )

            det != null && expectedFamily != null ->
                Assessment(
                    Ev.FORMAT_MISMATCH, Reason.FORMAT_MISMATCH,
                    "앞 4 KiB 서명 = ${det.label}인데 확장자는 .$ext($expectedLabel)입니다.",
                    det.label, expectedLabel, false
                )

            det != null ->
                Assessment(
                    Ev.FORMAT_UNKNOWN, Reason.FORMAT_UNKNOWN,
                    "지원 확장자가 아닙니다. 앞 4 KiB 서명: ${det.label}",
                    det.label, null, null
                )

            expectedFamily != null ->
                Assessment(
                    Ev.FORMAT_UNKNOWN, Reason.FORMAT_UNKNOWN,
                    "앞 4 KiB에서 $expectedLabel 서명을 찾지 못했습니다(확장자 .$ext).",
                    null, expectedLabel, null
                )

            else ->
                Assessment(
                    Ev.FORMAT_UNKNOWN, Reason.FORMAT_UNKNOWN,
                    "앞 4 KiB에서 지원 형식 서명을 찾지 못했습니다.",
                    null, null, null
                )
        }
    }

    private fun u(b: ByteArray, i: Int): Int = b[i].toInt() and 0xFF

    private fun startsWith(b: ByteArray, s: String): Boolean {
        val t = s.toByteArray(Charsets.ISO_8859_1)
        if (b.size < t.size) return false
        for (i in t.indices) if (b[i] != t[i]) return false
        return true
    }

    private fun ascii(b: ByteArray, off: Int, len: Int): String {
        if (off + len > b.size) return ""
        return String(b, off, len, Charsets.ISO_8859_1)
    }
}
