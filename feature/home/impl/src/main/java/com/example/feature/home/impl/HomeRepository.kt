package com.example.feature.home.impl

import com.example.feature.home.api.HomeApi
import com.example.feature.home.api.HomeSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Latest home data for the signed-in user, shared by the Home screen and the top bar (sober coins).
 * Filled from [HomeApi]; null until the first load.
 */
object HomeRepository {

    private val _summary = MutableStateFlow<HomeSummary?>(null)
    val summary: StateFlow<HomeSummary?> = _summary.asStateFlow()

    suspend fun refresh(token: String) {
        _summary.value = HomeApi.getSummary(token)
    }

    suspend fun logCigarette(token: String): HomeSummary =
        HomeApi.logCigarette(token).also { _summary.value = it }

    /** Call on sign-out so the next user doesn't see this user's numbers. */
    fun clear() {
        _summary.value = null
    }
}
