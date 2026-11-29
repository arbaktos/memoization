package com.example.android.memoization.ui.features.folderscreen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.TextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.android.memoization.R
import com.example.android.memoization.ui.composables.dialog.OkCancelDialog
import com.example.android.memoization.ui.theme.MemoTextFieldColors

/**
 * The library's one way to add anything: a round "+" that opens into Folder, Stack and Card,
 * stacked above it, and turns into a cross that closes them. [onCard] is null while there is
 * no stack for a card to go into; [onFolder] is null inside a folder, which holds no folders.
 */
@Composable
fun AddMenuFab(
    colors: StackListColors,
    onFolder: (() -> Unit)?,
    onStack: () -> Unit,
    onCard: (() -> Unit)?,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = open) { open = false }
    val turn by animateFloatAsState(if (open) 45f else 0f, label = "fab-turn")
    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(bottom = 12.dp),
    ) {
        AnimatedVisibility(
            visible = open,
            enter = fadeIn() + slideInVertically { it / 3 },
            exit = fadeOut() + slideOutVertically { it / 3 },
        ) {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (onFolder != null) {
                    AddMenuItem(Icons.Outlined.Folder, R.string.add_menu_folder, colors) { open = false; onFolder() }
                }
                AddMenuItem(Icons.Outlined.Layers, R.string.add_stack, colors) { open = false; onStack() }
                if (onCard != null) {
                    AddMenuItem(Icons.Outlined.Style, R.string.add_card, colors) { open = false; onCard() }
                }
            }
        }
        val shape = RoundedCornerShape(18.dp)
        Box(
            modifier = Modifier
                .size(56.dp)
                .shadow(12.dp, shape, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.35f))
                .clip(shape)
                .background(colors.accent)
                .clickable(role = Role.Button) { open = !open },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Add,
                contentDescription = stringResource(if (open) R.string.close else R.string.add),
                tint = colors.onAccent,
                modifier = Modifier
                    .size(24.dp)
                    .rotate(turn),
            )
        }
    }
}

@Composable
private fun AddMenuItem(icon: ImageVector, label: Int, colors: StackListColors, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .height(48.dp)
            .shadow(6.dp, shape)
            .clip(shape)
            .background(colors.card)
            .border(BorderStroke(1.dp, colors.addOutline), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 14.dp, end = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = colors.icon, modifier = Modifier.size(20.dp))
        Text(stringResource(label), color = colors.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** A folder's name, new or changed: OK once it is not blank. */
@Composable
fun FolderNameDialog(
    title: String,
    initial: String = "",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial) }
    OkCancelDialog(
        modifier = Modifier.padding(16.dp),
        onDismissRequest = onDismiss,
        onConfirm = {
            onConfirm(name.trim())
            onDismiss()
        },
        okEnabled = name.isNotBlank(),
        onCancel = onDismiss,
    ) {
        Text(text = title, modifier = Modifier.padding(16.dp))
        TextField(
            value = name,
            onValueChange = { name = it },
            singleLine = true,
            colors = MemoTextFieldColors(),
            textStyle = MaterialTheme.typography.body1,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .border(BorderStroke(1.dp, Color.Gray), RoundedCornerShape(4.dp)),
        )
    }
}
