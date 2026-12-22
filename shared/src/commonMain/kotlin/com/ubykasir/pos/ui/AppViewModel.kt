package com.ubykasir.pos.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.data.Session
import com.ubykasir.pos.data.StaffDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface AuthState {
    data object Loading : AuthState

    /** Perangkat belum terhubung ke outlet: login email, kode verifikasi, pilih outlet (keputusan pemilik 2026-12-22). */
    data object NeedsStore : AuthState

    data class SignedOut(val slug: String) : AuthState

    data class SignedIn(val slug: String, val staff: StaffDto) : AuthState
}

/** AuthProvider di web: muat staf dari /auth/me saat dibuka; gagal apa pun berarti token dihapus (sama dengan web). */
class AppViewModel(private val api: PosApi, private val session: Session) : ViewModel() {
    private val _state = MutableStateFlow<AuthState>(AuthState.Loading)
    val state: StateFlow<AuthState> = _state

    init {
        viewModelScope.launch {
            session.load()
            resolve()
        }
    }

    private suspend fun resolve() {
        val slug = session.tenantSlug.value
        _state.value = when {
            slug == null -> AuthState.NeedsStore
            session.token.value == null -> AuthState.SignedOut(slug)
            else -> try {
                AuthState.SignedIn(slug, api.me())
            } catch (_: Exception) {
                session.signOut()
                AuthState.SignedOut(slug)
            }
        }
    }

    fun onStoreSelected(slug: String) {
        _state.value = AuthState.SignedOut(slug)
    }

    fun changeStore() {
        _state.value = AuthState.NeedsStore
    }

    fun onSignedIn(staff: StaffDto) {
        val slug = session.tenantSlug.value ?: return
        _state.value = AuthState.SignedIn(slug, staff)
    }

    /** Setelah login akun (handoff), token sudah tersimpan; ambil staf dari /auth/me seperti saat halaman dimuat. */
    fun reload() {
        viewModelScope.launch {
            _state.value = AuthState.Loading
            resolve()
        }
    }

    fun logout() {
        val slug = session.tenantSlug.value ?: return
        val token = session.token.value
        // Gagal logout di server diabaikan, sama dengan web: sesi lokal tetap dihapus.
        if (token != null) viewModelScope.launch { try { api.logout(token) } catch (_: Exception) {} }
        session.signOut()
        _state.value = AuthState.SignedOut(slug)
    }
}
