# Agent Guidelines (Très Futé Paper Companion — KMP)

This file defines architecture boundaries, coding conventions, and verification steps for contributors and coding agents working in this Kotlin Multiplatform repository.

## Project Overview

A Kotlin Multiplatform + Compose Multiplatform implementation of the **Très Futé 3-Player Paper Companion** with an **on-device neural solver** (pure-Kotlin inference + Monte Carlo rollout lookahead) targeting:

- **Android** (`androidApp` + `com.android.kotlin.multiplatform.library` shared modules)
- **iOS** (`iosArm64`, `iosSimulatorArm64` + `iosApp` Xcode project)
- **Desktop JVM** (`jvm("desktop")`)

## Module Map & Dependency Rules

Respect strict acyclic layering. Never leak platform APIs into `commonMain`.

- `:core:mvi` — Unidirectional Flutter-Bloc-inspired MVI primitives on top of `androidx.lifecycle.ViewModel`. Zero domain or UI dependencies.
- `:core:engine` — Pure deterministic Très Futé rules engine, 3-player match controller, 209/638-feature observation encoders, and paper-session replay/JSON backup format. Zero platform or UI dependencies.
- `:core:storage` — Local persistence repository and model-weight loading via `expect`/`actual` across Android, iOS, and Desktop.
- `:core:solver` — Pure-Kotlin dense neural policy inference (`DensePolicyNetwork`) and Monte Carlo rollout lookahead (`MatchLookaheadPlanner`). Depends only on `:core:engine` and `kotlinx.coroutines`.
- `:feature:companion` — Bloc-style `ViewModel`s (`PaperCompanionViewModel`, `AdvisorViewModel`) and Compose Multiplatform UI components.
- `:composeApp` — Shared application root (`App()`), Compose resources (including bundled neural weights), Desktop `main()`, and iOS `MainViewController()`.
- `:androidApp` — Thin AGP 9 Android `com.android.application` shell hosting `MainActivity`.

## State Management Conventions (Bloc-Style ViewModel)

Every feature screen/subsystem follows unidirectional data flow mirroring Flutter Bloc:

1. **Immutable `UiState`**: All UI state lives in a single immutable `data class` implementing `UiState`, exposed via `StateFlow<S>`. Never expose `MutableStateFlow` publicly.
2. **Explicit `UiEvent`**: All user and lifecycle actions are modeled as a `sealed interface` implementing `UiEvent` and submitted via `viewModel.dispatch(event)`.
3. **One-shot `UiEffect`**: Transient events (notices, clipboard/file exports) are emitted via `emitEffect(...)` and collected from `effects: Flow<F>`.
4. **Pure transitions**: Derive state updates with `emit { copy(...) }`. Side effects (persistence, cancellable solver search) run inside `viewModelScope` with structured concurrency.
5. **Observability**: Support `BlocObserver` hooks (`onEvent`, `onTransition`, `onError`) for deterministic debugging and testing.

## Coding Guidelines

- Follow `kotlin.code.style=official` and `.editorconfig` (4 spaces, max line length 120, LF).
- Prefer `internal` visibility by default; keep public module APIs minimal and documented with KDoc.
- Keep `commonMain` 100% platform-agnostic (no `java.io`, `java.nio`, `android.*`, or `platform.*` imports in `commonMain`).
- Use `require(...)` for argument validation, `check(...)` for state invariants, and `error(...)` for unreachable branches.
- Always rethrow `CancellationException` when catching exceptions inside coroutines.
- Keep functions small and single-purpose; avoid deeply nested scope functions.
- Never use global randomness in `:core:engine` or `:core:solver`; all chance must flow from explicit state-owned or planner-owned seeds.

## Verification Checklist

Prefer module-scoped Gradle tasks before running full builds. Never consider a change complete until the relevant checks pass:

```bash
# Run unit tests for a specific module (fast feedback)
./gradlew :core:mvi:jvmTest
./gradlew :core:engine:jvmTest
./gradlew :core:storage:jvmTest
./gradlew :core:solver:jvmTest
./gradlew :feature:companion:jvmTest

# Run all JVM tests across the repository
./gradlew jvmTest

# Verify Android APK build
./gradlew :androidApp:assembleDebug

# Verify iOS simulator framework compilation (macOS with Xcode)
./gradlew :composeApp:linkDebugFrameworkIosSimulatorArm64

# Verify Desktop JVM packaging/compilation
./gradlew :composeApp:desktopJar
```

- Always run tests for every module touched by a change.
- Verify all configured targets (`desktop`, `android`, `iosSimulatorArm64`) compile after build/dependency or `expect`/`actual` changes.
- Keep local developer overrides (such as `local.properties`) out of git commits.
