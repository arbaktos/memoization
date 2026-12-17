package com.example.android.memoization.ui.features.language

import android.content.Context
import android.os.Build
import android.view.inputmethod.InputMethodManager

/**
 * The keyboard layouts the learner has enabled, across every keyboard app. Android lets no app
 * switch the keyboard; a field can only hint a language, and most keyboards follow the hint to
 * one of these layouts - so these are what a side can be given.
 */
object InstalledKeyboards {
    fun read(context: Context): List<KeyboardLayout> {
        val imm = context.getSystemService(InputMethodManager::class.java) ?: return emptyList()
        val pm = context.packageManager
        return imm.enabledInputMethodList.flatMap { imi ->
            val app = imi.loadLabel(pm).toString()
            imm.getEnabledInputMethodSubtypeList(imi, true)
                .filter { it.mode == KEYBOARD_MODE }
                .mapNotNull { subtype ->
                    @Suppress("DEPRECATION")
                    val tag = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) subtype.languageTag else "")
                        .ifEmpty { subtype.locale.replace('_', '-') }
                        .takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                    KeyboardLayout(
                        id = "${imi.id}#${subtype.hashCode()}",
                        tag = tag,
                        name = subtype.getDisplayName(context, imi.packageName, imi.serviceInfo.applicationInfo).toString(),
                        app = app,
                    )
                }
        }.distinctBy { it.id }
    }

    private const val KEYBOARD_MODE = "keyboard"
}
