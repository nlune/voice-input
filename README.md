# Floating Voice Input

This fork adds an on-device dictation button for Android 13 and later. Open a text field with your usual keyboard, tap the microphone, and dictate. The floating controls let you finish or discard a recording without switching keyboards.

**[Download the Android APK](https://github.com/nlune/voice-input/releases/latest)** for ARM64 phones. Open the APK and follow Android’s install prompts. On Android 13 and later, open **Floating Voice Input → Floating microphone** to finish setup. Preview users should enable the release’s service and turn off the preview’s service to keep one microphone on screen.

For updates, open the same release page and install the newer APK over the existing app. Android keeps the release’s settings. The preview has its own settings because it uses a separate package ID.

The fork is maintained on `nlune/voice-input`’s `main` branch. FUTO maintains the original application on [`futo-org/voice-input`’s `master` branch](https://github.com/futo-org/voice-input/tree/master). Official FUTO downloads and support are available on the [upstream project website](https://voiceinput.futo.org/).

The included English speech model is derived from Asr4All. Use of the embedded model is subject to the Limitations in the [FUTO Model Weights License (Restricted Use) 1.0](app/src/floatingMic/assets/licenses/ASR4ALL-LICENSE.txt).

## Upstream status

FUTO’s development has largely shifted focus to the [FUTO Keyboard app](https://keyboard.futo.org/), which has voice input built-in. However, FUTO Voice Input will remain available if you prefer to use it with another keyboard.

## Floating microphone

| Ready to dictate | Recording |
| --- | --- |
| <img src="docs/images/floating-microphone-keyboard.png" width="320" alt="Closed dusty-pink microphone above the keyboard."> | <img src="docs/images/floating-microphone-recording.png" width="320" alt="Blue recording controls above the keyboard, with cancel, audio level, and finish."> |

Tap × to discard the recording or ✓ to insert the transcript into the focused field.

On Android 13 and later, open **Floating Voice Input → Floating microphone**. The setup page guides you through granting microphone permission and enabling **FUTO floating microphone** in Android accessibility settings. Once both are enabled, tap the practice field to open your current keyboard and try dictation.

In **Model**, each model shows its file size. Select one to see its installation controls. Tap **Install** to download it and watch progress beneath its name, or tap **Cancel** to discard the partial download. Downloaded models have a **Remove** button and can be installed again. The English model included with the app is always available. Dictating with a missing model also opens its install controls.

Under **Appearance**, choose **Baby blue** (default) or **Dusty pink** for the microphone and recording controls. Choose a small (40 dp), standard (48 dp), or large (56 dp) microphone and adjust transparency from 0% to 70%. The preview updates as you adjust it. Changes are saved on this device and apply to the idle microphone above the keyboard. After five seconds of inactivity, the microphone shrinks. Its touch area stays the same size. Recording and recovery controls stay fully visible.

To move the microphone, press and hold the idle bubble, drag it to a spot on the screen, and release. A short vibration tells you when you can start dragging. You can turn it off under **Floating microphone → Appearance → Vibrate when ready to drag**. FUTO remembers where you dropped it. A quick tap still starts dictation.

After a restart, unlock the phone and open a text field. Android reconnects the enabled accessibility service, so you can use the bubble without opening FUTO first. If your phone restricts background apps and the bubble is missing, check that its accessibility service is still enabled and review the app’s battery or auto-launch settings. Recording always requires a tap.

If Android blocks accessibility access for an APK you installed directly from a source you trust, you may need **App info → More → Allow restricted settings** before enabling the service. Menu labels may vary by device. See [Android's restricted settings guide](https://support.google.com/android/answer/12623953).

Open a text field with your keyboard docked, tap the microphone, and start speaking when the checkmark lights up and the center bars respond to your voice. Capture starts silently. Tap ✓ to finish and insert the transcript, or × to discard the recording. Transcription runs on your device. Add a space before dictating after an unfinished word if you want to separate it from the transcript.

If you denied microphone permission, tap **Grant Microphone** to try again. When Android stops offering the prompt, use **Open app settings** and choose **Permissions → Microphone**. FUTO needs microphone permission for all dictation modes. If you prefer to keep accessibility access off, use FUTO through a compatible keyboard or an app that uses Android's speech intent. On Android 13 and later, **Keyboard integration** in FUTO Voice Input opens the setup for compatible keyboards. Earlier Android versions use the original setup.

The bubble requires a docked on-screen keyboard on the primary display and a text field that Android can identify. It stays hidden in password fields and on the lock screen. When the keyboard opens or an app briefly stops reporting the focused field, the service checks immediately, then rechecks at short intervals for about a second so the microphone can appear as soon as the field is identifiable. Some custom editors may never show the bubble. If you switch fields before dictation finishes, FUTO can offer **Copy transcript** when you return to an eligible field.

## API support

The following APIs are supported:
* `android.speech.action.RECOGNIZE_SPEECH` implicit intent, for apps and some keyboards - this opens the floating window in the center of the screen
* IME with `voice` subtype mode, for keyboards - this opens on the bottom half of the screen in place of the keyboard

Currently this does not support the SpeechRecognizer API, which few apps seem to use. Support for this is planned in the future.

## Keyboard support

These lists describe integration with the keyboard's own voice button. The floating microphone uses Android accessibility access. The Help section in the app covers keyboard integration.

The following keyboards are supported:
* [**FUTO Keyboard**](https://keyboard.futo.org/) which also has Whisper model support built-in; if you want to force it to use the external app you have to disable built-in voice input in its settings
* [**HeliBoard**](https://github.com/Helium314/HeliBoard)
* [**FlorisBoard**](https://github.com/florisboard/florisboard) supports it on newer releases
* [**AnySoftKeyboard**](https://github.com/AnySoftKeyboard/AnySoftKeyboard)
* [**Unexpected Keyboard**](https://github.com/Julow/Unexpected-Keyboard) (v1.23+)
* **AOSP Keyboard** available in LineageOS and others

If you're okay with using proprietary keyboards, the following are supported:
* **Grammarly Keyboard**, which uses the IME
* **Microsoft SwiftKey**, however users have reported issues where text would sometimes not get inserted

Incompatible keyboards:
* **Gboard** - hardcoded to use Google's voice input, does not support third-party options
* **Samsung Keyboard** - hardcoded to only allow either Samsung Voice Input, or Google Voice Input
* **Simple Keyboard** by Raimondas Rimkus - [no voice button](https://github.com/rkkr/simple-keyboard/issues/133)
* **Simple Keyboard** by Simple Mobile Tools - [no voice button](https://github.com/SimpleMobileTools/Simple-Keyboard/issues/201)
* **TypeWise** - no voice button [but suggestion filed in 2019](https://suggestions.typewise.app/suggestions/65517/voice-to-text-dictation)

## Model  support

Whisper, Parakeet, asr4all are currently supported, with more coming.

## Language support

For multilingual input we use OpenAI Whisper model, and could theoretically support all of the languages that OpenAI Whisper supports. However, in practice, the smaller models tend to not perform too good with languages that had fewer training hours. To avoid presenting something worse than nothing, only languages with more than 1,000 training hours are included as options in the UI:
* English
* Chinese (currently has some weird behavior between traditional/simplified)
* German
* Spanish
* Russian
* French
* Portuguese
* Korean
* Japanese
* Turkish
* Polish
* Italian
* Swedish
* Dutch
* Catalan
* Finnish
* Indonesian

Language support and accuracy may expand in the future with better optimization and fine-tuned models. Feedback is welcomed about language-related issues or general language accuracy.

## Development

Clone the fork with its native dependencies:

```bash
git clone --recurse-submodules https://github.com/nlune/voice-input.git
cd voice-input
```

You can develop this app by opening it in Android Studio. Otherwise, you can use Gradle to build the app like so:
```bash
./gradlew assembleStandaloneRelease
```

There are four build flavors:
* `dev` - for development, includes Play Store billing and all payment methods, auto-update, etc
* `playStore` - Play Store build, does not include auto-update and only includes Play Store billing
* `standalone` - does not include Play Store billing library, includes auto-update
* `fDroid` - does not include Play Store billing nor auto-update

Some prebuilt binaries are included in the `libs` directory to make the build faster, there are also instructions to build them yourself.

### Build a public APK

The `floatingMic` flavor uses the permanent package ID `io.github.nlune.floatingvoiceinput`. Increment its `versionCode` and update its `versionName` in `app/build.gradle` for each release. Build the ARM64 release from a checkout with submodules initialized:

```sh
./gradlew :app:assembleFloatingMicRelease
```

Sign the unsigned APK with Android Build Tools’ `apksigner sign` and the existing Floating Voice Input release key, then run `apksigner verify --verbose --print-certs` on the signed file. Publish the APK and its SHA-256 checksum in a GitHub Release tagged to that source commit. Android requires the same signing identity for subsequent updates. Keep a recoverable, encrypted backup of the keystore and its password.

### Build a preview

To build the side-by-side **FUTO Voice Preview** for an ARM64 phone, run `./gradlew :app:assembleDevDebug -PfloatingMicPreview=true -Pandroid.injected.build.abi=arm64-v8a`. Keep your Android debug keystore so subsequent builds can update the preview in place.

Install the resulting APK with `adb install -r -t path/to/preview.apk`. The `-t` flag allows Android to install a build marked `testOnly`, and `-r` keeps the preview’s data when updating.

### Floating microphone manual checks

1. On Android 13 or later with FUTO's voice IME disabled, open FUTO Voice Input. Check that you can open **Languages** and **Model**. Open **Floating microphone**, deny microphone permission, then grant it from app settings. Enable and disable the accessibility service and confirm the setup page updates when you return each time. Once enabled, dictate into **Practice text**. Change the size and transparency, reopen the app, and compare the preview with the microphone above your keyboard.
2. With the service enabled, try a native editor and a browser text field with two different docked keyboards. Dictate between existing words, replace a selection, and resume typing with each keyboard.
3. During another recording, switch to a different field in the same app, dismiss the keyboard, or rotate the device. Check that the microphone is released and no transcript lands in either field. Check that **Copy transcript** requires a tap and only appears in an eligible editor.
4. Focus a password field, lock the device, or disable accessibility access during a recording. Check that the bubble disappears and capture ends. Verify the speech intent and voice IME still work, including on an older Android version if available.

## License

This code is currently licensed under the [FUTO Source First License 1.0](LICENSE.md)

## Credits

The microphone icon was taken from [Feather Icons](https://feathericons.com/), an open-source icon pack authored by Cole Bemis.

Thanks to the following projects for making this possible:
* OpenAI - [OpenAI Whisper](https://github.com/openai/whisper/)
* Georgi Gerganov - [whisper.cpp](https://github.com/ggerganov/whisper.cpp)
* TensorFlow Authors - [TensorFlow Lite](https://mvnrepository.com/artifact/org.tensorflow/tensorflow-lite) (tflite was used in the past, it's no longer used)
* Max-Planck-Society - [PocketFFT](https://gitlab.mpcdf.mpg.de/mtr/pocketfft/-/blob/master/LICENSE.md)
* The WebRTC project authors - [WebRTC VAD](https://github.com/abb128/android-vad/blob/main/vad/src/main/jni/webrtc_vad/LICENSE)
* Georgiy Konovalov - [android-vad](https://github.com/abb128/android-vad)
* Other app dependencies, listed in app/build.gradle
