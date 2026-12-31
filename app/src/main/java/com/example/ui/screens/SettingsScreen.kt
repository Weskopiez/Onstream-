package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.StreamFlixBackendState
import com.example.ui.theme.LocalAdaptiveLayout
import com.example.ui.theme.OnStreamAccent
import com.example.ui.theme.OnStreamBg
import com.example.ui.theme.OnStreamCardBg
import com.example.ui.theme.OnStreamSecondary
import com.example.ui.theme.OnStreamStroke
import com.example.ui.theme.OnStreamSurface
import com.example.ui.theme.OnStreamSurfaceVariant
import com.example.ui.theme.OnStreamTextGray
import com.example.ui.theme.OnStreamTextWhite

private data class StreamLanguageOption(
    val code: String,
    val label: String
)

private val STREAM_LANGUAGES = listOf(
    StreamLanguageOption("en", "English (Default)"),
    StreamLanguageOption("it", "Italian"),
    StreamLanguageOption("es", "Spanish"),
    StreamLanguageOption("fr", "French"),
    StreamLanguageOption("de", "German")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    isCompact: Boolean,
    isTmdbConfigured: Boolean,
    isSyncing: Boolean,
    syncStatusMessage: String?,
    catalogCount: Int,
    streamLanguage: String,
    vixsrcBaseUrl: String,
    streamFlixState: StreamFlixBackendState,
    onSelectStreamLanguage: (String) -> Unit,
    onSaveVixsrcBaseUrl: (String) -> Unit,
    onSaveRemoteServerUrl: (String) -> Unit,
    onToggleRemoteServer: () -> Unit,
    onTestRemoteServer: () -> Unit,
    onSyncTmdb: () -> Unit,
    modifier: Modifier = Modifier
) {
    val layout = LocalAdaptiveLayout.current
    var vixBaseInput by remember(vixsrcBaseUrl) { mutableStateOf(vixsrcBaseUrl) }
    var remoteUrlInput by remember(streamFlixState.baseUrl) { mutableStateOf(streamFlixState.baseUrl) }

    LazyColumn(
        contentPadding = PaddingValues(
            start = layout.contentStartPadding,
            end = layout.contentEndPadding,
            top = if (layout.isShortHeight) 14.dp else 20.dp,
            bottom = 36.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .background(OnStreamBg)
            .statusBarsPadding()
            .displayCutoutPadding()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .testTag("settings_screen")
    ) {
        item(key = "settings_header") {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
            ) {
                Text(
                    text = stringResource(id = R.string.settings_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = OnStreamTextWhite
                )
                Text(
                    text = stringResource(id = R.string.settings_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnStreamTextGray
                )
            }
        }

        item(key = "tmdb_status_card") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = OnStreamSurface,
                border = BorderStroke(1.dp, if (isTmdbConfigured) OnStreamAccent.copy(alpha = 0.5f) else OnStreamStroke),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Movie,
                            contentDescription = null,
                            tint = OnStreamAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = "Cinemeta Posters & Catalog",
                            style = MaterialTheme.typography.titleMedium,
                            color = OnStreamTextWhite,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .background(
                                    color = if (isTmdbConfigured) OnStreamAccent.copy(alpha = 0.18f) else OnStreamSurfaceVariant,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (isTmdbConfigured) "ACTIVE" else "OFFLINE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isTmdbConfigured) OnStreamAccent else OnStreamTextGray,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Text(
                        text = "$catalogCount titles loaded via Cinemeta (RPDB manifest with automatic fallback to public Cinemeta v3).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnStreamTextGray
                    )

                    if (!syncStatusMessage.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                tint = OnStreamAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = syncStatusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = OnStreamAccent
                            )
                        }
                    }

                    Button(
                        onClick = onSyncTmdb,
                        enabled = !isSyncing,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OnStreamAccent,
                            contentColor = OnStreamBg
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_sync_tmdb_button")
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                color = OnStreamBg,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isSyncing) "Syncing Cinemeta…" else "Refresh Cinemeta Catalog",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        item(key = "language_card") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = OnStreamSurface,
                border = BorderStroke(1.dp, OnStreamStroke),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Language,
                            contentDescription = null,
                            tint = OnStreamAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "Preferred Stream & Audio Language",
                                style = MaterialTheme.typography.titleMedium,
                                color = OnStreamTextWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Sets the default audio track in ExoPlayer and the preferred language sent to VixSrc.",
                                style = MaterialTheme.typography.bodySmall,
                                color = OnStreamTextGray
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        STREAM_LANGUAGES.forEach { option ->
                            val selected = streamLanguage.equals(option.code, ignoreCase = true)
                            var isChipFocused by remember { mutableStateOf(false) }
                            Surface(
                                onClick = { onSelectStreamLanguage(option.code) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) OnStreamAccent else OnStreamCardBg,
                                border = BorderStroke(
                                    width = if (isChipFocused) 2.dp else 1.dp,
                                    color = when {
                                        isChipFocused -> Color.White
                                        selected -> OnStreamAccent
                                        else -> OnStreamStroke
                                    }
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .onFocusChanged { isChipFocused = it.isFocused }
                                    .testTag("settings_lang_${option.code}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = OnStreamBg,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) OnStreamBg else OnStreamTextWhite,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "vixsrc_card") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = OnStreamSurface,
                border = BorderStroke(1.dp, OnStreamStroke),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayCircle,
                            contentDescription = null,
                            tint = OnStreamAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "VixSrc Stream Extractor",
                                style = MaterialTheme.typography.titleMedium,
                                color = OnStreamTextWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "On-device HLS extraction using TMDB IDs resolved from Cinemeta metadata.",
                                style = MaterialTheme.typography.bodySmall,
                                color = OnStreamTextGray
                            )
                        }
                    }

                    if (layout.isCompactWidth) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = vixBaseInput,
                                onValueChange = { vixBaseInput = it },
                                singleLine = true,
                                label = { Text("VixSrc Base URL") },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = OnStreamSurfaceVariant,
                                    unfocusedContainerColor = OnStreamSurfaceVariant,
                                    focusedBorderColor = OnStreamAccent,
                                    unfocusedBorderColor = OnStreamStroke,
                                    focusedTextColor = OnStreamTextWhite,
                                    unfocusedTextColor = OnStreamTextWhite,
                                    cursorColor = OnStreamAccent
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_vixsrc_url_input")
                            )
                            OutlinedButton(
                                onClick = { onSaveVixsrcBaseUrl(vixBaseInput) },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, OnStreamAccent),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = OnStreamSecondary,
                                    contentColor = OnStreamAccent
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_vixsrc_url_save")
                            ) {
                                Text("Save")
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = vixBaseInput,
                                onValueChange = { vixBaseInput = it },
                                singleLine = true,
                                label = { Text("VixSrc Base URL") },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = OnStreamSurfaceVariant,
                                    unfocusedContainerColor = OnStreamSurfaceVariant,
                                    focusedBorderColor = OnStreamAccent,
                                    unfocusedBorderColor = OnStreamStroke,
                                    focusedTextColor = OnStreamTextWhite,
                                    unfocusedTextColor = OnStreamTextWhite,
                                    cursorColor = OnStreamAccent
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_vixsrc_url_input")
                            )
                            OutlinedButton(
                                onClick = { onSaveVixsrcBaseUrl(vixBaseInput) },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, OnStreamAccent),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = OnStreamSecondary,
                                    contentColor = OnStreamAccent
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("settings_vixsrc_url_save")
                            ) {
                                Text("Save")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Optional Remote VixSrc Server",
                                style = MaterialTheme.typography.titleSmall,
                                color = OnStreamTextWhite
                            )
                            Text(
                                text = streamFlixState.statusMessage ?: "On-device extractor active",
                                style = MaterialTheme.typography.bodySmall,
                                color = OnStreamTextGray
                            )
                        }
                        Switch(
                            checked = streamFlixState.enabled,
                            onCheckedChange = { onToggleRemoteServer() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = OnStreamBg,
                                checkedTrackColor = OnStreamAccent
                            ),
                            modifier = Modifier.testTag("settings_remote_toggle")
                        )
                    }

                    if (streamFlixState.enabled) {
                        if (layout.isCompactWidth) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = remoteUrlInput,
                                    onValueChange = { remoteUrlInput = it },
                                    singleLine = true,
                                    label = { Text("Server URL") },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = OnStreamSurfaceVariant,
                                        unfocusedContainerColor = OnStreamSurfaceVariant,
                                        focusedBorderColor = OnStreamAccent,
                                        unfocusedBorderColor = OnStreamStroke,
                                        focusedTextColor = OnStreamTextWhite,
                                        unfocusedTextColor = OnStreamTextWhite,
                                        cursorColor = OnStreamAccent
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("settings_remote_url_input")
                                )
                                OutlinedButton(
                                    onClick = {
                                        onSaveRemoteServerUrl(remoteUrlInput)
                                        onTestRemoteServer()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, OnStreamStroke),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = OnStreamSecondary,
                                        contentColor = OnStreamTextWhite
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("settings_remote_test_button")
                                ) {
                                    Text(if (streamFlixState.isBusy) "Testing…" else "Test")
                                }
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = remoteUrlInput,
                                    onValueChange = { remoteUrlInput = it },
                                    singleLine = true,
                                    label = { Text("Server URL") },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = OnStreamSurfaceVariant,
                                        unfocusedContainerColor = OnStreamSurfaceVariant,
                                        focusedBorderColor = OnStreamAccent,
                                        unfocusedBorderColor = OnStreamStroke,
                                        focusedTextColor = OnStreamTextWhite,
                                        unfocusedTextColor = OnStreamTextWhite,
                                        cursorColor = OnStreamAccent
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_remote_url_input")
                                )
                                OutlinedButton(
                                    onClick = {
                                        onSaveRemoteServerUrl(remoteUrlInput)
                                        onTestRemoteServer()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, OnStreamStroke),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = OnStreamSecondary,
                                        contentColor = OnStreamTextWhite
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("settings_remote_test_button")
                                ) {
                                    Text(if (streamFlixState.isBusy) "Testing…" else "Test")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
