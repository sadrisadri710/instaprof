package com.profins.feature.settings

import android.os.Build
import android.widget.Toast
import coil3.SingletonImageLoader
import androidx.annotation.Keep
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.profins.core.designsystem.component.AccountAvatar
import com.profins.core.designsystem.component.ProfinsCard
import com.profins.core.designsystem.theme.Spacing
import com.profins.core.domain.model.SessionState
import com.profins.core.domain.model.MagnetInterval
import com.profins.core.domain.model.ThemeMode

/** Rota argümanı: küçültülmüş sürümde adı korunmalı (navigasyon sınıfı adıyla bulur). */
@Keep
enum class LegalDocument(@StringRes val title: Int, @StringRes val body: Int) {
    PRIVACY(R.string.settings_privacy_policy, R.string.legal_privacy_body),
    TERMS(R.string.settings_terms, R.string.legal_terms_body),
}

@Composable
fun SettingsEntry(
    appVersion: String,
    contentPadding: PaddingValues,
    onConnectClick: () -> Unit,
    onOpenLegal: (LegalDocument) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clearedMessage = stringResource(R.string.settings_cleared)
    LaunchedEffect(viewModel) {
        viewModel.dataCleared.collect {
            // Görsel önbelleğinde profil ve gönderi küçük resimleri kalmasın.
            SingletonImageLoader.get(context).let { loader ->
                loader.memoryCache?.clear()
                loader.diskCache?.clear()
            }
            Toast.makeText(context, clearedMessage, Toast.LENGTH_SHORT).show()
        }
    }
    SettingsScreen(
        state = state,
        appVersion = appVersion,
        contentPadding = contentPadding,
        onThemeChange = viewModel::setTheme,
        onDynamicColorChange = viewModel::setDynamicColor,
        onWifiOnlyChange = viewModel::setWifiOnly,
        onMagnetIntervalChange = viewModel::setMagnetInterval,
        onStoryArchiveChange = viewModel::setStoryArchive,
        onConnectClick = onConnectClick,
        onSignOut = viewModel::signOut,
        onDeleteAll = viewModel::deleteAllData,
        onOpenLegal = onOpenLegal,
    )
}

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    appVersion: String,
    contentPadding: PaddingValues,
    onThemeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onWifiOnlyChange: (Boolean) -> Unit = {},
    onMagnetIntervalChange: (MagnetInterval) -> Unit = {},
    onStoryArchiveChange: (Boolean) -> Unit = {},
    onConnectClick: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAll: (deleteFiles: Boolean) -> Unit,
    onOpenLegal: (LegalDocument) -> Unit,
) {
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var deleteFiles by rememberSaveable { mutableStateOf(false) }
    val itemColors = ListItemDefaults.colors(containerColor = Color.Transparent)

    Column(
        Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.lg),
    ) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)

        SectionTitle(R.string.settings_account)
        ProfinsCard(Modifier.fillMaxWidth()) {
            when (val session = state.session) {
                is SessionState.SignedIn -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AccountAvatar(session.account.profilePictureUrl, session.account.username)
                        Spacer(Modifier.width(Spacing.md))
                        Column(Modifier.weight(1f)) {
                            Text("@${session.account.username}", style = MaterialTheme.typography.titleMedium)
                            session.account.facebookPageName?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        OutlinedButton(onClick = onSignOut, modifier = Modifier.testTag("signOut")) {
                            Text(stringResource(R.string.settings_sign_out))
                        }
                    }
                }
                else -> {
                    Text(stringResource(R.string.settings_not_connected), style = MaterialTheme.typography.bodyLarge)
                    TextButton(onClick = onConnectClick) { Text(stringResource(R.string.settings_connect)) }
                }
            }
        }

        SectionTitle(R.string.settings_appearance)
        ProfinsCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = Spacing.sm)) {
            Column(Modifier.selectableGroup()) {
                ThemeMode.entries.forEach { mode ->
                    val selected = state.preferences.themeMode == mode
                    ListItem(
                        headlineContent = { Text(stringResource(mode.label())) },
                        leadingContent = { RadioButton(selected = selected, onClick = null) },
                        colors = itemColors,
                        modifier = Modifier
                            .selectable(selected = selected, role = Role.RadioButton) { onThemeChange(mode) }
                            .testTag("theme_${mode.name}"),
                    )
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    HorizontalDivider(Modifier.padding(horizontal = Spacing.lg))
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.settings_dynamic_color)) },
                        supportingContent = { Text(stringResource(R.string.settings_dynamic_color_desc)) },
                        trailingContent = {
                            Switch(checked = state.preferences.dynamicColor, onCheckedChange = onDynamicColorChange)
                        },
                        colors = itemColors,
                    )
                }
            }
        }

        SectionTitle(R.string.settings_downloads)
        ProfinsCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = Spacing.sm)) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_wifi_only)) },
                supportingContent = { Text(stringResource(R.string.settings_wifi_only_desc)) },
                trailingContent = {
                    Switch(
                        checked = state.preferences.downloadOnWifiOnly,
                        onCheckedChange = onWifiOnlyChange,
                        modifier = Modifier.testTag("wifiOnly"),
                    )
                },
                colors = itemColors,
            )
        }

        SectionTitle(R.string.settings_magnet)
        ProfinsCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = Spacing.sm)) {
            Text(
                stringResource(R.string.settings_magnet_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            )
            Column(Modifier.selectableGroup()) {
                MagnetInterval.entries.forEach { interval ->
                    val selected = state.preferences.magnetInterval == interval
                    ListItem(
                        headlineContent = { Text(intervalLabel(interval)) },
                        leadingContent = { RadioButton(selected = selected, onClick = null) },
                        colors = itemColors,
                        modifier = Modifier
                            .selectable(selected = selected, role = Role.RadioButton) { onMagnetIntervalChange(interval) }
                            .testTag("magnet_${interval.name}"),
                    )
                }
            }
            HorizontalDivider(Modifier.padding(horizontal = Spacing.lg))
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_story_archive)) },
                supportingContent = { Text(stringResource(R.string.settings_story_archive_desc)) },
                trailingContent = {
                    Switch(
                        checked = state.preferences.storyArchiveEnabled,
                        onCheckedChange = onStoryArchiveChange,
                        modifier = Modifier.testTag("storyArchive"),
                    )
                },
                colors = itemColors,
            )
        }

        SectionTitle(R.string.settings_privacy)
        ProfinsCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = Spacing.sm)) {
            LegalDocument.entries.forEach { doc ->
                ListItem(
                    headlineContent = { Text(stringResource(doc.title)) },
                    trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null) },
                    colors = itemColors,
                    modifier = Modifier.selectable(selected = false, role = Role.Button) { onOpenLegal(doc) },
                )
            }
            HorizontalDivider(Modifier.padding(horizontal = Spacing.lg))
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_clear_all), color = MaterialTheme.colorScheme.error) },
                supportingContent = { Text(stringResource(R.string.settings_clear_all_desc)) },
                colors = itemColors,
                modifier = Modifier
                    .selectable(selected = false, role = Role.Button) { confirmDelete = true }
                    .testTag("clearAll"),
            )
        }

        SectionTitle(R.string.settings_about)
        Text(
            stringResource(R.string.settings_version, appVersion),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.settings_clear_all_confirm_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.settings_clear_all_confirm_body))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = Spacing.md)
                            .toggleable(value = deleteFiles, role = Role.Checkbox) { deleteFiles = it }
                            .testTag("deleteFiles"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = deleteFiles, onCheckedChange = null)
                        Spacer(Modifier.width(Spacing.sm))
                        Text(stringResource(R.string.settings_clear_all_files), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDeleteAll(deleteFiles) }, modifier = Modifier.testTag("confirmDelete")) {
                    Text(stringResource(R.string.settings_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.settings_cancel)) } },
        )
    }
}

@Composable
private fun intervalLabel(interval: MagnetInterval): String =
    if (interval == MagnetInterval.OFF) stringResource(R.string.settings_magnet_off)
    else pluralStringResource(R.plurals.settings_magnet_every, interval.hours, interval.hours)

@Composable
private fun SectionTitle(@StringRes title: Int) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = Spacing.xl, bottom = Spacing.sm),
    )
}

@StringRes
private fun ThemeMode.label(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.settings_theme_system
    ThemeMode.LIGHT -> R.string.settings_theme_light
    ThemeMode.DARK -> R.string.settings_theme_dark
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LegalScreen(document: LegalDocument, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(document.title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.settings_back))
                    }
                },
            )
        },
    ) { padding ->
        Text(
            stringResource(document.body),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.screenHorizontal, vertical = Spacing.lg),
        )
    }
}
