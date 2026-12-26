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
    val questions: List<McqQuestion>
)

data class CoachMockAnalysisResult(
    val detailedFeedback: String,
    val repeatedMistakes: List<String>,
    val newMistakes: List<String>,
    val nextSteps: List<String>
)

object GeminiApiClient {
    private const val MODEL_ENDPOINT =
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"

    fun extractTextFromUri(context: Context, uri: Uri, fileName: String): String {
        return runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return ""
            val lower = fileName.lowercase()
            when {
                lower.endsWith(".docx") -> extractXmlFromZip(bytes, "word/document.xml")
                lower.endsWith(".pptx") -> extractPptxSlidesText(bytes)
                lower.endsWith(".txt") || lower.endsWith(".csv") || lower.endsWith(".md") ->
                    String(bytes, Charsets.UTF_8).take(14_000)
                lower.endsWith(".pdf") -> extractReadableAsciiFromPdf(bytes)
                else -> String(bytes, Charsets.UTF_8).filter { it.code in 32..126 || it == '\n' }.take(8_000)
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

    private fun extractReadableAsciiFromPdf(bytes: ByteArray): String {
        val raw = String(bytes, Charsets.ISO_8859_1)
        val matches = Regex("\\(([^()]{4,200})\\)").findAll(raw)
            .map { it.groupValues[1].replace(Regex("[^\\x20-\\x7E]"), " ").trim() }
            .filter { it.length >= 4 && it.any { ch -> ch.isLetter() } }
            .take(180)
            .joinToString(" ")
        return matches.take(10_000)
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

    private suspend fun callGemini(
        apiKey: String,
        prompt: String,
        inlineMimeType: String? = null,
        inlineBase64: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val parts = JSONArray()
            parts.put(JSONObject().put("text", prompt))
            if (!inlineMimeType.isNullOrBlank() && !inlineBase64.isNullOrBlank()) {
                parts.put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", inlineMimeType)
                            .put("data", inlineBase64)
                    )
                )
            }
            val payload = JSONObject().put(
                "contents",
                JSONArray().put(JSONObject().put("parts", parts))
            )

            val url = URL("$MODEL_ENDPOINT?key=${apiKey.trim()}")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 25_000
                readTimeout = 60_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val responseText = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            conn.disconnect()
            if (code !in 200..299) {
                throw IllegalStateException("Gemini API HTTP $code")
            }
            val root = JSONObject(responseText)
            val candidates = root.optJSONArray("candidates")
            val text = candidates?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text", "")
                .orEmpty()
            if (text.isBlank()) throw IllegalStateException("Empty AI response")
            text
        }
    }

    /**
     * Feature #3: AI Tutor Quiz Generator (YouTube / PDF / Notes -> 5, 10, 20, 30 questions | Easy/Med/Hard | MCQ/TF/Fill/One-Word)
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
        questionType: QuizQuestionType = QuizQuestionType.MCQ
    ): StudyMaterialAnalysisResult = withContext(Dispatchers.IO) {
        val extracted = if (fileUri != null) extractTextFromUri(context, fileUri, sourceLabel) else ""
        val combinedContext = buildString {
            append("Source: $sourceLabel ($sourceType)\n")
            if (linkOrNotes.isNotBlank()) append("Notes/URL:\n$linkOrNotes\n")
            if (extracted.isNotBlank()) append("Extracted Content:\n${extracted.take(8000)}\n")
        }

        if (apiKey.isNotBlank()) {
            val typeRule = when (questionType) {
                QuizQuestionType.MCQ -> "4-option Bank Exam MCQs with options array of length 4 and correctIndex (0..3)"
                QuizQuestionType.TRUE_FALSE -> "True/False questions with options: [\"True\", \"False\"] and correctIndex (0 or 1)"
                QuizQuestionType.FILL_BLANK -> "Fill-in-the-blank questions with '____' in the question, options: [], correctIndex: 0, and exact short answer in expectedTextAnswer"
                QuizQuestionType.ONE_WORD -> "One-word answer questions with options: [], correctIndex: 0, and exact 1-2 word answer in expectedTextAnswer"
            }
            val prompt = """
You are a Bank Exam AI Tutor for $aspirantName (${subject.label}).
Create questions STRICTLY from the provided study material ONLY.
Settings: Count=$questionCount, Difficulty=${difficulty.label}, Type=$typeRule.
Return STRICT JSON ONLY (no markdown fences):
{
  "summary": "Simple, easy-to-understand summary of this material in 5 crisp bullet points with exam shortcuts.",
  "questions": [
    {
      "question": "Question text",
      "options": ["A", "B", "C", "D"],
      "correctIndex": 0,
      "expectedTextAnswer": "",
      "explanation": "Why the answer is correct (with formula/steps if Quant)",
      "formula": "Optional formula if Quant",
      "stepByStep": "Optional step-by-step solution if Quant",
      "topicTag": "Topic Tag"
    }
  ]
}
Material:
$combinedContext
            """.trimIndent()

            var inlineMime: String? = null
            var inlineB64: String? = null
            if (fileUri != null && sourceLabel.lowercase().endsWith(".pdf")) {
                runCatching {
                    val raw = context.contentResolver.openInputStream(fileUri)?.use { it.readBytes() }
                    if (raw != null && raw.size <= 4 * 1024 * 1024) {
                        inlineMime = "application/pdf"
                        inlineB64 = Base64.encodeToString(raw, Base64.NO_WRAP)
                    }
                }
            } else if (fileUri != null) {
                val img = loadCompressedImageBase64(context, fileUri)
                if (img != null) {
                    inlineMime = img.first
                    inlineB64 = img.second
                }
            }

            val aiRes = callGemini(apiKey, prompt, inlineMime, inlineB64)
            if (aiRes.isSuccess) {
                val parsed = parseStudyMaterialJson(aiRes.getOrThrow(), subject, questionType)
                if (parsed != null) return@withContext parsed
            }
        }

        // Smart offline material-grounded generator
        val sourceText = (extracted + "\n" + linkOrNotes).trim()
        val sentences = sourceText.split(Regex("[.\\n!?]+"))
            .map { it.trim() }
            .filter { it.length >= 24 }
            .distinct()

        val summary = buildString {
            append("Simple Breakdown for $aspirantName ($sourceType · ${difficulty.label}):\n")
            append("• Source: ${sourceLabel.ifBlank { subject.label }}\n")
            if (sentences.isNotEmpty()) {
                sentences.take(4).forEach { s -> append("• ${s.take(140)}\n") }
            } else {
                append("• Focus Area: ${subject.label} (${subject.nextMainTopic})\n")
            }
            append("• Generated $questionCount ${questionType.label} practice question(s). Add your free Gemini API Key in Profile for deep AI reading of PDFs & YouTube lectures.")
        }

        val generated = buildLocalMaterialQuestions(
            subject = subject,
            sentences = sentences,
            count = questionCount,
            questionType = questionType
        )
        StudyMaterialAnalysisResult(simpleSummary = summary, questions = generated)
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
                        val blanked = sent.replaceFirst(keyword, "______", ignoreCase = true)
                        val distractors = listOf("Liquidity", "Provision", "Mandate", "Benchmark", "Ratio", "Threshold")
                            .filterNot { it.equals(keyword, ignoreCase = true) }
                            .take(3)
                        val opts = listOf(keyword) + distractors
                        out.add(
                            McqQuestion(
                                id = id, subject = subject,
                                question = "Based on your material, complete the concept: $blanked",
                                options = opts,
                                correctIndex = 0,
                                explanation = "Correct term: '$keyword'. Original line: $sent",
                                topicTag = "Material MCQ",
                                questionType = QuizQuestionType.MCQ
                            )
                        )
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
            val start = raw.indexOf('{')
            val end = raw.lastIndexOf('}')
            if (start == -1 || end <= start) return null
            val obj = JSONObject(raw.substring(start, end + 1))
            val summary = obj.optString("summary", "").trim()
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
                        expectedTextAnswer = expected.ifBlank { safeOpts.getOrElse(qObj.optInt("correctIndex", 0)) { "" } }
                    )
                )
            }
            if (summary.isBlank() || qs.isEmpty()) null
            else StudyMaterialAnalysisResult(simpleSummary = summary, questions = qs)
        }.getOrNull()
    }

    /**
     * Feature #4: AI Flashcard Maker (10/20/30/50 cards | Easy/Med/Hard | Multi-language | Custom Prompt)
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

Return STRICT JSON ONLY:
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

            var inlineMime: String? = null
            var inlineB64: String? = null
            if (fileUri != null) {
                val img = loadCompressedImageBase64(context, fileUri)
                if (img != null) {
                    inlineMime = img.first
                    inlineB64 = img.second
                } else if (sourceLabel.lowercase().endsWith(".pdf")) {
                    runCatching {
                        val raw = context.contentResolver.openInputStream(fileUri)?.use { it.readBytes() }
                        if (raw != null && raw.size <= 4 * 1024 * 1024) {
                            inlineMime = "application/pdf"
                            inlineB64 = Base64.encodeToString(raw, Base64.NO_WRAP)
                        }
                    }
                }
            }

            val aiRes = callGemini(apiKey, prompt, inlineMime, inlineB64)
            if (aiRes.isSuccess) {
                val parsed = runCatching {
                    val raw = aiRes.getOrThrow()
                    val obj = JSONObject(raw.substring(raw.indexOf('{'), raw.lastIndexOf('}') + 1))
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

        // Smart local card builder from pasted notes/file or curated deck templates
        val lines = (extracted + "\n" + notesOrLink)
            .split(Regex("[\\n]+"))
            .map { it.trim() }
            .filter { it.length >= 6 }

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
                        aiDetailedNote = base.aiDetailedNote + " (Add free Gemini API key in Profile for custom $language AI cards.)",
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

    /**
     * Bug #8 Fix: Truly distinct analysis per attachment (real Gemini Vision on compressed image + attachment-aware local coach without hardcoded 74/59/15 repeats!)
     */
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

            val aiRes = callGemini(apiKey, coachPrompt, img?.first, img?.second)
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
            }
        }

        // Offline / No API key: Parse numbers if provided in inputs or notes, NEVER fabricate identical 74/59/15 numbers!
        val hasStats = totalQs != null || attemptedQs != null || correctQs != null || wrongQs != null
        val examLabel = examTitle.ifBlank {
            if (attachmentName.isNotBlank()) "${portal.label} · ${attachmentName.substringBeforeLast('.')}"
            else "${portal.label} ${subject.label} Mock"
        }

        val feedback = buildString {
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
                    append("Diagnosis: $wrong wrong answers cost -${String.format("%.2f", wrong * 0.25)} penalty marks. Cutting blind guesses will lift your score immediately.\n\n")
                }
            } else {
                append("Screenshot / File Logged: To auto-read every question number directly from \"$attachmentName\", paste your free Gemini API key in Profile — or enter Total / Attempted / Right / Wrong above for instant offline cutoff math!\n\n")
            }

            if (notes.isNotBlank()) {
                append("Your Noted Pain Point:\n\"${notes.trim()}\"\n\n")
            }

            val subjectRule = when (subject) {
                Subject.QUANT -> "Quant Rule: Sweep Simplification, Quadratic & Number Series first (8 min), then tackle DI sets, and never spend >90s stuck on one Arithmetic word problem."
                Subject.REASONING -> "Reasoning Rule: Sweep Syllogism, Inequality & Coding first, then scan each Puzzle for 60s—if clues feel tangled, Mark for Review and return in the last 5 min."
                Subject.ENGLISH -> "English Rule: Complete Error Detection, Fillers & Cloze first for fast accuracy, then read RC questions before scanning the passage."
                Subject.STATIC_GK, Subject.CURRENT_AFFAIRS -> "GA Rule: Zero wild guessing—only mark 100% known or 50-50 eliminated facts to protect your 0.25 negative marking."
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
