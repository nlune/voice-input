# Floating Voice Input 1.1.2

* Show the microphone whenever the on-screen keyboard is visible on the unlocked primary display, including during voice input. Check the focused field when dictation starts and before inserting text.
* Recognize focused text fields inside custom editor containers.

# Floating Voice Input 1.1.1

* Fix a floating microphone delay during keyboard transitions. The app now tracks its own voice keyboard visibility directly, avoiding a keyboard query that could block the UI for several seconds.

# Floating Voice Input 1.1.0

* See each speech model’s file size before selecting it. The default English model is marked **Built-in**.
* Install, cancel, retry, update, and remove downloaded models directly from the model list. Downloads show progress and discard partial files on cancellation.
* Open the install controls when dictation needs a missing model.

# Floating Voice Input 1.0.2

* Show the floating microphone sooner by checking the focused field directly and shortening the wait between retries.

# Floating Voice Input 1.0.1

* The floating microphone now checks again when a docked keyboard opens or an app briefly loses track of the focused field. This helps the icon appear without another tap.

# Floating Voice Input 1.0.0

* Add a floating microphone for docked keyboards on Android 13 and later, with guided setup and a practice field.
* Start dictation silently, see the live input level, and use ✓ to insert the transcript or × to discard the recording.
* Hold and drag to reposition the microphone. Choose Baby blue or Dusty pink, adjust size and transparency, and toggle drag feedback. The icon shrinks after five idle seconds and remembers its position across restarts.

# v1.3.7
* Support for devices with 16kb page size

# v1.3.6
* Updated Google Play billing SDK to latest
* Updated some other dependencies
* Added notice in payment menu about development status of the app
* Ported keyboard changes to allow inputs longer than 30 seconds

# v1.3.5
* Updated Android SDK to latest
* Support for window insets
* Updated setup menu
* Removed deprecated Tensorflow module
* Fixed a UTF-8 related JNI crash

# v1.3.4
* Fixed a compatibility issue with some devices causing a crash when used
* Improvements for TalkBack
* Updated the payment page design
* Updated license

# v1.3.3
* Fixed a bug causing infinite processing

# v1.3.2
* Replaced tflite with whisper.cpp (tflite still works for a transition period, but is unsupported and will later be removed)
* Now using fine-tuned models that make use of whisper.cpp audio_ctx parameter for speedup (thanks to whisper.cpp)
* Added personal dictionary option that make use of prompting (thanks to whisper.cpp)
* Beam search is now used instead of greedy search (thanks to whisper.cpp)
* Added English-244
* General UI improvements and theming
* You can now tap and hold the mic to prevent automatic stopping
* Added background model migration, and foreground model migration screen to download updated models
* Fixed a few minor bugs

Note: some version numbers were skipped

# v1.2.7
* Fixed issue with sampling invalid tokens, causing decoding to terminate unexpectedly
* Added option to disable animated circle (for e-ink devices, etc)

# v1.2.6
* Added screen-lock to keep screen awake during voice input
* Reduced number of memory-related crashes

# v1.2.5
* Added a setting to turn off VAD auto-stop 
* Added an option to configure model-switching behavior:
* * By default, as in previous versions, having multiple languages enabled will run the multilingual Whisper model at first, and if English is detected, it switches to the English Whisper model, which takes time
* * You can now disable this switch to continue decoding English with the multilingual Whisper model, which is technically capable of decoding English. This can be significantly faster, but may reduce accuracy.
* Fixed the issue preventing you from turning off the English language
* Added feedback for when recording is about to stop due to silence or 30 second limit
* Added option to try less-trained languages
* Added option to select language manually instead of auto-detecting

# v1.2.4
* Fixed a bug where the text would disappear after finishing

# v1.2.3
* Fixed support for Chromium based browsers (Google Chrome, Brave, etc)
* Fixed issues with screen rotation changes
* Fixed issues with space insertion logic always inserting a space at the start
* Fixed a few crashes and other miscellaneous bugs

# v1.2.2
* Recording now stops background media playback

# v1.2.1
* Added a link to the issue tracker
* Made it more difficult to accidentally misclick the already paid button
* Fixed text color issue with standalone payment dialogue

# v1.2.0
* Initial public release with standalone payment support