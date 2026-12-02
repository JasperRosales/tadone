# How Tadone was built

Tadone went from an empty folder to its fifth Windows release in three working sessions over four days
(26–29 November 2026). The work was done with **Claude Code**, Anthropic's AI coding agent. The developer set the goals
in plain language, made the product decisions and chose when to ship. Claude Code wrote and refactored the code,
checked it, and reported back each time with what it had and hadn't tested. The commits Claude Code made carry a
`Co-Authored-By: Claude` trailer. `154b3b0` ("other") was committed by the developer directly.

This page tells that story in order: what was asked for, what was built, and the problems found along the way.
All times are Philippine time (UTC+8).

## At a glance

| When | What happened | Commit | Release |
|---|---|---|---|
| Thu 26 Nov, 17:01 | The brief: a Compose desktop "magic task helper" for students | | |
| 17:20 | First version: splash, 3D "clay" UI, SQLite, Classroom via Composio, AI chat, CI installer | `2c0fb99` | v1.0.1 |
| 17:38 | Decision: no Claude inside the app; switch the AI to Gemini | | |
| 17:58 – 19:37 | Sign-in, Apps, Classes, Schedule, Notes and quizzes, file import, notifications, parallel jobs | `f4a362a` | v1.0.2 |
| 19:37 | Repo made public after a secret scan | | |
| 19:40 – 20:01 | Alerts tab, files to structured notes, working notifications with sound, floating assistant | `154b3b0` | v1.0.3 |
| Sun 29 Nov, 21:08 | "Golden hour" redesign on the `redesign/golden-hour` branch | | |
| 22:00 | New logo and splash screen | | |
| 22:08 – 22:13 | Branch pushed (pre-release), then fast-forwarded into `main` | `530ce74` | v1.0.4 (pre), **v1.0.5** |

## How a request turned into a feature

Almost every change in this repo went through the same loop:

1. **A plain request.** For example: "I should be able to get the modules from a clicked classroom, and lazy-load them so we
   don't burn the Composio limit."
2. **Read the existing code first**, then make the change in the files that own that concern.
3. **Verify without a screen.** The development PC had no display attached during these sessions. So every change was
   checked by compiling it and running `./gradlew preview`. That renders each screen to a PNG headlessly, in Day and Night
   themes, with seeded sample data. Logic that could be checked on its own got a small command-line check of its own:
   `parseCheck`, `importCheck` and `notifyCheck` (see [workflow.md](workflow.md)).
4. **An honest report.** Each step ended with a summary that separated what was verified from what wasn't: for example,
   "compiles and renders, but not clicked through in a real window" or "not tried against a real Classroom account yet".
5. **The developer decides when to ship.** Every push builds and publishes a Windows installer, so after the first
   release, commits and pushes were made only when the developer asked for them.

A few rules came out of these sessions and still apply:

- **No emojis** anywhere in the app, including AI replies (Gemini is told so in its prompt).
- **Keep source files at or under 400 lines**, split by responsibility. This is why `AppState` is spread across
  `AppState.kt`, `AppStateAccount.kt`, `AppStateNotes.kt`, `Focus.kt` and `Reminders.kt`.
- **Spare the quotas.** Composio calls and Gemini tokens are limited. Anything that can be done on the computer is done
  there, and remote data is cached in SQLite.

## Day 1, session 1: the first version (26 Nov, 17:01 – 17:41)

**The brief.** Build a new desktop app in Kotlin Compose called Tadone:

- use the [colorhunt palette](https://colorhunt.co/palette/ce7f20eedfc7607938533416) `#CE7F20 #EEDFC7 #607938 #533416`
- a "3D minimalist" look with eye-catching animations, and a splash screen on launch
- SQLite for storage
- a Windows installer built and released by GitHub Actions on **every push**
- a "magic helper" for tasks that uses Composio to see Google Classroom work, with full access to view, edit and upload
- AI to help students inline
- no authentication, because it's for personal use

**What was built** (`2c0fb99`, 2,055 lines):

- Compose for Desktop on Kotlin 2.1 / JDK 17, with SQLite through plain JDBC (`sqlite-jdbc`). There is no ORM, because
  Room is an Android library.
- A splash in which an animated 3D tile draws its own checkmark before the letters flip in.
- Soft "clay" cards that tilt toward the mouse, animated checkboxes, slowly drifting background shapes, and animated
  screen transitions.
- A Composio client over its v3 REST API: Classroom courses, coursework and submission state, plus upload through Drive,
  attach a link, turn in and unsubmit.
- "Ask Tadone": a chat per task, plus a global chat that knows the whole task list.
- `.github/workflows/release.yml`: builds MSI + EXE on `windows-latest` and publishes release `v1.0.<run>`. Pushes to
  branches other than `main` become pre-releases.

The first build passed and published **v1.0.1** five minutes after the commit. At this point the repo was private.

**The first pivot.** The first version used Claude as the in-app AI. The developer asked for it not to use Claude. The
options laid out were any OpenAI-compatible provider, or no AI at all, and the developer chose **Gemini**.
`ai/Assistant.kt` was rewritten to call Google's `generateContent` REST endpoint directly with OkHttp. The Anthropic
library was dropped, `gemini-2.5-flash` became the default model, and the key can also come from `GEMINI_API_KEY`.

## Day 1, session 2: from a demo to a daily tool (26 Nov, 17:58 – 20:01)

This was the busiest session, with a dozen requests in two hours. In order:

**Running it on Linux.** `./gradlew run` opens the window. `./gradlew preview` renders screenshots when there's no
display, and became the main way to look at changes. On Linux the database lives in `~/.local/share/Tadone`.

**Sign in without copying keys.** The ask was a sign-in that fetches the Composio key by itself. Composio doesn't document
a sign-in for third-party apps. So `data/Composio.kt` uses the same steps the `composio login` CLI uses: create a session,
open `dashboard.composio.dev/?cliKey=<id>` in the browser, poll every 2 s until it's approved, then resolve the
project. There's also a button that reuses an existing CLI login on the machine. *Caveat, noted at the time:* because
this flow is undocumented, a Composio CLI change could break it.

**A real sign-in page and an Apps page.** Tadone now opens on `SignInScreen` (Google, GitHub or email via Composio, reuse
the CLI login, or **Continue offline**). `AppsScreen` lists 22 apps (Classroom, Drive, Docs, Sheets, Calendar, Notion,
Canvas, Slack and more) with search and filters. **Connect** creates the Composio auth config itself, so the dashboard is
never needed, then opens only that app's permission page. Google blocks its login inside embedded windows, so that page
has to open in the real browser. A bug was caught on the way: Composio's slug is `google_classroom`, not
`googleclassroom`.

**"Get a key from Gemini".** Google gives apps no way to create an API key for the user, so this was made as close to
automatic as allowed. The button opens AI Studio, watches the clipboard for a freshly copied key, verifies it with
Google and saves it. Testing turned up a real problem: `gemini-2.5-flash` is no longer offered to new users. So after
saving a key, Tadone picks the newest Flash model that key can actually call (`ai/GeminiKeys.kt`).

**No emojis, plus Schedule and Notes.** Every emoji was removed. The **Schedule** tab is a Monday-to-Sunday timeline from
6 AM to 10 PM, with repeating or one-off classes, flexible time input (`9`, `2pm`, `14:00`), a now-line, and the tasks
due each day. **Notes** has a searchable list, an autosaving editor, and Gemini-generated multiple-choice practice
quizzes stored with the note.

**"Is the database SQL or Room?"** It's plain SQLite through JDBC, with hand-written SQL in `data/Db.kt`. It had no
migrations at the time, which was flagged as a risk; the next day's work added a small `addColumn` helper.

**Classes with lazy loading.** Clicking a class shows its modules (Classroom topics) with their assignments, questions and
materials. Composio is called only the first time a class is opened or when **Refresh** is pressed; everything is cached
in three new tables. Classroom sync was rewritten at the same time to read each course's submissions in one call instead
of one call per assignment. For six classes with 20 assignments each, that's **13 calls instead of 127**.

**Files to Markdown, offline quizzes, notifications and parallel work.** The request asked for these together, to save
time and Gemini usage:

- `data/MarkdownImport.kt` converts PDF, PPTX/PPT, DOCX, MD and TXT to Markdown on the computer with Apache PDFBox and
  POI: no API calls and no tokens. Slides become `## Slide N` sections and tables stay tables. Each sample file converted
  in under 250 ms.
- `ai/OfflineQuiz.kt` builds a **Quick quiz** with no AI, from definitions, headings and key terms. **Smart quiz** still
  uses Gemini, but sends the compact Markdown instead of raw text.
- Each action became a background **job** with its own key. Different jobs run side by side, the same job never runs
  twice, and pills at the top of the window show what's running. A shared semaphore caps the whole app at **3 Composio
  requests at a time**.
- Deadline reminders (24 h and 1 h before), class reminders (10 min before) and job-finished notifications. They're
  checked once a minute against local data only.

**Going public.** Before the repo was made public, the code and the **full git history** were scanned for Gemini keys,
Composio keys and account IDs, and none were found (they live in the user's SQLite file, outside the repo). The push
(`f4a362a`) published **v1.0.2**.

**After the push:**

- An **Alerts** tab (`InboxScreen`): a history of reminders, finished jobs and problems, with filters, unread counts and
  a "Coming up" panel.
- **Add from file** on each note runs a file → Markdown → **structured note** chain (`data/StudyNotes.kt`): Overview,
  Key terms and one section per heading or slide. That's the shape the Quick quiz reads best.
- **"Test notifications does nothing."** The cause: the app only knew `notify-send`, which wasn't installed, and the
  failure was silent. `Notifier.kt` now talks to the desktop's notification service directly over D-Bus with `gdbus`
  and reports what happened. It also got **sounds**: each type plays its own desktop theme sound through `pw-play` or
  `paplay`, and a synthesized chime is the fallback on Windows.
- The Ask tab became a **floating bubble** that opens a mini chat over any screen. Doing this exposed a bug: the floating
  chat and a task's chat shared one message list. Each chat now has its own list, and both can wait on Gemini at once.

These went out as `154b3b0`, which published **v1.0.3**.

## Day 4, session 3: the golden-hour redesign (29 Nov, 21:08 – 22:13)

**The brief.** Make Tadone more modern and appealing, in its UI and its features, and "make this color scheme work to
the fullest potential". The work happened on a branch, `redesign/golden-hour`.

**The palette got jobs.** Instead of four decorative colours, each one has a meaning, through a semantic `Tone` object in
`ui/Theme.kt`: **amber = now**, **olive = done**, **bark = structure**, **cream = paper**. The same roles drive a warm
**Night** theme and an **Auto** theme that switches at 6 PM and 6 AM. The type became Bricolage Grotesque, which is
bundled under the SIL OFL. Details are in [design.md](design.md).

**New and reworked features:**

- A Today hero card: progress ring, next class, next deadline, the week's completions, a streak and focus minutes.
- Tasks grouped into Overdue, Today, Tomorrow, This week and Later. Tasks done today stay visible so they can be undone.
- **Offline quick add** (`data/QuickParse.kt`): `lab report fri 5pm #Physics !` sets the date, subject and priority as
  you type. Gemini is used only for sentences the parser can't read.
- Steps (checklists) per task with Gemini "Suggest", due-date quick picks, and autosaving edits.
- A focus timer (Pomodoro) with a floating dock; its minutes count toward the streak.
- A Ctrl+K command palette and keyboard shortcuts, confetti on completion, a 3D check sphere, click-an-empty-hour to add
  a class, and an Edit/Read toggle for notes.

**Problems solved on the way:**

- `AppState.kt` had grown to 524 lines, so it was split to stay under the 400-line rule.
- Two new task columns (`steps`, `done_at`) are added to existing databases at launch, with no data loss.
- Compose's `Modifier.shadow` drew a stray light rectangle beside large cards (a Skia spot-shadow cut-out). It was
  replaced with a hand-drawn `softShadow` in `ui/Fx.kt`.
- **The screenshot tool froze forever.** Anything that called `delay()` or resumed from another thread deadlocked the
  headless `ImageComposeScene`. Timers and network calls are now guarded by `Env.preview`, and animations use
  animation-spec delays instead. The preview also gained `-Pshots=` to render only some screens, and `parseCheck` was
  added to test quick add on ten sample sentences (all pass).

**A new logo and splash.** The old glossy check-in-a-tile was replaced with a lowercase **t** whose stem sweeps up into a
**check**: "t" for Tadone, ✓ for done. It took two corrections at small sizes. First the bottom was a sharp V, so it
read as "tv". Then the top of the t was too short, so it looked like a plus sign. Its geometry lives in one place
(`ui/Logo.kt`, `LogoGeometry`), and `./gradlew icons` renders every image file from it. That includes a nine-size
Windows `.ico` (16–256 px), so the app, installer and README can't drift apart. The splash became a landscape 520×360
bark card in which the mark draws itself (stem, check, crossbar) above a thin amber loading line.

**Shipping it.** The branch was pushed first, which published pre-release **v1.0.4**. Then, as asked, it was
fast-forwarded into `main` (`530ce74`, no merge commit). That build passed and published **v1.0.5** as the latest
release, with both installers.

## Releases

| Release | Built from | Notes |
|---|---|---|
| v1.0.1 | `2c0fb99` on `main` | First version (Claude as the AI; the repo was still private) |
| v1.0.2 | `f4a362a` on `main` | Gemini, sign-in, Apps, Classes, Schedule, Notes, file import, reminders |
| v1.0.3 | `154b3b0` on `main` | Alerts tab, structured notes, sounds, floating assistant |
| v1.0.4 | `530ce74` on `redesign/golden-hour` | Pre-release of the redesign |
| v1.0.5 | `530ce74` on `main` | Golden-hour redesign, new logo and splash (latest) |

## What is still unproven

These were called out when they were built and remain true:

- **Uploading a file to a Classroom submission** was written against Composio's API but hasn't been run against a live
  account.
- **Composio sign-in** follows the CLI's undocumented flow, so a Composio change could break it. Pasting a key under
  Settings → Advanced still works as a fallback.
- **Editing coursework** (title and notes pushed back to Classroom) only works for teacher accounts. Students can't edit
  assignments.
- **Scanned PDFs** contain only images and need OCR, which Tadone doesn't do. They show up under Alerts as a problem.
- **Restructure** and **Structure with Gemini** replace a note's text, including edits made to the structured note.
- Most UI checks were headless screenshots. Hover, keyboard shortcuts and the installed Windows build need hands-on
  testing.
