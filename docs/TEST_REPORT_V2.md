# MOTO ODO 2.0 Test Report

Date: 2026-11-26  
Host: Debian ARM64, JDK 21, Android SDK 36.1, Gradle 9.3.1

## Completed

- `compileDebugKotlin`: **PASS** after the full v2 implementation.
- Room KSP schema generation: **PASS**; schema saved at `app/schemas/com.example.data.MotoOdoDatabase/2.json`.
- Git whitespace validation (`git diff --check`): **PASS**.
- Source test coverage added for:
  - preservation of 100,000 route points by the v2 codec;
  - milestone crossing/interpolation;
  - four maintenance threshold states;
  - maintenance baseline math without permanent odometer reset.
- CI workflow now runs `testDebugUnitTest assembleDebug assembleRelease` for `redesign-v2`, pull requests, and main branches.

## Environment blocker

`testDebugUnitTest` and APK packaging reach Android resource processing but cannot finish on this host because the Android Gradle Plugin downloads an x86_64 AAPT2 binary. On ARM64 it fails to execute with `Exec failed, error: 2`. This is an environment/tool binary limitation; Kotlin/KSP compilation succeeds. GitHub Actions uses x86_64 Ubuntu and is the configured full build path.

## Not claimed

- No physical-device test was performed.
- No Xiaomi/MIUI/HyperOS screen-off endurance run was performed.
- No measured FPS/frame-time, battery, RAM, leak, or ANR profile was produced.
- Offline tile behavior and 20k/50k/100k interactive gesture performance still require emulator/device profiling.
- Database upgrade and old-backup restore have implementation coverage but still require instrumentation execution on x86_64 CI/device.
