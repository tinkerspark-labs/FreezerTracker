package app.tinkerspark.freezertracker.platform

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import java.util.Locale

/**
 * Speech to text in two steps: first Android's on-device recogniser (works offline, needs the microphone
 * permission and a downloaded language pack), and if that is not possible, the system "Speak now" dialog.
 * [note] says which one was used or what went wrong.
 */
@Stable
class AndroidSpeechInput internal constructor(private val context: Context) : SpeechInput {
    override var listening by mutableStateOf(false)
        private set
    override var note by mutableStateOf<String?>(null)
        private set

    internal var onText: (String) -> Unit = {}
    internal var launchDialog: (Intent) -> Unit = {}
    internal var askPermission: () -> Unit = {}
    private var recognizer: SpeechRecognizer? = null

    private fun intent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        putExtra(RecognizerIntent.EXTRA_PROMPT, "Say what you put in the freezer")
    }

    private fun onDeviceAvailable(): Boolean =
        Build.VERSION.SDK_INT >= 33 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

    /** Called when the mic button is tapped. */
    override fun start() {
        if (listening) { stop(); return }
        note = null
        if (!onDeviceAvailable()) { useDialog(); return }
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) listenOnDevice() else askPermission()
    }

    internal fun permissionResult(granted: Boolean) {
        if (granted) listenOnDevice() else useDialog()
    }

    internal fun dialogResult(text: String?) {
        if (text != null) { note = "Heard by the system speech service."; onText(text) } else note = "Nothing was heard."
    }

    private fun useDialog() {
        try {
            launchDialog(intent())
        } catch (e: ActivityNotFoundException) {
            note = "This phone has no speech service. Type it instead, or use your keyboard's microphone."
        }
    }

    private fun listenOnDevice() {
        if (Build.VERSION.SDK_INT < 33) { useDialog(); return }
        val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) {
                listening = false
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                release()
                if (text != null) { note = "Heard on this phone, offline."; onText(text) } else note = "Nothing was heard."
            }
            override fun onError(error: Int) {
                listening = false
                release()
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> note = "Nothing was heard. Tap the microphone and try again."
                    else -> useDialog() // missing language pack, busy service and so on
                }
            }
            override fun onReadyForSpeech(params: Bundle?) { note = "Listening..." }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        listening = true
        r.startListening(intent())
    }

    private fun stop() {
        recognizer?.stopListening()
    }

    private fun release() {
        recognizer?.destroy()
        recognizer = null
    }

    internal fun dispose() {
        listening = false
        release()
    }
}

/** Remembers a [SpeechInput] wired to the permission request and the system speech dialog. [onText] gets what was heard. */
@Composable
actual fun rememberSpeechInput(onText: (String) -> Unit): SpeechInput {
    val context = LocalContext.current
    val input = remember { AndroidSpeechInput(context) }
    input.onText = onText
    val dialog = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val text = if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        } else null
        input.dialogResult(text)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { input.permissionResult(it) }
    input.launchDialog = { dialog.launch(it) }
    input.askPermission = { permission.launch(Manifest.permission.RECORD_AUDIO) }
    DisposableEffect(input) { onDispose { input.dispose() } }
    return input
}
