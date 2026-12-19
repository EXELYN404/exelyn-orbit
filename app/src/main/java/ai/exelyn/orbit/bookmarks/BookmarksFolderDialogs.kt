package ai.exelyn.orbit.bookmarks
import ai.exelyn.orbit.ui.OrbitDialogButton
import ai.exelyn.orbit.ui.OrbitDialogFooter
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Storage

import ai.exelyn.orbit.R

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.exelyn.orbit.ui.OrbitDialog
import ai.exelyn.orbit.ui.OrbitDialogCancelFooter
import ai.exelyn.orbit.ui.OrbitOutlinedTextField
import ai.exelyn.orbit.ui.theme.LocalOrbitColors
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType

@Composable
fun CreateBookmarkFolderDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }

    OrbitDialog(
        title = stringResource(R.string.bookmarks_new_folder_title),
        onDismiss = onDismiss,
        footer = {
            OrbitDialogFooter {
                OrbitDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                OrbitDialogButton(stringResource(R.string.bookmarks_folder_create), enabled = name.isNotBlank()) { if (name.isNotBlank()) onConfirm(name.trim()) }
            }
        }
    ) {
        OrbitOutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.bookmarks_folder_name_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
fun CreateBookmarkDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, url: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }

    OrbitDialog(
        title = stringResource(R.string.bookmarks_new_bookmark_title),
        onDismiss = onDismiss,
        footer = {
            OrbitDialogFooter {
                OrbitDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                OrbitDialogButton(stringResource(R.string.action_add), enabled = url.isNotBlank()) { if (url.isNotBlank()) onConfirm(title.trim(), url.trim()) }
            }
        }
    ) {
        Column(Modifier.fillMaxWidth()) {
            OrbitOutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.bookmarks_bookmark_title_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            )
            OrbitOutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text(stringResource(R.string.bookmarks_bookmark_url_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
fun RenameBookmarkFolderDialog(
    folder: BookmarkFolder,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(folder.id) { mutableStateOf(folder.name) }

    OrbitDialog(
        title = stringResource(R.string.bookmarks_rename_folder),
        onDismiss = onDismiss,
        footer = {
            OrbitDialogFooter {
                OrbitDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss)
                OrbitDialogButton(stringResource(R.string.action_save), enabled = name.isNotBlank()) { if (name.isNotBlank()) onConfirm(name.trim()) }
            }
        }
    ) {
        OrbitOutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.bookmarks_folder_name_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
fun MoveToFolderDialog(
    tree: List<FolderTreeEntry>,
    onDismiss: () -> Unit,
    onSelect: (Long?) -> Unit,
    title: String = stringResource(R.string.bookmarks_move_to_title)
) {
    OrbitDialog(
        title = title,
        onDismiss = onDismiss,
        footer = { OrbitDialogCancelFooter(onDismiss) }
    ) {
        Column(Modifier.fillMaxWidth()) {
            MoveToFolderRow(name = stringResource(R.string.bookmarks_title), depth = 0) { onSelect(null) }
            tree.forEach { entry ->
                MoveToFolderRow(name = entry.folder.name, depth = entry.depth + 1) { onSelect(entry.folder.id) }
            }
        }
    }
}

@Composable
fun BookmarksFormatPickerDialog(
    title: String,
    onDismiss: () -> Unit,
    onSelectHtml: () -> Unit,
    onSelectSqlite: () -> Unit
) {
    OrbitDialog(
        title = title,
        onDismiss = onDismiss,
        footer = { OrbitDialogCancelFooter(onDismiss) }
    ) {
        Column(Modifier.fillMaxWidth()) {
            BookmarksFormatRow(
                icon = Icons.Filled.Description,
                name = stringResource(R.string.bookmarks_format_html),
                description = stringResource(R.string.bookmarks_format_html_desc),
                onClick = onSelectHtml
            )
            BookmarksFormatRow(
                icon = Icons.Filled.Storage,
                name = stringResource(R.string.bookmarks_format_sqlite),
                description = stringResource(R.string.bookmarks_format_sqlite_desc),
                onClick = onSelectSqlite
            )
        }
    }
}

@Composable
private fun BookmarksFormatRow(icon: ImageVector, name: String, description: String, onClick: () -> Unit) {
    val colors = LocalOrbitColors.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(22.dp))
        Column(Modifier.padding(start = 14.dp)) {
            Text(name, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(description, color = colors.secondaryText, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun MoveToFolderRow(name: String, depth: Int, onClick: () -> Unit) {
    val colors = LocalOrbitColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = (16 + depth * 20).dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Icon(Icons.Filled.Folder, contentDescription = null, tint = colors.iconTint, modifier = Modifier.size(20.dp))
        Text(
            name, color = colors.onSurface, fontSize = 14.sp,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}
