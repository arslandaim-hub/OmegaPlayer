/*
 * OmegaPlayer Project Original (2026)
 * arslandaim-hub (GitHub.com/arslandaim-hub)
 * Licenced Under GPL-3.0+
*/

package com.arslandaim.omegaplayer.ui.feature.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.arslandaim.omegaplayer.R
import com.arslandaim.omegaplayer.data.AppTheme
import com.arslandaim.omegaplayer.ui.common.OmegaTopBar
import com.arslandaim.omegaplayer.ui.common.OmegaTopBarLeading
import com.arslandaim.omegaplayer.ui.feature.library.components.StorageBreakdownCard
import com.arslandaim.omegaplayer.viewmodel.LockerViewModel
import com.arslandaim.omegaplayer.viewmodel.StorageViewModel
import com.arslandaim.omegaplayer.viewmodel.ThemeViewModel
import com.arslandaim.omegaplayer.viewmodel.VideoViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    lockerViewModel: LockerViewModel,
    themeViewModel: ThemeViewModel,
    videoViewModel: VideoViewModel,
    storageViewModel: StorageViewModel,
    onOpenVault: () -> Unit,
    onOpenHistory: () -> Unit,
    bottomPadding: Dp
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    val currentTheme by themeViewModel.theme.collectAsState()
    val dynamicColor by themeViewModel.dynamicColor.collectAsState()
    val playbackPrefs by themeViewModel.playbackPreferences.collectAsState()
    val autoUpdateEnabled by themeViewModel.autoUpdateEnabled.collectAsState()
    val isHistoryPaused by videoViewModel.isHistoryPaused.collectAsState()
    val lockerSettings by lockerViewModel.settings.collectAsState()
    val videos by videoViewModel.videos.collectAsState()
    val storageStats by storageViewModel.storageStats.collectAsState()

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        themeViewModel.setAutoUpdateEnabled(context, true)
    }

    var showChangePinDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    val appVersionName = remember(context) {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "2.0.0"
        } catch (_: Exception) {
            "2.0.0"
        }
    }
    var canManageMedia by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaStore.canManageMedia(context) else true
        )
    }

    LaunchedEffect(videos) {
        storageViewModel.updateStorageStats(videos, emptyList())
    }

    // Refresh MANAGE_MEDIA status when returning from System Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                canManageMedia = MediaStore.canManageMedia(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val biometricSupported = remember(context) {
        BiometricManager.from(context).canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        OmegaTopBar(
            title = stringResource(R.string.settings_title),
            subtitle = "Playback, theme & privacy",
            leading = OmegaTopBarLeading.BadgeIcon(icon = Icons.Default.Settings),
            trailingBadgeText = "v$appVersionName"
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 14.dp,
                bottom = bottomPadding + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Appearance
            item {
                SettingsSection(title = stringResource(R.string.section_appearance)) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SettingsIconBadge(Icons.Default.Palette)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.app_theme),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val themeOptions = listOf(
                                AppTheme.SYSTEM to stringResource(R.string.theme_system),
                                AppTheme.DARK to stringResource(R.string.theme_dark),
                                AppTheme.LIGHT to stringResource(R.string.theme_light)
                            )
                            themeOptions.forEach { (mode, label) ->
                                FilterChip(
                                    selected = currentTheme == mode,
                                    onClick = { themeViewModel.setTheme(mode) },
                                    label = {
                                        Text(
                                            text = label,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                )
                            }
                        }
                    }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SettingsDivider()
                    SettingsSwitchRow(
                        icon = Icons.Default.Palette,
                        title = stringResource(R.string.dynamic_color),
                        subtitle = stringResource(R.string.dynamic_color_sub),
                        checked = dynamicColor,
                        onCheckedChange = { themeViewModel.setDynamicColor(it) }
                    )
                }
            }
        }

        // Video Playback
        item {
            SettingsSection(title = stringResource(R.string.section_playback)) {
                SettingsSwitchRow(
                    icon = Icons.Default.Replay,
                    title = stringResource(R.string.auto_resume_title),
                    subtitle = stringResource(R.string.auto_resume_sub),
                    checked = playbackPrefs.autoResume,
                    onCheckedChange = { themeViewModel.setAutoResume(it) }
                )
                SettingsDivider()
                SettingsSwitchRow(
                    icon = Icons.Default.SkipNext,
                    title = stringResource(R.string.auto_play_next_title),
                    subtitle = stringResource(R.string.auto_play_next_sub),
                    checked = playbackPrefs.autoPlayNext,
                    onCheckedChange = { themeViewModel.setAutoPlayNext(it) }
                )
                SettingsDivider()
                SettingsSwitchRow(
                    icon = Icons.Default.PictureInPictureAlt,
                    title = stringResource(R.string.auto_pip_title),
                    subtitle = stringResource(R.string.auto_pip_sub),
                    checked = playbackPrefs.autoPipEnabled,
                    onCheckedChange = { themeViewModel.setAutoPip(it) }
                )
                SettingsDivider()
                SettingsSwitchRow(
                    icon = Icons.Default.Memory,
                    title = stringResource(R.string.decoder_pref_title),
                    subtitle = stringResource(R.string.decoder_pref_sub),
                    checked = playbackPrefs.preferSoftwareDecoder,
                    onCheckedChange = { preferSw ->
                        videoViewModel.setPreferSoftwareDecoder(preferSw)
                    }
                )
                SettingsDivider()
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SettingsIconBadge(Icons.Default.FastForward)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.seek_step_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(5, 10, 15, 30).forEach { sec ->
                            FilterChip(
                                selected = playbackPrefs.seekStepSeconds == sec,
                                onClick = { themeViewModel.setSeekStepSeconds(sec) },
                                label = {
                                    Text(
                                        text = "${sec}s",
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        // History & Privacy
        item {
            SettingsSection(title = stringResource(R.string.section_privacy)) {
                SettingsSwitchRow(
                    icon = Icons.Default.History,
                    title = stringResource(R.string.watch_history_setting),
                    subtitle = if (isHistoryPaused) stringResource(R.string.history_paused_sub)
                    else stringResource(R.string.history_active_sub),
                    checked = !isHistoryPaused,
                    onCheckedChange = { record -> videoViewModel.toggleHistoryPause(!record) }
                )
                SettingsDivider()
                SettingsActionRow(
                    icon = Icons.Default.PlayCircleOutline,
                    title = stringResource(R.string.watch_history),
                    subtitle = "Browse or clear recently played items",
                    onClick = onOpenHistory
                )
            }
        }

        // Private Vault Security
        item {
            SettingsSection(title = stringResource(R.string.section_security)) {
                SettingsActionRow(
                    icon = Icons.Default.Lock,
                    title = stringResource(R.string.change_locker_pin),
                    subtitle = stringResource(R.string.change_pin_sub),
                    onClick = {
                        if (lockerSettings == null) {
                            Toast.makeText(context, R.string.toast_setup_pin_first, Toast.LENGTH_SHORT).show()
                            onOpenVault()
                        } else {
                            showChangePinDialog = true
                        }
                    }
                )
                SettingsDivider()
                SettingsSwitchRow(
                    icon = Icons.Default.Fingerprint,
                    title = stringResource(R.string.fingerprint_unlock),
                    subtitle = if (biometricSupported) stringResource(R.string.biometric_supported_sub)
                    else stringResource(R.string.biometric_unsupported_sub),
                    checked = lockerSettings?.isBiometricEnabled == true,
                    enabled = biometricSupported && lockerSettings != null,
                    onCheckedChange = { enabled ->
                        scope.launch {
                            if (lockerViewModel.updateBiometricEnabled(enabled)) {
                                Toast.makeText(context, R.string.toast_biometric_updated, Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, R.string.toast_setup_pin_first, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                )
            }
        }

        // Storage & Permissions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.section_storage),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 4.dp)
                )
                if (storageStats.totalBytes > 0L) {
                    StorageBreakdownCard(stats = storageStats)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ) {
                        SettingsActionRow(
                            icon = if (canManageMedia) Icons.Default.Security else Icons.Default.Storage,
                            title = stringResource(R.string.auto_locking),
                            subtitle = if (canManageMedia) "Granted — 1-tap Vault moves active"
                            else stringResource(R.string.media_mgmt_permission),
                            onClick = {
                                try {
                                    val intent = Intent(Settings.ACTION_REQUEST_MANAGE_MEDIA).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                    }
                                    context.startActivity(intent)
                                } catch (_: ActivityNotFoundException) {
                                    Toast.makeText(context, "Not supported on this device", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }
                }
            }
        }

        // About & Updates
        item {
            SettingsSection(title = stringResource(R.string.section_about)) {
                SettingsSwitchRow(
                    icon = Icons.Default.SystemUpdate,
                    title = stringResource(R.string.auto_update_title),
                    subtitle = stringResource(R.string.auto_update_sub),
                    checked = autoUpdateEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!granted) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                themeViewModel.setAutoUpdateEnabled(context, true)
                            }
                        } else {
                            themeViewModel.setAutoUpdateEnabled(context, enabled)
                        }
                    }
                )
                SettingsDivider()
                SettingsActionRow(
                    icon = Icons.Default.Info,
                    title = stringResource(R.string.about_developer),
                    subtitle = stringResource(R.string.version_format, appVersionName),
                    onClick = { showAboutDialog = true }
                )
                SettingsDivider()
                SettingsActionRow(
                    icon = Icons.Default.Code,
                    title = stringResource(R.string.view_source_code),
                    subtitle = stringResource(R.string.view_source_sub),
                    onClick = {
                        try {
                            val intent = Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://github.com/arslandaim-hub/OmegaPlayer")
                            )
                            context.startActivity(intent)
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(context, "No browser installed", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }
        }
    }

    if (showChangePinDialog) {
        ChangePinFlowDialog(
            securityQuestion = lockerSettings?.securityQuestion.orEmpty(),
            onVerifyAnswer = { lockerViewModel.verifySecurityAnswer(it) },
            onUpdatePin = { lockerViewModel.updatePin(it) },
            onDismiss = { showChangePinDialog = false }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            icon = { Icon(Icons.Default.Info, contentDescription = null) },
            title = { Text(stringResource(R.string.app_name)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.version_format, appVersionName),
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(stringResource(R.string.developer_info))
                    Text(
                        text = "Open-source offline cinema video & audio player licensed under GPL-3.0+.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 4.dp)
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsIconBadge(icon: ImageVector) {
    Surface(
        modifier = Modifier.size(38.dp),
        shape = RoundedCornerShape(11.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 14.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconBadge(icon)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsIconBadge(icon)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ChangePinFlowDialog(
    securityQuestion: String,
    onVerifyAnswer: suspend (String) -> Boolean,
    onUpdatePin: suspend (String) -> Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val incorrectAnswerText = stringResource(R.string.incorrect_answer)
    val pinsDontMatchText = stringResource(R.string.pins_dont_match)
    var verified by remember { mutableStateOf(false) }
    var answer by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (!verified) stringResource(R.string.verify_identity)
                else stringResource(R.string.new_security_pin)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!verified) {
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
                    Text(
                        text = stringResource(R.string.enter_new_pin_prompt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                    if (!verified) {
                        if (onVerifyAnswer(answer)) {
                            verified = true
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
                Text(if (!verified) stringResource(R.string.action_verify) else stringResource(R.string.action_update))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
