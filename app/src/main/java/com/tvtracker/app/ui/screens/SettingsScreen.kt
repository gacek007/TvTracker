package com.tvtracker.app.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.tvtracker.app.data.backup.BackupStorageHelper
import com.tvtracker.app.data.local.AppSettings
import com.tvtracker.app.domain.ShowCategory
import com.tvtracker.app.ui.BackupUiState

private data class NotificationCategoryOption(
    val category: ShowCategory,
    val title: String,
    val subtitle: String
)

private val NOTIFICATION_CATEGORY_OPTIONS = listOf(
    NotificationCategoryOption(
        category = ShowCategory.WATCHING,
        title = "Aktualnie oglądane",
        subtitle = "Seriale, które już oglądasz i mają wyemitowane odcinki do nadrobienia."
    ),
    NotificationCategoryOption(
        category = ShowCategory.UP_TO_DATE,
        title = "Na bieżąco",
        subtitle = "Trwające seriale, w których obejrzałeś wszystkie wyemitowane odcinki."
    ),
    NotificationCategoryOption(
        category = ShowCategory.TO_WATCH,
        title = "Do obejrzenia",
        subtitle = "Seriale dodane do listy, których jeszcze nie zacząłeś oglądać."
    ),
    NotificationCategoryOption(
        category = ShowCategory.COMPLETED,
        title = "Zakończone",
        subtitle = "Zakończone seriale, w których obejrzałeś wszystkie odcinki."
    ),
    NotificationCategoryOption(
        category = ShowCategory.DROPPED,
        title = "Odrzucone",
        subtitle = "Seriale oznaczone jako odrzucone."
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    backupState: BackupUiState,
    onBack: () -> Unit,
    onToggleNotificationCategory: (ShowCategory, Boolean) -> Unit,
    onToggleDeleteLastSeasonTestButton: (Boolean) -> Unit,
    onShareBackup: (Context, (Intent) -> Unit) -> Unit,
    onSaveBackupToUri: (Context, Uri) -> Unit,
    onImportBackupFromUri: (Context, Uri) -> Unit,
    onConfirmRestore: () -> Unit,
    onDismissRestore: () -> Unit,
    onClearBackupMessage: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            onSaveBackupToUri(context, uri)
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportBackupFromUri(context, uri)
        }
    }

    LaunchedEffect(backupState.statusMessage) {
        val message = backupState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        onClearBackupMessage()
    }

    backupState.pendingRestore?.let { pending ->
        AlertDialog(
            onDismissRequest = onDismissRestore,
            title = { Text("Przywrócić kopię zapasową?") },
            text = {
                Text(
                    "Znaleziono: ${pending.shows.size} seriali, ${pending.episodes.size} odcinków " +
                        "oraz ${pending.notifications.size} powiadomień.\n\n" +
                        "Obecne dane w aplikacji zostaną zastąpione zawartością pliku kopii."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = onConfirmRestore,
                    enabled = !backupState.isBusy
                ) {
                    Text("Przywróć")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissRestore,
                    enabled = !backupState.isBusy
                ) {
                    Text("Anuluj")
                }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Ustawienia") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Wstecz"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "notifications_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Powiadomienia o nowych odcinkach",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Wybierz, dla których kategorii seriali mają pojawiać się powiadomienia. Dane o odcinkach są pobierane nadal dla wszystkich obserwowanych seriali.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            NOTIFICATION_CATEGORY_OPTIONS.forEachIndexed { index, option ->
                                if (index > 0) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                    )
                                }
                                val checked = option.category in settings.notificationCategories
                                SettingsSwitchRow(
                                    title = option.title,
                                    subtitle = option.subtitle,
                                    checked = checked,
                                    onCheckedChange = { enabled ->
                                        onToggleNotificationCategory(option.category, enabled)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "backup_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Kopia zapasowa danych",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Zapisz seriale, obejrzane odcinki, oceny i ustawienia lokalnie w pliku .zip bez użycia chmury. Format .zip jest obsługiwany natywnie — nie potrzebujesz dodatkowych aplikacji.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (backupState.isBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            SettingsActionRow(
                                icon = Icons.Rounded.Share,
                                title = "Udostępnij kopię zapasową",
                                subtitle = "Spakuj dane do .zip i wyślij przez e-mail, komunikator lub dysk.",
                                enabled = !backupState.isBusy,
                                onClick = {
                                    onShareBackup(context) { intent ->
                                        runCatching { context.startActivity(intent) }
                                    }
                                }
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            )
                            SettingsActionRow(
                                icon = Icons.Rounded.Download,
                                title = "Zapisz kopię w pliku",
                                subtitle = "Zapisz plik .zip bezpośrednio w wybranym folderze na urządzeniu.",
                                enabled = !backupState.isBusy,
                                onClick = {
                                    saveDocumentLauncher.launch(
                                        BackupStorageHelper.defaultBackupFileName()
                                    )
                                }
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            )
                            SettingsActionRow(
                                icon = Icons.Rounded.UploadFile,
                                title = "Importuj dane z pliku",
                                subtitle = "Przywróć seriale, postępy i ustawienia z zapisanego pliku .zip.",
                                enabled = !backupState.isBusy,
                                onClick = {
                                    openDocumentLauncher.launch(
                                        arrayOf(
                                            "application/zip",
                                            "application/x-zip-compressed",
                                            "application/octet-stream"
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }

            item(key = "testing_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Narzędzia testowe",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SettingsSwitchRow(
                            title = "Przycisk usuwania ostatniego sezonu",
                            subtitle = "Pokazuje przycisk TEST na ostatnim sezonie serialu, pozwalający usunąć jego dane lokalnie i przetestować synchronizację z TVMaze.",
                            checked = settings.showDeleteLastSeasonTestButton,
                            onCheckedChange = onToggleDeleteLastSeasonTestButton
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            },
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
