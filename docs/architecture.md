# Architecture

Tadone is a single-module Kotlin app built on Compose for Desktop. It has no server of its own. Everything is stored in
one SQLite file on the user's computer, and the app talks to only two outside services: **Composio** (for Google
Classroom, Drive and other apps) and **Google Gemini** (for AI). Both are optional, and the app works offline.

```
                ┌───────────── Compose UI (ui/) ─────────────┐
                │ Rail · Today · Classes · Schedule · Notes · │
                │ Apps · Alerts · Settings · overlays         │
                └──────────────────┬──────────────────────────┘
                                   │ reads snapshot state, calls actions
                         ┌─────────▼─────────┐
                         │     AppState      │  jobs · toasts · reminders · focus timer
                         └───┬─────┬─────┬───┘
                 ┌───────────┘     │     └─────────────┐
          ┌──────▼──────┐   ┌──────▼──────┐   ┌────────▼────────┐
          │   data/Db   │   │ data/       │   │ ai/Assistant    │
          │  (SQLite)   │   │ Composio    │   │ (Gemini REST)   │
          └─────────────┘   └─────────────┘   └─────────────────┘
       %APPDATA%\Tadone or      Composio v3         generateContent
       ~/.local/share/Tadone    REST API
```

## Source layout

```
src/main/kotlin/com/tadone/
  Main.kt              Window setup: splash window, then the main window; tray; keyboard shortcuts
  AppState.kt          The app's state and actions: tasks, Classroom sync, chat, jobs, toasts, theme
  AppStateAccount.kt   Sign-in, sign-out, Gemini key helper, connecting and disconnecting apps
  AppStateNotes.kt     Notes, file import, structuring, quizzes
  Focus.kt             Focus timer (Pomodoro) and the streak/progress statistics
  Reminders.kt         The once-a-minute deadline and class reminder loop
  Notifier.kt          System notifications (notify-send, D-Bus via gdbus, or the tray) and sounds
  ai/
    Assistant.kt       Gemini client: chat, quick add, step suggestions, note structuring, quizzes
    GeminiKeys.kt      "Get a key from Gemini": clipboard watch, key check, model choice
    OfflineQuiz.kt     Quick quiz built from a note's text, with no AI
  data/
    Db.kt              SQLite schema, migrations (addColumn) and every query
    Models.kt          Task, Note, ScheduleEvent, Course, InboxItem… plus setting keys
    Composio.kt        Composio REST client, Classroom calls, and the browser sign-in flow
    Apps.kt            The catalogue of connectable apps shown on the Apps screen
    QuickParse.kt      Offline parser for "lab report fri 5pm #Physics !"
    MarkdownImport.kt  PDF / PPTX / PPT / DOCX / MD / TXT → Markdown (PDFBox + POI)
    StudyNotes.kt      Raw Markdown → structured study note (Overview, Key terms, sections)
  ui/
    Theme.kt           Palette, the semantic Tone roles, Day/Night/Auto, typography
    Fx.kt              Clay cards, softShadow, Tilt3D, Backdrop, MagicCheck, hover/press helpers
    Logo.kt            LogoGeometry and the drawing code for the mark and tile
    *Screen.kt         One file per screen
    TodayHero.kt, TaskDetail.kt, Rail.kt, CommandPalette.kt, AssistantBubble.kt, Chat.kt,
    Overlays.kt, Confetti.kt, Quiz.kt, Markdown.kt, EventEditor.kt, Dates.kt, Common.kt, Splash.kt
src/preview/kotlin/com/tadone/   Dev-only tools (see workflow.md): Preview, ParseCheck, ImportCheck,
                                 NotifyCheck, IconGen
```

## Startup

`main()` in `Main.kt` opens a small undecorated, transparent splash window (520×360). It initializes the database on
`Dispatchers.IO` while the splash animates, then swaps in the main window (1280×820, minimum 1000×660). The main window
installs the keyboard shortcut handler and tracks window focus. When Tadone isn't focused, finished background work is
also sent as a system notification. On Windows and macOS a tray icon is created for notifications.

`App()` shows `SignInScreen` until the user signs in or chooses **Continue offline**. After that it shows the
navigation rail and the current screen, plus the floating layers: focus dock, assistant bubble, job pills, toast, command
palette and confetti.

## State

`AppState` is a plain class of Compose snapshot state (`mutableStateOf`, `mutableStateListOf`). Screens read it directly
and call its functions. There's no view-model library and no dependency injection. To keep files small, related actions
live as extension functions in `AppStateAccount.kt` and `AppStateNotes.kt`.

### Background jobs

Long or remote work runs through `AppState.job(key, label, done, target) { … }`:

- each job is a coroutine launched on the app scope
- **different keys run side by side; the same key never runs twice** (pressing Sync twice does nothing extra)
- the `label` appears as a pill at the top of the window (up to 3, then "+N more")
- on completion, `done` is posted to Alerts; if the window isn't focused it also becomes a system notification, and
  `target` says what to open when it's clicked
- errors go to both a toast and Alerts

Toasts are queued, so messages from parallel jobs don't overwrite each other.

## Storage

`data/Db.kt` is a single object over one JDBC connection to `tadone.db`, with hand-written SQL and prepared statements.

| Table | Holds |
|---|---|
| `tasks` | Local and Classroom tasks: due date, priority, course, steps, `done_at`, Classroom ids and submission state |
| `chat` | Chat history, per task or global |
| `settings` | Key/value: API keys, account, theme, notification switches, focus minutes per day |
| `notified` | Which reminders have already fired, so each one fires only once |
| `inbox` | The Alerts history (the latest 300 are kept) |
| `events` | Schedule classes: weekday bitmask or a single date, start and end minutes, colour |
| `courses`, `topics`, `course_items` | Cached Classroom classes, their modules and their items |
| `notes` | Notes, their quiz, the extracted `source` text and `source_files` |

Tables are created with `CREATE TABLE IF NOT EXISTS`. New columns are added at launch by `addColumn()`, which checks
`PRAGMA table_info` before running `ALTER TABLE`. That way existing databases upgrade in place.

## Composio (Classroom and other apps)

`data/Composio.kt` is a thin client over `https://backend.composio.dev/api/v3`. It executes tools by slug, for example
`GOOGLE_CLASSROOM_COURSES_LIST`.

- **Rate safety:** a process-wide `Semaphore(3)` allows at most three Composio requests at once.
- **Sync:** one call for the course list, then two per course (coursework and all of your submissions). Due dates and
  submission state are merged into `tasks`.
- **Classes tab:** a class's topics, coursework and materials are fetched once (3 calls) and cached. They are fetched
  again only when **Refresh** is pressed.
- **Submissions:** turn in, reclaim (unsubmit), attach a link, or upload a file to Drive and attach it.
- **Apps:** `ensureAuthConfig(toolkit)` reuses or creates the auth config, `connectLink` returns the permission URL to
  open in the browser, and the app polls until the connection shows up.
- **Sign-in:** `ComposioLogin` follows the CLI's flow on the v3.1 API (`cli/create-session` → browser →
  `cli/get-session`), or reads an existing CLI login from disk.

## AI (Gemini)

`ai/Assistant.kt` calls `https://generativelanguage.googleapis.com/v1beta/models/<model>:generateContent` with OkHttp.
The key comes from Settings or `GEMINI_API_KEY`. Gemini is only used where it adds something:

| Feature | With Gemini | Without Gemini |
|---|---|---|
| Quick add | Shapes plain sentences into a task | `QuickParse` reads dates, `#subject`, `!priority` (always tried first) |
| Steps | "Suggest" writes a checklist | Add steps by hand |
| Notes | "Structure with Gemini" | `StudyNotes` structures on the computer |
| Quizzes | Smart quiz | Quick quiz (`OfflineQuiz`) |
| Ask Tadone | Chat that knows your task list | Not available |

The system prompt forbids emojis. Replies are rendered as Markdown by `ui/Markdown.kt`.

## Notifications and reminders

`Reminders.kt` runs once a minute, using local data only. It sends deadline reminders at 24 h and at 1 h before a task is
due, and class reminders 10 minutes before a class starts. Each reminder fires once, tracked by a key in `notified`, so
changing a due date creates a new reminder. At most three are shown at a time, and only the first plays a sound.

`Notifier.kt` delivers them as follows. On Linux it uses `notify-send` if installed, otherwise the freedesktop
notification service over D-Bus via `gdbus`. On Windows and macOS it uses the tray icon. Sounds use the desktop sound
theme (`pw-play` / `paplay`) and fall back to a short chime synthesized in Java.

## Dependencies

| Library | Why |
|---|---|
| Compose for Desktop 1.7.3, Material 3, extended icons | UI |
| Kotlin 2.1.0, kotlinx-coroutines 1.9, kotlinx-serialization-json 1.7 | Language, concurrency, JSON |
| `org.xerial:sqlite-jdbc` 3.47 | Storage |
| OkHttp 4.12 | Composio and Gemini HTTP |
| Apache PDFBox 3.0, Apache POI 5.3 | Local file → Markdown |
| slf4j-nop, log4j-to-slf4j | Silence library logging |

The Windows installer bundles a trimmed Java runtime. The JDK modules it needs are listed in `build.gradle.kts`
(`java.sql`, `java.net.http`, `jdk.crypto.ec`, the XML modules for POI, and others).
