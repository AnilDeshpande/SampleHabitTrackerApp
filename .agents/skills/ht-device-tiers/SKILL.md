---
name: ht-device-tiers
description: "Set up and run the instrumented device tiers of an Android project: find an arm64-compatible system image for the mandatory minimum API, create and boot an AVD without avdmanager, install with timeout and retry, run suites pinned to a serial, and capture platform SQLite evidence. Use when a document requires minimum-API device evidence."
---

# Device Tiers

Provide the real-device evidence that approved documents require, such as "SQL guards and migrations
count only after they pass on the minimum API". The method turns "we need an API 24 device" into a
repeatable procedure on this machine, including Apple-silicon hosts where x86 images do not run.

Use it from [the foundation method](../ht-android-foundation/SKILL.md), from
[verification](../ht-foundation-verification/SKILL.md), from
[increment implementation](../ht-increment-implementation/SKILL.md), or whenever an instrumented tier must run. To run the app
and look at it, use [emulator validation](../ht-emulator-validation/SKILL.md).
This is a repository-local skill. Native sub-agents are used only when the creator asks.

## Tier model

| Tier | Device | How it runs |
| --- | --- | --- |
| Newest API | A Gradle Managed Device declared in the module (managed devices start at API 27) | `./gradlew :app:<device>DebugAndroidTest` |
| Mandatory minimum API | A regular AVD, because the minimum API is below managed-device support | Boot it, then `ANDROID_SERIAL=<serial> ./gradlew :app:connectedDebugAndroidTest` |

Select the minimum-API device explicitly by serial so a connected higher-API device can never satisfy
the minimum-API job. In CI, in foundation work and at an increment's close-out, the same instrumented suites run on both
tiers; during an increment, local runs follow the [device budget](#device-budget-in-increment-work).
Run focused SQL, contention and migration checks on the minimum-API device as soon as the scenario is runnable. The
[Room test guidance](../ht-increment-implementation/SKILL.md#time-and-room-tests) covers shared fixtures and trace selection.

The tiers also differ in **screen size**. UI tests that pass on a tall device can fail on a shorter one that scrolls, so
name the smallest-screen tier in the plan and run Compose tests there. A creator's own emulator (often a large Pixel)
is a valid extra tier but never replaces either of these.

## Device budget in increment work

CI runs the full instrumented suite on both tiers on every push, so local device runs during an increment are for
evidence CI cannot give and for fast feedback on what changed. Device time, not test time, is the cost: a cold boot of
the minimum-API image, its first-install hang and repeated full runs take far longer than the tests themselves.

1. **The minimum-API device runs SQL-facing tests only:** guards, migrations, contention and the other database
   scenarios the documents require on that API. ViewModel and Compose tests run locally on the smallest-screen managed
   tier only.
2. **Boot it once,** when the first SQL-facing scenario is runnable, and keep it running until close-out. Do not stop it
   to run the managed tier. Serialize only first boots and first installs.
3. **While building, run only the classes being changed:**
   `-Pandroid.testInstrumentationRunnerArguments.class=<fully qualified class>[,<class>]`. Run each tier's full suite
   once, from the final state, at close-out.
4. **Keep to the budget the plan or the queue item sets.** By default that is at most three local runs on the
   minimum-API device, the close-out run included. Report any run beyond it with the reason.

Foundation work and [foundation verification](../ht-foundation-verification/SKILL.md) keep the full suites on both tiers.

## Procedure

1. **Find an image that matches the host.** List with `android sdk list --all 'system-images*'` and pick
   `arm64-v8a` on Apple silicon (x86 images need an x86 host). Prefer the AOSP `default` tag for platform
   SQLite evidence: it carries the platform's own SQLite and no Google services. Use `google_apis` only if the
   tests need it. Install: `android sdk install "system-images;android-<api>;default;arm64-v8a"`. Ask the creator
   before a large download if they have not approved one.
2. **Create the AVD** with [the AVD script](scripts/create-avd.sh). It writes the two definition files directly
   because the SDK's legacy `avdmanager` cannot run on JDK 11+. It refuses to overwrite an existing AVD. The
   definition lives under `~/.android/avd` (outside the repository), which the creator has accepted.
3. **Boot it** with [the boot script](scripts/boot-avd.sh). It starts the emulator headless, waits for boot, and
   reports the serial it started. Boot one emulator at a time, and do not run a Gradle build during the first install.
4. **Install** with [the retrying installer](scripts/install-with-retry.sh). A first install after a fresh boot can
   hang in `dex2oat`; the script times out and retries.
5. **Run the suite pinned to the serial**: `ANDROID_SERIAL=<serial> ./gradlew :app:connectedDebugAndroidTest`. The run
   installs and then uninstalls the app, so run it last on that device.
6. **Capture evidence** with [the evidence script](scripts/sql-evidence.sh), pointed at the Gradle results directory.
   Record API level, platform SQLite version and journal mode. Evidence for the minimum API counts only from that API.
7. **Clean up.** Stop only the emulators you started (`adb -s <serial> emu kill`) and confirm `adb devices` shows only
   devices you did not start.

## Rules

- Declare device ownership before the first command: `adb devices` plus the creator's word on which device is theirs. Never touch,
  reconfigure, clear data on or stop a device the creator started. Drive devices only with `adb -s <serial>`.
- The boot script is safe beside a creator's running emulator: it reports only the serial it started. A connected-test run installs and
  then uninstalls the app, so do not run a suite on a device the creator is looking at.
- Restore every device setting you change (for example auto-rotate).
- Serialize emulator boots; running several emulators plus Gradle at once starves the host and has coincided with
  install hangs. Parallelism is for file-only work, or for per-device checks when the creator asks for sub-agents.
- Do not report a device tier as passed from a run on a different API level. CI runs the same instrumented suite on API 24 and API 34
  with x86_64 images ([the workflow](../../../.github/workflows/android-tests.yml)); a local arm64 run and a CI run are separate evidence.

## Build and result evidence

Run Gradle from the repository root. Capture the command's exit status and fresh result files for its task and device. For a
long run, monitor the build process or session itself. A launch acknowledgement or an empty keyword filter cannot establish
completion. Use test result XML timestamps, counts and failing assertions for test evidence. Preserve the underlying log when
filtering output so an invocation or setup failure stays visible.

## Stopping boundary

Stop when each required tier has passed on its own device with recorded platform evidence, or when a concrete blocker
(no image, boot failure) is reported with the log path.
