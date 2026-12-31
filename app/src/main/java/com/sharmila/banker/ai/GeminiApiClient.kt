package com.sharmila.banker.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.sharmila.banker.data.BankerRepository
import com.sharmila.banker.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.util.UUID
import java.util.zip.ZipInputStream

data class StudyMaterialAnalysisResult(
    val simpleSummary: String,
    val questions: List<McqQuestion>,
    val aiStatusNote: String = ""
)

data class CoachMockAnalysisResult(
    val detailedFeedback: String,
    val repeatedMistakes: List<String>,
    val newMistakes: List<String>,
    val nextSteps: List<String>
)

object GeminiApiClient {
    private val MODEL_CHAIN = listOf(
        "gemini-3.5-flash-lite",
        "gemini-3.5-flash",
        "gemini-3.6-flash",
        "gemini-3.1-flash-lite",
        "gemini-2.5-flash"
    )

    @Volatile
    private var cachedWorkingModel: String? = null

    private fun discoverGenerateContentModels(cleanKey: String): List<String> {
        return runCatching {
            val url = "https://generativelanguage.googleapis.com/v1beta/models?key=$cleanKey"
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()
            if (code !in 200..299) return@runCatching emptyList()

            val arr = JSONObject(body).optJSONArray("models") ?: return@runCatching emptyList()
            val found = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val m = arr.optJSONObject(i) ?: continue
                val rawName = m.optString("name", "").removePrefix("models/")
                val lower = rawName.lowercase()
                if (!lower.startsWith("gemini-")) continue
                if (lower.contains("embedding") || lower.contains("imagen") || lower.contains("veo") ||
                    lower.contains("tts") || lower.contains("audio") || lower.contains("robotics") ||
                    lower.contains("banana") || lower.contains("computer-use")
                ) continue
                val methods = m.optJSONArray("supportedGenerationMethods")
                var supportsGen = false
                if (methods != null) {
                    for (j in 0 until methods.length()) {
                        if (methods.optString(j) == "generateContent") {
                            supportsGen = true
                            break
                        }
                    }
                }
                if (supportsGen) found.add(rawName)
            }
            // Prefer flash-lite, then flash, newest version first
            found.sortedWith(
                compareBy<String>(
                    {
                        when {
                            it.contains("flash-lite", ignoreCase = true) -> 0
                            it.contains("flash", ignoreCase = true) -> 1
                            else -> 2
                        }
                    },
                    { -it.length }
                ).thenByDescending { it }
            ).distinct().take(6)
        }.getOrDefault(emptyList())
    }

    private fun isReadableTextLine(s: String): Boolean {
        val trimmed = s.trim()
        if (trimmed.length < 12) return false
        val normalChars = trimmed.count { it.isLetterOrDigit() || it == ' ' || it in ".,:;?!-'\"()/%+&" }
        val ratio = normalChars.toDouble() / trimmed.length.toDouble()
        if (ratio < 0.88) return false
        val letterRatio = trimmed.count { it.isLetter() }.toDouble() / trimmed.length.toDouble()
        if (letterRatio < 0.45) return false
        val words = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size < 3) return false
        val realWords = words.count { w -> w.length >= 2 && w.count { it.isLetter() } >= (w.length * 0.7) }
        return realWords.toDouble() / words.size.toDouble() >= 0.65
    }

    fun extractTextFromUri(context: Context, uri: Uri, fileName: String): String {
        return runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return ""
            val lower = fileName.lowercase()
            val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
            when {
                lower.endsWith(".docx") || mime.contains("wordprocessingml") ->
                    extractXmlFromZip(bytes, "word/document.xml")
                lower.endsWith(".pptx") || mime.contains("presentationml") ->
                    extractPptxSlidesText(bytes)
                lower.endsWith(".txt") || lower.endsWith(".csv") || lower.endsWith(".md") || mime.startsWith("text/") ->
                    String(bytes, Charsets.UTF_8).take(14_000)
                lower.endsWith(".pdf") || mime.contains("pdf") ->
                    extractCleanTextFromPdf(bytes)
                else -> ""
            }
        }.getOrDefault("")
    }

    private fun extractXmlFromZip(bytes: ByteArray, entryName: String): String {
        val sb = StringBuilder()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == entryName) {
                    val xml = zis.readBytes().toString(Charsets.UTF_8)
                    val stripped = xml
                        .replace(Regex("</w:p>"), "\n")
                        .replace(Regex("<[^>]+>"), " ")
                        .replace(Regex("\\s+"), " ")
                    sb.append(stripped)
                    break
                }
                entry = zis.nextEntry
            }
        }
        return sb.toString().trim().take(14_000)
    }

    private fun extractPptxSlidesText(bytes: ByteArray): String {
        val sb = StringBuilder()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name.startsWith("ppt/slides/slide") && entry.name.endsWith(".xml")) {
                    val xml = zis.readBytes().toString(Charsets.UTF_8)
                    val stripped = xml.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ")
                    sb.append(stripped).append("\n")
                }
                entry = zis.nextEntry
            }
        }
        return sb.toString().trim().take(14_000)
    }

    /**
     * Strictly extracts only genuine human-readable text from uncompressed PDF segments,
     * rejecting compressed FlateDecode binary garbage (fixes garbled characters bug).
     */
    private fun extractCleanTextFromPdf(bytes: ByteArray): String {
        val raw = String(bytes, Charsets.ISO_8859_1)
        val matches = Regex("\\(([^()\\\\]{8,220})\\)").findAll(raw)
            .map { it.groupValues[1].trim() }
            .filter { isReadableTextLine(it) }
            .take(120)
            .joinToString(" ")
        return matches.take(8_000)
    }

    private fun loadCompressedImageBase64(context: Context, uri: Uri): Pair<String, String>? {
        return runCatching {
            val mime = context.contentResolver.getType(uri) ?: return null
            if (!mime.startsWith("image/")) return null
            val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            if (raw.size <= 3 * 1024 * 1024) {
                mime to Base64.encodeToString(raw, Base64.NO_WRAP)
            } else {
                val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return null
                val scale = 1280f / maxOf(bmp.width, bmp.height).coerceAtLeast(1)
                val resized = if (scale < 1f) {
                    Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true)
                } else bmp
                val baos = ByteArrayOutputStream()
                resized.compress(Bitmap.CompressFormat.JPEG, 82, baos)
                "image/jpeg" to Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            }
        }.getOrNull()
    }

    private data class PreparedAttachment(
        val mimeType: String,
        val inlineBase64: String? = null,
        val fileUri: String? = null,
        val sizeBytes: Long = 0L,
        val error: String = ""
    )

    private fun readUriBytes(context: Context, uri: Uri): ByteArray? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()
    }

    private fun isPdfBytes(raw: ByteArray, mime: String, fileName: String): Boolean {
        val hasPdfMagic = raw.size >= 4 &&
            raw[0] == '%'.code.toByte() &&
            raw[1] == 'P'.code.toByte() &&
            raw[2] == 'D'.code.toByte() &&
            raw[3] == 'F'.code.toByte()
        return hasPdfMagic || mime.contains("pdf") || fileName.lowercase().endsWith(".pdf")
    }

    private fun uploadToGeminiFilesApi(cleanKey: String, raw: ByteArray, mimeType: String, displayName: String): Result<String> {
        return runCatching {
            val endpoint = "https://generativelanguage.googleapis.com/upload/v1beta/files?uploadType=media&key=$cleanKey"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 30_000
                readTimeout = 120_000
                doOutput = true
                setRequestProperty("X-Goog-Upload-Protocol", "raw")
                setRequestProperty("Content-Type", mimeType)
                setRequestProperty("X-Goog-Upload-File-Name", displayName.ifBlank { "document.pdf" })
            }
            conn.outputStream.use { it.write(raw) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(body).optJSONObject("error")?.optString("message", "") }.getOrNull().orEmpty()
                throw IllegalStateException("File upload HTTP $code: ${msg.ifBlank { "Upload rejected" }}")
            }
            val fileUri = JSONObject(body).optJSONObject("file")?.optString("uri", "").orEmpty()
            if (fileUri.isBlank()) throw IllegalStateException("Gemini Files API returned empty file URI")
            fileUri
        }
    }

    private fun prepareAttachmentForGemini(
        context: Context,
        cleanKey: String,
        uri: Uri,
        fileName: String
    ): PreparedAttachment {
        val raw = readUriBytes(context, uri)
            ?: return PreparedAttachment(mimeType = "", error = "Could not open attached file '$fileName'. Please re-attach it.")
        if (raw.isEmpty()) {
            return PreparedAttachment(mimeType = "", error = "Attached file '$fileName' is empty (0 bytes).")
        }
        val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
        if (isPdfBytes(raw, mime, fileName)) {
            if (raw.size > 100 * 1024 * 1024) {
                return PreparedAttachment(mimeType = "application/pdf", sizeBytes = raw.size.toLong(), error = "PDF is larger than 100 MB (${raw.size / (1024 * 1024)} MB). Please split or compress it.")
            }
            // Use inline_data for PDFs <= 8 MB (fast single call), Files API for 8 MB - 50 MB
            return if (raw.size <= 8 * 1024 * 1024) {
                PreparedAttachment(
                    mimeType = "application/pdf",
                    inlineBase64 = Base64.encodeToString(raw, Base64.NO_WRAP),
                    sizeBytes = raw.size.toLong()
                )
            } else {
                val uploaded = uploadToGeminiFilesApi(cleanKey, raw, "application/pdf", fileName)
                if (uploaded.isSuccess) {
                    PreparedAttachment(
                        mimeType = "application/pdf",
                        fileUri = uploaded.getOrThrow(),
                        sizeBytes = raw.size.toLong()
                    )
                } else {
                    PreparedAttachment(
                        mimeType = "application/pdf",
                        sizeBytes = raw.size.toLong(),
                        error = uploaded.exceptionOrNull()?.message ?: "Could not upload large PDF to Gemini."
                    )
                }
            }
        }
        val img = loadCompressedImageBase64(context, uri)
        if (img != null) {
            return PreparedAttachment(mimeType = img.first, inlineBase64 = img.second, sizeBytes = raw.size.toLong())
        }
        return PreparedAttachment(mimeType = mime, sizeBytes = raw.size.toLong())
    }

    private fun loadPdfInlineBase64(context: Context, uri: Uri, fileName: String): Pair<String, String>? {
        val raw = readUriBytes(context, uri) ?: return null
        val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
        if (!isPdfBytes(raw, mime, fileName)) return null
        return if (raw.size <= 14 * 1024 * 1024) {
            "application/pdf" to Base64.encodeToString(raw, Base64.NO_WRAP)
        } else null
    }


    /**
     * Fetches title and readable text from an Article Link or YouTube URL so Gemini can quiz directly from it.
     */
    private fun fetchWebArticleText(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
            return ""
        }
        return runCatching {
            val conn = (URL(trimmed).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 15_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Android 14; Mobile) BankerApp/3.0")
            }
            val code = conn.responseCode
            val html = if (code in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText().take(120_000) }
            } else ""
            conn.disconnect()
            if (html.isBlank()) return@runCatching ""
            val title = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                .find(html)?.groupValues?.get(1)?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
            val metaDesc = Regex("<meta[^>]+name=[\"']description[\"'][^>]+content=[\"']([^\"']+)[\"']", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.get(1)?.trim().orEmpty()
            val cleaned = html
                .replace(Regex("<script[^>]*>.*?</script>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
                .replace(Regex("<style[^>]*>.*?</style>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
                .replace(Regex("<[^>]+>"), " ")
                .replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace(Regex("\\s+"), " ")
                .trim()
            buildString {
                if (title.isNotBlank()) append("Title: $title\n")
                if (metaDesc.isNotBlank()) append("Description: $metaDesc\n")
                if (cleaned.isNotBlank()) append("Page Text:\n${cleaned.take(10_000)}")
            }.trim()
        }.getOrDefault("")
    }

    private fun isTopicPromptRequest(notes: String, sourceType: String): Boolean {
        val t = notes.trim()
        if (t.isBlank()) return false
        if (sourceType.equals("Article Link", ignoreCase = true) || sourceType.equals("YouTube", ignoreCase = true)) {
            return true
        }
        val lower = t.lowercase()
        val actionLead = listOf(
            "make ", "create ", "generate ", "give ", "ask ", "quiz ", "test ",
            "questions on", "question on", "questions about", "mcq on", "mcqs on",
            "prepare ", "provide ", "latest ", "current ", "list of"
        ).any { lower.startsWith(it) || lower.contains("make a quiz") || lower.contains("quiz of ") || lower.contains("quiz on ") }
        val sentenceCount = t.split(Regex("[.!?\\n]+")).count { it.trim().length >= 12 }
        return actionLead || (t.length < 260 && sentenceCount <= 2)
    }

    private suspend fun callGemini(
        apiKey: String,
        prompt: String,
        inlineMimeType: String? = null,
        inlineBase64: String? = null,
        expectJson: Boolean = false,
        fileDataUri: String? = null,
        systemInstruction: String? = null,
        enableGoogleSearch: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) return@withContext Result.failure(IllegalStateException("No Gemini API key saved"))

        val candidatesToTry = LinkedHashSet<String>()
        cachedWorkingModel?.let { candidatesToTry.add(it) }
        candidatesToTry.addAll(MODEL_CHAIN)

        var lastError = "Gemini API request failed"
        var triedDiscovery = false
        val queue = ArrayDeque(candidatesToTry)

        while (queue.isNotEmpty()) {
            val model = queue.removeFirst()
            val attempt = runCatching {
                val parts = JSONArray()
                if (!inlineMimeType.isNullOrBlank() && !fileDataUri.isNullOrBlank()) {
                    parts.put(
                        JSONObject().put(
                            "file_data",
                            JSONObject()
                                .put("mime_type", inlineMimeType)
                                .put("file_uri", fileDataUri)
                        )
                    )
                } else if (!inlineMimeType.isNullOrBlank() && !inlineBase64.isNullOrBlank()) {
                    parts.put(
                        JSONObject().put(
                            "inline_data",
                            JSONObject()
                                .put("mime_type", inlineMimeType)
                                .put("data", inlineBase64)
                        )
                    )
                }
                parts.put(JSONObject().put("text", prompt))

                val payload = JSONObject().put(
                    "contents",
                    JSONArray().put(JSONObject().put("parts", parts))
                )
                if (!systemInstruction.isNullOrBlank()) {
                    payload.put(
                        "system_instruction",
                        JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
                    )
                }
                if (enableGoogleSearch) {
                    payload.put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
                }
                if (expectJson && !enableGoogleSearch) {
                    payload.put(
                        "generationConfig",
                        JSONObject().put("responseMimeType", "application/json")
                    )
                }

                val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$cleanKey"
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 25_000
                    readTimeout = 90_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val responseText = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                conn.disconnect()

                if (code !in 200..299) {
                    val apiMsg = runCatching {
                        JSONObject(responseText).optJSONObject("error")?.optString("message", "")
                    }.getOrNull().orEmpty().take(140)
                    throw IllegalStateException("HTTP $code ($model): ${apiMsg.ifBlank { "Request rejected" }}")
                }
                val root = JSONObject(responseText)
                val candidates = root.optJSONArray("candidates")
                val text = candidates?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text", "")
                    .orEmpty()
                if (text.isBlank()) throw IllegalStateException("Empty response from $model")
                text
            }
            if (attempt.isSuccess) {
                cachedWorkingModel = model
                return@withContext attempt
            }
            val msg = attempt.exceptionOrNull()?.message ?: "Unknown error"
            lastError = msg
            if (cachedWorkingModel == model) cachedWorkingModel = null
            // If invalid API key (HTTP 400/403 with API key error), don't waste time retrying other models
            if (msg.contains("API key not valid", ignoreCase = true) || msg.contains("HTTP 403")) {
                break
            }
            // If all hardcoded models failed (e.g. future deprecation), auto-discover live models from the API
            if (queue.isEmpty() && !triedDiscovery) {
                triedDiscovery = true
                val discovered = discoverGenerateContentModels(cleanKey)
                discovered.filter { it !in candidatesToTry }.forEach {
                    candidatesToTry.add(it)
                    queue.addLast(it)
                }
            }
        }
        Result.failure(IllegalStateException(lastError))
    }

    /** 1-tap API key verification in Profile */
    suspend fun testApiKey(apiKey: String): Result<String> {
        cachedWorkingModel = null
        val res = callGemini(
            apiKey = apiKey,
            prompt = "Reply with ONLY: Connected!"
        )
        return res.map { "✅ Gemini AI Studio key is active! (Model: ${cachedWorkingModel ?: "gemini-3.5-flash-lite"})" }
    }

    /**
     * AI Tutor Quiz Generator (YouTube / PDF / Notes -> 5, 10, 20, 30 questions | Easy/Med/Hard | MCQ/TF/Fill/One-Word)
     */
    suspend fun analyzeStudyMaterial(
        context: Context,
        apiKey: String,
        aspirantName: String,
        subject: Subject,
        sourceLabel: String,
        sourceType: String,
        linkOrNotes: String,
        fileUri: Uri?,
        questionCount: Int = 5,
        difficulty: QuizDifficulty = QuizDifficulty.MEDIUM,
        questionType: QuizQuestionType = QuizQuestionType.MCQ,
        outputLanguage: String = "Auto",
        customPrompt: String = "",
        focusWeakAreas: List<String> = emptyList()
    ): StudyMaterialAnalysisResult = withContext(Dispatchers.IO) {
        val cleanNotes = linkOrNotes.trim()
        val extracted = if (fileUri != null) extractTextFromUri(context, fileUri, sourceLabel) else ""
        val fetchedWeb = if (fileUri == null && (sourceType.equals("Article Link", ignoreCase = true) || sourceType.equals("YouTube", ignoreCase = true))) {
            fetchWebArticleText(cleanNotes)
        } else ""
        val isTopicMode = fileUri == null && isTopicPromptRequest(cleanNotes, sourceType)
        val combinedContext = buildString {
            append("Source: $sourceLabel ($sourceType)\n")
            if (fileUri != null && cleanNotes.isNotBlank()) {
                append("USER FOCUS INSTRUCTION (MUST FOLLOW):\n${cleanNotes.take(4000)}\n")
            } else if (cleanNotes.isNotBlank()) {
                if (isTopicMode) {
                    append("USER TOPIC / QUESTION REQUEST:\n${cleanNotes.take(4000)}\n")
                } else {
                    append("=== PASTED STUDY NOTES / CHAPTER TEXT ===\n${cleanNotes.take(30_000)}\n=== END OF PASTED NOTES ===\n")
                }
            }
            if (fetchedWeb.isNotBlank()) append("=== FETCHED WEB / VIDEO CONTENT ===\n${fetchedWeb.take(12_000)}\n")
            if (extracted.isNotBlank()) append("Extracted Text:\n${extracted.take(12_000)}\n")
        }

        var apiErrorNote = ""
        if (apiKey.isNotBlank()) {
            val cleanKey = apiKey.trim()
            var prepared: PreparedAttachment? = null
            if (fileUri != null) {
                prepared = prepareAttachmentForGemini(context, cleanKey, fileUri, sourceLabel)
                if (prepared.error.isNotBlank()) {
                    apiErrorNote = prepared.error
                }
            }

            val hasBinaryAttachment = prepared != null && (!prepared.inlineBase64.isNullOrBlank() || !prepared.fileUri.isNullOrBlank())
            val hasTextContext = extracted.isNotBlank() || linkOrNotes.isNotBlank()

            if (fileUri != null && !hasBinaryAttachment && !hasTextContext) {
                if (apiErrorNote.isBlank()) {
                    apiErrorNote = "Could not attach '$sourceLabel' to Gemini. Please re-select the PDF and try again."
                }
            } else if (apiErrorNote.isBlank()) {
                val typeRule = when (questionType) {
                    QuizQuestionType.MCQ -> "5-option Bank Exam MCQs (Options A, B, C, D, E) with options array of EXACTLY length 5 and correctIndex (0..4)"
                    QuizQuestionType.TRUE_FALSE -> "True/False questions with options: [\"True\", \"False\"] and correctIndex (0 or 1)"
                    QuizQuestionType.FILL_BLANK -> "Fill-in-the-blank questions with '____' in the question, options: [], correctIndex: 0, and exact short answer in expectedTextAnswer"
                    QuizQuestionType.ONE_WORD -> "One-word answer questions with options: [], correctIndex: 0, and exact 1-2 word answer in expectedTextAnswer"
                }
                val strictSystem = if (isTopicMode) {
                    """
You are an expert Indian Bank Exam & General Knowledge AI Tutor for $aspirantName.
MANDATORY RULES:
1. The user has requested a quiz on a specific topic, article, or YouTube video. Use accurate, up-to-date real-world facts (including Google Search results when available) to create genuine, well-researched exam-grade questions on EXACTLY what the user asked for.
2. NEVER repeat the user's prompt words as a fill-in-the-blank or loop the same facts across questions. Every single question must test a DISTINCT, real fact or concept from the requested topic.
3. Provide clear, accurate explanations and crisp summary bullets.
4. Return ONLY raw valid JSON (no markdown fences, no commentary outside JSON).
                    """.trimIndent()
                } else {
                    """
You are a strict document-grounded Indian Bank Exam tutor for $aspirantName.
MANDATORY RULES:
1. Read the attached PDF/image or pasted study notes carefully.
2. ENGLISH ONLY: If the PDF is bilingual (English + Hindi), extract ONLY the English text. NEVER include Hindi text anywhere in summary, passage, question, options, or explanation.
3. COMPLETE PASSAGE / PUZZLE / DI / RC DATA (CRITICAL — GUIDELY STYLE):
   - Whenever a question belongs to a Reasoning Puzzle, Seating Arrangement, Floor/Box Puzzle, Blood Relation set, Coding-Decoding set, Syllogism/Inequality set, Quantitative Data Interpretation (DI table/bar/pie/line chart/caselet), or English Reading Comprehension / Cloze Test, you MUST put the COMPLETE, UNABRIDGED English directions, ALL clues, ALL statements, and ALL data/table values into the "passage" field of EVERY sub-question in that set!
   - NEVER summarize, shorten, or omit any clue or number — the student must be able to solve every sub-question directly from the "passage" field without opening the PDF!
   - For DI charts/graphs/diagrams in a PDF, format the exact data values in "passage" AND set "sourcePageNumber" to the exact 1-based PDF page number and "hasVisualChart": true.
   - SOLUTION PAGE IMAGE (PDFs): If the PDF contains an answer key, worked solution, seating table, or DI calculation on a specific page, set "solutionPageNumber" to that exact 1-based PDF page number (otherwise 0). This solution image will ONLY be shown AFTER the student submits the quiz!
4. 5 OPTIONS (A–E): For MCQ type, ALWAYS output EXACTLY 5 options (A, B, C, D, E) matching Indian Bank Exam / Guidely format (use "None of these" or "Cannot be determined" if the PDF has 5th option like that).
5. Generate EVERY question exclusively from the attached file/notes and NEVER repeat the same question in a loop.
                    """.trimIndent()
                }

                val prompt = """
${if (isTopicMode) "Generate $questionCount fresh, unique, factually accurate questions strictly matching the user's requested topic/source below. Do NOT repeat the same question or data in a loop." else "Analyze the attached file / study material below and create $questionCount unique questions STRICTLY from this material ONLY. Do NOT ask unrelated questions outside this material."}
Settings: Count=$questionCount, Difficulty=${difficulty.label}, Type=$typeRule.
${if (customPrompt.isNotBlank()) "Custom Prompt Settings: $customPrompt" else ""}
${if (focusWeakAreas.isNotEmpty()) "PRIORITY WEAK AREAS TO TARGET: ${focusWeakAreas.joinToString("; ")}" else ""}
Return ONLY valid JSON matching this exact schema (summary MUST be a single string with bullet points separated by \n):
{
  "summary": "• Key point 1\n• Key point 2\n• Key point 3\n• Key point 4\n• Key point 5",
  "questions": [
    {
      "passage": "COMPLETE unabridged English directions, puzzle clues, seating conditions, DI table/data, or RC passage required to solve this question (leave empty string ONLY if standalone question with no shared data; NEVER include Hindi)",
      "sourcePageNumber": 0,
      "hasVisualChart": false,
      "solutionPageNumber": 0,
      "question": "The specific sub-question text in English ONLY",
      "options": ["Option A", "Option B", "Option C", "Option D", "Option E"],
      "correctIndex": 0,
      "expectedTextAnswer": "",
      "explanation": "Clear step-by-step solution/arrangement proving the correct answer",
      "formula": "Optional formula if applicable",
      "stepByStep": "Optional step-by-step reasoning",
      "topicTag": "Specific sub-topic label (e.g., Linear Seating Puzzle, Table DI, Syllogism)"
    }
  ]
}
Input & context:
$combinedContext
                """.trimIndent()

                var aiRes = callGemini(
                    apiKey = cleanKey,
                    prompt = prompt,
                    inlineMimeType = prepared?.mimeType?.ifBlank { null },
                    inlineBase64 = prepared?.inlineBase64,
                    expectJson = true,
                    fileDataUri = prepared?.fileUri,
                    systemInstruction = strictSystem,
                    enableGoogleSearch = isTopicMode
                )
                // If Google Search tool is not supported on the user's key/model combo, retry cleanly without search tool
                if (aiRes.isFailure && isTopicMode) {
                    aiRes = callGemini(
                        apiKey = cleanKey,
                        prompt = prompt,
                        inlineMimeType = null,
                        inlineBase64 = null,
                        expectJson = true,
                        fileDataUri = null,
                        systemInstruction = strictSystem,
                        enableGoogleSearch = false
                    )
                }
                if (aiRes.isSuccess) {
                    val parsed = parseStudyMaterialJson(aiRes.getOrThrow(), subject, questionType)
                    if (parsed != null) {
                        val badge = when {
                            hasBinaryAttachment && prepared != null -> {
                                val sizeLabel = if (prepared.sizeBytes >= 1024 * 1024) {
                                    String.format("%.1f MB", prepared.sizeBytes / (1024.0 * 1024.0))
                                } else {
                                    "${(prepared.sizeBytes / 1024).coerceAtLeast(1)} KB"
                                }
                                "📄 Read attached file: $sourceLabel ($sizeLabel · ${cachedWorkingModel ?: "Gemini"})\n\n"
                            }
                            cleanNotes.isNotBlank() -> {
                                val wc = cleanNotes.split(Regex("\\s+")).count { it.isNotEmpty() }
                                "📝 Read pasted notes ($wc words · ${cachedWorkingModel ?: "Gemini"})\n\n"
                            }
                            else -> ""
                        }
                        return@withContext parsed.copy(simpleSummary = badge + parsed.simpleSummary)
                    }
                    apiErrorNote = "Gemini returned an unexpected format. Please tap Generate again."
                } else {
                    apiErrorNote = aiRes.exceptionOrNull()?.message ?: "Gemini API call failed."
                }
            }
        }

        // Clean fallback (NEVER outputs binary PDF garbage and NEVER turns a short topic request into blanked-out MCQs!)
        val notesForFallback = if (isTopicMode || (fileUri != null && cleanNotes.length < 80)) "" else cleanNotes
        val sourceText = (extracted + "\n" + notesForFallback).trim()
        val rawLines = sourceText.split(Regex("[\\r\\n]+"))
            .map { it.trim().replace(Regex("^[•\\-*\\d.)]+\\s*"), "") }
            .filter { it.length >= 8 }
        val sentences = (rawLines + sourceText.split(Regex("[.!?]+")).map { it.trim() })
            .filter { isReadableTextLine(it) }
            .distinct()

        val summary = buildString {
            if (apiErrorNote.isNotBlank()) {
                append("⚠️ Live Gemini AI could not process this request: $apiErrorNote\n")
                append("• Check your API key in Profile (tap 'Test API Key') or ensure PDF is under 14 MB & internet is on.\n\n")
            }
            append("Offline Study Breakdown for $aspirantName ($sourceType · ${difficulty.label}):\n")
            append("• Source: ${sourceLabel.ifBlank { subject.label }}\n")
            if (sentences.isNotEmpty()) {
                sentences.take(4).forEach { s -> append("• ${s.take(140)}\n") }
            } else {
                append("• This PDF uses compressed/scanned pages that require live Gemini AI to read.\n")
                append("• Showing ${questionCount} curated ${subject.label} practice questions below in the meantime.\n")
            }
            if (apiKey.isBlank()) {
                append("• Tip: Paste your free Gemini API Key in Profile and tap 'Save Profile' for live PDF reading.")
            }
        }

        val generated = buildLocalMaterialQuestions(
            subject = subject,
            sentences = sentences,
            count = questionCount,
            questionType = questionType
        )
        StudyMaterialAnalysisResult(simpleSummary = summary, questions = generated, aiStatusNote = apiErrorNote)
    }

    private fun buildLocalMaterialQuestions(
        subject: Subject,
        sentences: List<String>,
        count: Int,
        questionType: QuizQuestionType
    ): List<McqQuestion> {
        val out = mutableListOf<McqQuestion>()
        val basePool = BankerRepository.dailyMcqsForDate(subject)

        for (i in 0 until count) {
            val id = "mat_${UUID.randomUUID().toString().take(8)}_$i"
            val sent = sentences.getOrNull(i % sentences.size.coerceAtLeast(1))
            if (sent != null && sentences.isNotEmpty()) {
                val words = sent.split(Regex("\\s+")).filter { it.length >= 5 && it.all(Char::isLetter) }
                val keyword = words.maxByOrNull { it.length } ?: "Concept"
                when (questionType) {
                    QuizQuestionType.TRUE_FALSE -> {
                        out.add(
                            McqQuestion(
                                id = id, subject = subject,
                                question = "True or False (from your notes): \"$sent\"",
                                options = listOf("True", "False"),
                                correctIndex = 0,
                                explanation = "This statement comes directly from your uploaded material.",
                                topicTag = "Material Check",
                                questionType = QuizQuestionType.TRUE_FALSE
                            )
                        )
                    }
                    QuizQuestionType.FILL_BLANK -> {
                        val blanked = sent.replaceFirst(keyword, "______", ignoreCase = true)
                        out.add(
                            McqQuestion(
                                id = id, subject = subject,
                                question = "Fill in the blank: $blanked",
                                options = emptyList(),
                                correctIndex = 0,
                                explanation = "The missing key term from your material is '$keyword'.",
                                topicTag = "Fill in Blanks",
                                questionType = QuizQuestionType.FILL_BLANK,
                                expectedTextAnswer = keyword
                            )
                        )
                    }
                    QuizQuestionType.ONE_WORD -> {
                        val blanked = sent.replaceFirst(keyword, "[ ? ]", ignoreCase = true)
                        out.add(
                            McqQuestion(
                                id = id, subject = subject,
                                question = "One-word answer — which term fits [ ? ]: $blanked",
                                options = emptyList(),
                                correctIndex = 0,
                                explanation = "Answer: '$keyword' — directly from your study notes.",
                                topicTag = "One-Word",
                                questionType = QuizQuestionType.ONE_WORD,
                                expectedTextAnswer = keyword
                            )
                        )
                    }
                    QuizQuestionType.MCQ -> {
                        val sepMatch = Regex("^(.{3,60}?)\\s*(?:[:\\-–—=]|means)\\s+(.{6,160})$", RegexOption.IGNORE_CASE).find(sent)
                        if (sepMatch != null) {
                            val term = sepMatch.groupValues[1].trim()
                            val meaning = sepMatch.groupValues[2].trim()
                            val otherMeanings = sentences
                                .mapNotNull { s ->
                                    val m = Regex("^(.{3,60}?)\\s*(?:[:\\-–—=]|means)\\s+(.{6,160})$", RegexOption.IGNORE_CASE).find(s)
                                    m?.groupValues?.get(2)?.trim()
                                }
                                .filter { !it.equals(meaning, ignoreCase = true) && it.length >= 4 }
                                .distinct()
                                .shuffled()
                                .take(4)
                            val fallbackDistractors = listOf(
                                "Opposite of what is stated in the notes",
                                "An unrelated exception not mentioned here",
                                "None of the above",
                                "Cannot be determined"
                            )
                            val distractors = (otherMeanings + fallbackDistractors).distinct().take(4)
                            val opts = (listOf(meaning) + distractors).shuffled()
                            out.add(
                                McqQuestion(
                                    id = id, subject = subject,
                                    question = "According to your notes, what does '$term' mean / refer to?",
                                    options = opts,
                                    correctIndex = opts.indexOf(meaning).coerceAtLeast(0),
                                    explanation = "From your notes: \"$sent\"",
                                    topicTag = "Pasted Notes",
                                    questionType = QuizQuestionType.MCQ
                                )
                            )
                        } else {
                            val blanked = sent.replaceFirst(keyword, "______", ignoreCase = true)
                            val poolWords = sentences.flatMap { s ->
                                s.split(Regex("\\s+")).filter { it.length >= 5 && it.all(Char::isLetter) }
                            }.distinct().filterNot { it.equals(keyword, ignoreCase = true) }.shuffled().take(4)
                            val distractors = (poolWords + listOf("Context", "Process", "Factor", "Principle", "None of these"))
                                .distinct()
                                .filterNot { it.equals(keyword, ignoreCase = true) }
                                .take(4)
                            val opts = (listOf(keyword) + distractors).shuffled()
                            out.add(
                                McqQuestion(
                                    id = id, subject = subject,
                                    question = "Complete the statement from your notes: $blanked",
                                    options = opts,
                                    correctIndex = opts.indexOf(keyword).coerceAtLeast(0),
                                    explanation = "From your notes: \"$sent\"",
                                    topicTag = "Pasted Notes",
                                    questionType = QuizQuestionType.MCQ
                                )
                            )
                        }
                    }
                }
            } else {
                val base = basePool[i % basePool.size]
                val ansText = base.options.getOrElse(base.correctIndex) { "" }
                when (questionType) {
                    QuizQuestionType.MCQ -> out.add(base.copy(id = id, questionType = QuizQuestionType.MCQ))
                    QuizQuestionType.TRUE_FALSE -> out.add(
                        base.copy(
                            id = id,
                            question = "True or False: For '${base.question}', the correct answer is '$ansText'.",
                            options = listOf("True", "False"),
                            correctIndex = 0,
                            questionType = QuizQuestionType.TRUE_FALSE
                        )
                    )
                    QuizQuestionType.FILL_BLANK, QuizQuestionType.ONE_WORD -> out.add(
                        base.copy(
                            id = id,
                            options = emptyList(),
                            correctIndex = 0,
                            questionType = questionType,
                            expectedTextAnswer = ansText
                        )
                    )
                }
            }
        }
        return out
    }

    private fun parseStudyMaterialJson(
        raw: String,
        subject: Subject,
        questionType: QuizQuestionType
    ): StudyMaterialAnalysisResult? {
        return runCatching {
            val cleaned = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            if (start == -1 || end <= start) return null
            val obj = JSONObject(cleaned.substring(start, end + 1))
            val summaryRaw = obj.opt("summary")
            val summary = when (summaryRaw) {
                is JSONArray -> (0 until summaryRaw.length())
                    .map { "• " + summaryRaw.optString(it).trim().removePrefix("•").trim() }
                    .filter { it.length > 2 }
                    .joinToString("\n")
                is String -> summaryRaw.trim()
                else -> obj.optString("summary", "").trim()
            }
            val arr = obj.optJSONArray("questions") ?: JSONArray()
            val qs = mutableListOf<McqQuestion>()
            for (i in 0 until arr.length()) {
                val qObj = arr.optJSONObject(i) ?: continue
                val optsArr = qObj.optJSONArray("options") ?: JSONArray()
                val opts = (0 until optsArr.length()).map { optsArr.optString(it) }.filter { it.isNotBlank() }
                val expected = qObj.optString("expectedTextAnswer", "").trim()
                val safeOpts = when (questionType) {
                    QuizQuestionType.TRUE_FALSE -> if (opts.size >= 2) opts.take(2) else listOf("True", "False")
                    QuizQuestionType.FILL_BLANK, QuizQuestionType.ONE_WORD -> emptyList()
                    QuizQuestionType.MCQ -> if (opts.size >= 2) opts else continue
                }
                qs.add(
                    McqQuestion(
                        id = "mat_${UUID.randomUUID().toString().take(8)}_$i",
                        subject = subject,
                        question = qObj.optString("question", ""),
                        options = safeOpts,
                        correctIndex = if (safeOpts.isNotEmpty()) qObj.optInt("correctIndex", 0).coerceIn(0, safeOpts.lastIndex) else 0,
                        explanation = qObj.optString("explanation", "Review this concept carefully."),
                        topicTag = qObj.optString("topicTag", subject.shortLabel),
                        formula = qObj.optString("formula", ""),
                        stepByStep = qObj.optString("stepByStep", ""),
                        questionType = questionType,
                        expectedTextAnswer = expected.ifBlank { safeOpts.getOrElse(qObj.optInt("correctIndex", 0)) { "" } },
                        passage = qObj.optString("passage", "").trim(),
                        sourcePageNumber = qObj.optInt("sourcePageNumber", 0).coerceAtLeast(0),
                        hasVisualChart = qObj.optBoolean("hasVisualChart", false),
                        solutionPageNumber = qObj.optInt("solutionPageNumber", 0).coerceAtLeast(0)
                    )
                )
            }
            if (summary.isBlank() || qs.isEmpty()) null
            else StudyMaterialAnalysisResult(simpleSummary = summary, questions = qs)
        }.getOrNull()
    }

    /**
     * Generates NoteGPT-style Learning Insights (Strengths + Areas to Improve) after submitting an AI quiz.
     */
    suspend fun generateQuizLearningInsights(
        apiKey: String,
        aspirantName: String,
        subject: Subject,
        title: String,
        questions: List<McqQuestion>,
        attempts: Map<String, McqAttemptRecord>
    ): Pair<List<String>, List<String>> = withContext(Dispatchers.IO) {
        val correctQs = questions.filter { attempts[it.id]?.isCorrect == true }
        val wrongQs = questions.filter { val a = attempts[it.id]; a != null && !a.isCorrect }
        val unansweredQs = questions.filter { !attempts.containsKey(it.id) }

        if (apiKey.isNotBlank() && questions.isNotEmpty()) {
            val detailSummary = buildString {
                append("Quiz: $title | Section: ${subject.label} | Score: ${correctQs.size}/${questions.size}\n")
                append("CORRECT QUESTIONS:\n")
                correctQs.take(12).forEachIndexed { idx, q ->
                    append("${idx + 1}. [${q.topicTag}] ${q.question.take(110)} -> Correct: ${q.options.getOrElse(q.correctIndex) { q.expectedTextAnswer }}\n")
                }
                append("INCORRECT QUESTIONS:\n")
                wrongQs.take(12).forEachIndexed { idx, q ->
                    val chosen = attempts[q.id]?.selectedOption ?: -1
                    val chosenText = q.options.getOrElse(chosen) { "Wrong answer" }
                    val rightText = q.options.getOrElse(q.correctIndex) { q.expectedTextAnswer }
                    append("${idx + 1}. [${q.topicTag}] ${q.question.take(110)} | User chose: $chosenText | Correct: $rightText\n")
                }
                if (unansweredQs.isNotEmpty()) {
                    append("UNANSWERED: ${unansweredQs.size} questions (${unansweredQs.take(5).joinToString { it.topicTag }})\n")
                }
            }
            val prompt = """
Analyze $aspirantName's completed quiz below and return ONLY valid JSON:
{
  "strengths": [
    "Title: Clear 2-sentence praise of specific concepts she answered correctly.",
    "Title: Second strength based on her correct answers."
  ],
  "areasToImprove": [
    "Title: Exact diagnosis of what she confused + a concrete memory tip to fix it.",
    "Title: Second improvement area (or next-level challenge if 100%)."
  ]
}
Quiz Performance Data:
$detailSummary
            """.trimIndent()

            val aiRes = callGemini(apiKey, prompt, expectJson = true)
            if (aiRes.isSuccess) {
                val parsed = runCatching {
                    val cleaned = aiRes.getOrThrow().trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
                    val obj = JSONObject(cleaned.substring(cleaned.indexOf('{'), cleaned.lastIndexOf('}') + 1))
                    val sArr = obj.optJSONArray("strengths") ?: JSONArray()
                    val wArr = obj.optJSONArray("areasToImprove") ?: JSONArray()
                    val sList = (0 until sArr.length()).map { sArr.optString(it).trim() }.filter { it.isNotBlank() }
                    val wList = (0 until wArr.length()).map { wArr.optString(it).trim() }.filter { it.isNotBlank() }
                    if (sList.isNotEmpty() || wList.isNotEmpty()) sList to wList else null
                }.getOrNull()
                if (parsed != null) return@withContext parsed
            }
        }

        // Clean structured fallback
        val fallbackStrengths = if (correctQs.isNotEmpty()) {
            correctQs.groupBy { it.topicTag }.entries.take(4).map { (tag, list) ->
                "$tag (${list.size} right): Strong accuracy on ${list.first().question.take(75)}."
            }
        } else {
            listOf("Attempted ${attempts.size}/${questions.size} questions — great start building test familiarity in ${subject.label}.")
        }
        val fallbackWeak = buildList {
            wrongQs.take(4).forEach { q ->
                val right = q.options.getOrElse(q.correctIndex) { q.expectedTextAnswer }
                add("${q.topicTag}: Revise '${q.question.take(70)}' — correct answer is '$right'. ${q.explanation.take(90)}")
            }
            if (unansweredQs.isNotEmpty()) {
                add("Unanswered Questions (${unansweredQs.size}): Practice pacing so you attempt every question in ${subject.label}.")
            }
            if (isEmpty()) {
                add("100% Accuracy! Try generating '+ More Questions' at Hard difficulty to stretch your speed.")
            }
        }
        fallbackStrengths to fallbackWeak
    }

    /**
     * AI Flashcard Maker (10/20/30/50 cards | Easy/Med/Hard | Multi-language | Custom Prompt)
     */
    suspend fun generateFlashcards(
        context: Context,
        apiKey: String,
        deck: FlashcardDeckType,
        sourceLabel: String,
        notesOrLink: String,
        fileUri: Uri?,
        cardCount: Int,
        difficulty: QuizDifficulty,
        language: String,
        cardStyle: String,
        customPrompt: String
    ): List<FlashcardItem> = withContext(Dispatchers.IO) {
        val extracted = if (fileUri != null) extractTextFromUri(context, fileUri, sourceLabel) else ""
        val today = LocalDate.now().toString()

        if (apiKey.isNotBlank()) {
            val prompt = """
Create $cardCount Bank Exam Active-Recall Flashcards for "${deck.title}".
Difficulty: ${difficulty.label} | Language: $language | Card Style: $cardStyle
Custom instruction: ${customPrompt.ifBlank { "Keep front crisp and back memorable with exam tricks." }}
Material:
Source: $sourceLabel
Notes/Link: $notesOrLink
Extracted: ${extracted.take(8000)}

Return valid JSON matching this schema:
{
  "cards": [
    {
      "front": "Concise question, word, or formula prompt",
      "back": "Crisp answer, meaning, or shortcut",
      "aiDetailedNote": "Full simple explanation + exam memory trick"
    }
  ]
}
            """.trimIndent()

            val prepared = if (fileUri != null) prepareAttachmentForGemini(context, apiKey.trim(), fileUri, sourceLabel) else null
            val aiRes = callGemini(
                apiKey = apiKey.trim(),
                prompt = prompt,
                inlineMimeType = prepared?.mimeType?.ifBlank { null },
                inlineBase64 = prepared?.inlineBase64,
                expectJson = true,
                fileDataUri = prepared?.fileUri,
                systemInstruction = "Create flashcards STRICTLY from the attached PDF/image or provided notes ONLY. Never invent unrelated general knowledge."
            )
            if (aiRes.isSuccess) {
                val parsed = runCatching {
                    val cleaned = aiRes.getOrThrow().trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
                    val obj = JSONObject(cleaned.substring(cleaned.indexOf('{'), cleaned.lastIndexOf('}') + 1))
                    val arr = obj.optJSONArray("cards") ?: JSONArray()
                    (0 until arr.length()).mapNotNull { i ->
                        val c = arr.optJSONObject(i) ?: return@mapNotNull null
                        val f = c.optString("front", "").trim()
                        val b = c.optString("back", "").trim()
                        if (f.isBlank() || b.isBlank()) null
                        else FlashcardItem(
                            deck = deck,
                            front = f,
                            back = b,
                            cardStyle = cardStyle,
                            aiDetailedNote = c.optString("aiDetailedNote", ""),
                            nextReviewDateIso = today
                        )
                    }
                }.getOrDefault(emptyList())
                if (parsed.isNotEmpty()) return@withContext parsed
            }
        }

        val lines = (extracted + "\n" + notesOrLink)
            .split(Regex("[\\n]+"))
            .map { it.trim() }
            .filter { isReadableTextLine(it) }

        val out = mutableListOf<FlashcardItem>()
        lines.take(cardCount).forEachIndexed { idx, line ->
            val parts = when {
                line.contains(":") -> line.split(":", limit = 2)
                line.contains("-") -> line.split("-", limit = 2)
                else -> listOf("Key Point #${idx + 1} (${sourceLabel.ifBlank { deck.shortLabel }})", line)
            }
            out.add(
                FlashcardItem(
                    deck = deck,
                    front = parts[0].trim(),
                    back = parts.getOrElse(1) { line }.trim(),
                    cardStyle = cardStyle,
                    aiDetailedNote = "Generated from ${sourceLabel.ifBlank { "your notes" }} ($language · ${difficulty.label}). Flip & test active recall!",
                    nextReviewDateIso = today
                )
            )
        }

        if (out.isEmpty()) {
            val topic = notesOrLink.trim().ifBlank { sourceLabel.ifBlank { deck.shortLabel } }
            val defaults = BankerRepository.initialFlashcards().filter { it.deck == deck }
            repeat(minOf(cardCount, 10)) { idx ->
                val base = defaults[idx % defaults.size]
                out.add(
                    base.copy(
                        id = UUID.randomUUID().toString(),
                        front = "[${topic.take(24)}] ${base.front}",
                        cardStyle = cardStyle,
                        aiDetailedNote = base.aiDetailedNote,
                        nextReviewDateIso = today
                    )
                )
            }
        }
        out
    }

    suspend fun explainFlashcard(apiKey: String, card: FlashcardItem): String = withContext(Dispatchers.IO) {
        if (apiKey.isNotBlank()) {
            val prompt = "Explain this Bank Exam flashcard in simple, crystal-clear steps with 1 quick memory trick:\nFront: ${card.front}\nBack: ${card.back}"
            val res = callGemini(apiKey, prompt)
            if (res.isSuccess) return@withContext res.getOrThrow().trim()
        }
        if (card.aiDetailedNote.isNotBlank()) card.aiDetailedNote
        else "Concept Breakdown:\n• Prompt: ${card.front}\n• Key Answer: ${card.back}\n• Recall Tip: Cover the back, write the answer once on paper, and re-test yourself tomorrow."
    }

    suspend fun analyzeMockTestCoach(
        context: Context,
        apiKey: String,
        aspirantName: String,
        portal: MockPortal,
        subject: Subject,
        examTitle: String,
        notes: String,
        attachmentName: String,
        attachmentMeta: String,
        attachmentUri: Uri?,
        totalQs: Int?,
        attemptedQs: Int?,
        correctQs: Int?,
        wrongQs: Int?
    ): CoachMockAnalysisResult = withContext(Dispatchers.IO) {
        var apiErrorNote = ""
        if (apiKey.isNotBlank()) {
            val img = if (attachmentUri != null) loadCompressedImageBase64(context, attachmentUri) else null
            val coachPrompt = """
You are an elite, honest, deeply encouraging Bank Exam Coach speaking directly to $aspirantName.
Review her mock test (${examTitle.ifBlank { "${portal.label} ${subject.label} Mock" }}).
Stats provided (if any): Total=$totalQs, Attempted=$attemptedQs, Correct=$correctQs, Wrong=$wrongQs.
Attachment: $attachmentName ($attachmentMeta).
Notes: $notes

Carefully inspect the attached screenshot (if any) and provide a UNIQUE analysis specific to THIS exact mock/image:
1. Exact Performance Summary: Total Questions, Attempted, Correct, Wrong, Left Blank, Accuracy %, and Net Score = Correct - (Wrong x 0.25).
2. Specific Pattern Diagnosis from this attachment/notes (skipped Puzzle/DI sets vs negative marking vs speed).
3. What-If Cutoff Math based on her exact numbers.
4. 4-step Golden Rule + tailored 7-day drill plan for ${subject.label}.
            """.trimIndent()

            val aiRes = callGemini(apiKey, coachPrompt, img?.first, img?.second, expectJson = false)
            if (aiRes.isSuccess) {
                val text = aiRes.getOrThrow().trim()
                return@withContext CoachMockAnalysisResult(
                    detailedFeedback = text,
                    repeatedMistakes = listOf("Reviewed from ${attachmentName.ifBlank { examTitle.ifBlank { portal.label } }}"),
                    newMistakes = listOf("${subject.label} pattern findings logged"),
                    nextSteps = listOf(
                        "Apply the 1-minute set scan rule on tough sets.",
                        "Practice 2 timed ${subject.shortLabel} sets daily (12 min each) for 7 days."
                    )
                )
            } else {
                apiErrorNote = aiRes.exceptionOrNull()?.message ?: "Gemini Vision call failed"
            }
        }

        val hasStats = totalQs != null || attemptedQs != null || correctQs != null || wrongQs != null
        val examLabel = examTitle.ifBlank {
            if (attachmentName.isNotBlank()) "${portal.label} · ${attachmentName.substringBeforeLast('.')}"
            else "${portal.label} ${subject.label} Mock"
        }

        val feedback = buildString {
            if (apiErrorNote.isNotBlank()) {
                append("⚠️ Live Gemini Vision note: $apiErrorNote\n\n")
            }
            append("$aspirantName, here is your ${examLabel} review:\n")
            if (attachmentName.isNotBlank()) {
                append("• File Analyzed: $attachmentName ($attachmentMeta)\n")
            }
            append("• Portal & Section: ${portal.label} · ${subject.label}\n\n")

            if (hasStats) {
                val total = totalQs ?: ((attemptedQs ?: 0).coerceAtLeast((correctQs ?: 0) + (wrongQs ?: 0))).coerceAtLeast(1)
                val correct = correctQs ?: 0
                val wrong = wrongQs ?: ((attemptedQs ?: correct) - correct).coerceAtLeast(0)
                val attempted = attemptedQs ?: (correct + wrong)
                val blank = (total - attempted).coerceAtLeast(0)
                val accuracy = if (attempted > 0) (correct * 100.0 / attempted) else 0.0
                val netScore = correct - (wrong * 0.25)
                val plus10Marks = (10 * (accuracy / 100.0)) - (10 * (1.0 - accuracy / 100.0) * 0.25)

                append("Exact Score Breakdown:\n")
                append("• Total: $total | Attempted: $attempted | Left Blank (--): $blank\n")
                append("• Correct: $correct | Wrong: $wrong\n")
                append("• Accuracy: ${String.format("%.1f", accuracy)}% ${if (accuracy >= 78.0) "— Topper level!" else "— Tighten option elimination"}\n")
                append("• Net Score: $correct - ($wrong × 0.25) = ${String.format("%.2f", netScore)}\n\n")

                if (blank >= 12) {
                    append("Diagnosis: You left $blank questions blank. Attempting just 10 of them at ${String.format("%.0f", accuracy)}% accuracy adds +${String.format("%.2f", plus10Marks)} marks → ${String.format("%.2f", netScore + plus10Marks)}!\n\n")
                } else if (wrong >= 10) {
                    append("Diagnosis: $wrong wrong answers cost -${String.format("%.2f", wrong * 0.25)} penalty marks.\n\n")
                }
            } else if (apiKey.isBlank()) {
                append("Tip: Save your free Gemini API key in Profile so Banker can read every question directly from \"$attachmentName\" — or enter Total / Attempted / Right / Wrong above!\n\n")
            }

            if (notes.isNotBlank()) {
                append("Your Noted Pain Point:\n\"${notes.trim()}\"\n\n")
            }

            val subjectRule = when (subject) {
                Subject.QUANT -> "Quant Rule: Sweep Simplification, Quadratic & Number Series first (8 min), then tackle DI sets."
                Subject.REASONING -> "Reasoning Rule: Sweep Syllogism, Inequality & Coding first, then apply the 60s scan rule on Puzzles."
                Subject.ENGLISH -> "English Rule: Complete Error Detection, Fillers & Cloze first for fast accuracy, then RC."
                Subject.STATIC_GK, Subject.CURRENT_AFFAIRS -> "GA Rule: Zero wild guessing—protect your 0.25 negative marking."
            }
            append("$subjectRule\n\n")
            append("4-Step Exam-Hall Golden Rule:\n1. Scan any tough set for 60 seconds only.\n2. If stuck, Mark for Review & move on.\n3. Lock all easy/quick questions first.\n4. Return in the last 5 minutes with elimination.")
        }

        val repeated = listOf(
            if (notes.isNotBlank()) notes.trim().take(100)
            else "Section pacing in ${subject.label} ($examLabel)"
        )
        val newM = listOf(
            if (attachmentName.isNotBlank()) "Attachment: $attachmentName ($attachmentMeta)"
            else "Score review logged for $examLabel"
        )
        val steps = listOf(
            "Re-solve skipped & wrong ${subject.shortLabel} questions from $examLabel untimed.",
            "Do 2 timed ${subject.shortLabel} sets daily (12 min each) for the next 7 days."
        )
        CoachMockAnalysisResult(feedback, repeated, newM, steps)
    }
}
