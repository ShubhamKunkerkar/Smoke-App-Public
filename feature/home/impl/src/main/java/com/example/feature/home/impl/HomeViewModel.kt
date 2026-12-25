package com.example.feature.home.impl

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.feature.home.api.HomeApiException
import com.example.feature.home.api.HomeSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

class HomeViewModel : ViewModel() {

    val summary: StateFlow<HomeSummary?> = HomeRepository.summary

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isLogging = MutableStateFlow(false)
    val isLogging: StateFlow<Boolean> = _isLogging.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun load(token: String, onUnauthorized: () -> Unit) {
        if (token.isEmpty() || _isLoading.value) return
        viewModelScope.launch {
            _isLoading.value = true
            runSafely(onUnauthorized, "Couldn't load your progress") { HomeRepository.refresh(token) }
            _isLoading.value = false
        }
    }

    /** "I smoked". [onLogged] gets today's new count. */
    fun logCigarette(token: String, onUnauthorized: () -> Unit, onLogged: (Int) -> Unit) {
        if (token.isEmpty() || _isLogging.value) return
        viewModelScope.launch {
            _isLogging.value = true
            runSafely(onUnauthorized, "Couldn't log the cigarette") {
                val summary = HomeRepository.logCigarette(token)
                onLogged(summary.week.firstOrNull { it.date == summary.today }?.cigarettes ?: 0)
            }
            _isLogging.value = false
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    private suspend fun runSafely(onUnauthorized: () -> Unit, failure: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (e: HomeApiException) {
            if (e.statusCode == 401) onUnauthorized() else _errorMessage.value = failure
        } catch (_: IOException) {
            _errorMessage.value = "$failure. Check your connection."
        } catch (_: org.json.JSONException) {
            _errorMessage.value = failure
        }
    }
}
