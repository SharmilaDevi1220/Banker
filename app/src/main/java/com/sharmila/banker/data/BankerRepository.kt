package com.sharmila.banker.data

import com.sharmila.banker.model.*
import java.time.LocalDate

object BankerRepository {

    val dailyQuotes: List<String> = listOf(
        "Two minutes of honest focus beats two hours of waiting for the perfect mood.",
        "Every IBPS and SBI topper once struggled with the exact puzzle you are solving today.",
        "Consistency compounds faster than talent. Show up for your 5 daily MCQs.",
        "Accuracy first, speed second — bank exams reward calm precision.",
        "A missed target date is not failure; it is data for a smarter revision plan.",
        "Your future officer self is watching today's discipline with pride.",
        "Small daily streaks build unbreakable exam-hall confidence."
    )

    fun quoteForToday(): String {
        val index = LocalDate.now().dayOfYear % dailyQuotes.size
        return dailyQuotes[index]
    }

    fun initialStreakHistory(): List<DailyStreakPoint> = listOf(
        DailyStreakPoint("Mon", 4),
        DailyStreakPoint("Tue", 6),
        DailyStreakPoint("Wed", 5),
        DailyStreakPoint("Thu", 8),
        DailyStreakPoint("Fri", 7),
        DailyStreakPoint("Sat", 10),
        DailyStreakPoint("Today", 5)
    )

    fun initialTopics(): List<StudyTopic> {
        val today = LocalDate.now()
        return listOf(
            StudyTopic(
                subject = Subject.ENGLISH,
                title = "Error Detection & Subject-Verb Agreement",
                startDateIso = today.minusDays(5).toString(),
                targetEndDateIso = today.minusDays(1).toString(),
                cumulativeSeconds = 5400L,
                isCompleted = false
            ),
            StudyTopic(
                subject = Subject.ENGLISH,
                title = "Cloze Test & Contextual Vocabulary",
                startDateIso = today.minusDays(2).toString(),
                targetEndDateIso = today.plusDays(4).toString(),
                cumulativeSeconds = 3600L,
                isCompleted = true
            ),
            StudyTopic(
                subject = Subject.REASONING,
                title = "Syllogism (Only a Few / Possibility)",
                startDateIso = today.minusDays(4).toString(),
                targetEndDateIso = today.plusDays(2).toString(),
                cumulativeSeconds = 4800L,
                isCompleted = true
            ),
            StudyTopic(
                subject = Subject.REASONING,
                title = "Circular & Linear Seating Arrangement",
                startDateIso = today.minusDays(6).toString(),
                targetEndDateIso = today.minusDays(2).toString(),
                cumulativeSeconds = 4200L,
                isCompleted = false
            ),
            StudyTopic(
                subject = Subject.QUANT,
                title = "Quadratic Equations & Number Series",
                startDateIso = today.minusDays(3).toString(),
                targetEndDateIso = today.plusDays(3).toString(),
                cumulativeSeconds = 6100L,
                isCompleted = true
            ),
            StudyTopic(
                subject = Subject.QUANT,
                title = "Profit, Loss & Compound Interest",
                startDateIso = today.minusDays(1).toString(),
                targetEndDateIso = today.plusDays(5).toString(),
                cumulativeSeconds = 2700L,
                isCompleted = false
            ),
            StudyTopic(
                subject = Subject.STATIC_GK,
                title = "RBI Structure, Monetary Policy & CRR/SLR",
                startDateIso = today.minusDays(3).toString(),
                targetEndDateIso = today.plusDays(2).toString(),
                cumulativeSeconds = 3300L,
                isCompleted = false
            ),
            StudyTopic(
                subject = Subject.CURRENT_AFFAIRS,
                title = "Union Budget, Banking Mergers & UPI Milestones",
                startDateIso = today.minusDays(2).toString(),
                targetEndDateIso = today.plusDays(4).toString(),
                cumulativeSeconds = 2900L,
                isCompleted = false
            )
        )
    }

    // 5 unique exam-oriented MCQs per subject (25 total)
    val dailyMcqsBySubject: Map<Subject, List<McqQuestion>> = mapOf(
        Subject.ENGLISH to listOf(
            McqQuestion(
                id = "eng_1",
                subject = Subject.ENGLISH,
                question = "Identify the grammatically correct sentence:",
                options = listOf(
                    "Neither the manager nor the clerks was present at the audit.",
                    "Neither the manager nor the clerks were present at the audit.",
                    "Neither the manager or the clerks were present at the audit.",
                    "Neither the manager nor the clerks has present at the audit."
                ),
                correctIndex = 1,
                explanation = "With 'neither...nor', the verb agrees with the nearer subject ('clerks' is plural, so 'were' is correct).",
                topicTag = "Subject-Verb Agreement"
            ),
            McqQuestion(
                id = "eng_2",
                subject = Subject.ENGLISH,
                question = "Choose the word most similar in meaning to 'PRUDENT' in a banking context:",
                options = listOf("Reckless", "Cautious and wise", "Temporary", "Aggressive"),
                correctIndex = 1,
                explanation = "'Prudent' means acting with or showing care and thought for the future, commonly used in 'prudential norms'.",
                topicTag = "Vocabulary"
            ),
            McqQuestion(
                id = "eng_3",
                subject = Subject.ENGLISH,
                question = "Fill in the blank: The central bank stepped in to ______ volatility in the foreign exchange market.",
                options = listOf("curb", "encourage", "inflate", "neglect"),
                correctIndex = 0,
                explanation = "'Curb' means to restrain or keep in check, fitting central bank intervention against volatility.",
                topicTag = "Fillers"
            ),
            McqQuestion(
                id = "eng_4",
                subject = Subject.ENGLISH,
                question = "Spot the error: 'Scarcely had the branch opened (A) / than customers rushed in (B) / to submit their KYC forms (C) / No error (D).'",
                options = listOf("Part A", "Part B", "Part C", "No error"),
                correctIndex = 1,
                explanation = "'Scarcely' is paired with 'when', not 'than'. It should read 'when customers rushed in'.",
                topicTag = "Error Detection"
            ),
            McqQuestion(
                id = "eng_5",
                subject = Subject.ENGLISH,
                question = "Choose the antonym of 'MITIGATE':",
                options = listOf("Alleviate", "Exacerbate", "Soften", "Lessen"),
                correctIndex = 1,
                explanation = "'Mitigate' means to make less severe; 'Exacerbate' means to make a problem or risk worse.",
                topicTag = "Antonyms"
            )
        ),
        Subject.REASONING to listOf(
            McqQuestion(
                id = "rea_1",
                subject = Subject.REASONING,
                question = "Statements: Only a few Banks are Digital. All Digital are Secure. Conclusion: I. Some Banks are Secure. II. All Banks can never be Digital.",
                options = listOf(
                    "Only I follows",
                    "Only II follows",
                    "Both I and II follow",
                    "Neither I nor II follows"
                ),
                correctIndex = 2,
                explanation = "'Only a few' means Some + Some Not. Thus some Banks are Digital (and hence Secure), and all Banks cannot be Digital.",
                topicTag = "Syllogism"
            ),
            McqQuestion(
                id = "rea_2",
                subject = Subject.REASONING,
                question = "If BANKER is coded as CBOLFS, how is CLERK coded in the same pattern?",
                options = listOf("DMGSL", "DMFSL", "DMESL", "CLFSL"),
                correctIndex = 1,
                explanation = "Each letter is shifted forward by +1: C->D, L->M, E->F, R->S, K->L giving DMFSL.",
                topicTag = "Coding-Decoding"
            ),
            McqQuestion(
                id = "rea_3",
                subject = Subject.REASONING,
                question = "In a row of 40 students facing north, A is 12th from the left and B is 15th from the right. How many students sit between A and B?",
                options = listOf("12", "13", "14", "15"),
                correctIndex = 1,
                explanation = "Total = 40. Left + Right = 12 + 15 = 27 (< 40). Between = 40 - 27 = 13.",
                topicTag = "Order & Ranking"
            ),
            McqQuestion(
                id = "rea_4",
                subject = Subject.REASONING,
                question = "Inequality: A > B >= C = D < E. Which conclusion is definitely true?",
                options = listOf("A > D", "B < E", "A = C", "C > E"),
                correctIndex = 0,
                explanation = "From A > B >= C = D, strict '>' dominates, so A > D is definitely true.",
                topicTag = "Inequalities"
            ),
            McqQuestion(
                id = "rea_5",
                subject = Subject.REASONING,
                question = "Pointing to a photograph, Riya says, 'He is the only son of my mother's father.' How is the man related to Riya?",
                options = listOf("Brother", "Maternal Uncle", "Father", "Cousin"),
                correctIndex = 1,
                explanation = "Mother's father is maternal grandfather; his only son is Riya's maternal uncle.",
                topicTag = "Blood Relations"
            )
        ),
        Subject.QUANT to listOf(
            McqQuestion(
                id = "qnt_1",
                subject = Subject.QUANT,
                question = "What is the compound interest on Rs. 10,000 at 10% per annum for 2 years compounded annually?",
                options = listOf("Rs. 2,000", "Rs. 2,100", "Rs. 2,200", "Rs. 1,900"),
                correctIndex = 1,
                explanation = "Effective CI rate for 2 years at 10% = 10 + 10 + (10*10)/100 = 21%. 21% of 10,000 = Rs. 2,100.",
                topicTag = "Compound Interest"
            ),
            McqQuestion(
                id = "qnt_2",
                subject = Subject.QUANT,
                question = "Find the next term in the number series: 5, 11, 23, 47, 95, ?",
                options = listOf("185", "190", "191", "195"),
                correctIndex = 2,
                explanation = "Pattern is (Previous term x 2) + 1: 95 x 2 + 1 = 191.",
                topicTag = "Number Series"
            ),
            McqQuestion(
                id = "qnt_3",
                subject = Subject.QUANT,
                question = "A train 180 m long crosses a pole in 9 seconds. What is its speed in km/h?",
                options = listOf("60 km/h", "72 km/h", "64 km/h", "80 km/h"),
                correctIndex = 1,
                explanation = "Speed = 180 / 9 = 20 m/s. Convert to km/h: 20 x (18/5) = 72 km/h.",
                topicTag = "Time, Speed & Distance"
            ),
            McqQuestion(
                id = "qnt_4",
                subject = Subject.QUANT,
                question = "Solve: x^2 - 7x + 12 = 0 and y^2 - 5y + 6 = 0. Choose the relation between x and y:",
                options = listOf("x > y", "x >= y", "x < y", "x <= y"),
                correctIndex = 1,
                explanation = "Roots of x are 3 and 4; roots of y are 2 and 3. Comparing all pairs gives x >= y.",
                topicTag = "Quadratic Equations"
            ),
            McqQuestion(
                id = "qnt_5",
                subject = Subject.QUANT,
                question = "If the ratio of A to B is 3:4 and B to C is 2:5, what is A:B:C?",
                options = listOf("3:4:10", "3:4:5", "6:8:15", "3:8:10"),
                correctIndex = 0,
                explanation = "Multiply B:C by 2 to match B=4 -> B:C = 4:10. Therefore A:B:C = 3:4:10.",
                topicTag = "Ratio & Proportion"
            )
        ),
        Subject.STATIC_GK to listOf(
            McqQuestion(
                id = "sgk_1",
                subject = Subject.STATIC_GK,
                question = "Which committee recommended the establishment of NABARD in 1982?",
                options = listOf("Narasimham Committee", "B. Sivaraman Committee", "Kelkar Committee", "Urjit Patel Committee"),
                correctIndex = 1,
                explanation = "NABARD was established on 12 July 1982 based on the recommendations of the B. Sivaraman Committee (CRAFICARD).",
                topicTag = "Banking History"
            ),
            McqQuestion(
                id = "sgk_2",
                subject = Subject.STATIC_GK,
                question = "In banking terminology, what does the 'L' stand for in SLR?",
                options = listOf("Lending", "Liquidity", "Liability", "Leverage"),
                correctIndex = 1,
                explanation = "SLR stands for Statutory Liquidity Ratio — the minimum percentage of deposits a commercial bank must maintain in liquid assets.",
                topicTag = "RBI Monetary Tools"
            ),
            McqQuestion(
                id = "sgk_3",
                subject = Subject.STATIC_GK,
                question = "Where is the headquarters of the Small Industries Development Bank of India (SIDBI) located?",
                options = listOf("Mumbai", "New Delhi", "Lucknow", "Kolkata"),
                correctIndex = 2,
                explanation = "SIDBI is headquartered in Lucknow, Uttar Pradesh.",
                topicTag = "Financial Institutions"
            ),
            McqQuestion(
                id = "sgk_4",
                subject = Subject.STATIC_GK,
                question = "Which Act governs the functioning of the Reserve Bank of India?",
                options = listOf("Banking Regulation Act, 1949", "RBI Act, 1934", "Companies Act, 2013", "SEBI Act, 1992"),
                correctIndex = 1,
                explanation = "The Reserve Bank of India was established and is governed under the RBI Act, 1934.",
                topicTag = "Banking Acts"
            ),
            McqQuestion(
                id = "sgk_5",
                subject = Subject.STATIC_GK,
                question = "What is the maximum deposit insurance cover per depositor per bank provided by DICGC?",
                options = listOf("Rs. 1 lakh", "Rs. 2 lakh", "Rs. 5 lakh", "Rs. 10 lakh"),
                correctIndex = 2,
                explanation = "DICGC insures both principal and interest up to a maximum of Rs. 5 lakh per depositor per bank.",
                topicTag = "Banking Awareness"
            )
        ),
        Subject.CURRENT_AFFAIRS to listOf(
            McqQuestion(
                id = "ca_1",
                subject = Subject.CURRENT_AFFAIRS,
                question = "Which organization operates the Unified Payments Interface (UPI) in India?",
                options = listOf("SEBI", "NPCI", "IBA", "NITI Aayog"),
                correctIndex = 1,
                explanation = "The National Payments Corporation of India (NPCI) developed and operates UPI.",
                topicTag = "Digital Payments"
            ),
            McqQuestion(
                id = "ca_2",
                subject = Subject.CURRENT_AFFAIRS,
                question = "Under RBI's Prompt Corrective Action (PCA) framework, which key metric is monitored to assess bank solvency?",
                options = listOf("CRAR (Capital to Risk-Weighted Assets Ratio)", "Repo Volume", "ATM Density", "Forex Reserve"),
                correctIndex = 0,
                explanation = "Capital (CRAR), Asset Quality (NNPA), and Leverage are the core triggers under RBI's PCA framework.",
                topicTag = "Banking Regulation"
            ),
            McqQuestion(
                id = "ca_3",
                subject = Subject.CURRENT_AFFAIRS,
                question = "UPI Lite is designed primarily for which type of transactions?",
                options = listOf("High-value RTGS transfers", "Small-value fast on-device wallet payments", "International SWIFT wires", "Stock IPO bids"),
                correctIndex = 1,
                explanation = "UPI Lite enables quick, PIN-less small-value payments via an on-device wallet to reduce core bank load.",
                topicTag = "Fintech & UPI"
            ),
            McqQuestion(
                id = "ca_4",
                subject = Subject.CURRENT_AFFAIRS,
                question = "The RBI's Monetary Policy Committee (MPC) consists of how many total members?",
                options = listOf("4 members", "5 members", "6 members", "8 members"),
                correctIndex = 2,
                explanation = "The MPC has 6 members: 3 from RBI (including the Governor as ex-officio Chairperson) and 3 external members appointed by the Government.",
                topicTag = "Monetary Policy"
            ),
            McqQuestion(
                id = "ca_5",
                subject = Subject.CURRENT_AFFAIRS,
                question = "What is the primary goal of RBI's Central Bank Digital Currency (e-Rupee / CBDC) retail pilot?",
                options = listOf(
                    "Replace commercial banks",
                    "Provide a sovereign digital equivalent of physical cash",
                    "Offer high-interest savings deposits",
                    "Regulate cryptocurrency exchanges"
                ),
                correctIndex = 1,
                explanation = "Retail CBDC (e-Rupee) is legal tender in digital form, offering a sovereign digital equivalent to physical banknotes.",
                topicTag = "Financial Innovation"
            )
        )
    )

    fun initialRevisionItems(): List<RevisionItem> {
        val yesterdayQ = dailyMcqsBySubject[Subject.REASONING]!!.first()
        val weekQ = dailyMcqsBySubject[Subject.QUANT]!!.first()
        return listOf(
            RevisionItem(question = yesterdayQ, bucket = RevisionBucket.YESTERDAY, wrongAttempts = 1),
            RevisionItem(question = weekQ, bucket = RevisionBucket.ONE_WEEK, wrongAttempts = 2)
        )
    }
}

object AiCoachEngine {

    private fun esc(s: String): String = s.replace("\\", "\\\\").replace("\"", "'").replace("\n", " ")

    fun generateEmotionalSupport(name: String, mood: MoodType, journalText: String): String {
        val lower = journalText.lowercase()
        val extraHint = when {
            lower.contains("mock") || lower.contains("score") || lower.contains("percentile") ->
                "Mock scores fluctuate before they jump — treat today's percentile as a diagnostic map, not a verdict."
            lower.contains("puzzle") || lower.contains("quant") || lower.contains("math") ->
                "Tough puzzles and Quant sets feel heavy right before the pattern clicks. Do just 3 untimed questions first."
            lower.contains("sleep") || lower.contains("exhaust") || lower.contains("burnout") ->
                "Rest is part of exam preparation. Take a 20-minute recharge, then do one 2-minute start."
            else ->
                "Every 2-minute start compounds into bank exam selection confidence."
        }

        val variant = when (mood) {
            MoodType.MOTIVATED, MoodType.CONFIDENT -> "success"
            MoodType.STRESSED, MoodType.ANXIOUS -> "warning"
            else -> "info"
        }

        val core = when (mood) {
            MoodType.MOTIVATED ->
                "Love that energy, $name! Channel this momentum into your hardest subject first while your focus is peak."
            MoodType.CALM ->
                "A calm mind is a superpower in IBPS & SBI exams, $name. Use this steady clarity to clear your Daily 5 MCQs."
            MoodType.STRESSED ->
                "Take one slow breath, $name. Shrink today's goal to just 2 minutes on one small topic and let momentum carry you."
            MoodType.TIRED ->
                "You have been working hard, $name. Switch to light Yesterday Revision or Static GK for 10 minutes, then rest guilt-free."
            MoodType.CONFIDENT ->
                "That confidence is earned, $name! Test it with a timed 25-minute block and log any tiny slip-ups into Mastery Revision."
            MoodType.ANXIOUS ->
                "Exam pressure is completely normal, $name. Anxiety shrinks the moment action starts — solve one easy MCQ right now."
        }

        return """
            header = CardHeader("${esc(mood.emoji + " AI Coach for " + name)}", "Mood: ${esc(mood.label)} • OpenUI Emotional Support")
            callout = Callout("$variant", "Empathetic Guidance", "${esc(core)}")
            steps = Steps("Your Next 2-Minute Action", ["${esc(extraHint)}", "Start a 25-minute focus block or clear 1 Daily MCQ right now."])
            tags = TagBlock(["${esc(mood.label)}", "2-Min Rule", "Banker AI"])
            root = Card([header, callout, steps, tags])
        """.trimIndent()
    }

    fun analyzeDelayRootCause(name: String, topic: StudyTopic, reason: String): String {
        val lower = reason.lowercase()
        val rootCause = when {
            lower.contains("time") || lower.contains("busy") || lower.contains("work") || lower.contains("college") ->
                "Schedule Fragmentation & Unrealistic Daily Allocation"
            lower.contains("hard") || lower.contains("difficult") || lower.contains("confus") || lower.contains("concept") ->
                "Foundational Concept Bottleneck"
            lower.contains("distract") || lower.contains("phone") || lower.contains("youtube") || lower.contains("procrastin") ->
                "Activation Friction & Attention Leakage"
            lower.contains("sick") || lower.contains("tired") || lower.contains("health") ->
                "Energy Dip / Recovery Deficit"
            else ->
                "Scope Overestimation on ${topic.subject.label}"
        }

        val minutesLogged = topic.cumulativeSeconds / 60
        return """
            header = CardHeader("AI Delay Root-Cause Analysis", "${esc(topic.title)} • Logged $minutesLogged min")
            callout = Callout("warning", "Root Cause Identified", "${esc(rootCause)} (missed target ${esc(topic.targetEndDateIso)})")
            steps = Steps("Concrete Correction Plan for ${esc(name)}", ["Break '${esc(topic.title)}' into two 25-minute floating-timer blocks over the next 48 hours.", "Watch at most one targeted concept video with Banker's floating bubble over YouTube, then solve 5 MCQs.", "Move missed questions into Mastery Revision and add a +2 day buffer on the next topic."])
            tags = TagBlock(["${esc(topic.subject.shortLabel)}", "Recovery Plan", "Zero Delay"])
            root = Card([header, callout, steps, tags])
        """.trimIndent()
    }

    fun analyzeMockTest(
        name: String,
        portal: MockPortal,
        examTitle: String,
        attachmentName: String,
        notes: String
    ): MockTestReport {
        val lower = notes.lowercase()
        val repeated = mutableListOf<String>()
        val fresh = mutableListOf<String>()
        val steps = mutableListOf<String>()

        if (lower.contains("puzzle") || lower.contains("seating")) {
            repeated += "Spending >4 minutes on complex Reasoning puzzles before scanning easier miscellaneous questions."
        }
        if (lower.contains("accuracy") || lower.contains("guess") || lower.contains("negative")) {
            repeated += "Negative marking leakage from 50-50 guesswork in English & GA."
        }
        if (lower.contains("time") || lower.contains("speed") || lower.contains("slow")) {
            repeated += "Calculation bottleneck in Quant simplification and DI percentage ratios."
        }
        if (repeated.isEmpty()) {
            repeated += "Time allocation drift during mid-section questions on ${portal.label} mocks."
            repeated += "Skipping quick-win questions while stuck on one high-difficulty set."
        }

        if (lower.contains("di") || lower.contains("caselet") || lower.contains("arithmetic")) {
            fresh += "New question variation encountered in Arithmetic / DI Caselets."
        }
        if (lower.contains("rc") || lower.contains("para") || lower.contains("vocab")) {
            fresh += "Inference-heavy Reading Comprehension phrasing and unfamiliar contextual vocabulary."
        }
        val titleClean = examTitle.ifBlank { "${portal.label} Full Mock" }
        val attachClean = attachmentName.ifBlank { "Notes-only review" }
        if (fresh.isEmpty()) {
            fresh += "New exam-pattern phrasing spotted in $titleClean ($attachClean)."
        }

        steps += "$name, spend 25 minutes re-solving every skipped and incorrect question from this ${portal.label} mock without a timer."
        steps += "Add the top 2 weak topics under Dynamic Topics with a 3-day target countdown."
        steps += "Clear your Yesterday & One-Week Mastery Revision loop with 0 mistakes before the next mock."

        val repArgs = repeated.joinToString(", ") { "\"${esc(it)}\"" }
        val newArgs = fresh.joinToString(", ") { "\"${esc(it)}\"" }
        val stepArgs = steps.joinToString(", ") { "\"${esc(it)}\"" }

        val openUi = """
            header = CardHeader("${esc(portal.label + " • " + titleClean)}", "Attachment: ${esc(attachClean)}")
            rep = ListBlock("Repeated Mistakes", "danger", [$repArgs])
            freshList = ListBlock("New Mistakes", "warning", [$newArgs])
            plan = Steps("Next Steps for ${esc(name)}", [$stepArgs])
            tags = TagBlock(["${esc(portal.label)}", "Mock AI", "Accuracy"])
            root = Card([header, rep, freshList, plan, tags])
        """.trimIndent()

        return MockTestReport(
            portal = portal,
            examTitle = titleClean,
            attachmentName = attachClean,
            notes = notes,
            repeatedMistakes = repeated,
            newMistakes = fresh,
            nextSteps = steps,
            openUiLang = openUi
        )
    }
}
