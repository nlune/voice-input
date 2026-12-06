# Floating dictation bubble

Give people who use FUTO Voice Input a microphone that appears alongside their chosen Android keyboard. Opening a normal text field shows a mic above the keyboard. Tap to record, tap again to finish, and continue typing where the transcript ends. Speech processing stays on device.

## Approach

Add an opt-in accessibility service to the existing app on Android 13 and later. Its accessibility overlay can receive taps without taking input focus. The service can use Android’s accessibility input connection to commit text. The existing speech-intent activity would add a second recording window and a focus handoff. The voice IME would temporarily replace the keyboard. Both existing entry points remain available, including on the app’s current minimum of Android 7.

## Setup and visibility

On supported devices, settings explain that Android accessibility access lets the service observe keyboard windows and interact with the current editor. Request microphone permission from a visible settings activity and direct the user to enable the service in Android settings. Reflect the actual permission and service state. Disabling the service removes its overlay and releases capture resources.

Show a small, labeled, non-focusable mic above the keyboard window bounds when an eligible editor is active. Reposition it when the bounds change and remove it when the keyboard closes. Suppress it on the lock screen, in password fields, and where the service cannot identify an eligible editor. Begin with a fixed trailing-edge position. Appearance and spacing follow existing app conventions.

## Recording and insertion

Use the existing recognizer, selected models, languages and recording preferences. Give visible and accessible feedback for listening, processing, and recoverable errors. Handle a second tap as finish during recording and ignore repeated starts during processing. Request audio only after an explicit tap. A real-device check must confirm usable audio from the overlay while another app owns the editor. If Android requires a visible recording activity on the target device, report that UX tradeoff before adopting it.

Track the original input session and invalidate automatic insertion if the target changes, even when two fields belong to the same app. Recheck the input connection, eligibility and session immediately before committing a final result, at most once. Honor the editor's cursor and selected text. Never replace the whole field as a fallback. Offer an explicit Copy transcript action for an ordinary destination if the target was lost. Keep the pending result in memory only, discard it on a new recording or service shutdown, and suppress recovery controls on protected screens. Avoid logging field contents or transcripts.

## Critical review decisions

Scope initial placement to an identifiable docked keyboard on the default display. Treat input restarts as a new target. Bind the transcript to the original connection and issue one insertion request. Android provides no acknowledgement of the edit. Preserve explicit language selection when the configured model requires it. Test capture using actual speech, since a recorder may start successfully and receive silence. Test active keyboard composition and overlap with FUTO’s other dictation entry points. Distribution and Play submission are outside this local feature branch.

## Acceptance

- On a real Android 13+ phone, open a notes field, dictate between two existing words, replace a selection, and resume typing with the original keyboard.
- Check the same flow with two keyboards, one browser editor and one native editor. Record the device, OS, keyboards and outcomes.
- Exercise keyboard dismissal, editor switches during recognition, password fields, denied microphone permission, rotation and service shutdown. Check that the mic is released and a stale result never enters another field.
- Exercise FUTO's existing speech intent and voice IME, and verify that older Android versions can still use the app without enabling the bubble.
- Build and run focused regression tests for visibility, target invalidation and repeated callbacks. Report unavailable hardware or toolchain checks explicitly.
