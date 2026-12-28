package app.tinkerspark.freezertracker.platform

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.util.Locale

/**
 * The owner's choice to use OpenAI, and the key. They live in their own preferences file, which the backup rules
 * leave out (they list the files that are saved), so the key never goes to Google backup.
 */
class AndroidOpenAiSetup(private val prefs: SharedPreferences) : OpenAiSetup {
    private var enabledState by mutableStateOf(prefs.getBoolean("enabled", false))
    private var keyState by mutableStateOf(prefs.getString("key", "") ?: "")

    override var enabled: Boolean
        get() = enabledState
        set(value) { enabledState = value; prefs.edit().putBoolean("enabled", value).apply() }

    override var key: String
        get() = keyState
        set(value) { keyState = value; prefs.edit().putString("key", value).apply() }
}

/**
 * Speech to text. Normally Android's own "Speak now" dialog (the phone's speech service records, so no permission is
 * needed). If the owner switched on OpenAI and gave a key, the app records the voice itself, sends it to OpenAI and
 * puts the tidied words in the text box. [note] says what happened or what went wrong.
 */
@Stable
class AndroidSpeechInput internal constructor(private val context: Context, private val setup: AndroidOpenAiSetup?) : SpeechInput {
    override var listening by mutableStateOf(false)
        private set
    override var note by mutableStateOf<String?>(null)
        private set
    override val openAi: OpenAiSetup? get() = setup

    internal var onText: (String) -> Unit = {}
    internal var launchDialog: (Intent) -> Unit = {}
    internal var askPermission: () -> Unit = {}
    internal var scope: CoroutineScope? = null
    private var recorder: MediaRecorder? = null
    private var sending by mutableStateOf(false)
    private val recording get() = File(context.cacheDir, "dictation.m4a")

    private fun intent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
        putExtra(RecognizerIntent.EXTRA_PROMPT, "Say what you put in the freezer")
    }

    /** Called when the mic button is tapped. */
    override fun start() {
        if (sending) return
        if (listening) { stopAndSend(); return }
        note = null
        if (setup != null && setup.enabled && setup.key.isNotBlank()) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (granted) record() else askPermission()
        } else useDialog()
    }

    internal fun permissionResult(granted: Boolean) {
        if (granted) record() else {
            note = "OpenAI dictation needs the microphone, so Android's speech dialog was used instead."
            useDialog()
        }
    }

    internal fun dialogResult(text: String?) {
        if (text != null) { note = null; onText(text) } else note = "Nothing was heard. Tap the microphone and try again."
    }

    private fun useDialog() {
        try {
            launchDialog(intent())
        } catch (e: ActivityNotFoundException) {
            note = "This phone has no speech service. Type it instead, or use your keyboard's microphone."
        }
    }

    private fun record() {
        @Suppress("DEPRECATION")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
        try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(16_000)
            r.setAudioEncodingBitRate(64_000)
            r.setMaxDuration(120_000)
            r.setOutputFile(recording.absolutePath)
            r.setOnInfoListener { _, what, _ -> if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) stopAndSend() }
            r.prepare()
            r.start()
        } catch (e: Exception) {
            r.release()
            note = "The microphone could not be started."
            return
        }
        recorder = r
        listening = true
        note = "Listening... tap again when you have finished."
    }

    private fun stopAndSend() {
        val r = recorder ?: return
        recorder = null
        listening = false
        val recorded = try { r.stop(); true } catch (e: RuntimeException) { false } finally { r.release() }
        val key = setup?.key
        val file = recording
        if (!recorded || !file.exists() || key.isNullOrBlank()) {
            note = "Nothing was heard. Tap the microphone and try again."
            return
        }
        sending = true
        note = "Sending to OpenAI..."
        scope?.launch {
            try {
                val client = OpenAiClient(key)
                val heard = client.transcribe(file)
                // Tidying is a bonus: if it fails the plain words are still used.
                val tidy = try { client.tidy(heard).ifBlank { null } } catch (e: Exception) { if (e is CancellationException) throw e; null }
                if (heard.isBlank()) note = "Nothing was heard. Tap the microphone and try again."
                else { note = if (tidy != null) "Heard by OpenAI." else "Heard by OpenAI (the words could not be tidied)."; onText(tidy ?: heard) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                note = "OpenAI dictation failed: " + when (e) {
                    is OpenAiException -> e.message
                    is IOException -> "no connection to OpenAI."
                    else -> "something went wrong."
                }
            } finally {
                sending = false
                file.delete()
            }
        }
    }

    /** The app left the screen: a recording is thrown away, never sent. A clip already on its way is left alone. */
    internal fun leftApp() {
        if (recorder == null) return
        dispose()
        note = "Recording stopped because you left the app. Nothing was sent."
    }

    internal fun dispose() {
        recorder?.let { r -> try { r.stop() } catch (e: RuntimeException) { } ; r.release() }
        recorder = null
        listening = false
        recording.delete()
    }
}

/** Remembers a [SpeechInput] wired to the system speech dialog, the microphone permission and the OpenAI option. [onText] gets what was heard. */
@Composable
actual fun rememberSpeechInput(onText: (String) -> Unit): SpeechInput {
    val context = LocalContext.current
    // The OpenAI option exists only in builds that may use the internet.
    val input = remember {
        AndroidSpeechInput(context, if (canCheckForUpdates(context)) AndroidOpenAiSetup(context.getSharedPreferences("openai", Context.MODE_PRIVATE)) else null)
    }
    input.onText = onText
    input.scope = rememberCoroutineScope()
    val dialog = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val text = if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        } else null
        input.dialogResult(text)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { input.permissionResult(it) }
    input.launchDialog = { dialog.launch(it) }
    input.askPermission = { permission.launch(Manifest.permission.RECORD_AUDIO) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(input, lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_STOP) input.leftApp() }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            input.dispose()
        }
    }
    return input
}
