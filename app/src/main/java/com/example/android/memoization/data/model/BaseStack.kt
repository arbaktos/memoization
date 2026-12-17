package com.example.android.memoization.data.model


interface BaseStack {
    val name: String
    var numRep: Int //to schedule check days
    val stackId: Long
    var hasWords: Boolean
    var isVisible: Boolean
    /** When the learner deleted the stack; null while it is not deleted. See [isVisible]. */
    val deletedAt: Long?
    var pinnedTime: Long?
    val fromLanguage: String?
    val toLanguage:String?
    /** Sessions with this stack ended with "Enough for today"; see domain.session.Stamina. */
    val tiredSessions: Int
    /** Answers given in those sessions, summed. */
    val tiredAnswersSum: Int
    /**
     * The stack's own Practice sides, by enum name; null follows the library's setting.
     * See PracticeSides.fromName and MemoStack.practice.
     */
    val practiceSides: String?
    /**
     * Whether and when the stack reminds the learner, as StackReminder.stored writes it; null
     * follows the library's notification settings. See MemoStack.ownReminder.
     */
    val reminder: String?
    /** The folder the stack is in; null for the library's root. See FolderEntity. */
    val folderId: Long?
    /**
     * The folder's own words: pairs that sit in the folder itself rather than in one of its
     * stacks, kept in this stack so they schedule like any other. Never shown as a stack.
     */
    val folderOwn: Boolean
    /**
     * The keyboard layout picked for the word side, as a language tag the field hints its
     * keyboard with ("sr-Latn"); null hints the side's language itself. See KeyboardChoice.
     */
    val fromKeyboard: String?
    /** As [fromKeyboard], for the meaning side. */
    val toKeyboard: String?
}