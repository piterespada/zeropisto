package hn.piterespada.zeropisto

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import androidx.compose.runtime.*
import hn.piterespada.zeropisto.data.FinanceDatabase
import hn.piterespada.zeropisto.security.Vault
import hn.piterespada.zeropisto.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : FragmentActivity() {
    private var unlocked by mutableStateOf(false)
    private var demo by mutableStateOf(false)
    private var busy by mutableStateOf(false)
    private var message by mutableStateOf("")
    private var db: FinanceDatabase? = null
    private var generation = 0
    private var pickingDocument = false
    private val documentTimeout = android.os.Handler(android.os.Looper.getMainLooper())
    private val expireDocument = Runnable { lock() }
    fun beginDocumentPicker() { pickingDocument = true; documentTimeout.removeCallbacks(expireDocument); documentTimeout.postDelayed(expireDocument, 60_000) }
    fun endDocumentPicker() { pickingDocument = false; documentTimeout.removeCallbacks(expireDocument) }
    private val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        val prefs = getSharedPreferences("appearance", MODE_PRIVATE)
        if(hn.piterespada.zeropisto.updates.Updates.auto(this))lifecycleScope.launch{hn.piterespada.zeropisto.updates.Updates.check(this@MainActivity)}
        setContent {
            var mode by remember { mutableStateOf(runCatching { ThemeMode.valueOf(prefs.getString("theme", "SYSTEM")!!) }.getOrDefault(ThemeMode.SYSTEM)) }
            ZeroTheme(mode) {
                if (unlocked || demo) ZeroApp(demo, db, mode, { mode = it; prefs.edit().putString("theme", it.name).apply() }, { lock() })
                else LockScreen(busy, message, ::authenticate, { demo = true; message = "" })
            }
        }
    }

    private fun authenticate() {
        if (busy) return
        if (BiometricManager.from(this).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            message = "Configura el bloqueo de pantalla del teléfono. Puedes explorar el modo demo."
            return
        }
        busy = true
        message = ""
        val attempt = ++generation
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (attempt == generation) { busy = false; message = "No se desbloqueó la aplicación." }
                }
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    lifecycleScope.launch {
                        val candidate = withContext(Dispatchers.IO) {
                            runCatching {
                                val secret = Vault(applicationContext).passphrase()
                                try {
                                    FinanceDatabase.open(applicationContext, secret).also {
                                        try { it.openHelper.writableDatabase } catch (e: Exception) { it.close(); throw e }
                                    }
                                } finally { secret.fill(0) }
                            }
                        }
                        if (attempt != generation || isFinishing || isDestroyed) {
                            candidate.getOrNull()?.close()
                            return@launch
                        }
                        busy = false
                        candidate.onSuccess { db = it; unlocked = true }
                            .onFailure { message = "No se pudo abrir la bóveda. No se eliminaron datos." }
                    }
                }
            })
        prompt.authenticate(BiometricPrompt.PromptInfo.Builder()
            .setTitle("Desbloquear ZeroPisto")
            .setAllowedAuthenticators(authenticators).build())
    }

    private fun lock() {
        endDocumentPicker()
        generation++
        unlocked = false
        demo = false
        busy = false
        db?.close()
        db = null
    }
    override fun onStop() {
        super.onStop()
        // A system credential prompt may temporarily stop this Activity; it never exposes private UI.
        if ((unlocked || demo) && !pickingDocument) lock()
    }
    override fun onDestroy() { lock(); super.onDestroy() }
}
