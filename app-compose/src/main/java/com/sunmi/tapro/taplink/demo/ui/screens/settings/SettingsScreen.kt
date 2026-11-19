package com.sunmi.tapro.taplink.demo.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sunmi.tapro.taplink.demo.model.MessageAction
import com.sunmi.tapro.taplink.demo.ui.components.MessageCard
import com.sunmi.tapro.taplink.demo.ui.screens.settings.table.SettingsTableScreen
import com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme
import com.sunmi.tapro.taplink.demo.ui.theme.brandEmphasis
import com.sunmi.tapro.taplink.demo.ui.utils.rememberDebouncedClick
import com.sunmi.tapro.taplink.demo.ui.utils.rememberScreenConfig

// Settings page sections
internal enum class SettingsSection {
    CONNECTION,
    PROFILE,
    TIP,
    TAX,
    SURCHARGE,
    PARAMETERS,
    DIAGNOSTICS,
    SAF
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToSaf: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModelFactory(
            context.applicationContext as android.app.Application
        )
    )
    val state by viewModel.state.collectAsState()
    val screenConfig = rememberScreenConfig()

    LaunchedEffect(state.shouldNavigateBack) {
        if (state.shouldNavigateBack) {
            viewModel.handleIntent(SettingsIntent.NavigationConsumed)
            onNavigateBack()
        }
    }

    // Landscape: track which section is open in the right panel
    var selectedSection by remember { mutableStateOf(SettingsSection.CONNECTION) }
    // Portrait starts with a category list and opens one configuration section at a time.
    var portraitSelectedSection by remember { mutableStateOf<SettingsSection?>(null) }
    val isPortraitDetail = !screenConfig.isLandscape && portraitSelectedSection != null

    val onIntent: (SettingsIntent) -> Unit = { viewModel.handleIntent(it) }
    // SAF has its own full-screen configuration/management surface. Selecting
    // SAF from either settings layout opens it immediately instead of showing
    // an extra shortcut card first.
    val selectSection: (SettingsSection) -> Unit = { section ->
        if (section == SettingsSection.SAF) onNavigateToSaf() else selectedSection = section
    }
    val selectPortraitSection: (SettingsSection) -> Unit = { section ->
        if (section == SettingsSection.SAF) onNavigateToSaf() else portraitSelectedSection = section
    }
    val onNavigateUp = {
        if (isPortraitDetail) {
            portraitSelectedSection = null
        } else {
            onNavigateBack()
        }
    }

    BackHandler(enabled = isPortraitDetail) {
        portraitSelectedSection = null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (isPortraitDetail) getSectionName(requireNotNull(portraitSelectedSection)) else "Settings")
                },
                navigationIcon = {
                    IconButton(onClick = rememberDebouncedClick(onClick = onNavigateUp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (screenConfig.isLandscape) {
                SettingsTableScreen(
                    sectionTitle = getSectionName(selectedSection),
                    sidebar = {
                        SettingsCategorySidebar(
                            modeName = getModeName(state.selectedMode),
                            connectLabel = if (state.usesLan) "Connect all" else "Connect",
                            selectedSection = selectedSection,
                            onSectionSelect = selectSection,
                            isTesting = state.isTesting,
                            isConfigValid = state.isConfigurationValid(),
                            onConnect = { onIntent(SettingsIntent.TestConnection) },
                            onExit = { onIntent(SettingsIntent.ExitApplication) }
                        )
                    },
                    detailContent = {
                        when (selectedSection) {
                            SettingsSection.CONNECTION -> ConnectionSectionContent(
                                state = state,
                                onIntent = onIntent
                            )
                            SettingsSection.PROFILE -> ProfileSectionContent(
                                state = state,
                                onIntent = onIntent
                            )
                            SettingsSection.TIP -> TipConfigSectionContent(
                                state = state,
                                onIntent = onIntent
                            )
                            SettingsSection.TAX -> TaxConfigSectionContent(state, onIntent)
                            SettingsSection.SURCHARGE -> SurchargeConfigSectionContent(state, onIntent)
                            SettingsSection.PARAMETERS -> ParameterConfigurationSectionContent(
                                state = state,
                                onIntent = onIntent
                            )
                            SettingsSection.DIAGNOSTICS -> CheckSectionContent()
                            SettingsSection.SAF -> SafManagementShortcut(onNavigateToSaf)
                        }
                        if (selectedSection != SettingsSection.DIAGNOSTICS && state.testResult != null) {
                            Spacer(modifier = Modifier.height(16.dp))
                            TestResultCard(
                                result = state.testResult!!,
                                isSuccess = state.testSuccess
                            )
                        }
                    }
                )
            } else {
                val section = portraitSelectedSection
                if (section == null) {
                    PortraitSettingsList(
                        modeName = getModeName(state.selectedMode),
                        onSectionSelect = selectPortraitSection,
                        onExit = { onIntent(SettingsIntent.ExitApplication) }
                    )
                } else {
                    PortraitSettingsDetail(
                        section = section,
                        state = state,
                        onIntent = onIntent,
                        onNavigateToSaf = onNavigateToSaf
                    )
                }
            }

            // Message card overlay
            state.message?.let { message ->
                MessageCard(
                    message = message,
                    onDismiss = { onIntent(SettingsIntent.DismissMessage) },
                    onAction = { action ->
                        when (action) {
                            MessageAction.DISMISS -> onIntent(SettingsIntent.DismissMessage)
                            else -> {}
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(16.dp)
                )
            }

        }
    }
}

// ─── Helper functions ──────────────────────────────────────────────────────────

private fun getSectionName(section: SettingsSection): String = when (section) {
    SettingsSection.CONNECTION -> "Connection"
    SettingsSection.PROFILE -> "Terminals & Profile"
    SettingsSection.TIP -> "Tip"
    SettingsSection.TAX -> "Tax"
    SettingsSection.SURCHARGE -> "Surcharge"
    SettingsSection.PARAMETERS -> "Receipts, Signature and Staff"
    SettingsSection.DIAGNOSTICS -> "Diagnostics"
    SettingsSection.SAF -> "Store and Forward"
}

private fun getSectionIcon(section: SettingsSection): ImageVector = when (section) {
    SettingsSection.CONNECTION -> Icons.Default.Wifi
    SettingsSection.PROFILE -> Icons.Default.Devices
    SettingsSection.TIP -> Icons.Default.Add
    SettingsSection.TAX -> Icons.Default.Calculate
    SettingsSection.SURCHARGE -> Icons.Default.Percent
    SettingsSection.PARAMETERS -> Icons.Default.Tune
    SettingsSection.DIAGNOSTICS -> Icons.Default.Info
    SettingsSection.SAF -> Icons.Default.CloudUpload
}

// ─── Layout: Landscape sidebar ────────────────────────────────────────────────

/**
 * Landscape left sidebar with settings category navigation and action buttons.
 */
@Composable
private fun SettingsCategorySidebar(
    modeName: String,
    connectLabel: String,
    selectedSection: SettingsSection,
    onSectionSelect: (SettingsSection) -> Unit,
    isTesting: Boolean,
    isConfigValid: Boolean,
    onConnect: () -> Unit,
    onExit: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(200.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            SettingsSection.values().forEach { section ->
                SettingsCategoryItem(
                    section = section,
                    modeName = modeName,
                    isSelected = selectedSection == section,
                    onClick = { onSectionSelect(section) }
                )
            }
        }

        HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))

        Column(modifier = Modifier.padding(12.dp)) {
            Button(
                onClick = rememberDebouncedClick(onClick = onConnect),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                enabled = !isTesting && isConfigValid
            ) {
                if (isTesting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(connectLabel)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = rememberDebouncedClick(onClick = onExit),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("Exit")
            }
        }
    }
}

/**
 * Single category item in the landscape sidebar.
 */
@Composable
private fun SettingsCategoryItem(
    section: SettingsSection,
    modeName: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)
    } else {
        androidx.compose.ui.graphics.Color.Transparent
    }
    val contentColor = if (isSelected) {
        MaterialTheme.colorScheme.brandEmphasis
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        onClick = rememberDebouncedClick(onClick = onClick),
        color = containerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(28.dp)
                    .background(
                        color = if (isSelected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
                        shape = RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)
                    )
            )
            Spacer(modifier = Modifier.width(12.dp))
            Icon(
                imageVector = getSectionIcon(section),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = contentColor
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = getSectionName(section),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = contentColor
                )
                if (section == SettingsSection.CONNECTION && !isSelected) {
                    Text(modeName, style = MaterialTheme.typography.bodySmall, color = contentColor)
                }
            }
        }
    }
}

// ─── Layout: Portrait list and detail ────────────────────────────────────────

@Composable
internal fun PortraitSettingsList(
    modeName: String,
    onSectionSelect: (SettingsSection) -> Unit,
    onExit: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsSection.values().forEach { section ->
                PortraitSettingsListItem(
                    section = section,
                    modeName = modeName,
                    onClick = { onSectionSelect(section) }
                )
            }
        }

        HorizontalDivider()
        OutlinedButton(
            onClick = rememberDebouncedClick(onClick = onExit),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.error
            )
        ) {
            Text("Exit Application")
        }
    }
}

@Composable
private fun PortraitSettingsListItem(
    section: SettingsSection,
    modeName: String,
    onClick: () -> Unit
) {
    Card(
        onClick = rememberDebouncedClick(onClick = onClick),
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = getSectionIcon(section), contentDescription = null,
                modifier = Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = getSectionName(section),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (section == SettingsSection.CONNECTION) {
                    Text(modeName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PortraitSettingsDetail(
    section: SettingsSection,
    state: SettingsState,
    onIntent: (SettingsIntent) -> Unit,
    onNavigateToSaf: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            when (section) {
                SettingsSection.CONNECTION -> ConnectionSectionContent(state, onIntent)
                SettingsSection.PROFILE -> ProfileSectionContent(state, onIntent)
                SettingsSection.TIP -> TipConfigSectionContent(state, onIntent)
                SettingsSection.TAX -> TaxConfigSectionContent(state, onIntent)
                SettingsSection.SURCHARGE -> SurchargeConfigSectionContent(state, onIntent)
                SettingsSection.PARAMETERS -> ParameterConfigurationSectionContent(state, onIntent)
                SettingsSection.DIAGNOSTICS -> CheckSectionContent()
                SettingsSection.SAF -> SafManagementShortcut(onNavigateToSaf)
            }

            if (section == SettingsSection.CONNECTION && state.testResult != null) {
                Spacer(modifier = Modifier.height(16.dp))
                TestResultCard(result = state.testResult!!, isSuccess = state.testSuccess)
            }
        }

        if (section == SettingsSection.CONNECTION) {
            HorizontalDivider()
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding(),
                color = MaterialTheme.colorScheme.surface
            ) {
                Button(
                    onClick = rememberDebouncedClick { onIntent(SettingsIntent.TestConnection) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .heightIn(min = 56.dp),
                    enabled = !state.isTesting && state.isConfigurationValid()
                ) {
                    if (state.isTesting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(if (state.usesLan) "Connect all" else "Connect", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun SettingsScreenPreview() {
    TaplinkTheme {
        SettingsScreen(onNavigateBack = {}, onNavigateToSaf = {})
    }
}

@Composable
private fun SafManagementShortcut(onNavigateToSaf: () -> Unit) {
    Button(
        onClick = rememberDebouncedClick(onClick = onNavigateToSaf),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.Default.CloudUpload, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Open Store-and-Forward")
    }
}
