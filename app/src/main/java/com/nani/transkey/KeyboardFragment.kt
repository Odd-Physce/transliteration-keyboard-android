package com.nani.transkey

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.nani.transkey.data.api.TransKeyApiProvider
import com.nani.transkey.data.model.TransliterationRequest
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import androidx.activity.result.contract.ActivityResultContracts
import com.nani.transkey.util.NetworkErrorMapper

class KeyboardFragment : Fragment() {

    private val api by lazy { TransKeyApiProvider.api }

    // Suggestions
    private val suggestions = mutableListOf<String>()
    private lateinit var suggestionAdapter: SuggestionAdapter

    // Shared settings ViewModel (language + mode) across activity
    private lateinit var settingsViewModel: TransKeySettingsViewModel

    // Backend status ViewModel
    private lateinit var backendStatusViewModel: BackendStatusViewModel

    private var tts: TextToSpeech? = null
    private var ttsReady: Boolean = false

    // Keep reference so STT callback can update it
    private var inputEditText: EditText? = null

    // History
    private val historyItems = mutableListOf<TransliterationHistoryItem>()
    private lateinit var historyAdapter: TransliterationHistoryAdapter
    private var historyEmptyView: TextView? = null

    // Auto transliteration debounce
    private var transliterateJob: Job? = null
    private val debounceMillis = 500L

    // --- Activity Result launchers ---

    // Speech-to-text result
    private val speechLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                val results =
                    result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                val spoken = results?.firstOrNull() ?: return@registerForActivityResult

                inputEditText?.apply {
                    setText(spoken)
                    setSelection(spoken.length)
                }
            }
        }

    // RECORD_AUDIO permission
    private val recordAudioPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startVoiceInputInternal()
            } else {
                Toast.makeText(
                    requireContext(),
                    "Mic permission denied",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_keyboard, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Shared ViewModels from Activity scope
        settingsViewModel =
            ViewModelProvider(requireActivity())[TransKeySettingsViewModel::class.java]
        backendStatusViewModel =
            ViewModelProvider(requireActivity())[BackendStatusViewModel::class.java]

        val spinnerLang = view.findViewById<Spinner>(R.id.spinnerLanguage)
        val spinnerMode = view.findViewById<Spinner>(R.id.spinnerMode)
        val input = view.findViewById<EditText>(R.id.editInput)
        val btnTransliterate = view.findViewById<Button>(R.id.buttonTransliterate)
        val textOutput = view.findViewById<TextView>(R.id.textOutput)
        val textError = view.findViewById<TextView>(R.id.textError)
        val progress = view.findViewById<ProgressBar>(R.id.progressBar)
        val btnMic = view.findViewById<Button>(R.id.buttonMic)
        val btnSpeak = view.findViewById<Button>(R.id.buttonSpeak)
        val backendBanner = view.findViewById<TextView>(R.id.textBackendStatus)

        // History views
        val recyclerHistory = view.findViewById<RecyclerView>(R.id.recyclerHistory)
        historyEmptyView = view.findViewById(R.id.textHistoryEmpty)

        inputEditText = input

        // Observe backend status
        backendStatusViewModel.isOnline.observe(viewLifecycleOwner) { online ->
            backendBanner.visibility = if (online) View.GONE else View.VISIBLE
        }
        backendStatusViewModel.checkHealthIfNeeded()

        // ---- Language + mode lists ----
        val langs = listOf("hi", "te", "ta", "kn", "ml", "mr", "gu", "bn", "pa")
        val modes = listOf("native", "mix")

        // Language spinner
        val langAdapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            langs
        )
        langAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerLang.adapter = langAdapter

        // Mode spinner
        val modeAdapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            modes
        )
        modeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerMode.adapter = modeAdapter

        // ---- Sync spinner with shared settings ----

        spinnerLang.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                val lang = langs[position]
                settingsViewModel.setTargetLang(lang)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        spinnerMode.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                val m = modes[position]
                settingsViewModel.setMode(m)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        settingsViewModel.targetLang.observe(viewLifecycleOwner, Observer { lang ->
            val idx = langs.indexOf(lang)
            if (idx >= 0 && spinnerLang.selectedItemPosition != idx) {
                spinnerLang.setSelection(idx)
            }
        })

        settingsViewModel.mode.observe(viewLifecycleOwner, Observer { m ->
            val idx = modes.indexOf(m)
            if (idx >= 0 && spinnerMode.selectedItemPosition != idx) {
                spinnerMode.setSelection(idx)
            }
        })

        // 🔊 TTS init
        ttsReady = false
        tts = TextToSpeech(requireContext()) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (!ttsReady) {
                Toast.makeText(requireContext(), "TTS init failed", Toast.LENGTH_SHORT).show()
            }
        }

        // 📜 History recycler
        historyAdapter = TransliterationHistoryAdapter(historyItems)
        recyclerHistory.layoutManager = LinearLayoutManager(requireContext())
        recyclerHistory.adapter = historyAdapter
        updateHistoryEmptyState()

        // --- Suggestions ---
        suggestionAdapter = SuggestionAdapter(suggestions) { selected ->
            // When clicked: replace output text
            view.findViewById<TextView>(R.id.textOutput).text = selected
        }
        view.findViewById<RecyclerView>(R.id.recyclerSuggestions).apply {
            layoutManager =
                LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            adapter = suggestionAdapter
        }

        // ✨ Manual Transliterate button (adds to history)
        btnTransliterate.setOnClickListener {
            val text = input.text.toString()
            val lang = spinnerLang.selectedItem as String
            val mode = spinnerMode.selectedItem as String

            if (text.trim().isEmpty()) {
                textError.visibility = View.VISIBLE
                textError.text = "Enter text"
                return@setOnClickListener
            }

            textError.visibility = View.GONE

            triggerTransliteration(
                text = text,
                lang = lang,
                mode = mode,
                textOutput = textOutput,
                textError = textError,
                progress = progress,
                btnTransliterate = btnTransliterate,
                addToHistory = true      // ✅ manual calls go into history
            )
        }

        // 🧠 Auto transliteration as you type (debounced)
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                val text = s?.toString() ?: ""

                // Clear output if input is empty
                if (text.trim().isEmpty()) {
                    textOutput.text = ""
                    textError.visibility = View.GONE
                    transliterateJob?.cancel()
                    updateSuggestions(emptyList())
                    return
                }

                // Debounce – cancel previous job and schedule new one
                transliterateJob?.cancel()
                transliterateJob = viewLifecycleOwner.lifecycleScope.launch {
                    delay(debounceMillis)

                    val latest = input.text.toString()
                    if (latest.trim().isEmpty()) return@launch

                    val lang = spinnerLang.selectedItem as String
                    val mode = spinnerMode.selectedItem as String

                    triggerTransliteration(
                        text = latest,
                        lang = lang,
                        mode = mode,
                        textOutput = textOutput,
                        textError = textError,
                        progress = progress,
                        btnTransliterate = btnTransliterate,
                        addToHistory = false   // ⚠ auto mode does NOT add to history
                    )
                }
            }
        })

        // 🎤 Mic / STT
        btnMic.setOnClickListener {
            startVoiceInput()
        }

        // 🔊 Speak / TTS
        btnSpeak.setOnClickListener {
            if (!ttsReady || tts == null) {
                Toast.makeText(requireContext(), "TTS not ready yet", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val textToSpeak = when {
                textOutput.text.toString().isNotBlank() -> textOutput.text.toString()
                input.text.toString().isNotBlank() -> input.text.toString()
                else -> ""
            }

            if (textToSpeak.isBlank()) {
                Toast.makeText(requireContext(), "Nothing to speak", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val langCode = spinnerLang.selectedItem as String
            val locale = when (langCode) {
                "hi" -> Locale("hi", "IN")
                "te" -> Locale("te", "IN")
                "ta" -> Locale("ta", "IN")
                "kn" -> Locale("kn", "IN")
                "ml" -> Locale("ml", "IN")
                "mr" -> Locale("mr", "IN")
                "gu" -> Locale("gu", "IN")
                "bn" -> Locale("bn", "IN")
                "pa" -> Locale("pa", "IN")
                else -> Locale.ENGLISH
            }

            val engine = tts ?: return@setOnClickListener
            engine.language = locale
            engine.speak(textToSpeak, TextToSpeech.QUEUE_FLUSH, null, "transkey-utterance")
        }
    }

    private fun updateSuggestions(list: List<String>) {
        suggestions.clear()
        suggestions.addAll(list)
        suggestionAdapter.notifyDataSetChanged()
    }

    // Shared function used by both manual button and auto mode
    private fun triggerTransliteration(
        text: String,
        lang: String,
        mode: String,
        textOutput: TextView,
        textError: TextView,
        progress: ProgressBar,
        btnTransliterate: Button,
        addToHistory: Boolean
    ) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                progress.visibility = View.VISIBLE
                btnTransliterate.isEnabled = false
                textError.visibility = View.GONE

                val req = TransliterationRequest(
                    text = text,
                    source_lang = "en",
                    target_lang = lang,
                    mode = mode
                )
                val res = api.transliterate(req)
                textOutput.text = res.primary

                updateSuggestions(res.candidates.map { it.text })
                backendStatusViewModel.markOnline()

                if (addToHistory) {
                    addToHistory(
                        input = text,
                        output = res.primary,
                        lang = lang,
                        mode = mode
                    )
                }
            } catch (e: Exception) {
                backendStatusViewModel.markOffline()
                textError.visibility = View.VISIBLE
                textError.text = NetworkErrorMapper.toUserMessage(e)
            } finally {
                progress.visibility = View.GONE
                btnTransliterate.isEnabled = true
            }
        }
    }

    private fun addToHistory(input: String, output: String, lang: String, mode: String) {
        if (output.isBlank()) return

        // Add newest at top
        historyItems.add(0, TransliterationHistoryItem(input, output, lang, mode))
        // Keep only last 10
        if (historyItems.size > 10) {
            historyItems.removeLast()
        }
        historyAdapter.notifyDataSetChanged()
        updateHistoryEmptyState()
    }

    private fun updateHistoryEmptyState() {
        historyEmptyView?.visibility =
            if (historyItems.isEmpty()) View.VISIBLE else View.GONE
    }

    // Entry point when Mic is pressed
    private fun startVoiceInput() {
        val hasPermission = ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) {
            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            startVoiceInputInternal()
        }
    }

    // Actually launch speech recogniser
    private fun startVoiceInputInternal() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your sentence in English")
        }
        try {
            speechLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(
                requireContext(),
                "Speech recognition not available",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onDestroyView() {
        transliterateJob?.cancel()
        tts?.stop()
        tts?.shutdown()
        tts = null
        inputEditText = null
        historyEmptyView = null
        super.onDestroyView()
    }
}
