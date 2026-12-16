package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Local Android Multimodal Extractor.
 * Reads user-selected files via zero-permission ContentResolver / SAF URIs,
 * unpacks ZIP/APK/JAR archives recursively, extracts PDF/Image/Audio/Video
 * structural & perceptual telemetry, and emits clean JSON payloads for the
 * pure JavaScript AutoMindEngine.
 */
object MultimodalExtractor {

    data class ExtractOptions(
        val bookModeEnabled: Boolean = true,
        val chunkChars: Int = 5500,
        val maxSections: Int = 24
    )

    private const val MAX_TEXT_CHARS = 32_000
    private const val MAX_ARCHIVE_ENTRIES = 28
    private const val MAX_ENTRY_BYTES = 180_000

    fun extractFromUri(
        context: Context,
        uri: Uri,
        isRulesetHint: Boolean = false,
        options: ExtractOptions = ExtractOptions()
    ): List<JSONObject> {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri) ?: "application/octet-stream"
        val displayName = queryDisplayName(context, uri) ?: uri.lastPathSegment ?: "imported_artifact"
        val ext = displayName.substringAfterLast('.', "").lowercase()

        return when {
            ext in setOf("zip", "apk", "jar", "aar", "epub") ||
                mimeType.contains("zip") ||
                mimeType.contains("epub") -> {
                extractArchive(context, uri, displayName, mimeType, ext == "epub" || mimeType.contains("epub"), options)
            }
            ext == "pdf" || mimeType == "application/pdf" -> {
                extractPdf(context, uri, displayName, mimeType, options)
            }
            mimeType.startsWith("image/") || ext in setOf("png", "jpg", "jpeg", "webp", "bmp") -> {
                listOf(extractImage(context, uri, displayName, mimeType))
            }
            mimeType.startsWith("audio/") || mimeType.startsWith("video/") ||
                ext in setOf("mp3", "wav", "ogg", "m4a", "flac", "mp4", "mkv", "webm") -> {
                listOf(extractMedia(context, uri, displayName, mimeType, ext))
            }
            isTextLike(mimeType, ext) -> {
                val readCap = if (options.bookModeEnabled) 600_000 else 256_000
                val text = readBytesBounded(context, uri, readCap)?.toString(StandardCharsets.UTF_8) ?: ""
                val cleanText = if (ext in setOf("html", "htm", "xhtml")) stripHtmlTags(text) else text
                val modality = classifyTextModality(ext, cleanText)
                if (options.bookModeEnabled && !isRulesetHint && modality == "text" && cleanText.length > options.chunkChars) {
                    splitTextIntoBookPayloads(
                        title = displayName,
                        rawText = cleanText,
                        sourceLocation = uri.toString(),
                        mimeType = mimeType,
                        options = options
                    )
                } else {
                    listOf(
                        JSONObject().apply {
                            put("title", displayName)
                            put("modality", modality)
                            put("isRuleset", isRulesetHint)
                            put("content", cleanText.take(MAX_TEXT_CHARS))
                            put("sourceLocation", uri.toString())
                            put("metadata", JSONObject().apply {
                                put("mimeType", mimeType)
                                put("extension", ext)
                                put("charLength", cleanText.length)
                            })
                        }
                    )
                }
            }
            else -> {
                extractBinaryOrTextFallback(context, uri, displayName, mimeType, ext)
            }
        }
    }

    fun splitTextIntoBookPayloads(
        title: String,
        rawText: String,
        sourceLocation: String,
        mimeType: String = "text/plain",
        options: ExtractOptions = ExtractOptions()
    ): List<JSONObject> {
        val normalized = rawText.replace("\r\n", "\n").trim()
        val bookId = "book_${(title + ":" + normalized.take(256)).hashCode().toUInt().toString(16)}"

        val headingRegex = Regex(
            pattern = """(?im)^(?:#{1,3}\s+.+|(?:chapter|part|section|book|canto)\s+(?:\d+|[ivxlcdm]+)\b.*)$"""
        )
        val matches = headingRegex.findAll(normalized).toList()

        val rawSections = mutableListOf<Pair<String, String>>()
        if (matches.size >= 2) {
            val firstStart = matches.first().range.first
            if (firstStart > 120) {
                rawSections.add("$title · Preface" to normalized.substring(0, firstStart).trim())
            }
            for (i in matches.indices) {
                val heading = matches[i].value.replace(Regex("^#+\\s*"), "").trim().take(60)
                val bodyStart = matches[i].range.first
                val bodyEnd = if (i + 1 < matches.size) matches[i + 1].range.first else normalized.length
                val slice = normalized.substring(bodyStart, bodyEnd).trim()
                if (slice.length >= 40) {
                    appendSubChunks(heading, slice, options.chunkChars, rawSections)
                }
            }
        } else {
            appendSubChunks(title, normalized, options.chunkChars, rawSections)
        }

        val cappedSections = rawSections.take(options.maxSections)
        val payloads = mutableListOf<JSONObject>()
        payloads.add(
            JSONObject().apply {
                put("id", bookId)
                put("title", title)
                put("modality", "book")
                put("sourceLocation", sourceLocation)
                put("content", "Book '$title' (${cappedSections.size} sections, ${normalized.length} chars): ${normalized.take(600)}")
                put("metadata", JSONObject().apply {
                    put("mimeType", mimeType)
                    put("sectionCount", cappedSections.size)
                    put("charLength", normalized.length)
                })
            }
        )

        var prevSectionId: String? = null
        cappedSections.forEachIndexed { idx, (secTitle, secBody) ->
            val secId = "${bookId}_s${idx + 1}"
            payloads.add(
                JSONObject().apply {
                    put("id", secId)
                    put("title", secTitle)
                    put("modality", "book_section")
                    put("parentArtifactId", bookId)
                    if (prevSectionId != null) put("previousArtifactId", prevSectionId)
                    put("sourceLocation", "$sourceLocation#section-${idx + 1}")
                    put("content", secBody)
                    put("metadata", JSONObject().apply {
                        put("sectionIndex", idx + 1)
                        put("totalSections", cappedSections.size)
                        put("mimeType", mimeType)
                    })
                }
            )
            prevSectionId = secId
        }
        return payloads
    }

    private fun appendSubChunks(
        baseTitle: String,
        text: String,
        chunkChars: Int,
        out: MutableList<Pair<String, String>>
    ) {
        if (text.length <= chunkChars) {
            out.add(baseTitle to text)
            return
        }
        var start = 0
        var part = 1
        while (start < text.length) {
            val roughEnd = min(text.length, start + chunkChars)
            val end = if (roughEnd < text.length) {
                val paraBreak = text.lastIndexOf("\n\n", roughEnd)
                val lineBreak = text.lastIndexOf('\n', roughEnd)
                val sentBreak = text.lastIndexOf(". ", roughEnd)
                when {
                    paraBreak > start + chunkChars / 2 -> paraBreak
                    lineBreak > start + chunkChars / 2 -> lineBreak
                    sentBreak > start + chunkChars / 2 -> sentBreak + 1
                    else -> roughEnd
                }
            } else {
                roughEnd
            }
            val chunk = text.substring(start, end).trim()
            if (chunk.isNotEmpty()) {
                out.add("$baseTitle (Part $part)" to chunk)
                part++
            }
            start = maxOf(end, start + 1)
        }
    }

    private fun stripHtmlTags(rawHtml: String): String {
        return rawHtml
            .replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>"), " ")
            .replace(Regex("(?i)<(?:p|div|br|li|h[1-6]|tr)[^>]*>"), "\n")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun extractArchive(
        context: Context,
        uri: Uri,
        displayName: String,
        mimeType: String,
        isEpub: Boolean,
        options: ExtractOptions
    ): List<JSONObject> {
        val payloads = mutableListOf<JSONObject>()
        val archiveId = "${if (isEpub) "book" else "arch"}_${displayName.hashCode().toUInt().toString(16)}"
        val entriesJson = JSONArray()
        val childPayloads = mutableListOf<JSONObject>()
        var prevChildId: String? = null

        context.contentResolver.openInputStream(uri)?.use { stream ->
            ZipInputStream(stream).use { zis ->
                var entry = zis.nextEntry
                var count = 0
                while (entry != null && count < 180) {
                    val path = entry.name
                    val isDir = entry.isDirectory
                    entriesJson.put(JSONObject().apply {
                        put("path", path)
                        put("isDirectory", isDir)
                        put("size", entry.size)
                        put("crc", entry.crc)
                    })

                    if (!isDir && childPayloads.size < MAX_ARCHIVE_ENTRIES) {
                        val childExt = path.substringAfterLast('.', "").lowercase()
                        val bytes = readZipEntryBytes(zis, MAX_ENTRY_BYTES)
                        val isMarkupBookDoc = childExt in setOf("xhtml", "html", "htm")
                        val skipEpubMeta = isEpub && (path.startsWith("META-INF", true) || path.endsWith(".opf", true) || path.endsWith(".ncx", true) || childExt == "css")
                        if (!skipEpubMeta && (isTextLike("", childExt) || isMarkupBookDoc || looksUtf8Text(bytes))) {
                            val rawContent = bytes.toString(StandardCharsets.UTF_8)
                            val cleanContent = if (isMarkupBookDoc || rawContent.trimStart().startsWith("<?xml") && rawContent.contains("<html", true)) {
                                stripHtmlTags(rawContent)
                            } else {
                                rawContent
                            }
                            if (cleanContent.length >= 25) {
                                val mod = if (isEpub && (isMarkupBookDoc || childExt in setOf("txt", "md"))) "book_section" else classifyTextModality(childExt, cleanContent)
                                val childId = "${archiveId}_e${childPayloads.size + 1}"
                                childPayloads.add(JSONObject().apply {
                                    put("id", childId)
                                    put("title", path.substringAfterLast('/'))
                                    put("modality", mod)
                                    put("parentArtifactId", archiveId)
                                    if (prevChildId != null && (isEpub || options.bookModeEnabled)) {
                                        put("previousArtifactId", prevChildId)
                                    }
                                    put("sourceLocation", "$displayName!/$path")
                                    put("content", cleanContent.take(14_000))
                                    put("metadata", JSONObject().apply {
                                        put("archivePath", path)
                                        put("sizeBytes", bytes.size)
                                    })
                                })
                                prevChildId = childId
                            }
                        }
                    }
                    zis.closeEntry()
                    count++
                    entry = zis.nextEntry
                }
            }
        }

        // Root archive / epub book container payload first
        payloads.add(JSONObject().apply {
            put("id", archiveId)
            put("title", displayName)
            put("modality", if (isEpub) "book" else "archive")
            put("sourceLocation", uri.toString())
            put("content", "${if (isEpub) "EPUB Book" else "Archive"} $displayName containing ${entriesJson.length()} entries (${childPayloads.size} extracted sections)")
            put("metadata", JSONObject().apply {
                put("mimeType", mimeType)
                put("entryCount", entriesJson.length())
                put("extractedSections", childPayloads.size)
            })
            put("telemetry", JSONObject().apply {
                put("entries", entriesJson)
            })
        })
        payloads.addAll(childPayloads)
        return payloads
    }

    private fun extractPdf(
        context: Context,
        uri: Uri,
        displayName: String,
        mimeType: String,
        options: ExtractOptions
    ): List<JSONObject> {
        var pageCount = 0
        var avgLuminance = 0.0
        var edgeDensity = 0.0
        val extractedStreams = StringBuilder()

        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    pageCount = renderer.pageCount
                    val samplePages = min(3, pageCount)
                    var lumSum = 0.0
                    var edgeSum = 0.0
                    for (pIdx in 0 until samplePages) {
                        renderer.openPage(pIdx).use { page ->
                            val w = min(320, maxOf(64, page.width / 2))
                            val h = min(420, maxOf(64, page.height / 2))
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val stats = computeBitmapMetrics(bmp)
                            lumSum += stats.luminance
                            edgeSum += stats.edgeDensity
                            bmp.recycle()
                        }
                    }
                    if (samplePages > 0) {
                        avgLuminance = lumSum / samplePages
                        edgeDensity = edgeSum / samplePages
                    }
                }
            }
        } catch (_: Throwable) {
            // Fallback gracefully if PDF is malformed or protected
        }

        // Local PDF literal & array text stream scan: (...) Tj and [...] TJ
        val scanCap = if (options.bookModeEnabled) 600_000 else 260_000
        val rawBytes = readBytesBounded(context, uri, scanCap)
        if (rawBytes != null) {
            val latin = rawBytes.toString(StandardCharsets.ISO_8859_1)
            val tjRegex = Regex("""\(([^()\\]{2,220})\)\s*Tj""")
            val tjArrRegex = Regex("""\[([^\]]{4,600})\]\s*TJ""")
            val chunkLimit = if (options.bookModeEnabled) 450 else 120
            var count = 0
            for (m in tjRegex.findAll(latin)) {
                if (count >= chunkLimit) break
                val cleaned = m.groupValues[1].replace(Regex("""[^\x20-\x7E]"""), " ").trim()
                if (cleaned.isNotBlank()) {
                    extractedStreams.append(cleaned).append(' ')
                    count++
                }
            }
            if (count < 20) {
                val innerStr = Regex("""\(([^()\\]{1,120})\)""")
                for (m in tjArrRegex.findAll(latin)) {
                    if (count >= chunkLimit) break
                    val joined = innerStr.findAll(m.groupValues[1])
                        .joinToString("") { it.groupValues[1] }
                        .replace(Regex("""[^\x20-\x7E]"""), " ")
                        .trim()
                    if (joined.length >= 2) {
                        extractedStreams.append(joined).append(' ')
                        count++
                    }
                }
            }
        }

        val contentText = extractedStreams.toString().trim().ifEmpty {
            "PDF document $displayName pages=$pageCount edgeDensity=${"%.3f".format(edgeDensity)}"
        }

        if (options.bookModeEnabled && contentText.length > options.chunkChars) {
            return splitTextIntoBookPayloads(
                title = displayName,
                rawText = contentText,
                sourceLocation = uri.toString(),
                mimeType = mimeType,
                options = options
            )
        }

        return listOf(
            JSONObject().apply {
                put("title", displayName)
                put("modality", "text")
                put("sourceLocation", uri.toString())
                put("content", contentText.take(MAX_TEXT_CHARS))
                put("metadata", JSONObject().apply {
                    put("mimeType", mimeType)
                    put("format", "pdf")
                    put("pageCount", pageCount)
                })
                put("telemetry", JSONObject().apply {
                    put("pageCount", pageCount)
                    put("luminance", avgLuminance)
                    put("edgeDensity", edgeDensity)
                })
            }
        )
    }

    private fun extractImage(
        context: Context,
        uri: Uri,
        displayName: String,
        mimeType: String
    ): JSONObject {
        var width = 0
        var height = 0
        var metrics = BitmapMetrics(0.5, 0.2, 0.5, listOf("neutral"))

        try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
            width = boundsOpts.outWidth
            height = boundsOpts.outHeight

            val sample = maxOf(1, maxOf(width, height) / 128)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val bmp = BitmapFactory.decodeStream(stream, null, decodeOpts)
                if (bmp != null) {
                    metrics = computeBitmapMetrics(bmp)
                    bmp.recycle()
                }
            }
        } catch (_: Throwable) {
        }

        return JSONObject().apply {
            put("title", displayName)
            put("modality", "image")
            put("sourceLocation", uri.toString())
            put("content", "Image $displayName ${width}x$height colors=${metrics.dominantColors.joinToString(",")}")
            put("metadata", JSONObject().apply {
                put("mimeType", mimeType)
                put("width", width)
                put("height", height)
            })
            put("telemetry", JSONObject().apply {
                put("width", width)
                put("height", height)
                put("luminance", metrics.luminance)
                put("edgeDensity", metrics.edgeDensity)
                put("symmetry", metrics.symmetry)
                put("dominantColors", JSONArray(metrics.dominantColors))
            })
        }
    }

    private fun extractMedia(
        context: Context,
        uri: Uri,
        displayName: String,
        mimeType: String,
        ext: String
    ): JSONObject {
        val isVideo = mimeType.startsWith("video/") || ext in setOf("mp4", "mkv", "webm")
        var durationMs = 0L
        var bitrate = 0L
        var width = 0
        var height = 0

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        } catch (_: Throwable) {
        } finally {
            try { retriever.release() } catch (_: Throwable) {}
        }

        // Compute raw temporal signal RMS & zero-crossing rate on header/sample slice
        val sampleBytes = readBytesBounded(context, uri, 32_768) ?: ByteArray(0)
        var sumSq = 0.0
        var zeroCrossings = 0
        var prev = 0
        val offset = min(44, sampleBytes.size)
        val count = maxOf(1, sampleBytes.size - offset)
        for (i in offset until sampleBytes.size) {
            val centered = (sampleBytes[i].toInt() and 0xFF) - 128
            sumSq += (centered / 128.0) * (centered / 128.0)
            if ((centered >= 0 && prev < 0) || (centered < 0 && prev >= 0)) zeroCrossings++
            prev = centered
        }
        val rmsEnergy = sqrt(sumSq / count)
        val zcr = zeroCrossings.toDouble() / count

        return JSONObject().apply {
            put("title", displayName)
            put("modality", if (isVideo) "video" else "audio")
            put("sourceLocation", uri.toString())
            put("content", "${if (isVideo) "Video" else "Audio"} $displayName durationMs=$durationMs bitrate=$bitrate")
            put("metadata", JSONObject().apply {
                put("mimeType", mimeType)
                put("durationMs", durationMs)
                put("bitrate", bitrate)
                put("width", width)
                put("height", height)
            })
            put("telemetry", JSONObject().apply {
                put("mimeType", mimeType)
                put("durationMs", durationMs)
                put("rmsEnergy", String.format("%.4f", rmsEnergy).toDouble())
                put("zeroCrossingRate", String.format("%.4f", zcr).toDouble())
            })
        }
    }

    private fun extractBinaryOrTextFallback(
        context: Context,
        uri: Uri,
        displayName: String,
        mimeType: String,
        ext: String
    ): List<JSONObject> {
        val bytes = readBytesBounded(context, uri, 65_536) ?: ByteArray(0)
        if (looksUtf8Text(bytes)) {
            val text = bytes.toString(StandardCharsets.UTF_8)
            return listOf(JSONObject().apply {
                put("title", displayName)
                put("modality", classifyTextModality(ext, text))
                put("sourceLocation", uri.toString())
                put("content", text.take(MAX_TEXT_CHARS))
                put("metadata", JSONObject().apply { put("mimeType", mimeType) })
            })
        }

        val magicHex = bytes.take(8).joinToString("") { "%02X".format(it) }
        return listOf(JSONObject().apply {
            put("title", displayName)
            put("modality", "unsupported_binary")
            put("sourceLocation", uri.toString())
            put("content", "")
            put("metadata", JSONObject().apply {
                put("mimeType", mimeType)
                put("byteSampleSize", bytes.size)
            })
            put("telemetry", JSONObject().apply {
                put("mimeType", mimeType)
                put("magicHex", magicHex)
                put("unsupportedReason", "Unsupported binary format ($mimeType, magic $magicHex); metadata and unresolved ontological state preserved.")
            })
        })
    }

    private data class BitmapMetrics(
        val luminance: Double,
        val edgeDensity: Double,
        val symmetry: Double,
        val dominantColors: List<String>
    )

    private fun computeBitmapMetrics(bmp: Bitmap): BitmapMetrics {
        val w = bmp.width
        val h = bmp.height
        if (w <= 1 || h <= 1) return BitmapMetrics(0.5, 0.0, 1.0, listOf("neutral"))

        var lumSum = 0.0
        var edgeSum = 0.0
        var symDiff = 0.0
        val hueBuckets = mutableMapOf<String, Int>()
        var samples = 0

        val stepX = maxOf(1, w / 32)
        val stepY = maxOf(1, h / 32)
        for (y in 0 until h step stepY) {
            for (x in 0 until w step stepX) {
                val px = bmp.getPixel(x, y)
                val r = Color.red(px)
                val g = Color.green(px)
                val b = Color.blue(px)
                val lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
                lumSum += lum

                if (x + stepX < w) {
                    val nx = bmp.getPixel(x + stepX, y)
                    val nl = (0.299 * Color.red(nx) + 0.587 * Color.green(nx) + 0.114 * Color.blue(nx)) / 255.0
                    edgeSum += abs(lum - nl)
                }

                val mirrorPx = bmp.getPixel(w - 1 - x, y)
                val mLum = (0.299 * Color.red(mirrorPx) + 0.587 * Color.green(mirrorPx) + 0.114 * Color.blue(mirrorPx)) / 255.0
                symDiff += abs(lum - mLum)

                val bucket = when {
                    r > g + 35 && r > b + 35 -> "warm_red"
                    g > r + 25 && g > b + 25 -> "emerald_green"
                    b > r + 25 && b > g + 25 -> "cobalt_blue"
                    r > 180 && g > 150 && b < 110 -> "amber_gold"
                    lum > 0.8 -> "luminous_white"
                    lum < 0.2 -> "obsidian_dark"
                    else -> "slate_neutral"
                }
                hueBuckets[bucket] = (hueBuckets[bucket] ?: 0) + 1
                samples++
            }
        }

        val topColors = hueBuckets.entries.sortedByDescending { it.value }.take(3).map { it.key }
        return BitmapMetrics(
            luminance = (lumSum / maxOf(1, samples)).coerceIn(0.0, 1.0),
            edgeDensity = ((edgeSum / maxOf(1, samples)) * 3.0).coerceIn(0.0, 1.0),
            symmetry = (1.0 - (symDiff / maxOf(1, samples))).coerceIn(0.0, 1.0),
            dominantColors = topColors.ifEmpty { listOf("neutral") }
        )
    }

    private fun isTextLike(mimeType: String, ext: String): Boolean {
        if (mimeType.startsWith("text/")) return true
        if (mimeType.contains("json") || mimeType.contains("xml") || mimeType.contains("javascript") || mimeType.contains("csv")) return true
        return ext in setOf(
            "txt", "md", "json", "csv", "tsv", "xml", "html", "htm", "xhtml",
            "rst", "tex", "latex", "org", "adoc",
            "js", "ts", "kt", "java", "py", "c", "cpp", "h", "rs", "go",
            "yaml", "yml", "toml", "gradle", "kts", "sql", "rules", "dsl"
        )
    }

    private fun classifyTextModality(ext: String, content: String): String {
        val trimmed = content.trimStart()
        return when {
            ext == "json" || trimmed.startsWith("{") || trimmed.startsWith("[") -> "json"
            ext in setOf("csv", "tsv") -> "csv"
            ext in setOf("js", "ts", "kt", "java", "py", "c", "cpp", "rs", "go", "kts") -> "code"
            else -> "text"
        }
    }

    private fun looksUtf8Text(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return false
        var controlCount = 0
        val checkLen = min(512, bytes.size)
        for (i in 0 until checkLen) {
            val b = bytes[i].toInt() and 0xFF
            if (b == 0) return false
            if (b < 0x09 || (b in 0x0E..0x1F)) controlCount++
        }
        return controlCount <= checkLen / 20
    }

    private fun readBytesBounded(context: Context, uri: Uri, maxBytes: Int): ByteArray? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArray(4096)
                val out = ByteArrayOutputStream()
                var total = 0
                while (total < maxBytes) {
                    val read = input.read(buffer, 0, min(buffer.size, maxBytes - total))
                    if (read <= 0) break
                    out.write(buffer, 0, read)
                    total += read
                }
                out.toByteArray()
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun readZipEntryBytes(zis: ZipInputStream, maxBytes: Int): ByteArray {
        val buffer = ByteArray(4096)
        val out = ByteArrayOutputStream()
        var total = 0
        while (total < maxBytes) {
            val read = zis.read(buffer, 0, min(buffer.size, maxBytes - total))
            if (read <= 0) break
            out.write(buffer, 0, read)
            total += read
        }
        return out.toByteArray()
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Throwable) {
            null
        }
    }
}
