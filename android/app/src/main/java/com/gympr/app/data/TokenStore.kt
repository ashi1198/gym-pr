package com.gympr.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gympr.app.network.ApiService
import com.gympr.app.network.AuthResponse
import com.gympr.app.network.RefreshRequest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.util.UUID

private val Context.legacyPreferences by preferencesDataStore(name = "gympr_prefs")

// Only opaque handles reach screen state. A process restart requires sign-in.
object TokenStore {
    private val lock = Mutex()
    private val _handle = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    val handle: kotlinx.coroutines.flow.StateFlow<String?> = _handle
    @Volatile
    private var current: Pair<String, AuthResponse>? = null

    fun user(handle: String) = current?.takeIf { it.first == handle }?.second?.user

    suspend fun invalidate(handle: String) = lock.withLock {
        if (current?.first == handle) {
            current = null
            _handle.value = null
        }
    }

    suspend fun restore(context: Context): String? {
        context.legacyPreferences.edit { it.remove(stringPreferencesKey("auth_token")) }
        return lock.withLock { current?.first }
    }

    suspend fun start(response: AuthResponse): AuthResponse = lock.withLock {
        val handle = UUID.randomUUID().toString()
        current = handle to response
        _handle.value = handle
        response.copy(token = handle, refreshToken = "")
    }

    suspend fun bearer(handle: String, api: ApiService): String = lock.withLock {
        val session = checkNotNull(current?.takeIf { it.first == handle }?.second)
        val valid = if (Instant.now().plusSeconds(60).isBefore(Instant.parse(session.expiresAt))) {
            session
        } else {
            api.refresh(RefreshRequest(session.refreshToken)).also {
                check(it.user.id == session.user.id)
                current = handle to it
            }
        }
        "Bearer ${valid.token}"
    }

    suspend fun logout(handle: String, api: ApiService) {
        val session = lock.withLock {
            val saved = current?.takeIf { it.first == handle }?.second ?: return
            current = null
            _handle.value = null
            saved
        }
        // Local sign-out succeeds even when the server cannot be reached.
        runCatching {
            val token = if (Instant.now().isBefore(Instant.parse(session.expiresAt))) session.token
                else api.refresh(RefreshRequest(session.refreshToken)).token
            api.logout("Bearer $token")
        }
    }
}
