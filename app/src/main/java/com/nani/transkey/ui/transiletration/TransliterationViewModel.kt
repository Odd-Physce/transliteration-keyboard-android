package com.nani.transkey.ui.transliteration

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nani.transkey.data.api.TransKeyApiProvider
import com.nani.transkey.data.model.TransliterationRequest
import kotlinx.coroutines.launch

class TransliterationViewModel : ViewModel() {

    private val api = TransKeyApiProvider.api

    private val _output = MutableLiveData<String>("")
    val output: LiveData<String> get() = _output

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> get() = _loading

    private val _error = MutableLiveData<String?>(null)
    val error: LiveData<String?> get() = _error

    fun transliterate(text: String, lang: String, mode: String) {
        if (text.trim().isEmpty()) {
            _error.value = "Enter text"
            return
        }

        viewModelScope.launch {
            _loading.value = true
            _error.value = null

            try {
                val req = TransliterationRequest(
                    text = text,
                    source_lang = "en",
                    target_lang = lang,
                    mode = mode
                )
                val res = api.transliterate(req)
                _output.value = res.primary
            } catch (e: Exception) {
                _error.value = "Failed: ${e.message}"
            } finally {
                _loading.value = false
            }
        }
    }
}
