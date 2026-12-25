# Contributing to FrameX

FrameX is licensed under **GPL-3.0 or later**. By submitting a pull request, you agree that your contribution is licensed under the same terms.

## Toolchain

- JDK 17, Android SDK 34 (`minSdk 26`, `targetSdk 34`)
- Kotlin `1.9.22`, AGP `8.2.2`, Compose `1.6.1`, Material 3 `1.2.0`, Hilt `2.50`, Coroutines `1.7.3`, Shizuku `13.1.5`, `kapt`
- Do not introduce APIs incompatible with this toolchain (no Compose 1.7+, Kotlin 2.0, or `ksp`).

## Local Checks

Run the same checks enforced by CI (`.github/workflows/ci.yml`) before opening a PR:

```sh
sh config/check_privilege_boundary.sh
python3 config/check_size_limits.py
./gradlew lint compileDebugKotlin compileDebugUnitTestKotlin
./gradlew testDebugUnitTest -PtestKind=unit
./gradlew testDebugUnitTest -PtestKind=integration
```

For changes touching UI flows or privileged commands, also verify on a real device or emulator (`./gradlew connectedDebugAndroidTest`).

## Code Rules

See `AGENTS.md` and `.github/pull_request_template.md` for full standards. Key rules:

- Kotlin only; avoid `!!`, `GlobalScope`, `runBlocking`, empty `catch` blocks, and dead code.
- Keep files under **500 lines** and non-Composable functions under **60 lines**.
- Route all privileged Shizuku/root calls through the `privilege` layer with strict input sanitization and bounded timeouts.
- Every system-setting mutation must snapshot its baseline and provide an idempotent restore path.
- Keep UI strings in `app/src/main/res/values/strings.xml` and use `collectAsStateWithLifecycle()`.
- Use `FrameXLog` for logging — never `printStackTrace()`.

## Pull Requests

1. Open a focused branch from `main` (one fix or feature per PR).
2. Fill out `.github/pull_request_template.md` and link related issues (`Closes #...`).
3. Do not modify `AndroidManifest.xml`, ProGuard/R8 rules, or AIDL contracts unless the change requires it.
4. Never commit keystores, credentials, or personal device identifiers.
