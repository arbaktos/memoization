package com.example.android.memoization.ui

import androidx.navigation.NavController
import com.example.android.memoization.utils.NO_STACK_ID

fun NavController.navigateToStackScreen(stackId: Long) {
    navigate(route = StackDestination(id = stackId))
}

fun NavController.navigateToFolderScreen() {
    popBackStack(route = FolderDestination, inclusive = false)
}

fun NavController.navigateToNewPair(
    stackId: Long,
    fromLanguage: String?,
    toLanguage: String?,
    folderId: Long = com.example.android.memoization.utils.NO_FOLDER_ID,
) {
    navigate(route = NewPairDestination(stackId, fromLanguage, toLanguage, folderId = folderId))
}

/**
 * The pair a shared word opens; the picker behind it is dropped, so a back press hands the
 * learner straight back to the app the word came from.
 */
fun NavController.navigateFromShareToNewPair(
    stackId: Long,
    fromLanguage: String?,
    toLanguage: String?,
    word: String,
) {
    navigate(route = NewPairDestination(stackId, fromLanguage, toLanguage, word)) {
        popUpTo<SharedWordDestination> { inclusive = true }
    }
}

fun NavController.navigateToEditPair(
    wordPairId: Long,
    fromLanguage: String?,
    toLanguage: String?,
) {
    navigate(route = EditPairDestination(wordPairId, fromLanguage, toLanguage))
}

fun NavController.navigateToMemorization(stackId: Long, ahead: Boolean = false) {
    navigate(route = MemorizationDestination(stackId, ahead))
}

/** Every stack in the folder, in one session. */
fun NavController.navigateToFolderMemorization(folderId: Long, ahead: Boolean = false) {
    navigate(route = MemorizationDestination(NO_STACK_ID, ahead, folderId))
}

fun NavController.navigateToStackFolder(folderId: Long) {
    navigate(route = StackFolderDestination(folderId))
}
