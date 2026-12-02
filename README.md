<img src="packaging/tadone-512.png" width="96" alt="Tadone logo">

# Tadone

Your magic task helper — a Kotlin Compose desktop app for students. Warm "golden hour" UI built from one four-colour palette,
SQLite storage, Google Classroom via [Composio](https://composio.dev), and Gemini as an inline study helper.

Palette: `#CE7F20` `#EEDFC7` `#607938` `#533416`. Every colour in the app is mixed from these four, and each has a job:
amber is *now* (actions, due soon, the current time), olive is *done* (progress, completion), bark is *structure*
(the navigation rail, ink) and cream is *paper*. Day and Night themes use the same roles; Auto switches at 6 PM / 6 AM.
Type is Bricolage Grotesque (SIL OFL, bundled in `src/main/resources/fonts`).

The logo is a lowercase **t** whose stem sweeps up into a check. Its geometry lives in `ui/Logo.kt`
(`LogoGeometry`); `./gradlew icons` regenerates `tadone.png`, `packaging/tadone.ico`, `packaging/tadone-512.png`
and `packaging/tadone-logo.svg` from it, so the app, installer and README never drift apart.

## Features
- **Today panel**: progress ring for today, next class, next deadline, this week's completions, streak and focus time
- Tasks grouped by Overdue / Today / Tomorrow / This week / Later, with "Done today" kept for a quick undo
- **Quick add that reads dates offline**: "lab report fri 5pm #Physics !" sets the due date, subject and priority as you type
- **Steps** (checklists) per task, with optional "Suggest" from Gemini
- Due-date quick picks (Today 5 PM, Tonight, Tomorrow, Friday, Next week); edits save automatically
- **Focus timer** (Pomodoro): start from any task; a floating dock shows the ring, pause and stop; minutes count toward the streak
- **Command palette** (Ctrl+K): jump to any task, note, class or screen, or run an action
- Confetti when you finish a task, a 3D check sphere, tilting hero card
- Schedule week view: click an empty hour to add a class there; event colours come from the palette
- Notes with Edit / Read (rendered Markdown), word count, file import, local or Gemini structuring, practice quizzes
- Local tasks in SQLite (`%APPDATA%\Tadone\tadone.db`, `~/.local/share/Tadone` on Linux)
- Google Classroom sync: courses, coursework, your submission state; upload a file or attach a link, turn in / unsubmit
- "Ask Tadone": per-task and global AI chat that knows your task list (Markdown replies)

### Keyboard
| Keys | Does |
|---|---|
| Ctrl K | Search or run a command |
| Ctrl N | New task |
| Ctrl J | Ask Tadone |
| Ctrl 1 to 7 | Jump to a screen |
| Ctrl Shift L | Switch Day / Night |
| Esc | Close the panel on top |

## Setup
1. On first launch, **Sign in** (Google, GitHub or email via Composio) — or reuse an existing
   `composio login` on this machine, or continue offline. The account keys are stored automatically.
2. Open **Apps** and click **Connect** on Google Classroom (plus Drive, Docs, Sheets, … as needed).
   Tadone creates the Composio auth config for you; you only approve access in the browser.
3. Add a **Gemini API key** in Settings ([AI Studio](https://aistudio.google.com/apikey), or `GEMINI_API_KEY`).

A project API key can still be pasted under Settings → Advanced.

## Docs
The [docs folder](docs/README.md) explains [how Tadone was built](docs/development-history.md), session by session,
along with its [architecture](docs/architecture.md), [design](docs/design.md) and [workflow](docs/workflow.md).

## Build
```bash
./gradlew run                 # run locally (JDK 17)
./gradlew packageMsi          # Windows installer (on Windows)
./gradlew preview             # headless screenshots (Day + Night) → /tmp/tadone-shots; -Pshots=tasks,night-tasks for a few
./gradlew parseCheck          # how quick add reads sample sentences
./gradlew icons               # regenerate the PNG / ICO / SVG logo files
```
Every push triggers `.github/workflows/release.yml`, which builds MSI + EXE on Windows
and publishes a GitHub release `v1.0.<run>` (pre-release for non-main branches).
