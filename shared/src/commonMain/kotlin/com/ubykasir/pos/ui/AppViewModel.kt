package com.ubykasir.pos.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ubykasir.pos.data.ApiException
import com.ubykasir.pos.data.OfflineStore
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
class AppViewModel(private val api: PosApi, private val session: Session, private val offline: OfflineStore? = null) : ViewModel() {
    private val _state = MutableStateFlow<AuthState>(AuthState.Loading)
    val state: StateFlow<AuthState> = _state

    init {
        viewModelScope.launch {
            session.load()
            resolve(coldStart = true)
        }
    }

    /**
     * Aplikasi dibuka ulang (update atau dimatikan) saat online: selalu mulai dari pilih peran, sesi lama dicabut.
     * Offline tidak bisa login PIN, jadi sesi terakhir tetap dipakai agar kasir bisa jualan dan pesanan offline tersimpan.
     */
    private suspend fun endSessionIfOnline(): Boolean {
        val token = session.token.value ?: return false
        try { api.me() } catch (_: Exception) { return false }
        try { api.logout(token) } catch (_: Exception) {}
        session.signOut()
        return true
    }

    private suspend fun resolve(coldStart: Boolean = false) {
        val slug = session.tenantSlug.value
        _state.value = when {
            slug == null -> AuthState.NeedsStore
            session.token.value == null || (coldStart && endSessionIfOnline()) -> AuthState.SignedOut(slug)
            else -> try {
                AuthState.SignedIn(slug, offline?.cached("me", StaffDto.serializer()) { api.me() } ?: api.me())
            } catch (error: Exception) {
                // Jaringan putus tanpa data staf tersimpan: sesi dipertahankan agar terbuka lagi saat online.
                if (!(error is ApiException && error.status == 0)) session.signOut()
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
        // Agar aplikasi bisa dibuka lagi tanpa internet dengan staf yang sama.
        viewModelScope.launch { offline?.save("me", StaffDto.serializer(), staff) }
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
