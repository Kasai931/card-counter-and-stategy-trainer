# Contributing

Thanks for your interest in Counting Edge: Card Counter. Contributions of all sizes are welcome — bug reports, feature ideas, documentation fixes, and code.

## Reporting issues

Open a GitHub issue with:
- What you expected to happen
- What actually happened
- Steps to reproduce (device model, Android version, counting system in use)

## Development setup

Requirements:
- Android Studio (latest stable), or JDK 21 and the Android SDK on the command line
- Android SDK platform 36 (compile), minimum 24

```bash
git clone https://github.com/vectorlogic-dev/card-counter.git
cd card-counter
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

The debug APK lands at `app/build/outputs/apk/debug/app-debug.apk`.

UI smoke tests live in `app/src/androidTest` and need a running emulator or device:

```bash
./gradlew connectedDebugAndroidTest
```

CI runs them on an API 34 emulator for every pull request and every push to `main`.

### Project layout

- `shared/`: Kotlin Multiplatform module with the domain logic, view models, Compose UI and strings (`src/commonMain/composeResources/values/strings.xml`). Unit tests are in `src/commonTest` and run on Android and the desktop JVM.
- `app/`: the Android app (MainActivity, SharedPreferences storage).
- `desktop/`: the Windows and macOS app.

### Desktop app

The desktop module is opt-in, so Android-only builds (including F-Droid's) never download Compose Desktop. Enable it once in `~/.gradle/gradle.properties`:

```properties
countingEdge.desktop=true
```

or pass `-PcountingEdge.desktop=true` to each command:

```bash
./gradlew -PcountingEdge.desktop=true :desktop:run
./gradlew -PcountingEdge.desktop=true :shared:desktopTest :desktop:test
./gradlew -PcountingEdge.desktop=true :desktop:packageDmg   # macOS; packageMsi on Windows
```

Packaging needs a full JDK 21 with `jpackage`, such as Temurin 21. Android Studio's bundled JDK runs the app and tests but cannot package it. Installers land in `desktop/build/compose/binaries/main/`. To regenerate the installer icons from the store icon, run `scripts/make-desktop-icons.sh` on macOS.

## Submitting changes

1. Fork and create a feature branch off `main`.
2. Keep commits focused — one logical change per commit is easier to review.
3. Run `./gradlew testDebugUnitTest lintDebug :shared:testAndroidHostTest` before pushing, plus `-PcountingEdge.desktop=true :shared:desktopTest :desktop:test` if you changed shared or desktop code.
4. Open a pull request describing what changed and why.

CI ([`.github/workflows/ci.yml`](.github/workflows/ci.yml)) runs `testDebugUnitTest lintDebug assembleDebug :shared:testAndroidHostTest` and the instrumented smoke test on every pull request and push to `main`. [`.github/workflows/desktop.yml`](.github/workflows/desktop.yml) runs the desktop tests and builds the .msi and .dmg on Windows and macOS. Please check that both pass.

## Style

- Kotlin + Jetpack Compose, MVVM
- Match existing patterns in the module you're editing
- Prefer small, pure functions in `domain/` and keep Compose code declarative

## Commit messages

- Focus on the change itself (what and why), not the tool or session that produced it.
- Do not include `Co-Authored-By:` lines naming AI tools, "Generated with" footers, or robot emoji. The git author/committer is the human who ran the command.

## License

By contributing, you agree that your contributions will be licensed under the Apache License 2.0 (see [LICENSE](LICENSE)).
