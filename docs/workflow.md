# Workflow: run, check, release

## Requirements

- **JDK 17.** The Gradle toolchain is pinned to 17. If your default Java is different, set `JAVA_HOME`, for example
  `JAVA_HOME=~/.local/opt/jdk-17 ./gradlew run`.
- A graphical session (X11, or Wayland with XWayland) to open the window. Everything else below works without one.

## Run it

```bash
./gradlew run                      # opens the splash, then the app
GEMINI_API_KEY=... ./gradlew run   # optional: supply the Gemini key from the environment
```

The first run downloads dependencies and takes a few minutes. Data goes to `~/.local/share/Tadone/tadone.db` on Linux
and `%APPDATA%\Tadone\tadone.db` on Windows. You can inspect it with any SQLite tool:

```bash
sqlite3 ~/.local/share/Tadone/tadone.db ".tables"
```

To get a standalone copy that starts without Gradle:

```bash
./gradlew createDistributable
./build/compose/binaries/main/app/Tadone/bin/Tadone
```

## Checking changes without a screen

Most of Tadone was developed on a machine with no display attached, so the project has its own headless checks. They
all live in the `preview` source set (`src/preview/kotlin`), which is never shipped.

| Command | What it does |
|---|---|
| `./gradlew preview` | Seeds sample tasks, classes, notes, alerts and chat into a throwaway database (`APPDATA=/tmp/tadone-preview`), then renders each screen to `/tmp/tadone-shots/*.png` in Day and Night themes |
| `./gradlew preview -Pshots=tasks,night-tasks` | Renders only the named shots, which is much faster than the full set |
| `./gradlew parseCheck` | Prints how quick add reads ten sample sentences against a fixed "now" |
| `./gradlew importCheck -Pdir=<folder>` | Converts every supported file in a folder to Markdown and prints a sample Quick quiz |
| `./gradlew notifyCheck` | Sends one real system notification and plays each notification sound |
| `./gradlew icons` | Regenerates the PNG, ICO and SVG logo files from `LogoGeometry` |

Shot names include `splash`, `signin`, `tasks`, `detail`, `detail-classroom`, `palette`, `focus`, `schedule`, `notes`,
`quiz`, `classes`, `apps`, `inbox`, `settings`, `assistant`, `confetti`, and `night-*` versions of the main screens.
See `Preview.kt` for the full list.

**Keep the preview from hanging.** `ImageComposeScene` renders on a virtual clock. Anything in the scene that calls
`delay()` or resumes from another thread will deadlock it. Timers, network calls and the reminder loop are guarded with
`if (Env.preview) return`. In UI code, use animation-spec delays (`tween(…, delayMillis = …)`) instead of `delay()`.

## Code conventions

- Keep each source file at or under **400 lines**. Split by responsibility, as `AppState` is split into
  `AppStateAccount.kt` and `AppStateNotes.kt`.
- Use `Tone` roles for colour, never raw hex values (see [design.md](design.md)).
- Use `softShadow`, not `Modifier.shadow`, on large surfaces.
- No emojis in the UI or in AI output (the Gemini prompts say so).
- Remote work goes through `AppState.job(…)` so it runs in parallel, shows a pill and reports errors. Composio calls are
  capped at three at a time by the client itself.
- Add a new database column with an `addColumn(…)` line in `Db.init()`, so existing databases upgrade in place.

## Releases

`.github/workflows/release.yml` runs on **every push to any branch** (and can be started by hand from the Actions tab):

1. Check out the code on `windows-latest`, then set up Temurin JDK 17 and Gradle.
2. `./gradlew packageMsi packageExe -PappVersion=1.0.<run_number>`.
3. Upload the MSI and EXE as a workflow artifact.
4. Publish a GitHub release tagged `v1.0.<run_number>`. Pushes to `main` become full releases; any other branch
   becomes a **pre-release**.

The installer is per-user, adds Start menu and desktop shortcuts, lets the user pick the install folder, and keeps a
fixed `upgradeUuid`, so a newer MSI upgrades an older install in place.

Because every push publishes an installer, push deliberately. Work on a branch to get a pre-release for testing, then
bring it into `main` when it's ready. For a change that doesn't touch the app, such as documentation, put `[skip ci]` in
the commit message to skip the build.
