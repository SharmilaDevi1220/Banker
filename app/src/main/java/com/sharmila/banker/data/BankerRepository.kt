package com.sharmila.banker.data

import com.sharmila.banker.model.*
import java.time.LocalDate
import kotlin.math.abs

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

    fun initialTopics(): List<StudyTopic> {
        val today = LocalDate.now()
        return listOf(
            StudyTopic(
                subject = Subject.ENGLISH,
                title = "Error Detection & Subject-Verb Agreement",
                startDateIso = today.toString(),
                targetEndDateIso = today.plusDays(3).toString()
            ),
            StudyTopic(
                subject = Subject.ENGLISH,
                title = "Cloze Test & Contextual Vocabulary",
                startDateIso = today.toString(),
                targetEndDateIso = today.plusDays(5).toString()
            ),
            StudyTopic(
                subject = Subject.REASONING,
                title = "Syllogism (Only a Few / Possibility)",
                startDateIso = today.toString(),
                targetEndDateIso = today.plusDays(3).toString()
            ),
            StudyTopic(
                subject = Subject.REASONING,
                title = "Circular & Linear Seating Arrangement",
                startDateIso = today.toString(),
                targetEndDateIso = today.plusDays(5).toString()
            ),
            StudyTopic(
                subject = Subject.QUANT,
                title = "Quadratic Equations & Number Series",
                startDateIso = today.toString(),
                targetEndDateIso = today.plusDays(3).toString()
            ),
            StudyTopic(
                subject = Subject.QUANT,
                title = "Profit, Loss & Compound Interest",
                startDateIso = today.toString(),
                targetEndDateIso = today.plusDays(6).toString()
            ),
            StudyTopic(
                subject = Subject.STATIC_GK,
                title = "RBI Structure, Monetary Policy & CRR/SLR",
                startDateIso = today.toString(),
                targetEndDateIso = today.plusDays(4).toString()
            ),
            StudyTopic(
                subject = Subject.CURRENT_AFFAIRS,
                title = "Union Budget, Banking Mergers & UPI Milestones",
                startDateIso = today.toString(),
                targetEndDateIso = today.plusDays(5).toString()
            )
        )
    }

    /** Feature #4: Curated starter cards across ONLY 4 high-yield Bank Exam Decks */
    fun initialFlashcards(): List<FlashcardItem> {
        val today = LocalDate.now().toString()
        return listOf(
            // Deck 1: Quant Formulas
            FlashcardItem(
                id = "fc_q1", deck = FlashcardDeckType.QUANT_FORMULAS,
                front = "Simple Interest (SI) Formula",
                back = "SI = (P × R × T) / 100",
                cardStyle = "Formula",
                aiDetailedNote = "P = Principal, R = Annual Rate %, T = Time in years. Trick: For T years at R%, SI is simply (R×T)% of P.",
                nextReviewDateIso = today
            ),
            FlashcardItem(
                id = "fc_q2", deck = FlashcardDeckType.QUANT_FORMULAS,
                front = "What is 15², 16², 17², 18², 19²?",
                back = "225, 256, 289, 324, 361",
                cardStyle = "Formula",
                aiDetailedNote = "Memorizing squares 1–30 saves 20–30 seconds per Number Series & Simplification set in IBPS/SBI Prelims.",
                nextReviewDateIso = today
            ),
            FlashcardItem(
                id = "fc_q3", deck = FlashcardDeckType.QUANT_FORMULAS,
                front = "2-Year Effective Compound Interest Rate Trick",
                back = "Effective % = R + R + (R² / 100)",
                cardStyle = "Formula",
                aiDetailedNote = "Example: At 10% p.a. for 2 years -> 10 + 10 + (100/100) = 21%. Directly multiply Principal by 21%!",
                nextReviewDateIso = today
            ),
            FlashcardItem(
                id = "fc_q4", deck = FlashcardDeckType.QUANT_FORMULAS,
                front = "Convert m/s to km/h & km/h to m/s",
                back = "m/s → km/h: multiply by 18/5\nkm/h → m/s: multiply by 5/18",
                cardStyle = "Formula",
                aiDetailedNote = "Memory trick: km/h is a bigger unit, so multiply by the bigger fraction (18/5). m/s is smaller, so multiply by 5/18.",
                nextReviewDateIso = today
            ),
            // Deck 2: English Vocab
            FlashcardItem(
                id = "fc_e1", deck = FlashcardDeckType.ENGLISH_VOCAB,
                front = "Synonym of ABANDON",
                back = "Leave / Give up / Forsake (Antonym: Retain / Continue)",
                cardStyle = "Word - Meaning",
                aiDetailedNote = "Frequently tested in SBI & IBPS Clerk RC and Cloze Tests. Usage: 'The committee decided to abandon the outdated norm.'",
                nextReviewDateIso = today
            ),
            FlashcardItem(
                id = "fc_e2", deck = FlashcardDeckType.ENGLISH_VOCAB,
                front = "Meaning of PRUDENT",
                back = "Wise, cautious & showing good judgment (Antonym: Reckless)",
                cardStyle = "Word - Meaning",
                aiDetailedNote = "Common in banking editorials ('prudential lending norms by RBI').",
                nextReviewDateIso = today
            ),
            FlashcardItem(
                id = "fc_e3", deck = FlashcardDeckType.ENGLISH_VOCAB,
                front = "Meaning of MITIGATE",
                back = "Make less severe / Alleviate (Antonym: Exacerbate)",
                cardStyle = "Word - Meaning",
                aiDetailedNote = "Pair trick: Mitigate = Milder; Exacerbate = Extra bad.",
                nextReviewDateIso = today
            ),
            // Deck 3: Reasoning Rules
            FlashcardItem(
                id = "fc_r1", deck = FlashcardDeckType.REASONING_RULES,
                front = "Syllogism Rule: 'Only a few A are B'",
                back = "Means BOTH: (1) Some A are B AND (2) Some A are NOT B.",
                cardStyle = "Concept",
                aiDetailedNote = "Therefore: 'All A can be B' is FALSE, but 'All B can be A' is TRUE (Possibility).",
                nextReviewDateIso = today
            ),
            FlashcardItem(
                id = "fc_r2", deck = FlashcardDeckType.REASONING_RULES,
                front = "Circular Seating: Facing Center vs Facing Outside",
                back = "Facing Center: Right = Anti-clockwise, Left = Clockwise.\nFacing Outside: Opposite!",
                cardStyle = "Concept",
                aiDetailedNote = "Always start fixing the person with the most definite left/right clues first, never floating clues.",
                nextReviewDateIso = today
            ),
            FlashcardItem(
                id = "fc_r3", deck = FlashcardDeckType.REASONING_RULES,
                front = "Inequality Priority Chain",
                back = "Strict (> or <) > Non-Strict (>= or <=) > Equal (=). Opposite signs (< and >) = No Relation.",
                cardStyle = "Concept",
                aiDetailedNote = "If a path has A > B >= C = D, strict '>' wins so A > D is 100% true.",
                nextReviewDateIso = today
            ),
            // Deck 4: GA / Current Affairs
            FlashcardItem(
                id = "fc_g1", deck = FlashcardDeckType.GA_CURRENT_AFFAIRS,
                front = "DICGC Maximum Deposit Insurance Cover",
                back = "Rs. 5 Lakh per depositor per bank (Principal + Interest)",
                cardStyle = "GA",
                aiDetailedNote = "DICGC is a wholly owned subsidiary of RBI. Covers savings, FD, current, and recurring deposits.",
                nextReviewDateIso = today
            ),
            FlashcardItem(
                id = "fc_g2", deck = FlashcardDeckType.GA_CURRENT_AFFAIRS,
                front = "RBI Monetary Policy Committee (MPC) Composition",
                back = "6 Members total: 3 from RBI (Governor is Chairperson) + 3 External Govt Nominees",
                cardStyle = "GA",
                aiDetailedNote = "Meets at least 4 times a year (bi-monthly) to decide Repo Rate & inflation target (4% ± 2%).",
                nextReviewDateIso = today
            ),
            FlashcardItem(
                id = "fc_g3", deck = FlashcardDeckType.GA_CURRENT_AFFAIRS,
                front = "What is RBI's UDGAM Portal?",
                back = "Unclaimed Deposits – Gateway to Access inforMation (search unclaimed deposits across banks)",
                cardStyle = "GA",
                aiDetailedNote = "Distinguish from PRAVAAH (regulatory applications to RBI) and DAKSH (supervisory monitoring).",
                nextReviewDateIso = today
            )
        )
    }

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
                1, "'Accommodation' has double 'c' and double 'm'.", "Spelling"),
            McqQuestion("eng_11", Subject.ENGLISH, "Spot the error: 'No sooner did the RBI announce the rate cut (A) / when bank stocks rallied (B) / across the exchange (C) / No error (D).'",
                listOf("Part A", "Part B", "Part C", "No error"),
                1, "'No sooner' always pairs with 'than', not 'when'.", "Error Detection"),
            McqQuestion("eng_12", Subject.ENGLISH, "Choose the antonym of 'STRINGENT':",
                listOf("Strict", "Lenient", "Rigorous", "Severe"),
                1, "'Stringent' means strict/binding; 'Lenient' means relaxed/permissive.", "Antonyms"),
            McqQuestion("eng_13", Subject.ENGLISH, "Fill in the blank: The bank's robust digital infrastructure helped ______ customer onboarding time by half.",
                listOf("slash", "prolong", "worsen", "ignore"),
                0, "'Slash' means to reduce sharply.", "Fillers"),
            McqQuestion("eng_14", Subject.ENGLISH, "Idiom meaning of 'BREAK EVEN':",
                listOf("Neither make a profit nor suffer a loss", "Declare bankruptcy", "Double quarterly revenue", "Close a branch"),
                0, "'Break even' means total revenue equals total cost.", "Idioms & Phrases"),
            McqQuestion("eng_15", Subject.ENGLISH, "Spot the error: 'The manager, along with his senior officers, (A) / are attending (B) / the annual review meeting (C) / No error (D).'",
                listOf("Part A", "Part B", "Part C", "No error"),
                1, "With 'along with', the verb agrees with the first subject ('The manager' -> singular 'is attending').", "Subject-Verb Agreement")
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
                3, "121 (11^2), 144 (12^2), 169 (13^2), 196 (14^2) are perfect squares; 215 is not.", "Classification"),
            McqQuestion("rea_11", Subject.REASONING, "If South-East becomes North and North-East becomes West, what will West become?",
                listOf("South-East", "North-East", "South-West", "North-West"),
                0, "Each direction rotates 135° anti-clockwise. Rotating West 135° anti-clockwise lands on South-East.", "Direction Sense"),
            McqQuestion("rea_12", Subject.REASONING, "Statements: All Coins are Notes. No Note is Digital. Conclusions: I. No Coin is Digital. II. Some Digital are Coins.",
                listOf("Only I follows", "Only II follows", "Both follow", "Neither follows"),
                0, "Since all Coins are inside Notes and Notes have zero overlap with Digital, No Coin is Digital definitely follows.", "Syllogism"),
            McqQuestion("rea_13", Subject.REASONING, "In a row of 25 people facing North, Priya is 9th from the left. What is her position from the right end?",
                listOf("16th", "17th", "18th", "15th"),
                1, "Right position = Total - Left + 1 = 25 - 9 + 1 = 17th.", "Order & Ranking"),
            McqQuestion("rea_14", Subject.REASONING, "A is the brother of B. C is the mother of A. D is the father of C. How is B related to D?",
                listOf("Grandson", "Granddaughter", "Grandchild (Cannot determine gender)", "Son"),
                2, "B's gender is not specified, so B is D's grandchild (cannot be uniquely determined as grandson or granddaughter).", "Blood Relations"),
            McqQuestion("rea_15", Subject.REASONING, "If 'LOAN' is coded as 'MPBO', how is 'FUND' coded?",
                listOf("GVOE", "GVOF", "GUNE", "HVOE"),
                0, "Each letter shifts +1: F->G, U->V, N->O, D->E = GVOE.", "Coding-Decoding")
        ),
        Subject.QUANT to listOf(
            McqQuestion(
                "qnt_1", Subject.QUANT,
                "What is the compound interest on Rs. 10,000 at 10% p.a. for 2 years compounded annually?",
                listOf("Rs. 2,000", "Rs. 2,100", "Rs. 2,200", "Rs. 1,900"), 1,
                "Effective 2-year CI at 10% = 21%, so CI = Rs. 2,100.", "Compound Interest",
                formula = "2-Yr Effective CI % = R + R + (R² / 100);  CI = P × Effective %",
                stepByStep = "Step 1: Effective rate for 2 years = 10 + 10 + (10×10)/100 = 21%\nStep 2: CI = 21% of 10,000 = (21/100) × 10,000\nStep 3: CI = Rs. 2,100"
            ),
            McqQuestion(
                "qnt_2", Subject.QUANT,
                "Find the next term in the series: 5, 11, 23, 47, 95, ?",
                listOf("185", "190", "191", "195"), 2,
                "Pattern is (Previous × 2) + 1 -> 95 × 2 + 1 = 191.", "Number Series",
                formula = "T(n) = 2 × T(n-1) + 1",
                stepByStep = "Step 1: Check ratio between consecutive terms: 5×2+1=11, 11×2+1=23, 23×2+1=47, 47×2+1=95\nStep 2: Apply same rule to 95: (95 × 2) + 1\nStep 3: 190 + 1 = 191"
            ),
            McqQuestion(
                "qnt_3", Subject.QUANT,
                "A train 180 m long crosses a pole in 9 seconds. What is its speed in km/h?",
                listOf("60 km/h", "72 km/h", "64 km/h", "80 km/h"), 1,
                "Speed = 180/9 = 20 m/s = 20 × 18/5 = 72 km/h.", "Time, Speed & Distance",
                formula = "Speed = Distance / Time;  m/s to km/h = Speed × (18 / 5)",
                stepByStep = "Step 1: Speed in m/s = 180 m / 9 s = 20 m/s\nStep 2: Convert to km/h = 20 × (18 / 5)\nStep 3: 4 × 18 = 72 km/h"
            ),
            McqQuestion(
                "qnt_4", Subject.QUANT,
                "Solve: x² - 7x + 12 = 0 and y² - 5y + 6 = 0. Relation between x and y:",
                listOf("x > y", "x >= y", "x < y", "x <= y"), 1,
                "x = 3, 4 and y = 2, 3 -> x >= y.", "Quadratic Equations",
                formula = "For ax² - bx + c = 0, both roots are positive: find factors of c adding to b",
                stepByStep = "Step 1: For x² - 7x + 12 = 0 -> (x - 3)(x - 4) = 0 -> x = 3, 4\nStep 2: For y² - 5y + 6 = 0 -> (y - 2)(y - 3) = 0 -> y = 2, 3\nStep 3: Compare: 3 > 2, 3 = 3, 4 > 2, 4 > 3 -> x >= y"
            ),
            McqQuestion(
                "qnt_5", Subject.QUANT,
                "If A:B = 3:4 and B:C = 2:5, what is A:B:C?",
                listOf("3:4:10", "3:4:5", "6:8:15", "3:8:10"), 0,
                "Scale B:C by 2 -> 4:10, so A:B:C = 3:4:10.", "Ratio & Proportion",
                formula = "Equalize the common term (B) using LCM of both B values",
                stepByStep = "Step 1: A:B = 3:4 (B=4) and B:C = 2:5 (B=2)\nStep 2: Multiply B:C by 2 so B becomes 4 -> B:C = 4:10\nStep 3: Combine directly -> A:B:C = 3:4:10"
            ),
            McqQuestion(
                "qnt_6", Subject.QUANT,
                "A shopkeeper marks an item 25% above cost price and gives a 10% discount. What is his profit %?",
                listOf("12.5%", "15%", "10%", "14%"), 0,
                "Successive change: +25 - 10 - (250/100) = +12.5%.", "Profit & Loss",
                formula = "Net Profit % = M - D - (M × D) / 100",
                stepByStep = "Step 1: Markup M = +25%, Discount D = 10%\nStep 2: Profit % = 25 - 10 - (25 × 10) / 100\nStep 3: 15 - 2.5 = 12.5%"
            ),
            McqQuestion(
                "qnt_7", Subject.QUANT,
                "A can complete a work in 12 days and B in 18 days. Working together, in how many days will they finish?",
                listOf("6.5 days", "7.2 days", "8 days", "9 days"), 1,
                "LCM = 36 units; A = 3/day, B = 2/day -> 36 / 5 = 7.2 days.", "Time & Work",
                formula = "Together Time = (A × B) / (A + B)  OR  Total Work (LCM) / Combined Efficiency",
                stepByStep = "Step 1: Total Work = LCM(12, 18) = 36 units\nStep 2: Efficiency: A = 36/12 = 3 units/day, B = 36/18 = 2 units/day\nStep 3: Combined = 5 units/day -> Days = 36 / 5 = 7.2 days"
            ),
            McqQuestion(
                "qnt_8", Subject.QUANT,
                "What is 35% of 420 + 20% of 150?",
                listOf("167", "177", "187", "157"), 1,
                "35% of 420 = 147; 20% of 150 = 30; Total = 177.", "Simplification",
                formula = "x% of y = (x / 100) × y  (Split 35% = 30% + 5%)",
                stepByStep = "Step 1: 10% of 420 = 42 -> 30% = 126, 5% = 21 -> 35% = 147\nStep 2: 20% of 150 = (1/5) × 150 = 30\nStep 3: 147 + 30 = 177"
            ),
            McqQuestion(
                "qnt_9", Subject.QUANT,
                "The average of 5 consecutive odd numbers is 27. What is the largest number?",
                listOf("29", "31", "33", "35"), 1,
                "Middle (3rd) number is 27 -> sequence is 23, 25, 27, 29, 31.", "Averages",
                formula = "For odd count (n) of consecutive odd/even numbers: Average = Middle Term; Largest = Avg + (n - 1)",
                stepByStep = "Step 1: Since there are 5 consecutive odd numbers, the 3rd (middle) number = 27\nStep 2: Add 2 twice to reach the 5th number: 27 + 2 = 29, 29 + 2 = 31\nStep 3: Largest number = 31"
            ),
            McqQuestion(
                "qnt_10", Subject.QUANT,
                "A boat's speed in still water is 12 km/h and stream speed is 3 km/h. Time to travel 45 km downstream:",
                listOf("2.5 hrs", "3 hrs", "3.5 hrs", "5 hrs"), 1,
                "Downstream speed = 12 + 3 = 15 km/h; Time = 45 / 15 = 3 hours.", "Boats & Streams",
                formula = "Downstream Speed = Boat (u) + Stream (v);  Time = Distance / Downstream Speed",
                stepByStep = "Step 1: Downstream Speed = 12 + 3 = 15 km/h\nStep 2: Time = Distance / Speed = 45 / 15\nStep 3: Time = 3 hours"
            ),
            McqQuestion(
                "qnt_11", Subject.QUANT,
                "What is the Simple Interest on Rs. 8,000 at 7.5% p.a. for 4 years?",
                listOf("Rs. 2,200", "Rs. 2,400", "Rs. 2,600", "Rs. 2,000"), 1,
                "SI = (8000 × 7.5 × 4) / 100 = Rs. 2,400.", "Simple Interest",
                formula = "SI = (P × R × T) / 100",
                stepByStep = "Step 1: Total Rate % = R × T = 7.5% × 4 = 30%\nStep 2: SI = 30% of 8,000 = (30/100) × 8,000\nStep 3: SI = Rs. 2,400"
            ),
            McqQuestion(
                "qnt_12", Subject.QUANT,
                "A sum doubles itself in 8 years at Simple Interest. What is the annual rate of interest?",
                listOf("10%", "12.5%", "15%", "8%"), 1,
                "To double, SI = P (100% of P) in 8 years -> R = 100 / 8 = 12.5%.", "Simple Interest",
                formula = "Rate R = ((n - 1) × 100) / T  (where n = times it becomes)",
                stepByStep = "Step 1: Sum doubles -> n = 2, so SI = 100% of Principal\nStep 2: R = ((2 - 1) × 100) / 8 = 100 / 8\nStep 3: R = 12.5% p.a."
            )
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
                0, "NEFT stands for National Electronic Funds Transfer.", "Payment Systems"),
            McqQuestion("sgk_11", Subject.STATIC_GK, "How many digits are there in a MICR code printed on bank cheques?",
                listOf("6 digits", "9 digits", "11 digits", "12 digits"),
                1, "MICR code has 9 digits: 3 for City, 3 for Bank, and 3 for Branch.", "Payment Systems"),
            McqQuestion("sgk_12", Subject.STATIC_GK, "Which institution regulates the Insurance sector in India?",
                listOf("SEBI", "IRDAI", "PFRDA", "NABARD"),
                1, "Insurance Regulatory and Development Authority of India (IRDAI), headquartered in Hyderabad.", "Regulators")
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
                0, "PRAVAAH streamlines regulatory authorization and license applications to RBI.", "RBI Initiatives"),
            McqQuestion("ca_11", Subject.CURRENT_AFFAIRS, "What is the purpose of RBI's DAKSH web application?",
                listOf("Advanced Supervisory Monitoring System for regulated entities", "Foreign exchange trading desk", "ATM cash logistics", "Gold loan auction portal"),
                0, "DAKSH is RBI's SupTech platform for monitoring compliance of banks and NBFCs.", "RBI Initiatives"),
            McqQuestion("ca_12", Subject.CURRENT_AFFAIRS, "Which RBI app assists visually impaired persons to identify Indian currency note denominations?",
                listOf("UDGAM", "MANI", "PRAVAAH", "BHIM"),
                1, "MANI stands for Mobile Aided Note Identifier.", "Financial Inclusion")
        )
    )

    /**
     * Bug #3 & #4: Dynamically generates fresh Quant MCQs (with Formula & Step-by-Step) seeded by calendar day
     * so daily Quant quizzes NEVER repeat even after finishing the static pool!
     */
    private fun generateFreshQuantQuestionsForDate(date: LocalDate, count: Int): List<McqQuestion> {
        val seed = abs(date.toEpochDay().toInt())
        val out = mutableListOf<McqQuestion>()
        for (i in 0 until count) {
            val k = (seed + i * 7) % 5
            val id = "qnt_dyn_${date}_$i"
            when (k) {
                0 -> {
                    val p = (4 + ((seed + i) % 9)) * 1000
                    val r = 5 + ((seed + i * 3) % 8)
                    val t = 2 + ((seed + i) % 4)
                    val ans = (p * r * t) / 100
                    out.add(
                        McqQuestion(
                            id = id, subject = Subject.QUANT,
                            question = "Find the Simple Interest on Rs. $p at $r% p.a. for $t years:",
                            options = listOf("Rs. ${ans - 100}", "Rs. $ans", "Rs. ${ans + 150}", "Rs. ${ans + 250}"),
                            correctIndex = 1,
                            explanation = "SI = ($p × $r × $t) / 100 = Rs. $ans.",
                            topicTag = "Simple Interest",
                            formula = "SI = (P × R × T) / 100",
                            stepByStep = "Step 1: Total Rate % = R × T = $r × $t = ${r * t}%\nStep 2: SI = ${r * t}% of $p = ($p × ${r * t}) / 100\nStep 3: SI = Rs. $ans"
                        )
                    )
                }
                1 -> {
                    val m = 20 + ((seed + i * 5) % 4) * 5 // 20,25,30,35
                    val d = 10 + ((seed + i) % 2) * 10 // 10,20
                    val net = m - d - (m * d) / 100.0
                    val netStr = if (net % 1.0 == 0.0) "${net.toInt()}%" else "${String.format("%.1f", net)}%"
                    out.add(
                        McqQuestion(
                            id = id, subject = Subject.QUANT,
                            question = "An article is marked $m% above CP and sold at a $d% discount. What is the net profit/loss %?",
                            options = listOf(netStr, "${(net + 2.5)}%", "${(net - 2.0)}%", "${(net + 4.0)}%"),
                            correctIndex = 0,
                            explanation = "Net % = $m - $d - ($m × $d)/100 = $netStr.",
                            topicTag = "Profit & Loss",
                            formula = "Net Profit % = M - D - (M × D) / 100",
                            stepByStep = "Step 1: Markup M = $m%, Discount D = $d%\nStep 2: Profit % = $m - $d - ($m × $d) / 100\nStep 3: ${m - d} - ${(m * d) / 100.0} = $netStr"
                        )
                    )
                }
                2 -> {
                    val speedMs = 15 + ((seed + i * 2) % 6) * 5 // 15,20,25,30,35,40
                    val timeS = 8 + ((seed + i) % 5) * 2
                    val dist = speedMs * timeS
                    val speedKmh = (speedMs * 18) / 5
                    out.add(
                        McqQuestion(
                            id = id, subject = Subject.QUANT,
                            question = "A train $dist m long crosses a signal pole in $timeS seconds. Find its speed in km/h:",
                            options = listOf("${speedKmh - 9} km/h", "${speedKmh + 9} km/h", "$speedKmh km/h", "${speedKmh + 18} km/h"),
                            correctIndex = 2,
                            explanation = "Speed = $dist / $timeS = $speedMs m/s = $speedKmh km/h.",
                            topicTag = "Time, Speed & Distance",
                            formula = "Speed = Distance / Time;  m/s to km/h = Speed × (18 / 5)",
                            stepByStep = "Step 1: Speed in m/s = $dist / $timeS = $speedMs m/s\nStep 2: Convert to km/h = $speedMs × (18 / 5)\nStep 3: Speed = $speedKmh km/h"
                        )
                    )
                }
                3 -> {
                    val a = 10 + ((seed + i) % 5) * 2
                    val b = a + 5
                    val num = a * b
                    val den = a + b
                    val ans = String.format("%.2f", num.toDouble() / den.toDouble())
                    out.add(
                        McqQuestion(
                            id = id, subject = Subject.QUANT,
                            question = "A completes a job in $a days and B in $b days. Working together, they finish in:",
                            options = listOf("$ans days", "${String.format("%.2f", (num.toDouble() / den) + 1.2)} days", "${a / 2}.00 days", "${String.format("%.2f", (num.toDouble() / den) - 0.8)} days"),
                            correctIndex = 0,
                            explanation = "Together time = ($a × $b) / ($a + $b) = $num / $den = $ans days.",
                            topicTag = "Time & Work",
                            formula = "Combined Days = (A × B) / (A + B)",
                            stepByStep = "Step 1: A's 1-day work = 1/$a, B's 1-day work = 1/$b\nStep 2: Combined Days = ($a × $b) / ($a + $b) = $num / $den\nStep 3: $ans days"
                        )
                    )
                }
                else -> {
                    val base = 12 + ((seed + i * 3) % 15)
                    val mult = 2
                    val add = 3 + ((seed + i) % 4)
                    val t1 = base
                    val t2 = t1 * mult + add
                    val t3 = t2 * mult + add
                    val t4 = t3 * mult + add
                    val t5 = t4 * mult + add
                    out.add(
                        McqQuestion(
                            id = id, subject = Subject.QUANT,
                            question = "Find the next number in the series: $t1, $t2, $t3, $t4, ?",
                            options = listOf("${t5 - 4}", "${t5 + 2}", "$t5", "${t5 + 6}"),
                            correctIndex = 2,
                            explanation = "Pattern is (Prev × $mult) + $add -> ($t4 × $mult) + $add = $t5.",
                            topicTag = "Number Series",
                            formula = "T(n) = $mult × T(n-1) + $add",
                            stepByStep = "Step 1: Check pattern: $t1×$mult+$add = $t2; $t2×$mult+$add = $t3; $t3×$mult+$add = $t4\nStep 2: Next term = ($t4 × $mult) + $add\nStep 3: ${t4 * mult} + $add = $t5"
                        )
                    )
                }
            }
        }
        return out
    }

    /**
     * Bug #3 Fix: Picks 5 daily questions for a subject, strictly excluding any question IDs
     * the user already answered on PREVIOUS days (keeping today's answered ones intact so today's quiz stays stable).
     */
    fun dailyMcqsForDate(
        subject: Subject,
        date: LocalDate = LocalDate.now(),
        pastAnsweredIds: Set<String> = emptySet()
    ): List<McqQuestion> {
        val pool = fullQuestionPool[subject].orEmpty()
        val unseen = pool.filterNot { pastAnsweredIds.contains(it.id) }
        val result = mutableListOf<McqQuestion>()

        if (unseen.isNotEmpty()) {
            val offset = (abs(date.toEpochDay().toInt()) * 5) % unseen.size
            for (i in 0 until minOf(5, unseen.size)) {
                result.add(unseen[(offset + i) % unseen.size])
            }
        }

        if (result.size < 5 && subject == Subject.QUANT) {
            val needed = 5 - result.size
            result.addAll(generateFreshQuantQuestionsForDate(date, needed))
        }

        // If non-Quant pool was exhausted after weeks of practice, rotate by day with fresh day-shifted order
        if (result.size < 5 && pool.isNotEmpty()) {
            val offset = (abs(date.toEpochDay().toInt()) * 5) % pool.size
            for (i in 0 until pool.size) {
                if (result.size >= 5) break
                val candidate = pool[(offset + i) % pool.size]
                if (result.none { it.id == candidate.id }) {
                    result.add(candidate.copy(id = "${candidate.id}_d${date.dayOfYear}"))
                }
            }
        }
        return result.take(5)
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
                "Review just the top 3 wrong questions from your latest mock and log them in your Mistake Sheet."
            lower.contains("puzzle") || lower.contains("quant") || lower.contains("di") ->
                "Solve 3 untimed questions on this exact topic first to rebuild pattern clarity before turning the timer back on."
            lower.contains("sleep") || lower.contains("tired") || lower.contains("burnout") ->
                "Take a 20-minute screen-free rest, drink water, and only do 1 light 5-question Daily MCQ set afterward."
            lower.contains("distract") || lower.contains("phone") || lower.contains("procrastin") ->
                "Use the 2-Minute Rule: open Subject MCQs and commit to answering just Question 1 right now."
            else ->
                "Turn this check-in into one small win: complete 1 Daily 5 MCQ set or flip 5 Flashcards."
        }

        val variant = when (mood) {
            MoodType.MOTIVATED, MoodType.CONFIDENT -> "success"
            MoodType.STRESSED, MoodType.ANXIOUS -> "warning"
            else -> "info"
        }

        val empathy = when (mood) {
            MoodType.MOTIVATED -> "$focusSummary Love that fire, $name! Lock this momentum into your highest-weight bank exam topic right now."
            MoodType.CALM -> "$focusSummary Your calm clarity is a huge edge for IBPS & SBI exams, $name. Steady execution wins."
            MoodType.STRESSED -> "$focusSummary Take a slow breath, $name. Shrink the target to one 2-minute step."
            MoodType.TIRED -> "$focusSummary You've been pushing hard, $name. Switch to light Flashcards or Mistake Sheet revision, then rest guilt-free."
            MoodType.CONFIDENT -> "$focusSummary That confidence is earned, $name! Channel it into timed accuracy and zero-mistake revision."
            MoodType.ANXIOUS -> "$focusSummary Exam anxiety is completely normal, $name, and action dissolves it faster than overthinking."
            MoodType.OTHER -> "$focusSummary Thank you for expressing exactly how you feel, $name. Every honest check-in helps you reset and keep moving forward."
        }

        val tag1 = detectedFocus.firstOrNull()?.split(" ")?.firstOrNull() ?: mood.label
        return """
            header = CardHeader("${esc(mood.emoji + " AI Coach for " + name)}", "Today's check-in • ${esc(mood.label)}")
            callout = Callout("$variant", "Personalized Reflection", "${esc(empathy)}")
            steps = Steps("Action Tailored to You", ["${esc(tailoredStep)}"])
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
            steps = Steps("Concrete Correction Plan for ${esc(name)}", ["Break '${esc(topic.title)}' into two 15-minute focused timer blocks over the next 48 hours.", "Use Banker's floating bubble (+ / - controls) over one concept video, then solve 5 MCQs.", "Log any missed concepts into your Mistake Sheet for spaced revision."])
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
        val titleClean = examTitle.ifBlank { "${portal.label} ${subject.shortLabel} Mock" }
        return MockTestReport(
            portal = portal,
            subject = subject,
            examTitle = titleClean,
            attachmentName = attachmentName,
            attachmentMeta = attachmentMeta,
            notes = cleanNotes,
            repeatedMistakes = listOf("Review skipped & wrong ${subject.label} sets in $titleClean"),
            newMistakes = listOf(if (attachmentName.isNotBlank()) "Analyzed $attachmentName ($attachmentMeta)" else "Notes review for $titleClean"),
            nextSteps = listOf(
                "$name, re-solve every skipped & wrong ${subject.shortLabel} question untimed.",
                "Apply the 1-minute set scan rule on tough Puzzles/DI."
            ),
            openUiLang = ""
        )
    }
}
