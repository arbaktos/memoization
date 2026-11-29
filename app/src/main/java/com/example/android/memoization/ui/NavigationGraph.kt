package com.example.android.memoization.ui

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.example.android.memoization.navigation.MemoDestination
import com.example.android.memoization.utils.NO_FOLDER_ID
import com.example.android.memoization.utils.NO_STACK_ID
import com.example.android.memoization.ui.features.folderscreen.StackFolderScreen
import com.example.android.memoization.ui.features.addnewpair.AddNewPairScreen
import com.example.android.memoization.ui.features.folderscreen.FoldersScreen
import com.example.android.memoization.ui.features.memoizationscreen.MemorizationScreen
import com.example.android.memoization.ui.features.share.ShareWordScreen
import com.example.android.memoization.ui.features.stackscreen.StackScreen
import kotlinx.serialization.Serializable

@Serializable
internal data class StackDestination(val id: Long) : MemoDestination

@Serializable
internal object FolderDestination : MemoDestination

/**
 * Adding a word pair and editing one are separate destinations so every argument
 * stays a primitive - that is what type-safe navigation understands out of the box.
 */
@Serializable
internal data class NewPairDestination(
    val stackId: Long,
    val fromLanguage: String? = null,
    val toLanguage: String? = null,
    /** Filled in when the pair starts from a word shared in from another app. */
    val word: String? = null,
    /**
     * With [stackId] NO_STACK_ID, the stack is picked on the card screen; a card made from a
     * folder's screen starts in that folder's own words.
     */
    val folderId: Long = NO_FOLDER_ID,
) : MemoDestination

@Serializable
internal data class EditPairDestination(
    val wordPairId: Long,
    val fromLanguage: String? = null,
    val toLanguage: String? = null,
) : MemoDestination

/**
 * A session with the stack [id], or - with [folderId] set and [id] NO_STACK_ID - with every
 * stack in a folder at once.
 */
@Serializable
internal data class MemorizationDestination(
    val id: Long,
    /** "Study anyway": nothing is due, so the session takes every practised side. */
    val ahead: Boolean = false,
    val folderId: Long = NO_FOLDER_ID,
) : MemoDestination

/** One folder of the library, with the stacks in it. */
@Serializable
internal data class StackFolderDestination(val id: Long) : MemoDestination

/**
 * Where a share from another app lands: the word, waiting for a stack to go into. [stackId] is
 * set when the share sheet already named one - the learner shared to that stack itself - and is
 * [NO_STACK_ID] when the stack is still to be picked.
 */
@Serializable
internal data class SharedWordDestination(
    val word: String,
    val stackId: Long = NO_STACK_ID,
) : MemoDestination

fun NavGraphBuilder.stackScreenDestination(
    navController: NavController
) {
    composable<StackDestination> {
        StackScreen(navController = navController)
    }
}

@OptIn(ExperimentalComposeUiApi::class)
fun NavGraphBuilder.folderScreenDestination(
    navController: NavController,
    preferenceStorage: DataStore<Preferences>
) {
    composable<FolderDestination> {
        FoldersScreen(navController = navController, preferenceStorage)
    }
}

fun NavGraphBuilder.stackFolderDestination(navController: NavController) {
    composable<StackFolderDestination> {
        StackFolderScreen(navController = navController)
    }
}

fun NavGraphBuilder.memorizationDestination(
    navController: NavController
) {
    composable<MemorizationDestination> {
        MemorizationScreen(navController = navController)
    }
}

fun NavGraphBuilder.sharedWordDestination(
    navController: NavController
) {
    composable<SharedWordDestination> {
        ShareWordScreen(navController = navController)
    }
}

fun NavGraphBuilder.newPairDestination(
    navController: NavController
) {
    composable<NewPairDestination> {
        AddNewPairScreen(navController)
    }
    composable<EditPairDestination> {
        AddNewPairScreen(navController)
    }
}
