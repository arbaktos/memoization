package com.example.android.memoization.ui.composables.dialog

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.RadioButton
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.android.memoization.R
import com.example.android.memoization.data.model.MemoStack
import com.example.android.memoization.ui.features.stackscreen.NewStackSheet

/**
 * A new stack, in the bottom sheet a stack's settings use (NewStackSheet). It starts in
 * [folderId]: the folder it is added from, or none from the library.
 */
@Composable
fun AddStackDialog(
    onStackAdded: (stack: MemoStack) -> Unit,
    onDismiss: () -> Unit,
    onImportFromAnki: ((AnkiImportOptions) -> Unit)? = null,
    folderId: Long? = null,
) {
    NewStackSheet(
        onCreate = onStackAdded,
        onDismiss = onDismiss,
        folderId = folderId,
        onImportFromAnki = onImportFromAnki,
    )
}

/** What the learner chose for an Anki import in the New stack dialog. */
data class AnkiImportOptions(val practiceSides: String?, val resetProgress: Boolean)

@Composable
private fun PracticeChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(text = label, modifier = Modifier.padding(start = 12.dp))
    }
}

/** The folders a stack can go into, and the library's root, as one choice. */
@Composable
internal fun FolderPickerDialog(
    folders: List<Pair<Long, String>>,
    selected: Long?,
    onPicked: (Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    PlainDialog(onDismissRequest = onDismiss) {
        Text(text = stringResource(R.string.folder), modifier = Modifier.padding(bottom = 8.dp))
        PracticeChoice(
            label = stringResource(R.string.no_folder),
            selected = selected == null,
            onClick = { onPicked(null) }
        )
        folders.forEach { (id, name) ->
            PracticeChoice(label = name, selected = selected == id, onClick = { onPicked(id) })
        }
    }
}
