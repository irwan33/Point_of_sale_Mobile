package com.ubykasir.pos.ui.finance

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import com.ubykasir.pos.core.money.jsRound
import com.ubykasir.pos.data.PosApi
import com.ubykasir.pos.ui.components.ModalActions
import com.ubykasir.pos.ui.components.PosModal
import com.ubykasir.pos.ui.components.T
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.LocalDate
import kotlin.math.abs

/** `Rp ${Math.round(v).toLocaleString('id-ID')}`: negatif ditulis "Rp -20.000". */
private fun cashMoney(value: Double): String {
    val rounded = jsRound(value)
    val digits = abs(rounded).toLong().toString().reversed().chunked(3).joinToString(".").reversed()
    return "Rp ${if (rounded < 0) "-" else ""}$digits"
}

/**
 * confirmNegativeCash web (lib/negative-cash.ts): bila kas hari ini kurang dari nominal tunai, minta konfirmasi
 * (window.confirm di web, dialog di sini). Gagal memuat laporan atau paket tanpa Neraca = lanjut tanpa tanya.
 */
class CashGuard(private val api: PosApi, private val today: () -> LocalDate) {
    private val _prompt = MutableStateFlow<String?>(null)
    val prompt: StateFlow<String?> = _prompt
    private var pending: CompletableDeferred<Boolean>? = null

    suspend fun confirm(amount: Double, label: String, withBalance: Boolean): Boolean {
        if (!(amount > 0) || !withBalance) return true
        val date = today().toString()
        val cash = try {
            api.financialReport("?from=$date&to=$date&asOf=$date").balance?.assets?.current?.cash ?: return true
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            return true
        }
        if (cash - amount >= -0.01) return true
        return ask("Kas tersedia ${cashMoney(cash)} lebih kecil dari $label ${cashMoney(amount)}. Lanjutkan? Kas akan menjadi ${cashMoney(cash - amount)}.")
    }

    /** window.confirm: tampilkan dialog dan tunggu jawaban. */
    suspend fun ask(text: String): Boolean {
        val answer = CompletableDeferred<Boolean>()
        pending = answer
        _prompt.value = text
        return try {
            answer.await()
        } finally {
            _prompt.value = null
            pending = null
        }
    }

    fun answer(ok: Boolean) {
        pending?.complete(ok)
    }
}

@Composable
fun CashGuardDialog(guard: CashGuard) {
    val prompt by guard.prompt.collectAsState()
    prompt?.let { text ->
        PosModal({ guard.answer(false) }, "Konfirmasi", maxWidth = 384.dp, footer = { ModalActions({ guard.answer(false) }, { guard.answer(true) }, "Lanjutkan") }) {
            T(text, 12)
        }
    }
}
