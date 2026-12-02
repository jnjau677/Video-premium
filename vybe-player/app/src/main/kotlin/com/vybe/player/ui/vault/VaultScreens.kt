package com.vybe.player.ui.vault

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.vybe.player.core.design.LocalVybeColors
import com.vybe.player.core.design.LocalVybeTypography
import com.vybe.player.data.db.MediaEntity
import com.vybe.player.data.media.MediaRepository
import com.vybe.player.data.vault.VaultManager
import com.vybe.player.ui.components.EmptyState
import com.vybe.player.ui.components.MediaRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class VaultViewModel @Inject constructor(
    private val repository: MediaRepository,
    private val vault: VaultManager,
) : ViewModel() {

    val vaulted: StateFlow<List<MediaEntity>> = repository.observeVaulted()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Process-local by design: never persisted, so killing the app re-locks the vault.
    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    val configured: Boolean get() = vault.state().configured
    val lockoutSeconds: Long get() = vault.isLockedOut()
    val biometricEnabled: Boolean get() = vault.state().biometricEnabled

    fun setPin(pin: String) = viewModelScope.launch {
        when (val r = vault.setPin(pin)) {
            is VaultManager.Result.Ok -> {
                _unlocked.value = true
                _message.value = "Vault PIN set"
            }
            is VaultManager.Result.Error -> _message.value = r.message
            is VaultManager.Result.LockedOut -> _message.value = "Locked for ${r.secondsRemaining}s"
        }
    }

    fun verify(pin: String) = viewModelScope.launch {
        when (val r = vault.verify(pin)) {
            is VaultManager.Result.Ok -> _unlocked.value = true
            is VaultManager.Result.Error -> _message.value = r.message
            is VaultManager.Result.LockedOut -> _message.value = "Locked for ${r.secondsRemaining}s"
        }
    }

    fun onBiometricSuccess() {
        // Biometric success proves the user is present; the Keystore key gate is the PIN MAC,
        // so we still require the vault to have been configured.
        if (vault.state().configured) _unlocked.value = true
    }

    fun lock() {
        vault.lock()
        _unlocked.value = false
    }

    fun reset() = viewModelScope.launch {
        when (val r = vault.clear()) {
            is VaultManager.Result.Ok -> {
                _unlocked.value = false
                _message.value = "Vault reset"
            }
            is VaultManager.Result.Error -> _message.value = r.message
            else -> Unit
        }
    }

    fun removeFromVault(ids: List<Long>) = viewModelScope.launch {
        repository.setVaulted(ids, false)
        _message.value = "Moved ${ids.size} item(s) out of the vault"
    }

    fun consumeMessage() { _message.value = null }
}

/**
 * Vault screen. Two states: the gate (PIN / biometric) and, once unlocked, the vaulted items.
 * Nothing about the vault is shown before authentication — not even a count.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultScreen(
    onOpenMedia: (Long, List<Long>) -> Unit,
    viewModel: VaultViewModel = hiltViewModel(),
) {
    val unlocked by viewModel.unlocked.collectAsStateWithLifecycle()
    val items by viewModel.vaulted.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val colors = LocalVybeColors.current
    val context = LocalContext.current

    Scaffold(
        containerColor = colors.background,
        topBar = {
            TopAppBar(
                title = { Text("Private vault") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background),
                actions = {
                    if (unlocked) TextButton(onClick = viewModel::lock) { Text("Lock") }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (!unlocked) {
                VaultGate(
                    configured = viewModel.configured,
                    lockoutSeconds = viewModel.lockoutSeconds,
                    message = message,
                    onSubmit = { pin ->
                        if (viewModel.configured) viewModel.verify(pin) else viewModel.setPin(pin)
                    },
                    onBiometric = {
                        promptBiometric(context, onSuccess = viewModel::onBiometricSuccess) {
                            viewModel.consumeMessage()
                        }
                    },
                    onReset = viewModel::reset,
                )
            } else if (items.isEmpty()) {
                EmptyState(
                    title = "Vault is empty",
                    body = "Select items in the library and choose \"Move to vault\".",
                    icon = Icons.Outlined.Lock,
                )
            } else {
                val ids = items.map { it.id }
                LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                    items(items, key = { it.id }) { item ->
                        MediaRow(item) { onOpenMedia(item.id, ids) }
                    }
                    item {
                        TextButton(
                            onClick = { viewModel.removeFromVault(ids) },
                            modifier = Modifier.padding(16.dp),
                        ) { Text("Remove all from vault", color = colors.danger) }
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultGate(
    configured: Boolean,
    lockoutSeconds: Long,
    message: String?,
    onSubmit: (String) -> Unit,
    onBiometric: () -> Unit,
    onReset: () -> Unit,
) {
    val colors = LocalVybeColors.current
    var pin by remember { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Outlined.Lock, contentDescription = null, tint = colors.accent)
        Text(
            if (configured) "Enter your PIN" else "Create a vault PIN",
            style = LocalVybeTypography.current.title,
            color = colors.textPrimary,
        )
        Text(
            "Your PIN is never stored. It is checked against a key held in the Android " +
                "Keystore. There is no recovery — forgetting it means resetting the vault.",
            style = LocalVybeTypography.current.caption,
            color = colors.textTertiary,
        )
        OutlinedTextField(
            value = pin,
            onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pin = it },
            label = { Text("4–8 digit PIN") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.NumberPassword,
                imeAction = ImeAction.Done,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        message?.let { Text(it, color = colors.danger, style = LocalVybeTypography.current.body) }
        if (lockoutSeconds > 0) {
            Text(
                "Too many attempts — try again in ${lockoutSeconds}s",
                color = colors.danger,
                style = LocalVybeTypography.current.body,
            )
        }
        Button(
            enabled = pin.length >= 4 && lockoutSeconds <= 0,
            onClick = { onSubmit(pin) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (configured) "Unlock" else "Set PIN") }

        if (configured) {
            TextButton(onClick = onBiometric) { Text("Use biometrics", color = colors.accent) }
            TextButton(onClick = onReset) { Text("Reset vault", color = colors.danger) }
        }
    }
}

private fun promptBiometric(
    context: android.content.Context,
    onSuccess: () -> Unit,
    onError: () -> Unit,
) {
    val activity = context as? FragmentActivity ?: return onError()
    val manager = BiometricManager.from(context)
    val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK
    if (manager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
        return onError()
    }
    BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(context),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onError()
        },
    ).authenticate(
        BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock VYBE vault")
            .setNegativeButtonText("Use PIN")
            .setAllowedAuthenticators(authenticators)
            .build()
    )
}
