# Banker — Bank Exam Preparation App (v0.0)

- **Created by:** Sharmila Devi
- **Date of Creation:** 17/12/2026
- **Version:** v0.0
- **Target Audience:** Bank Exam Students & Aspirants (IBPS PO/Clerk, SBI PO/Clerk, RBI, RRB)
- **Platform:** Android (Kotlin + Jetpack Compose + Material 3)
- **Repository:** `https://github.com/SharmilaDevi1220/Banker.git` (`main` branch)

## 15 Core Modules Included
1. **Study Streak & Line Graph** — Interactive Canvas line graph tracking daily completed quests & MCQs.
2. **Mood Journal & AI Emotional Support** — 10,000-character journal + 6 emoji radio buttons (`Motivated`, `Calm`, `Stressed`, `Tired`, `Confident`, `Anxious`) with empathetic AI responses.
3. **2-Minute Rule Notifications** — Periodic native Android nudges via `WorkManager`.
4. **Daily Motivational Quotes** — Fresh daily quote on the home dashboard and native notifications.
5. **Inbuilt Timer, Stopwatch & Floating Overlay Bubble** — 25-minute countdown, stopwatch, and draggable `FloatingTimerService.kt` bubble over YouTube/3rd-party apps with `↗`, `⏸`/`▶`, and `✓`.
6. **5-Subject Header** — Quick-switch tabs for English, Reasoning, Quantitative Aptitude, Static GK, and Current Affairs.
7. **Daily 5 MCQs per Subject** — 25 exam-oriented MCQs with instant answer verification, explanations, motivation, and next-topic guidance.
8. **Dynamic Topics** — Add custom topics under any subject.
9. **Start/End Dates & Cumulative Duration** — Tracks dates and accumulates study time per topic.
10. **Target Countdowns & Delay Reason Capture** — Daily/topic countdowns and overdue delay reason logging.
11. **AI Delay Root-Cause Analyzer** — Diagnoses delay causes and outputs a concrete correction plan.
12. **Mastery Revision Engine** — Yesterday & One-Week Revision queues looping missed MCQs until zero mistakes.
13. **Mock Test AI Analysis** — Supports Oliveboard, Testbook, PracticeMock, and Guidely with screenshot/screen-recording attachment and mistake breakdown.
14. **Overall & Subject-Wise Roadmap** — Milestone progress bars for overall syllabus and each subject.
15. **Personalized User Profile** — Customizable aspirant name used across the UI and AI coach.

## Android Project Structure (12 Core Files)
1. `settings.gradle.kts`
2. `build.gradle.kts`
3. `app/build.gradle.kts`
4. `app/src/main/AndroidManifest.xml`
5. `app/src/main/java/com/sharmila/banker/model/BankerModels.kt`
6. `app/src/main/java/com/sharmila/banker/data/BankerRepository.kt`
7. `app/src/main/java/com/sharmila/banker/viewmodel/BankerViewModel.kt`
8. `app/src/main/java/com/sharmila/banker/service/FloatingTimerService.kt`
9. `app/src/main/java/com/sharmila/banker/notifications/StudyReminderWorker.kt`
10. `app/src/main/java/com/sharmila/banker/ui/theme/BankerTheme.kt`
11. `app/src/main/java/com/sharmila/banker/ui/BankerScreens.kt`
12. `app/src/main/java/com/sharmila/banker/MainActivity.kt`

## 1-Tap GitHub Pusher
Unzip `Banker_Android_v0.0.zip`, open the `Banker` folder, and run:
- **Windows:** Double-click `push_to_github.bat`
- **macOS / Linux / Termux:** Run `chmod +x push_to_github.sh && ./push_to_github.sh`

*(Sign in with GitHub CLI / Personal Access Token when prompted by Git.)*
