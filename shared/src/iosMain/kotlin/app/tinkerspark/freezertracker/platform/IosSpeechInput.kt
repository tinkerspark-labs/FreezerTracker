@file:OptIn(ExperimentalForeignApi::class)

package app.tinkerspark.freezertracker.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVAudioEngine
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryRecord
import platform.AVFAudio.setActive
import platform.Foundation.NSLocale
import platform.Foundation.currentLocale
import platform.Speech.SFSpeechAudioBufferRecognitionRequest
import platform.Speech.SFSpeechRecognitionTask
import platform.Speech.SFSpeechRecognizer
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * Speech to text with Apple's speech recogniser. It asks for the speech and microphone permissions the first
 * time, listens until the button is tapped again, and hands over the whole phrase once. It listens on the phone
 * itself when the language supports that, and says so; otherwise iOS uses Apple's speech service, and the note says that.
 * Not run yet: the macOS build only proves it compiles.
 */
/** SFSpeechRecognizerAuthorizationStatus.authorized (0 not determined, 1 denied, 2 restricted, 3 authorized). */
private const val AUTHORIZED = 3L

private class IosSpeechInput : SpeechInput {
    var onText: (String) -> Unit = {}
    private var isListening by mutableStateOf(false)
    override val listening: Boolean get() = isListening
    override var note: String? by mutableStateOf(null)
        private set

    private var engine: AVAudioEngine? = null
    private var request: SFSpeechAudioBufferRecognitionRequest? = null
    private var task: SFSpeechRecognitionTask? = null
    private var heardOnDevice = false

    private fun onMain(block: () -> Unit) {
        dispatch_async(dispatch_get_main_queue()) { block() }
    }

    override fun start() {
        if (isListening) {
            stopListening()
            return
        }
        note = null
        SFSpeechRecognizer.requestAuthorization { status ->
            onMain {
                if (status.value != AUTHORIZED) {
                    note = "Speech recognition is turned off for this app. Turn it on in Settings, Freezer Tracker."
                } else {
                    AVAudioSession.sharedInstance().requestRecordPermission { granted ->
                        onMain {
                            if (granted) begin() else note = "The microphone is turned off for this app. Turn it on in Settings, Freezer Tracker."
                        }
                    }
                }
            }
        }
    }

    private fun begin() {
        val recognizer = SFSpeechRecognizer(locale = NSLocale.currentLocale)
        if (!recognizer.available) {
            note = "Speech recognition is not available right now. Type it instead, or use the keyboard's microphone."
            return
        }
        val newRequest = SFSpeechAudioBufferRecognitionRequest()
        newRequest.shouldReportPartialResults = false
        heardOnDevice = recognizer.supportsOnDeviceRecognition
        newRequest.requiresOnDeviceRecognition = heardOnDevice

        val session = AVAudioSession.sharedInstance()
        session.setCategory(AVAudioSessionCategoryRecord, error = null)
        session.setActive(true, error = null)

        val newEngine = AVAudioEngine()
        val input = newEngine.inputNode
        input.installTapOnBus(0uL, 1024u, input.outputFormatForBus(0uL)) { buffer, _ ->
            if (buffer != null) newRequest.appendAudioPCMBuffer(buffer)
        }
        newEngine.prepare()
        if (!newEngine.startAndReturnError(null)) {
            input.removeTapOnBus(0uL)
            note = "The microphone could not be started."
            return
        }

        engine = newEngine
        request = newRequest
        task = recognizer.recognitionTaskWithRequest(newRequest) { result, error ->
            onMain {
                val text = result?.bestTranscription?.formattedString?.trim()
                if (result != null && result.final) {
                    finish()
                    if (!text.isNullOrEmpty()) {
                        note = if (heardOnDevice) "Heard on this phone, offline." else "Heard by Apple's speech service."
                        onText(text)
                    } else note = "Nothing was heard. Tap the microphone and try again."
                } else if (error != null) {
                    finish()
                    note = "Nothing was heard. Tap the microphone and try again."
                }
            }
        }
        isListening = true
        note = "Listening..."
    }

    /** Stops the microphone; the recogniser then finishes and delivers the phrase. */
    private fun stopListening() {
        engine?.stop()
        engine?.inputNode?.removeTapOnBus(0uL)
        request?.endAudio()
    }

    private fun finish() {
        engine?.stop()
        engine?.inputNode?.removeTapOnBus(0uL)
        task?.cancel()
        engine = null
        request = null
        task = null
        isListening = false
        AVAudioSession.sharedInstance().setActive(false, error = null)
    }
}

@Composable
internal fun rememberIosSpeechInput(onText: (String) -> Unit): SpeechInput {
    val input = remember { IosSpeechInput() }
    input.onText = onText
    return input
}
