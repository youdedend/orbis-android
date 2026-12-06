package com.orbis.android.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.orbis.android.BuildConfig
import com.orbis.android.OrbisLogger
import com.orbis.android.R
import com.orbis.android.ui.components.AppleActionRow
import com.orbis.android.ui.components.AppleGroupedCard
import com.orbis.android.ui.components.AppleHairlineDivider
import com.orbis.android.ui.components.AppleSectionHeader
import com.orbis.android.ui.components.AppleSegmentedControl
import com.orbis.android.ui.components.AppleSquircleIcon
import com.orbis.android.ui.components.MetadataRow
import com.orbis.android.ui.components.PathPickerRow
import com.orbis.android.ui.theme.AppleColors
import com.orbis.android.ui.theme.ThemePreference
import com.orbis.android.viewmodel.OrbisUiState

@Composable
fun SettingsScreen(
    state: OrbisUiState,
    hasStoragePermission: Boolean,
    onRequestStoragePermission: () -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onPickDefaultOutputDir: () -> Unit
) {
    val context = LocalContext.current
    val currentLocales = AppCompatDelegate.getApplicationLocales()
    val currentLang = if (currentLocales.isEmpty) "system" else currentLocales.toLanguageTags()
    val langIndex = when {
        currentLang.startsWith("ar") -> 1
        currentLang.startsWith("en") -> 2
        else -> 0
    }

    var showLogDialog by remember { mutableStateOf(false) }
    var logText by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column {
                AppleSectionHeader(stringResource(R.string.settings_appearance))
                AppleGroupedCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppleSquircleIcon(Icons.Rounded.DarkMode, AppleColors.Indigo)
                            Spacer(Modifier.width(12.dp))
                            Text(stringResource(R.string.theme_label), style = MaterialTheme.typography.bodyMedium)
                        }
                        AppleSegmentedControl(
                            options = listOf(
                                stringResource(R.string.theme_system),
                                stringResource(R.string.theme_dark),
                                stringResource(R.string.theme_light)
                            ),
                            selectedIndex = state.themePreference.ordinal,
                            onSelect = { onThemeChange(ThemePreference.entries[it]) }
                        )
                    }
                    AppleHairlineDivider(insetStart = true)
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppleSquircleIcon(Icons.Rounded.Language, AppleColors.Blue)
                            Spacer(Modifier.width(12.dp))
                            Text(stringResource(R.string.language_label), style = MaterialTheme.typography.bodyMedium)
                        }
                        AppleSegmentedControl(
                            options = listOf(
                                stringResource(R.string.lang_system),
                                stringResource(R.string.lang_arabic),
                                stringResource(R.string.lang_english)
                            ),
                            selectedIndex = langIndex,
                            onSelect = { idx ->
                                val locales = when (idx) {
                                    1 -> LocaleListCompat.forLanguageTags("ar")
                                    2 -> LocaleListCompat.forLanguageTags("en")
                                    else -> LocaleListCompat.getEmptyLocaleList()
                                }
                                AppCompatDelegate.setApplicationLocales(locales)
                            }
                        )
                    }
                }
            }

            Column {
                AppleSectionHeader(stringResource(R.string.settings_storage))
                AppleGroupedCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppleSquircleIcon(
                            icon = Icons.Rounded.Security,
                            backgroundColor = if (hasStoragePermission) AppleColors.Green else AppleColors.Red
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.storage_permission_title),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = if (hasStoragePermission) {
                                    stringResource(R.string.storage_permission_granted)
                                } else {
                                    stringResource(R.string.storage_permission_missing)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hasStoragePermission) AppleColors.Green else AppleColors.Red
                            )
                        }
                        if (!hasStoragePermission) {
                            TextButton(onClick = onRequestStoragePermission) {
                                Text(stringResource(R.string.storage_permission_grant))
                            }
                        }
                    }
                    AppleHairlineDivider(insetStart = true)
                    PathPickerRow(
                        label = stringResource(R.string.default_output_dir),
                        path = state.defaultOutputDir,
                        iconColor = AppleColors.Orange,
                        onPickClick = onPickDefaultOutputDir
                    )
                    AppleHairlineDivider(insetStart = true)
                    AppleActionRow(
                        icon = Icons.Rounded.BugReport,
                        iconColor = AppleColors.Purple,
                        title = stringResource(R.string.view_logs),
                        subtitle = stringResource(R.string.view_logs_sub),
                        onClick = {
                            logText = OrbisLogger.readLog()
                            showLogDialog = true
                        }
                    )
                }
            }

            Column {
                AppleSectionHeader(stringResource(R.string.settings_about))
                AppleGroupedCard {
                    MetadataRow("Version", BuildConfig.VERSION_NAME, monospace = true)
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.about_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.license_info),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }

    if (showLogDialog) {
        AlertDialog(
            onDismissRequest = { showLogDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text(stringResource(R.string.view_logs)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = OrbisLogger.publicLogPath(),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 360.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp)
                        ) {
                            Text(
                                text = logText.ifBlank { stringResource(R.string.logs_empty) },
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Orbis Log", logText))
                    }
                ) {
                    Text(stringResource(R.string.copy_logs))
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            OrbisLogger.clearLog()
                            logText = ""
                        }
                    ) {
                        Text(stringResource(R.string.clear_logs), color = AppleColors.Red)
                    }
                    TextButton(onClick = { showLogDialog = false }) {
                        Text(stringResource(R.string.close))
                    }
                }
            }
        )
    }
}
