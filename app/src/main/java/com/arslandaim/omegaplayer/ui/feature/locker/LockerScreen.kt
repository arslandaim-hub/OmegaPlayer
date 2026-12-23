/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.ui.feature.locker

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.arslandaim.omegaplayer.R
import com.arslandaim.omegaplayer.data.LockedVideo
import com.arslandaim.omegaplayer.ui.common.EmptyMediaState
import com.arslandaim.omegaplayer.ui.common.OmegaTopBar
import com.arslandaim.omegaplayer.ui.common.OmegaTopBarAction
import com.arslandaim.omegaplayer.ui.common.OmegaTopBarLeading
import com.arslandaim.omegaplayer.ui.feature.library.components.VideoThumbnailBox
import com.arslandaim.omegaplayer.util.FormatUtils
import com.arslandaim.omegaplayer.util.findActivity
import com.arslandaim.omegaplayer.viewmodel.LockerViewModel
import com.arslandaim.omegaplayer.viewmodel.PinState
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

private val SECURITY_QUESTIONS = listOf(
    "What was the name of your first pet?",
    "In what city were you born?",
    "What is your favorite movie?",
    "What was the name of your first school?"
)

@Composable
fun LockerScreen(
    viewModel: LockerViewModel,
    onVideoClick: (String) -> Unit,
    onAudioClick: (String) -> Unit,
    bottomPadding: Dp,
    isFocused: Boolean
) {
    val pinState by viewModel.pinState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val lockedItems by viewModel.lockedVideos.collectAsState()
    val expandedFolder by viewModel.expandedFolder.collectAsState()

    LaunchedEffect(isFocused) {
        if (isFocused) {
            viewModel.checkLockerStatus()
        }
    }

    BackHandler(enabled = isFocused && pinState is PinState.Unlocked && expandedFolder != null) {
        viewModel.setExpandedFolder(null)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        when (pinState) {
            PinState.Loading -> {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            }
            PinState.NotSet -> {
                VaultSetupView(
                    bottomPadding = bottomPadding,
                    onComplete = { pin, question, answer ->
                        viewModel.setupLocker(pin, question, answer)
                    }
                )
            }
            PinState.Required -> {
                VaultUnlockView(
                    viewModel = viewModel,
                    biometricEnabled = settings?.isBiometricEnabled == true,
                    securityQuestion = settings?.securityQuestion.orEmpty(),
                    isFocused = isFocused,
                    bottomPadding = bottomPadding
                )
            }
            PinState.Unlocked -> {
                VaultContentView(
                    viewModel = viewModel,
                    lockedItems = lockedItems,
                    expandedFolder = expandedFolder,
                    bottomPadding = bottomPadding,
                    onVideoClick = onVideoClick,
                    onAudioClick = onAudioClick
                )
            }
        }
    }
}

@Composable
private fun VaultSetupView(
    bottomPadding: Dp,
    onComplete: (pin: String, question: String, answer: String) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var selectedQuestion by remember { mutableStateOf(SECURITY_QUESTIONS.first()) }
    var questionMenuOpen by remember { mutableStateOf(false) }
    var answer by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 24.dp, bottom = bottomPadding + 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            modifier = Modifier.size(68.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }

        Text(
            text = stringResource(R.string.setup_pin_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.setup_pin_sub),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        OutlinedTextField(
            value = pin,
            onValueChange = { input ->
                val digits = input.filter { it.isDigit() }.take(4)
                pin = digits
                errorText = null
            },
            label = { Text(stringResource(R.string.pin_label)) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = confirmPin,
            onValueChange = { input ->
                confirmPin = input.filter { it.isDigit() }.take(4)
                errorText = null
            },
            label = { Text(stringResource(R.string.confirm_pin)) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            isError = confirmPin.length == 4 && confirmPin != pin,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { questionMenuOpen = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = selectedQuestion,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            DropdownMenu(
                expanded = questionMenuOpen,
                onDismissRequest = { questionMenuOpen = false }
            ) {
                SECURITY_QUESTIONS.forEach { q ->
                    DropdownMenuItem(
                        text = { Text(q) },
                        onClick = {
                            selectedQuestion = q
                            questionMenuOpen = false
                        }
                    )
                }
            }
        }

        OutlinedTextField(
            value = answer,
            onValueChange = {
                answer = it
                errorText = null
            },
            label = { Text(stringResource(R.string.your_answer_label)) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        errorText?.let { err ->
            Text(
                text = err,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Button(
            onClick = {
                when {
                    pin.length != 4 -> errorText = "PIN must be 4 digits"
                    pin != confirmPin -> errorText = "PINs do not match"
                    answer.isBlank() -> errorText = "Please enter a recovery answer"
                    else -> onComplete(pin, selectedQuestion, answer)
                }
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text(
                text = "Create Private Vault",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun VaultUnlockView(
    viewModel: LockerViewModel,
    biometricEnabled: Boolean,
    securityQuestion: String,
    isFocused: Boolean,
    bottomPadding: Dp
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var enteredPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }
    var showForgotDialog by remember { mutableStateOf(false) }
    val shakeOffset = remember { Animatable(0f) }

    val canUseBiometric = remember(context, biometricEnabled) {
        if (!biometricEnabled) false
        else BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    val lockerTitleStr = stringResource(R.string.locker_title)
    val useFingerprintStr = stringResource(R.string.use_fingerprint)
    val cancelStr = stringResource(R.string.action_cancel)

    fun launchBiometricPrompt() {
        val activity = context.findActivity() as? FragmentActivity ?: return
        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    viewModel.unlockWithBiometric()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(lockerTitleStr)
            .setSubtitle(useFingerprintStr)
            .setNegativeButtonText(cancelStr)
            .build()
        prompt.authenticate(info)
    }

    LaunchedEffect(isFocused, canUseBiometric) {
        if (isFocused && canUseBiometric) {
            launchBiometricPrompt()
        }
    }

    fun onDigitPressed(digit: String) {
        if (enteredPin.length >= 4) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        pinError = false
        val next = enteredPin + digit
        enteredPin = next
        if (next.length == 4) {
            scope.launch {
                val ok = viewModel.verifyPin(next)
                if (!ok) {
                    pinError = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    for (dx in listOf(-18f, 18f, -12f, 12f, 0f)) {
                        shakeOffset.animateTo(dx, animationSpec = tween(45))
                    }
                    enteredPin = ""
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = bottomPadding)
    ) {
        val availWidth = maxWidth
        val availHeight = maxHeight
        val isShort = availHeight < 580.dp
        val isNarrow = availWidth < 340.dp
        val keySize = ((availWidth - 96.dp) / 3f)
            .coerceIn(52.dp, if (isShort) 58.dp else 68.dp)
        val keyHSpacing = if (isNarrow) 14.dp else 22.dp
        val keyVSpacing = if (isShort) 8.dp else 12.dp
        val badgeSize = if (isShort) 48.dp else 60.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (isNarrow) 16.dp else 24.dp)
                .padding(top = if (isShort) 14.dp else 28.dp, bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isShort) 16.dp else 24.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    modifier = Modifier.size(badgeSize),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(if (isShort) 24.dp else 28.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(if (isShort) 10.dp else 14.dp))
                Text(
                    text = stringResource(R.string.enter_pin_title),
                    style = if (isShort) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (pinError) "Incorrect PIN. Try again." else stringResource(R.string.enter_pin_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (pinError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(if (isShort) 14.dp else 22.dp))

                // 4 PIN Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                ) {
                    repeat(4) { idx ->
                        val filled = idx < enteredPin.length
                        Box(
                            modifier = Modifier
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        pinError -> MaterialTheme.colorScheme.error
                                        filled -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                    }
                                )
                        )
                    }
                }
            }

            // Responsive Numeric Keypad
            Column(
                verticalArrangement = Arrangement.spacedBy(keyVSpacing),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9")
                )
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(keyHSpacing)) {
                        row.forEach { d ->
                            KeypadCircleButton(
                                label = d,
                                size = keySize,
                                onClick = { onDigitPressed(d) }
                            )
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(keyHSpacing),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canUseBiometric) {
                        Surface(
                            onClick = { launchBiometricPrompt() },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.size(keySize)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Fingerprint,
                                    contentDescription = stringResource(R.string.use_fingerprint),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.size(keySize))
                    }

                    KeypadCircleButton(
                        label = "0",
                        size = keySize,
                        onClick = { onDigitPressed("0") }
                    )

                    Surface(
                        onClick = {
                            if (enteredPin.isNotEmpty()) {
                                enteredPin = enteredPin.dropLast(1)
                            }
                        },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(keySize)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "Backspace",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                TextButton(onClick = { showForgotDialog = true }) {
                    Text(stringResource(R.string.forgot_pin))
                }
            }
        }
    }

    if (showForgotDialog) {
        ForgotPinResetDialog(
            securityQuestion = securityQuestion,
            onVerifyAnswer = { viewModel.verifySecurityAnswer(it) },
            onUpdatePin = { viewModel.updatePin(it) },
            onDismiss = { showForgotDialog = false }
        )
    }
}

@Composable
private fun KeypadCircleButton(
    label: String,
    size: Dp,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = if (size < 58.dp) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ForgotPinResetDialog(
    securityQuestion: String,
    onVerifyAnswer: suspend (String) -> Boolean,
    onUpdatePin: suspend (String) -> Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val incorrectAnswerText = stringResource(R.string.incorrect_answer)
    val pinsDontMatchText = stringResource(R.string.pins_dont_match)
    var step by remember { mutableStateOf(0) }
    var answer by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (step == 0) stringResource(R.string.verify_identity)
                else stringResource(R.string.reset_pin)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (step == 0) {
                    Text(
                        text = securityQuestion.ifBlank { stringResource(R.string.security_question_prompt) },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    OutlinedTextField(
                        value = answer,
                        onValueChange = {
                            answer = it
                            errorMsg = null
                        },
                        label = { Text(stringResource(R.string.security_answer_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = {
                            newPin = it.filter { c -> c.isDigit() }.take(4)
                            errorMsg = null
                        },
                        label = { Text(stringResource(R.string.pin_label)) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = {
                            confirmPin = it.filter { c -> c.isDigit() }.take(4)
                            errorMsg = null
                        },
                        label = { Text(stringResource(R.string.confirm_pin)) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                errorMsg?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                scope.launch {
                    if (step == 0) {
                        if (onVerifyAnswer(answer)) {
                            step = 1
                            errorMsg = null
                        } else {
                            errorMsg = incorrectAnswerText
                        }
                    } else {
                        when {
                            newPin.length != 4 -> errorMsg = "PIN must be 4 digits"
                            newPin != confirmPin -> errorMsg = pinsDontMatchText
                            else -> {
                                if (onUpdatePin(newPin)) {
                                    Toast.makeText(context, R.string.toast_pin_updated, Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                }
                            }
                        }
                    }
                }
            }) {
                Text(if (step == 0) stringResource(R.string.action_verify) else stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun VaultContentView(
    viewModel: LockerViewModel,
    lockedItems: List<LockedVideo>,
    expandedFolder: String?,
    bottomPadding: Dp,
    onVideoClick: (String) -> Unit,
    onAudioClick: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var confirmUnlockItem by remember { mutableStateOf<LockedVideo?>(null) }
    var confirmUnlockFolder by remember { mutableStateOf<Pair<String, List<LockedVideo>>?>(null) }

    val grouped = remember(lockedItems) {
        lockedItems.groupBy { it.originFolderName?.takeIf { n -> n.isNotBlank() } ?: "Private" }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OmegaTopBar(
            title = expandedFolder ?: stringResource(R.string.locker_title),
            subtitle = if (expandedFolder != null) {
                "${grouped[expandedFolder]?.size ?: 0} protected file(s)"
            } else {
                "${lockedItems.size} protected file(s)"
            },
            leading = if (expandedFolder != null) {
                OmegaTopBarLeading.Back { viewModel.setExpandedFolder(null) }
            } else {
                OmegaTopBarLeading.BadgeIcon(icon = Icons.Default.Shield)
            },
            actions = listOf(
                OmegaTopBarAction(
                    icon = Icons.Default.Lock,
                    label = "Lock Vault",
                    highlighted = true,
                    onClick = { viewModel.lock() }
                )
            )
        )

        if (lockedItems.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                EmptyMediaState(
                    icon = Icons.Default.Shield,
                    title = stringResource(R.string.locker_empty),
                    subtitle = "Move sensitive videos or audio from your library into Private Vault to hide them behind your PIN."
                )
            }
        } else if (expandedFolder == null) {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = bottomPadding + 16.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(grouped.entries.toList(), key = { it.key }) { (folderName, itemsInFolder) ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { viewModel.setExpandedFolder(folderName) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier.size(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Folder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folderName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.items_count, itemsInFolder.size),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = {
                                confirmUnlockFolder = folderName to itemsInFolder
                            }) {
                                Icon(
                                    imageVector = Icons.Default.LockOpen,
                                    contentDescription = stringResource(R.string.unlock_file),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val folderItems = grouped[expandedFolder].orEmpty()
            if (folderItems.isEmpty()) {
                LaunchedEffect(Unit) { viewModel.setExpandedFolder(null) }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = bottomPadding + 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(folderItems, key = { it.id }) { item ->
                        val fileUri = remember(item.lockerPath) { Uri.fromFile(File(item.lockerPath)) }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    val uriStr = fileUri.toString()
                                    if (item.isAudio) onAudioClick(uriStr) else onVideoClick(uriStr)
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (item.isAudio) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.secondaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.MusicNote,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                } else {
                                    VideoThumbnailBox(
                                        uri = fileUri,
                                        cacheKeyId = item.id.toLong() + 1_000_000L,
                                        durationMs = item.duration,
                                        modifier = Modifier
                                            .width(108.dp)
                                            .aspectRatio(16f / 9f)
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.duration > 0L) {
                                        Text(
                                            text = FormatUtils.formatDuration(item.duration),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                IconButton(onClick = { confirmUnlockItem = item }) {
                                    Icon(
                                        imageVector = Icons.Default.LockOpen,
                                        contentDescription = stringResource(R.string.unlock_file),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    confirmUnlockItem?.let { item ->
        AlertDialog(
            onDismissRequest = { confirmUnlockItem = null },
            title = { Text(stringResource(R.string.unlock_file)) },
            text = { Text(stringResource(R.string.unlock_confirm_msg, item.name)) },
            confirmButton = {
                TextButton(onClick = {
                    val target = item
                    confirmUnlockItem = null
                    scope.launch {
                        val ok = viewModel.unlockItem(context, target)
                        Toast.makeText(
                            context,
                            if (ok) "Restored to gallery" else "Could not restore file",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmUnlockItem = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    confirmUnlockFolder?.let { (name, items) ->
        AlertDialog(
            onDismissRequest = { confirmUnlockFolder = null },
            title = { Text(stringResource(R.string.unlock_file)) },
            text = { Text(stringResource(R.string.unlock_folder_confirm_msg, items.size, name)) },
            confirmButton = {
                TextButton(onClick = {
                    val list = items
                    confirmUnlockFolder = null
                    scope.launch {
                        val count = viewModel.unlockFolderItems(context, list)
                        Toast.makeText(
                            context,
                            "Restored $count of ${list.size} file(s)",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmUnlockFolder = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
