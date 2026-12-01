# Très Futé — Paper Companion (KMP)

A Kotlin Multiplatform and Compose Multiplatform companion app for three-player, five-round paper games of **Très Futé** (*Ganz schön clever*), featuring an **on-device neural policy & Monte Carlo lookahead advisor** running completely offline on Android, iOS, and Desktop.

## Highlights

- **3-Player Paper Companion**: Record real physical dice rolls (never simulated for your table), track all three player sheets, inspect any sheet at any time, undo moves across app restarts, and import/export JSON backups compatible with the `tres-fute-paper` format.
- **100% On-Device AI Advisor**: Pure-Kotlin inference over the trained 638-input neural policy (LayerNorm + SiLU MLP) paired with cancellable Monte Carlo complete-match lookahead (**Quick**, **Compare moves**, and **Deep search**) and 10th–90th percentile final score & win-probability forecasts.
- **Bloc-Style MVI Architecture**: Built on `androidx.lifecycle.ViewModel` (`BlocViewModel<UiState, UiEvent, UiEffect>`) with strict unidirectional state flow, one-shot effects, and `BlocObserver` hooks.
- **Modern KMP + AGP 9 Multi-Module Layout**: Shared Compose Multiplatform UI across Android, iOS, and Desktop JVM.

## Modules

| Module | Responsibility |
| --- | --- |
| `:core:mvi` | `BlocViewModel`, `UiState`, `UiEvent`, `UiEffect`, `BlocObserver` |
| `:core:engine` | Deterministic rules engine, 3-player match controller, 209/638 observations, paper session & backup codec |
| `:core:storage` | Multiplatform local persistence & asset loading (`expect`/`actual`) |
| `:core:solver` | Pure-Kotlin neural policy network & Monte Carlo lookahead planner |
| `:feature:companion` | `PaperCompanionViewModel`, `AdvisorViewModel`, and Compose Multiplatform UI |
| `:composeApp` | Shared Compose app root, resources, Desktop & iOS entrypoints |
| `:androidApp` | Android application entrypoint |

## Building & Testing

Requires JDK 21+ (and Xcode on macOS for iOS builds, Android SDK 36 for Android builds).

```bash
# Run all unit tests on JVM
./gradlew jvmTest

# Run Desktop app
./gradlew :composeApp:run

# Build Android debug APK
./gradlew :androidApp:assembleDebug

# Link iOS simulator framework (macOS)
./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64
```

This is an unofficial personal project. Original board game: Wolfgang Warsch / Schmidt Spiele.
