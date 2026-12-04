package com.example.android.memoization.ui.features.folderscreen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.LinearProgressIndicator
import androidx.compose.material.Scaffold
import androidx.compose.material.SnackbarResult
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.draw.shadow
import com.example.android.memoization.ui.composables.components.reviewUrgency
import androidx.compose.material.rememberScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.compose.runtime.remember
import com.example.android.memoization.ui.composables.components.DeletedRow
import com.example.android.memoization.ui.composables.components.SwipeToReveal
import com.example.android.memoization.ui.composables.components.deletedSection
import com.example.android.memoization.ui.features.stackscreen.WordPairListItem
import com.example.android.memoization.R
import com.example.android.memoization.data.model.MemoFolder
import com.example.android.memoization.data.model.MemoStack
import com.example.android.memoization.ui.composables.components.StackListItem
import com.example.android.memoization.ui.composables.components.SwipeToDismiss
import com.example.android.memoization.ui.composables.dialog.AddStackDialog
import kotlinx.coroutines.launch

/**
 * One folder (opened from its card in the library): the folder's own card on top, with Study
 * all, then its stacks as the library shows them. The menu renames or deletes the folder; a
 * deleted folder's stacks go back to the library's root, and the folder waits in its Deleted
 * section.
 */
@Composable
fun StackFolderScreen(
    navController: NavController,
    viewModel: StackFolderViewModel = hiltViewModel(),
) {
    val state by viewModel.folder.collectAsStateWithLifecycle()
    val practice by viewModel.practiceSides.collectAsStateWithLifecycle()
    val colors = stackListColors()
    val scaffoldState = rememberScaffoldState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var renaming by rememberSaveable { mutableStateOf(false) }
    var addingStack by rememberSaveable { mutableStateOf(false) }
    // One word row open at a time, as on a stack's screen.
    var openWordId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(state) {
        if (state == FolderState.Gone) navController.popBackStack()
    }
    val folder = (state as? FolderState.Shown)?.folder

    Scaffold(
        scaffoldState = scaffoldState,
        backgroundColor = colors.background,
        topBar = {
            FolderAppBar(
                name = folder?.name.orEmpty(),
                colors = colors,
                onBack = { navController.popBackStack() },
                onRename = { renaming = true },
                onDelete = viewModel::delete,
            )
        },
        floatingActionButton = {
            if (folder != null) {
                // As on a stack's screen: "+" on top, Study all under it while anything is due.
                Column(horizontalAlignment = Alignment.End) {
                    AddMenuFab(
                        colors = colors,
                        onFolder = null,
                        onStack = { addingStack = true },
                        // Always: with no stack picked, a card goes into the folder itself.
                        onCard = { viewModel.addCard(navController) },
                    )
                    if (folder.hasDue(practice)) {
                        StudyAllFab(colors, folder.reviewUrgency(practice)) { viewModel.studyAll(navController, ahead = false) }
                    }
                }
            }
        },
    ) { padding ->
        if (folder == null) {
            LinearProgressIndicator(modifier = Modifier.padding(padding))
            return@Scaffold
        }
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            // Room under the last row for the two buttons.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 168.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(padding),
        ) {
            if (folder.stacks.isEmpty() && folder.ownWords.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.folder_empty),
                        color = colors.secondaryText,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            items(folder.stacks, key = { it.stackId }) { stack ->
                SwipeToDismiss(
                    item = stack,
                    dismissContent = {
                        StackListItem(
                            stack = stack,
                            libraryPractice = practice,
                            colors = colors,
                            onPin = { viewModel.pin(stack) },
                            onAdd = { viewModel.addWord(navController, stack) },
                            onPlay = { ahead -> viewModel.study(navController, stack, ahead) },
                            onClick = { viewModel.open(navController, stack) },
                        )
                    },
                    onDismiss = {
                        scope.launch {
                            viewModel.setStackDeleted(stack, deleted = true)
                            if (scaffoldState.snackbarHostState.showOnStackDeleteSnackBar(stack, context) ==
                                SnackbarResult.ActionPerformed
                            ) {
                                viewModel.setStackDeleted(stack, deleted = false)
                            }
                        }
                    },
                )
            }
            // The folder's own words, after its stacks.
            val own = folder.own
            if (own != null && folder.ownWords.isNotEmpty()) {
                item(key = "own-header") {
                    Text(
                        text = stringResource(R.string.folder_own_words, folder.ownWords.size),
                        color = colors.secondaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 4.dp, top = 12.dp),
                    )
                }
                items(folder.ownWords, key = { "word-${it.wordPairId}" }) { pair ->
                    val id = pair.wordPairId
                    SwipeToReveal(
                        open = openWordId == id,
                        onOpenChange = { open -> openWordId = if (open) id else openWordId.takeUnless { it == id } },
                        onSwipeStart = { if (openWordId != id) openWordId = null },
                        onDelete = {
                            openWordId = null
                            viewModel.setWordDeleted(pair, deleted = true)
                            scope.launch {
                                scaffoldState.snackbarHostState.currentSnackbarData?.dismiss()
                                val result = scaffoldState.snackbarHostState.showSnackbar(
                                    context.getString(R.string.word_deleted, pair.word1),
                                    actionLabel = context.getString(R.string.undo),
                                )
                                if (result == SnackbarResult.ActionPerformed) viewModel.setWordDeleted(pair, deleted = false)
                            }
                        },
                        colors = colors,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth().animateItem(),
                    ) {
                        WordPairListItem(
                            wordPair = pair,
                            practice = own.practice(practice),
                            colors = colors,
                            onClick = { viewModel.editWord(navController, pair, folder) },
                        )
                    }
                }
            }
            deletedSection("folder-${folder.folderId}", own?.deletedWords.orEmpty(), itemKey = { it.wordPairId }, colors = colors) { pair ->
                DeletedRow(
                    title = pair.word1,
                    caption = pair.word2,
                    colors = colors,
                    onRestore = { viewModel.setWordDeleted(pair, deleted = false) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }

    if (renaming && folder != null) {
        FolderNameDialog(
            title = stringResource(R.string.rename_folder),
            initial = folder.name,
            onConfirm = viewModel::rename,
            onDismiss = { renaming = false },
        )
    }
    if (addingStack && folder != null) {
        AddStackDialog(
            folderId = folder.folderId,
            onDismiss = { addingStack = false },
            onStackAdded = { viewModel.addStackAndOpenIt(it, navController) },
        )
    }
}

/** Study all, the pill under "+", as bright as the review is urgent. */
@Composable
private fun StudyAllFab(colors: StackListColors, urgency: Float, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val (fill, text) = colors.study(urgency)
    Row(
        modifier = Modifier
            .padding(bottom = 12.dp)
            .height(56.dp)
            .shadow(12.dp, shape, ambientColor = colors.fabShadow, spotColor = colors.fabShadow)
            .clip(shape)
            .background(fill)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 18.dp, end = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = text, modifier = Modifier.size(18.dp))
        Text(text = stringResource(R.string.study_all), color = text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FolderAppBar(
    name: String,
    colors: StackListColors,
    onBack: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by rememberSaveable { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = colors.icon)
        }
        Text(
            text = name,
            color = colors.text,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.folder_menu), tint = colors.icon)
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(onClick = { menu = false; onRename() }) { Text(stringResource(R.string.rename_folder)) }
                DropdownMenuItem(onClick = { menu = false; onDelete() }) { Text(stringResource(R.string.delete_folder)) }
            }
        }
    }
}
