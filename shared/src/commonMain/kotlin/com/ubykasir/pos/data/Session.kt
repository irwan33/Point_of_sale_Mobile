package com.ubykasir.pos.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import okio.Path.Companion.toPath

/** Penyimpanan rahasia per platform: Android Keystore, iOS Keychain. */
interface SecureStore {
    fun get(key: String): String?
    fun put(key: String, value: String?)
}

fun createPreferences(path: String, scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())): DataStore<Preferences> =
    PreferenceDataStoreFactory.createWithPath(scope = scope, produceFile = { path.toPath() })

/**
 * Sesi staf. Web menyimpan token di localStorage `pos.token` (dan cookie) dan tenant di subdomain; di sini token
 * disimpan di SecureStore dan slug tenant di DataStore. Tidak ada refresh otomatis, sama seperti web: token habis
 * (12 jam) berarti /auth/me 401 dan staf login lagi.
 */
class Session(private val secure: SecureStore, private val prefs: DataStore<Preferences>) {
    private val _tenantSlug = MutableStateFlow<String?>(null)
    private val _token = MutableStateFlow<String?>(null)
    val tenantSlug: StateFlow<String?> = _tenantSlug
    val token: StateFlow<String?> = _token

    suspend fun load() {
        _tenantSlug.value = prefs.data.first()[TENANT_SLUG]
        _token.value = secure.get(TOKEN)
    }

    suspend fun selectTenant(slug: String) {
        prefs.edit { it[TENANT_SLUG] = slug }
        _tenantSlug.value = slug
    }

    suspend fun signIn(slug: String, token: String) {
        selectTenant(slug)
        secure.put(TOKEN, token)
        _token.value = token
    }

    /** Hapus token saja; slug toko tetap supaya layar login langsung menampilkan staf toko itu. */
    fun signOut() {
        secure.put(TOKEN, null)
        _token.value = null
    }

    /** `pos.homeView` di localStorage web. */
    val homeView: Flow<String?> = prefs.data.map { it[HOME_VIEW] }

    suspend fun setHomeView(view: String) {
        prefs.edit { it[HOME_VIEW] = view }
    }

    private companion object {
        const val TOKEN = "pos.token"
        val TENANT_SLUG = stringPreferencesKey("pos.tenantSlug")
        val HOME_VIEW = stringPreferencesKey("pos.homeView")
    }
}
