# Item 97 Listening flow QA

- Worktree: `/home/son/orca/workspaces/Final_Project_TOEIC_app/item97`
- Branch: `codex/item97-listening-part-intro-20261228`
- Verified base: `d8a981c439e86aab7cbefb35baf2b56c69b6ebd0`
- Device: Pixel_6a_2, serial `emulator-5556`; emulator-5554 was not targeted.
- Data: synthetic Firestore fixture served by local Firebase emulators on ports 18881/18882. Audio URLs use loopback port 1, so this offline UI run verifies selection and flow, not successful audio playback.

## Changes

Listening Home now opens Part selection directly. The Part picker Back route returns to Home. The Part intro is built from the existing Reading Part 5 intro layout and has a `Cho phép nghe lại` switch enabled on each new attempt. The former Listening Practice Modes, By Test/Random, Test 01–10 and adjustable question-count route is removed from this entry path. Each attempt samples across the selected Part: Part 1/2 requests 6/25 individual questions; Part 3/4 requests 13/10 passage groups (39/30 questions), keeping groups intact and avoiding duplicate units. If the available pool is smaller than the target, the current random loader returns the available distinct entries instead of failing.

The end-to-end test drove Home → Part chooser → Intro → Learn → Result for Parts 1–4. It checked Part 1 Back to picker, Learn Back to Intro, review return to Result and Result Home navigation; validated each attempt’s shape and distinct unit IDs; and checked default replay ON and the OFF playback-control state. A one-entry pool check confirmed the smaller-pool behavior. Part 3/4 groups were advanced as groups in the UI.

## Verification

Build, unit tests and AndroidTest compile passed:

```sh
ANDROID_HOME=/home/son/Android/Sdk ANDROID_SDK_ROOT=/home/son/Android/Sdk bash ./gradlew testDebugUnitTest assembleDebug compileDebugAndroidTestJavaWithJavac
```

The AndroidTest was run against the emulator with the local Firebase fixture:

```sh
adb -s emulator-5556 shell am instrument -w -e localAuth true -e class com.example.finalproject.listening.ListeningYbmAvdTest#wholePartEntryUsesReadingIntroAndCompletesAllFourParts com.example.finalproject.test/androidx.test.runner.AndroidJUnitRunner
```

Result: `OK (1 test)`; `run finished: 1 tests, 0 failed, 0 ignored`.

## Screenshots

All screenshots are 1080×2400 PNGs captured by the AndroidTest from the running app. The Reading Part 5 intro is included as a visual reference. Listening uses the Reading toolbar, light-blue page, rounded white cards, typography, spacing, replay row and sticky action pattern; content is Part-specific. The Result images are from completed synthetic attempts.

- `item97-reading-part5-intro.png`
- `item97-listening-part1-intro.png`, `item97-listening-part1-result.png`
- `item97-listening-part2-intro.png`, `item97-listening-part2-replay-off.png`, `item97-listening-part2-result.png`
- `item97-listening-part3-intro.png`, `item97-listening-part3-result.png`
- `item97-listening-part4-intro.png`, `item97-listening-part4-replay-off.png`, `item97-listening-part4-result.png`

No production service/data or primary checkout was changed, and nothing was pushed.
