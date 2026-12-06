# Floating dictation bubble implementation plan

> For agentic workers, use Superpowers subagent-driven development. Check off each task after its review.

**Goal** — Dictate from a floating microphone while keeping the current keyboard selected.

**Architecture** — An API 33+ accessibility service owns a touchable, non-focusable overlay and observes Android's input-method lifecycle. Each recording has its own recognizer and target identity. The existing settings activity handles setup.

**Stack** — Kotlin, Android accessibility input method, WindowManager, FUTO AudioRecognizer, Compose settings, Gradle and JUnit.

**Design** — [Reviewed design](../specs/2026-12-06-floating-dictation-bubble-design.md)

## Global constraints

Keep the app minimum at API 24. Enable the service component only on API 33+. Preserve the selected keyboard, on-device recognition and existing entry points. Audio requires an explicit tap. A stale result must never reach a different editor. No transcript logging, partial insertion or automatic clipboard writes.

## Task 1 — Deliver a testable recording bubble

- [x] In the app's new `bubble` package, first write focused JVM tests for session identity, duplicate completion, loss of eligibility, and explicit recovery. Exercise an editor switch away and back. Run the tests before and after the implementation.
- [x] Implement the smallest service and session state needed for those tests. Register the service in the manifest with the binding permission and versioned enabled resource. Declare interactive window retrieval and accessibility input-method support in XML. Track start/restart/finish input, keyboard window bounds and focused editor on the same display. Capture the original session-bound connection, invalidate even on restart, verify active eligibility, and send at most one commitText(text, 1, null). Its void return cannot acknowledge insertion. Limit first-version positioning to a known docked IME on the default display. Handle custom password fields and unknown targets conservatively.
- [x] Add a touchable non-focusable mic above the keyboard, using localized accessible labels. Wire start/finish to the existing model manager, settings and recognizer. Use a fresh recording instance, handle startup failure, model errors, microphone loss, VAD, asynchronous callbacks and shutdown. Honor manual language selection, release model ownership before overlapping with existing entry points, and surface silenced capture or failed reads instead of leaving recording active. Keep a reachable, explicit copy action after a lost target; never start recording automatically on return or expose recovery on protected screens.
- [x] Exercise the first device milestone as soon as the service can run: enable it from system settings, tap while another app owns a native editor, speak a known phrase, and verify insertion in the middle of existing text. Record unavailable hardware as unverified. Run `./gradlew :app:testDevDebugUnitTest :app:assembleDevDebug` and commit the service, resources and tests.

## Task 2 — Expose setup and verify the feature

- [x] Add an Android 13+ floating microphone entry to FUTO settings. Explain the scope of accessibility access and on-device processing before opening system settings. Request microphone permission from the visible activity. Refresh both permission and actual service status when the user returns. Keep setup accessible to people using a keyboard without FUTO integration.
- [x] Update README with activation steps, alternatives for denied permissions, supported Android versions and limitations. Add a short manual test sequence for narrow target cases that local JVM tests cannot prove.
- [x] Verify native and browser editors, selections, same-app field changes, keyboard dismissal, rotation, password fields, disabled access, legacy entry points and operation with two keyboards where hardware permits. Run focused tests and assemble. Review the scoped diff and commit.

## Verification record

- On an Android 13 ARM64 emulator, synthetic speech was inserted at the cursor and replaced selected text in a native editor. A Chromium WebView HTML field received the same sentence. AOSP LatinIME and a second test keyboard remained selected across dictation.
- Switching fields left both fields untouched until explicit copy and paste. The bubble hid in password fields and on screen-off. Rotation and disabling the service released the microphone. The existing speech intent and voice IME both returned the expected phrase, including speech-intent preemption during bubble capture.
- Fresh-install setup exposed Model and Floating microphone with the FUTO IME disabled. Denying and granting microphone access and enabling, disabling and re-enabling the service through Android settings updated the app’s status correctly.
- Physical phone microphones, commercial keyboards, pre-Android 13 runtime and Android 14+ device behavior remain unverified. The universal dev APK built on Apple Silicon using the pinned NDK’s Intel host compiler under Rosetta for the two Intel Android targets. The native Apple Silicon compiler crashed in unchanged upstream transcription code for those targets.
- Final results were 14 passing JVM tests and one focused Android 13 instrumentation regression. Rapid switching between a regular field and a password field retained one bubble only on the regular field. The full instrumentation suite is blocked by the pre-existing FeatureExtractorTestAndroid reference to the removed WhisperModel. A temporary Gradle filter excluded that test for the focused run.
