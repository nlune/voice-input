# Floating dictation bubble implementation plan

> For agentic workers, use Superpowers subagent-driven development. Check off each task after its review.

**Goal** — Dictate from a floating microphone while keeping the current keyboard selected.

**Architecture** — An API 33+ accessibility service owns a touchable, non-focusable overlay and observes Android's input-method lifecycle. Each recording has its own recognizer and target identity. The existing settings activity handles setup.

**Stack** — Kotlin, Android accessibility input method, WindowManager, FUTO AudioRecognizer, Compose settings, Gradle and JUnit.

**Design** — [Reviewed design](../specs/2026-12-06-floating-dictation-bubble-design.md)

## Global constraints

Keep the app minimum at API 24. Enable the service component only on API 33+. Preserve the selected keyboard, on-device recognition and existing entry points. Audio requires an explicit tap. A stale result must never reach a different editor. No transcript logging, partial insertion or automatic clipboard writes.

## Task 1 — Deliver a testable recording bubble

- [ ] In the app's new `bubble` package, first write focused JVM tests for session identity, duplicate completion, loss of eligibility, and explicit recovery. Exercise an editor switch away and back. Run the tests before and after the implementation.
- [ ] Implement the smallest service and session state needed for those tests. Register the service in the manifest with the binding permission and versioned enabled resource. Declare interactive window retrieval and accessibility input-method support in XML. Track start/restart/finish input, keyboard window bounds and focused editor on the same display. Capture the original session-bound connection, invalidate even on restart, verify active eligibility, and send at most one commitText(text, 1, null). Its void return cannot acknowledge insertion. Limit first-version positioning to a known docked IME on the default display. Handle custom password fields and unknown targets conservatively.
- [ ] Add a touchable non-focusable mic above the keyboard, using localized accessible labels. Wire start/finish to the existing model manager, settings and recognizer. Use a fresh recording instance, handle startup failure, model errors, microphone loss, VAD, asynchronous callbacks and shutdown. Honor manual language selection, release model ownership before overlapping with existing entry points, and surface silenced capture or failed reads instead of leaving recording active. Keep a reachable, explicit copy action after a lost target; never start recording automatically on return or expose recovery on protected screens.
- [ ] Exercise the first device milestone as soon as the service can run: enable it from system settings, tap while another app owns a native editor, speak a known phrase, and verify insertion in the middle of existing text. Record unavailable hardware as unverified. Run `./gradlew :app:testDevDebugUnitTest :app:assembleDevDebug` and commit the service, resources and tests.

## Task 2 — Expose setup and verify the feature

- [ ] Add an Android 13+ floating microphone entry to FUTO settings. Explain the scope of accessibility access and on-device processing before opening system settings. Request microphone permission from the visible activity. Refresh both permission and actual service status when the user returns. Keep setup accessible to people using a keyboard without FUTO integration.
- [ ] Update README with activation steps, alternatives for denied permissions, supported Android versions and limitations. Add a short manual test sequence for narrow target cases that local JVM tests cannot prove.
- [ ] Verify native and browser editors, selections, same-app field changes, keyboard dismissal, rotation, password fields, disabled access, legacy entry points and operation with two keyboards where hardware permits. Run focused tests and assemble. Review the scoped diff and commit.
