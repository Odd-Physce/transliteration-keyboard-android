package com.nani.transkey

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nani.transkey.data.api.TransKeyApiProvider
import kotlinx.coroutines.launch

class BackendStatusViewModel : ViewModel() {

    private val api = TransKeyApiProvider.api

    private val _isOnline = MutableLiveData<Boolean>(true)
    val isOnline: LiveData<Boolean> get() = _isOnline

    private var lastCheckMillis: Long = 0L
    private val minIntervalMillis = 15_000L // 15 seconds throttle

    fun checkHealthIfNeeded(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastCheckMillis < minIntervalMillis) return

        lastCheckMillis = now

        viewModelScope.launch {
            try {
                api.health()
                _isOnline.postValue(true)
            } catch (e: Exception) {
                _isOnline.postValue(false)
            }
        }
    }

    fun markOnline() {
        _isOnline.value = true
        lastCheckMillis = System.currentTimeMillis()
    }

    fun markOffline() {
        _isOnline.value = false
        lastCheckMillis = System.currentTimeMillis()
    }
}
