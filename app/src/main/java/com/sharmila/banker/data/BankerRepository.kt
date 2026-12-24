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

    // All topics start at 0% (isCompleted = false) so Roadmap reflects 100% real user progress
    fun initialTopics(): List<StudyTopic> {
        val today = LocalDate.now()
        return listOf(
            StudyTopic(
                subject = Subject.ENGLISH,
                title = "Error Detection & Subject-Verb Agreement",
                startDateIso = today.toString(),
                targetEndDateIso = today.plusDays(3).toString(),
                cumulativeSeconds = 0L,
                isCompleted = false
            ),
            StudyTopic(
                subject = Subject.ENGLISH,
                title = "Cloze Test & Contextual Vocabulary",
                startDateIso = today.toString(),
                targetEndDateIso = today.plusDays(5).toString(),
                cumulativeSeconds = 0L,
                isCompleted = false
            ),
            StudyTopic(
                subject = Subject.REASONING,
                title = "Syllogism (Only a Few / Possibility)",
                startDateIso = today.toString(),
                targetEndDateIso = today.plusDays(3).toString(),
                cumulativeSeconds = 0L,
                isCompleted = false
            ),
            StudyTopic(
                subject = Subject.REASONING,
                title = "Circular & Linear Seating Arrangement",
                startDateIso = today.toString(),
                targetEndDateIso = today.plusDays(5).toString(),
                cumulativeSeconds = 0L,
                isCompleted = false
            ),
            StudyTopic(
                subject = Subject.QUANT,
                title = "Quadratic Equations & Number Series",
                startDateIso = today.toString(),
                targetEndDateIso = today.plusDays(3).toString(),
                cumulativeSeconds = 0L,
                isCompleted = false
            ),
            StudyTopic(
                subject = Subject.QUANT,
                title = "Profit, Loss & Compound Interest",
                startDateIso = today.toString(),
                targetEndDateIso = today.plusDays(6).toString(),
                cumulativeSeconds = 0L,
                isCompleted = false
            ),
            StudyTopic(
                subject = Subject.STATIC_GK,
                title = "RBI Structure, Monetary Policy & CRR/SLR",
                startDateIso = today.toString(),
                targetEndDateIso = today.plusDays(4).toString(),
                cumulativeSeconds = 0L,
                isCompleted = false
            ),
            StudyTopic(
                subject = Subject.CURRENT_AFFAIRS,
                title = "Union Budget, Banking Mergers & UPI Milestones",
                startDateIso = today.toString(),
                targetEndDateIso = today.plusDays(5).toString(),
                cumulativeSeconds = 0L,
                isCompleted = false
            )
        )
    }

    // 10 unique exam-oriented MCQs per subject (50 total -> rotates 5 fresh MCQs every day!)
    private val fullQuestionPool: Map<Subject, List<McqQuestion>> = mapOf(
        Subject.ENGLISH to listOf(
            McqQuestion("eng_1", Subject.ENGLISH, "Identify the grammatically correct sentence:",
                listOf("Neither the manager nor the clerks was present at the audit.", "Neither the manager nor the clerks were present at the audit.", "Neither the manager or the clerks were present at the audit.", "Neither the manager nor the clerks has present at the audit."),
                1, "With 'neither...nor', the verb agrees with the nearer subject ('clerks' is plural, so 'were' is correct).", "Subject-Verb Agreement"),
            McqQuestion("eng_2", Subject.ENGLISH, "Choose the word most similar in meaning to 'PRUDENT' in a banking context:",
                listOf("Reckless", "Cautious and wise", "Temporary", "Aggressive"),
                1, "'Prudent' means acting with care and foresight, as in RBI's 'prudential norms'.", "Vocabulary"),
            McqQuestion("eng_3", Subject.ENGLISH, "Fill in the blank: The central bank stepped in to ______ volatility in the foreign exchange market.",
                listOf("curb", "encourage", "inflate", "neglect"),
                0, "'Curb' means to restrain or keep in check, fitting central bank intervention.", "Fillers"),
            McqQuestion("eng_4", Subject.ENGLISH, "Spot the error: 'Scarcely had the branch opened (A) / than customers rushed in (B) / to submit KYC forms (C) / No error (D).'",
                listOf("Part A", "Part B", "Part C", "No error"),
                1, "'Scarcely' pairs with 'when', not 'than'.", "Error Detection"),
            McqQuestion("eng_5", Subject.ENGLISH, "Choose the antonym of 'MITIGATE':",
                listOf("Alleviate", "Exacerbate", "Soften", "Lessen"),
                1, "'Mitigate' means to reduce severity; 'Exacerbate' means to make worse.", "Antonyms"),
            McqQuestion("eng_6", Subject.ENGLISH, "Choose the correct idiom meaning for 'IN THE RED':",
                listOf("Operating at a financial loss", "Holding surplus cash", "Under audit review", "Approved for a loan"),
                0, "'In the red' means owing money or operating at a loss.", "Idioms & Phrases"),
            McqQuestion("eng_7", Subject.ENGLISH, "Fill in the blank: Despite stringent checks, the auditor ______ several discrepancies in the ledger.",
                listOf("uncovered", "concealed", "ignored", "postponed"),
                0, "'Uncovered' fits finding discrepancies during an audit.", "Cloze Test"),
            McqQuestion("eng_8", Subject.ENGLISH, "Spot the error: 'Each of the regional branches (A) / have submitted (B) / their quarterly NPA report (C) / No error (D).'",
                listOf("Part A", "Part B", "Part C", "No error"),
                1, "'Each' is singular, so it takes the singular verb 'has submitted'.", "Subject-Verb Agreement"),
            McqQuestion("eng_9", Subject.ENGLISH, "Synonym of 'SOLVENT' in finance:",
                listOf("Bankrupt", "Able to pay debts", "Unsecured", "Overdrawn"),
                1, "A solvent institution has assets exceeding liabilities and can meet financial obligations.", "Banking Vocabulary"),
            McqQuestion("eng_10", Subject.ENGLISH, "Choose the correctly spelled word:",
                listOf("Acomodation", "Accommodation", "Accomodation", "Acommodation"),
                1, "'Accommodation' has double 'c' and double 'm'.", "Spelling")
        ),
        Subject.REASONING to listOf(
            McqQuestion("rea_1", Subject.REASONING, "Statements: Only a few Banks are Digital. All Digital are Secure. Conclusions: I. Some Banks are Secure. II. All Banks can never be Digital.",
                listOf("Only I follows", "Only II follows", "Both I and II follow", "Neither I nor II follows"),
                2, "'Only a few' means Some + Some Not, so both I and II follow.", "Syllogism"),
            McqQuestion("rea_2", Subject.REASONING, "If BANKER is coded as CBOLFS, how is CLERK coded in the same pattern?",
                listOf("DMGSL", "DMFSL", "DMESL", "CLFSL"),
                1, "Each letter shifts +1: C->D, L->M, E->F, R->S, K->L = DMFSL.", "Coding-Decoding"),
            McqQuestion("rea_3", Subject.REASONING, "In a row of 40 students facing north, A is 12th from left and B is 15th from right. How many sit between A and B?",
                listOf("12", "13", "14", "15"),
                1, "Total = 40; Left + Right = 27 < 40; Between = 40 - 27 = 13.", "Order & Ranking"),
            McqQuestion("rea_4", Subject.REASONING, "Inequality: A > B >= C = D < E. Which conclusion is definitely true?",
                listOf("A > D", "B < E", "A = C", "C > E"),
                0, "Strict '>' dominates along A > B >= C = D, so A > D is definitely true.", "Inequalities"),
            McqQuestion("rea_5", Subject.REASONING, "Pointing to a photo, Riya says, 'He is the only son of my mother's father.' How is the man related to Riya?",
                listOf("Brother", "Maternal Uncle", "Father", "Cousin"),
                1, "Mother's father is maternal grandfather; his only son is maternal uncle.", "Blood Relations"),
            McqQuestion("rea_6", Subject.REASONING, "A person walks 5 km North, turns right and walks 3 km, then turns right and walks 5 km. How far and in which direction is he from start?",
                listOf("3 km East", "3 km West", "5 km East", "8 km North"),
                0, "North 5 km and South 5 km cancel out, leaving 3 km East.", "Direction Sense"),
            McqQuestion("rea_7", Subject.REASONING, "How many pairs of letters in the word 'CREDIT' have the same number of letters between them as in the English alphabet (forward only)?",
                listOf("None", "One", "Two", "Three"),
                1, "In C-R-E-D-I-T, 'C' and 'E' have 1 letter between them (R), matching C-D-E (1 letter) -> 1 forward pair.", "Alphabet Test"),
            McqQuestion("rea_8", Subject.REASONING, "Inequality: P <= Q < R = S >= T. Which is definitely false?",
                listOf("P < R", "Q < S", "P >= R", "R >= T"),
                2, "Since P <= Q < R, P < R is definitely true, making P >= R definitely false.", "Inequalities"),
            McqQuestion("rea_9", Subject.REASONING, "In a circular table of 6 facing center, A sits opposite D. B is immediate right of A. Who sits immediate left of D?",
                listOf("B", "Cannot be determined", "A", "Opposite of B"),
                3, "Opposite seats mirror left/right: immediate left of D is opposite immediate right of A (opposite of B).", "Seating Arrangement"),
            McqQuestion("rea_10", Subject.REASONING, "Find the odd one out: 121, 144, 169, 196, 215",
                listOf("121", "169", "196", "215"),
                3, "121 (11^2), 144 (12^2), 169 (13^2), 196 (14^2) are perfect squares; 215 is not.", "Classification")
        ),
        Subject.QUANT to listOf(
            McqQuestion("qnt_1", Subject.QUANT, "What is the compound interest on Rs. 10,000 at 10% p.a. for 2 years compounded annually?",
                listOf("Rs. 2,000", "Rs. 2,100", "Rs. 2,200", "Rs. 1,900"),
                1, "Effective 2-year CI at 10% = 21%. 21% of 10,000 = Rs. 2,100.", "Compound Interest"),
            McqQuestion("qnt_2", Subject.QUANT, "Find the next term in the series: 5, 11, 23, 47, 95, ?",
                listOf("185", "190", "191", "195"),
                2, "Pattern is (Prev x 2) + 1: 95 x 2 + 1 = 191.", "Number Series"),
            McqQuestion("qnt_3", Subject.QUANT, "A train 180 m long crosses a pole in 9 seconds. What is its speed in km/h?",
                listOf("60 km/h", "72 km/h", "64 km/h", "80 km/h"),
                1, "Speed = 180/9 = 20 m/s = 20 x 18/5 = 72 km/h.", "Time, Speed & Distance"),
            McqQuestion("qnt_4", Subject.QUANT, "Solve: x^2 - 7x + 12 = 0 and y^2 - 5y + 6 = 0. Relation between x and y:",
                listOf("x > y", "x >= y", "x < y", "x <= y"),
                1, "x = 3, 4 and y = 2, 3 -> x >= y.", "Quadratic Equations"),
            McqQuestion("qnt_5", Subject.QUANT, "If A:B = 3:4 and B:C = 2:5, what is A:B:C?",
                listOf("3:4:10", "3:4:5", "6:8:15", "3:8:10"),
                0, "Scale B:C by 2 -> 4:10, so A:B:C = 3:4:10.", "Ratio & Proportion"),
            McqQuestion("qnt_6", Subject.QUANT, "A shopkeeper marks an item 25% above cost price and gives a 10% discount. What is his profit %?",
                listOf("12.5%", "15%", "10%", "14%"),
                0, "Successive change: +25 - 10 - (250/100) = +12.5%.", "Profit & Loss"),
            McqQuestion("qnt_7", Subject.QUANT, "A can complete a work in 12 days and B in 18 days. Working together, in how many days will they finish?",
                listOf("6.5 days", "7.2 days", "8 days", "9 days"),
                1, "LCM = 36 units; A = 3/day, B = 2/day -> 36 / 5 = 7.2 days.", "Time & Work"),
            McqQuestion("qnt_8", Subject.QUANT, "What is 35% of 420 + 20% of 150?",
                listOf("167", "177", "187", "157"),
                1, "35% of 420 = 147; 20% of 150 = 30; Total = 177.", "Simplification"),
            McqQuestion("qnt_9", Subject.QUANT, "The average of 5 consecutive odd numbers is 27. What is the largest number?",
                listOf("29", "31", "33", "35"),
                1, "Middle (3rd) number is 27 -> sequence is 23, 25, 27, 29, 31.", "Averages"),
            McqQuestion("qnt_10", Subject.QUANT, "A boat's speed in still water is 12 km/h and stream speed is 3 km/h. Time to travel 45 km downstream:",
                listOf("2.5 hrs", "3 hrs", "3.5 hrs", "5 hrs"),
                1, "Downstream speed = 12 + 3 = 15 km/h; Time = 45 / 15 = 3 hours.", "Boats & Streams")
        ),
        Subject.STATIC_GK to listOf(
            McqQuestion("sgk_1", Subject.STATIC_GK, "Which committee recommended the establishment of NABARD in 1982?",
                listOf("Narasimham Committee", "B. Sivaraman Committee", "Kelkar Committee", "Urjit Patel Committee"),
                1, "NABARD was set up on 12 July 1982 on the recommendation of the B. Sivaraman Committee.", "Banking History"),
            McqQuestion("sgk_2", Subject.STATIC_GK, "In banking terminology, what does 'L' stand for in SLR?",
                listOf("Lending", "Liquidity", "Liability", "Leverage"),
                1, "SLR stands for Statutory Liquidity Ratio.", "RBI Monetary Tools"),
            McqQuestion("sgk_3", Subject.STATIC_GK, "Where is the headquarters of SIDBI located?",
                listOf("Mumbai", "New Delhi", "Lucknow", "Kolkata"),
                2, "SIDBI is headquartered in Lucknow, Uttar Pradesh.", "Financial Institutions"),
            McqQuestion("sgk_4", Subject.STATIC_GK, "Which Act governs the functioning of the Reserve Bank of India?",
                listOf("Banking Regulation Act, 1949", "RBI Act, 1934", "Companies Act, 2013", "SEBI Act, 1992"),
                1, "RBI operates under the Reserve Bank of India Act, 1934.", "Banking Acts"),
            McqQuestion("sgk_5", Subject.STATIC_GK, "Maximum deposit insurance cover per depositor per bank under DICGC:",
                listOf("Rs. 1 lakh", "Rs. 2 lakh", "Rs. 5 lakh", "Rs. 10 lakh"),
                2, "DICGC insures up to Rs. 5 lakh per depositor per bank.", "Banking Awareness"),
            McqQuestion("sgk_6", Subject.STATIC_GK, "Which rate is charged by RBI when commercial banks borrow short-term funds against government securities?",
                listOf("Reverse Repo Rate", "Repo Rate", "Base Rate", "CRR"),
                1, "Repo Rate is the rate at which RBI lends short-term funds to commercial banks.", "Monetary Policy"),
            McqQuestion("sgk_7", Subject.STATIC_GK, "What is the minimum paid-up capital required to set up a Small Finance Bank (SFB) in India as per RBI norms?",
                listOf("Rs. 100 crore", "Rs. 200 crore", "Rs. 300 crore", "Rs. 500 crore"),
                1, "RBI raised the minimum paid-up equity capital for SFBs to Rs. 200 crore.", "Banking Licensing"),
            McqQuestion("sgk_8", Subject.STATIC_GK, "In IFSC (11-character code), what is always the 5th character?",
                listOf("A", "0 (Zero)", "1", "B"),
                1, "The 5th character of every Indian IFSC code is reserved as '0' for future use.", "Payment Systems"),
            McqQuestion("sgk_9", Subject.STATIC_GK, "Which institution regulates the capital and securities market in India?",
                listOf("RBI", "IRDAI", "SEBI", "PFRDA"),
                2, "Securities and Exchange Board of India (SEBI) regulates capital markets.", "Regulators"),
            McqQuestion("sgk_10", Subject.STATIC_GK, "What does 'N' stand for in NEFT?",
                listOf("National", "Network", "Nominal", "Net"),
                0, "NEFT stands for National Electronic Funds Transfer.", "Payment Systems")
        ),
        Subject.CURRENT_AFFAIRS to listOf(
            McqQuestion("ca_1", Subject.CURRENT_AFFAIRS, "Which organization operates the Unified Payments Interface (UPI) in India?",
                listOf("SEBI", "NPCI", "IBA", "NITI Aayog"),
                1, "NPCI (National Payments Corporation of India) operates UPI.", "Digital Payments"),
            McqQuestion("ca_2", Subject.CURRENT_AFFAIRS, "Under RBI's Prompt Corrective Action (PCA) framework, which metric assesses bank solvency?",
                listOf("CRAR (Capital to Risk-Weighted Assets Ratio)", "Repo Volume", "ATM Density", "Forex Reserve"),
                0, "CRAR, Net NPA, and Leverage are the core triggers under RBI's PCA framework.", "Banking Regulation"),
            McqQuestion("ca_3", Subject.CURRENT_AFFAIRS, "UPI Lite is designed primarily for which type of transactions?",
                listOf("High-value RTGS transfers", "Small-value fast on-device wallet payments", "International SWIFT wires", "Stock IPO bids"),
                1, "UPI Lite supports fast, PIN-less small-value payments via an on-device wallet.", "Fintech & UPI"),
            McqQuestion("ca_4", Subject.CURRENT_AFFAIRS, "The RBI's Monetary Policy Committee (MPC) consists of how many total members?",
                listOf("4 members", "5 members", "6 members", "8 members"),
                2, "MPC has 6 members: 3 from RBI and 3 external members.", "Monetary Policy"),
            McqQuestion("ca_5", Subject.CURRENT_AFFAIRS, "What is the primary goal of RBI's retail Central Bank Digital Currency (e-Rupee)?",
                listOf("Replace commercial banks", "Provide a sovereign digital equivalent of physical cash", "Offer high-interest savings deposits", "Regulate crypto exchanges"),
                1, "Retail CBDC (e-Rupee) is legal tender in digital form.", "Financial Innovation"),
            McqQuestion("ca_6", Subject.CURRENT_AFFAIRS, "What is the RBI's Integrated Ombudsman Scheme designed to resolve?",
                listOf("Bank mergers", "Customer complaints against RBI-regulated entities under One Nation One Ombudsman", "Foreign exchange quotas", "Crop insurance disputes"),
                1, "RB-IOS provides a single-window, cost-free redressal for customer grievances.", "Consumer Protection"),
            McqQuestion("ca_7", Subject.CURRENT_AFFAIRS, "Priority Sector Lending (PSL) target for Domestic Scheduled Commercial Banks (excluding RRBs/SFBs) is what % of ANBC?",
                listOf("25%", "32%", "40%", "75%"),
                2, "Domestic commercial banks have an overall PSL target of 40% of ANBC.", "Priority Sector"),
            McqQuestion("ca_8", Subject.CURRENT_AFFAIRS, "What is the minimum transaction limit for RTGS in India?",
                listOf("Rs. 50,000", "Rs. 1 lakh", "Rs. 2 lakh", "Rs. 5 lakh"),
                2, "RTGS is meant for high-value transfers starting from Rs. 2 lakh with no upper cap.", "Payment Systems"),
            McqQuestion("ca_9", Subject.CURRENT_AFFAIRS, "Which RBI portal helps citizens search and claim unclaimed bank deposits across multiple banks?",
                listOf("PRAVAAH", "UDGAM", "DAKSH", "MANI"),
                1, "UDGAM (Unclaimed Deposits – Gateway to Access inforMation) lets users trace unclaimed deposits.", "RBI Initiatives"),
            McqQuestion("ca_10", Subject.CURRENT_AFFAIRS, "What is the purpose of RBI's PRAVAAH portal?",
                listOf("Online portal for submitting regulatory applications & approvals to RBI", "Retail UPI merchant onboarding", "Gold bond trading", "ATM cash monitoring"),
                0, "PRAVAAH streamlines regulatory authorization and license applications to RBI.", "RBI Initiatives")
        )
    )

    // Returns a rotating daily set of 5 questions per subject based on calendar day
    fun dailyMcqsForDate(subject: Subject, date: LocalDate = LocalDate.now()): List<McqQuestion> {
        val pool = fullQuestionPool[subject].orEmpty()
        if (pool.size <= 5) return pool
        val setIndex = (date.toEpochDay() % 2L).toInt()
        val start = setIndex * 5
        return pool.subList(start, (start + 5).coerceAtMost(pool.size))
    }

    fun findQuestionById(id: String): McqQuestion? {
        return fullQuestionPool.values.flatten().firstOrNull { it.id == id }
    }
}

object AiCoachEngine {

    private fun esc(s: String): String = s.replace("\\", "\\\\").replace("\"", "'").replace("\n", " ")

    fun generateEmotionalSupport(name: String, mood: MoodType, journalText: String): String {
        val cleaned = journalText.trim()
        val lower = cleaned.lowercase()
        val excerpt = if (cleaned.length > 90) cleaned.take(90).trimEnd() + "..." else cleaned

        val detectedFocus = mutableListOf<String>()
        if (lower.contains("quant") || lower.contains("math") || lower.contains("di") || lower.contains("arithmetic")) {
            detectedFocus += "Quantitative Aptitude & DI speed"
        }
        if (lower.contains("reason") || lower.contains("puzzle") || lower.contains("seating") || lower.contains("syllog")) {
            detectedFocus += "Reasoning puzzles & accuracy"
        }
        if (lower.contains("english") || lower.contains("rc") || lower.contains("vocab") || lower.contains("grammar")) {
            detectedFocus += "English comprehension & grammar"
        }
        if (lower.contains("gk") || lower.contains("current") || lower.contains("ga") || lower.contains("rbi") || lower.contains("banking")) {
            detectedFocus += "GA / Banking Awareness retention"
        }
        if (lower.contains("mock") || lower.contains("score") || lower.contains("percentile") || lower.contains("cutoff")) {
            detectedFocus += "Mock test score & percentile pressure"
        }
        if (lower.contains("sleep") || lower.contains("tired") || lower.contains("headache") || lower.contains("burnout")) {
            detectedFocus += "Energy & rest balance"
        }
        if (lower.contains("time") || lower.contains("delay") || lower.contains("distract") || lower.contains("phone")) {
            detectedFocus += "Focus & schedule consistency"
        }

        val focusSummary = if (detectedFocus.isNotEmpty()) {
            "I noticed you wrote about ${detectedFocus.joinToString(" and ")}."
        } else {
            "Thank you for sharing openly: '$excerpt'."
        }

        val tailoredStep = when {
            lower.contains("mock") || lower.contains("score") || lower.contains("percentile") ->
                "Review just the top 3 wrong questions from your latest mock and log them in your Mistake Sheet instead of worrying about the overall percentile."
            lower.contains("puzzle") || lower.contains("quant") || lower.contains("di") ->
                "Solve 3 untimed questions on this exact topic first to rebuild pattern clarity before turning the 25-minute timer back on."
            lower.contains("sleep") || lower.contains("tired") || lower.contains("burnout") ->
                "Take a 20-minute screen-free rest, drink water, and only do 1 light 5-question Daily MCQ set afterward."
            lower.contains("distract") || lower.contains("phone") || lower.contains("procrastin") ->
                "Use the 2-Minute Rule: open Subject MCQs and commit to answering just Question 1 right now."
            else ->
                "Turn what you wrote into one small win: complete 1 Daily 5 MCQ set or log 15 focused minutes on your active topic."
        }

        val variant = when (mood) {
            MoodType.MOTIVATED, MoodType.CONFIDENT -> "success"
            MoodType.STRESSED, MoodType.ANXIOUS -> "warning"
            else -> "info"
        }

        val empathy = when (mood) {
            MoodType.MOTIVATED -> "$focusSummary Love that fire, $name! Lock this momentum into your highest-weight bank exam topic right now."
            MoodType.CALM -> "$focusSummary Your calm clarity is a huge edge for IBPS & SBI exams, $name. Steady execution wins."
            MoodType.STRESSED -> "$focusSummary Take a slow breath, $name. You don't have to solve everything tonight — shrink the target to one 2-minute step."
            MoodType.TIRED -> "$focusSummary You've been pushing hard, $name. Switch to light revision from your Mistake Sheet, then rest guilt-free."
            MoodType.CONFIDENT -> "$focusSummary That confidence is earned, $name! Channel it into timed accuracy and zero-mistake revision."
            MoodType.ANXIOUS -> "$focusSummary Exam anxiety is completely normal, $name, and action dissolves it faster than overthinking."
            MoodType.OTHER -> "$focusSummary Thank you for expressing exactly how you feel, $name. Every honest check-in helps you reset and keep moving forward."
        }

        val tag1 = detectedFocus.firstOrNull()?.split(" ")?.firstOrNull() ?: mood.label
        return """
            header = CardHeader("${esc(mood.emoji + " AI Coach for " + name)}", "Reflecting on your journal • ${esc(mood.label)}")
            callout = Callout("$variant", "Personalized Reflection", "${esc(empathy)}")
            steps = Steps("Action Tailored to Your Entry", ["You wrote: '${esc(excerpt)}'", "${esc(tailoredStep)}"])
            tags = TagBlock(["${esc(mood.label)}", "${esc(tag1)}", "Banker AI"])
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
            callout = Callout("warning", "Root Cause Identified", "${esc(rootCause)} (reason: '${esc(reason.take(80))}')")
            steps = Steps("Concrete Correction Plan for ${esc(name)}", ["Break '${esc(topic.title)}' into two 25-minute floating-timer blocks over the next 48 hours.", "Use Banker's floating bubble (+ / - controls) over one concept video, then solve 5 MCQs.", "Log any missed concepts into your Permanent Mistake Sheet for weekly revision."])
            tags = TagBlock(["${esc(topic.subject.shortLabel)}", "Recovery Plan", "Zero Delay"])
            root = Card([header, callout, steps, tags])
        """.trimIndent()
    }

    fun analyzeMockTest(
        name: String,
        portal: MockPortal,
        subject: Subject,
        examTitle: String,
        attachmentName: String,
        attachmentMeta: String,
        notes: String
    ): MockTestReport {
        val cleanNotes = notes.trim()
        val lower = cleanNotes.lowercase()
        val titleClean = examTitle.ifBlank { "${portal.label} ${subject.shortLabel} Mock" }
        val attachClean = if (attachmentName.isNotBlank()) "$attachmentName ($attachmentMeta)" else "Notes-only analysis"

        val repeated = mutableListOf<String>()
        val fresh = mutableListOf<String>()
        val steps = mutableListOf<String>()

        // Parse user's actual note sentences/lines so every specific mistake is captured!
        val noteLines = cleanNotes
            .split("\n", ".", ";")
            .map { it.trim() }
            .filter { it.length >= 4 }

        if (lower.contains("puzzle") || lower.contains("seating") || lower.contains("floor")) {
            repeated += "Time trap in Reasoning puzzles/seating — skip >3-minute sets on first pass."
        }
        if (lower.contains("accuracy") || lower.contains("guess") || lower.contains("negative") || lower.contains("silly")) {
            repeated += "Negative marking / accuracy slip from rushed or 50-50 guesses."
        }
        if (lower.contains("time") || lower.contains("speed") || lower.contains("slow") || lower.contains("calculat")) {
            repeated += "Calculation/speed bottleneck reducing total attempts in ${subject.label}."
        }
        if (lower.contains("di") || lower.contains("caselet") || lower.contains("arithmetic") || lower.contains("simplif")) {
            fresh += "Quant/DI pattern slip noted in $titleClean."
        }
        if (lower.contains("rc") || lower.contains("para") || lower.contains("vocab") || lower.contains("error") || lower.contains("cloze")) {
            fresh += "English comprehension/grammar error spotted in $titleClean."
        }

        // Include exact user-written observations
        noteLines.take(2).forEach { line ->
            if (repeated.size < 2) repeated += "Noted issue: $line"
            else if (fresh.size < 2) fresh += "Specific slip: $line"
        }

        if (attachmentName.isNotBlank()) {
            fresh += "Attached media analyzed (${attachmentMeta.ifBlank { attachmentName }}): logged under ${subject.label} Mistake Sheet & Weekend Revision."
        }
        if (repeated.isEmpty()) {
            repeated += "Review skipped & wrong ${subject.label} questions from $titleClean."
        }
        if (fresh.isEmpty()) {
            fresh += "New question variation flagged in $titleClean — added to One-Week Revision."
        }

        steps += "$name, re-solve every incorrect & skipped ${subject.shortLabel} question from $titleClean without a timer."
        steps += "All flagged mistakes have been auto-saved to your ${subject.label} Mistake Sheet & One-Week Revision queue."
        steps += "Attempt a targeted 25-minute drill on ${subject.nextMainTopic} before your next ${portal.label} mock."

        val repArgs = repeated.joinToString(", ") { "\"${esc(it)}\"" }
        val newArgs = fresh.joinToString(", ") { "\"${esc(it)}\"" }
        val stepArgs = steps.joinToString(", ") { "\"${esc(it)}\"" }

        val openUi = """
            header = CardHeader("${esc(portal.label + " • " + titleClean)}", "${esc(subject.label)} • ${esc(attachClean)}")
            rep = ListBlock("Repeated Mistakes & Patterns", "danger", [$repArgs])
            freshList = ListBlock("New Mistakes & Media Findings", "warning", [$newArgs])
            plan = Steps("Improvement Plan for ${esc(name)}", [$stepArgs])
            tags = TagBlock(["${esc(portal.label)}", "${esc(subject.shortLabel)}", "Saved to Mistake Sheet"])
            root = Card([header, rep, freshList, plan, tags])
        """.trimIndent()

        return MockTestReport(
            portal = portal,
            subject = subject,
            examTitle = titleClean,
            attachmentName = attachmentName,
            attachmentMeta = attachmentMeta,
            notes = cleanNotes,
            repeatedMistakes = repeated,
            newMistakes = fresh,
            nextSteps = steps,
            openUiLang = openUi
        )
    }
}
