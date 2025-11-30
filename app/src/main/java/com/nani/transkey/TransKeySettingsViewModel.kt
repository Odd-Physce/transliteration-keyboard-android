package com.nani.transkey

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel

/**
 * Shared across MainActivity + KeyboardFragment + ChatFragment.
 * Holds current target language (hi/te/ta/...) and mode (native/mix).
 */
class TransKeySettingsViewModel : ViewModel() {

    private val _targetLang = MutableLiveData("hi")   // default
    val targetLang: LiveData<String> get() = _targetLang

    private val _mode = MutableLiveData("native")     // "native" or "mix"
    val mode: LiveData<String> get() = _mode

    fun setTargetLang(lang: String) {
        _targetLang.value = lang
    }

    fun setMode(mode: String) {
        _mode.value = mode
    }
}
