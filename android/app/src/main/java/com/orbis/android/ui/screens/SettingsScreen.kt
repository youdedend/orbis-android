package com.orbis.android.ui.screens

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.orbis.android.BuildConfig
import com.orbis.android.R
import com.orbis.android.ui.components.MetadataRow
import com.orbis.android.ui.components.PathPickerField
import com.orbis.android.ui.components.SectionCard
import com.orbis.android.ui.theme.ThemePreference
import com.orbis.android.viewmodel.OrbisUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: OrbisUiState,
    hasStoragePermission: Boolean,
    onRequestStoragePermission: () -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onPickDefaultOutputDir: () -> Unit
) {
    val currentLocales = AppCompatDelegate.getApplicationLocales()
    val currentLang = if (currentLocales.isEmpty) "system" else currentLocales.toLanguageTags()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SectionCard(title = stringResource(R.string.settings_appearance), icon = Icons.Rounded.Palette) {
            Text(
                text = stringResource(R.string.theme_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.themePreference == ThemePreference.SYSTEM,
                    onClick = { onThemeChange(ThemePreference.SYSTEM) },
                    label = { Text(stringResource(R.string.theme_system)) }
                )
                FilterChip(
                    selected = state.themePreference == ThemePreference.DARK,
                    onClick = { onThemeChange(ThemePreference.DARK) },
                    label = { Text(stringResource(R.string.theme_dark)) }
                )
                FilterChip(
                    selected = state.themePreference == ThemePreference.LIGHT,
                    onClick = { onThemeChange(ThemePreference.LIGHT) },
                    label = { Text(stringResource(R.string.theme_light)) }
                )
            }

            HorizontalDivider(Modifier.padding(vertical = 12.dp))

            Text(
                text = stringResource(R.string.language_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = currentLang == "system",
                    onClick = { AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList()) },
                    label = { Text(stringResource(R.string.lang_system)) }
                )
                FilterChip(
                    selected = currentLang.startsWith("ar"),
                    onClick = { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar")) },
                    label = { Text(stringResource(R.string.lang_arabic)) }
                )
                FilterChip(
                    selected = currentLang.startsWith("en"),
                    onClick = { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en")) },
                    label = { Text(stringResource(R.string.lang_english)) }
                )
            }
        }

        SectionCard(title = stringResource(R.string.settings_storage), icon = Icons.Rounded.Folder) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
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
                        color = if (hasStoragePermission) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                }
                if (!hasStoragePermission) {
                    OutlinedButton(onClick = onRequestStoragePermission) {
                        Text(stringResource(R.string.storage_permission_grant))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            PathPickerField(
                label = stringResource(R.string.default_output_dir),
                path = state.defaultOutputDir,
                onPickClick = onPickDefaultOutputDir
            )
        }

        SectionCard(title = stringResource(R.string.settings_about), icon = Icons.Rounded.Info) {
            MetadataRow("Version", BuildConfig.VERSION_NAME, monospace = true)
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.about_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.license_info),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(Modifier.height(16.dp))
    }
}
