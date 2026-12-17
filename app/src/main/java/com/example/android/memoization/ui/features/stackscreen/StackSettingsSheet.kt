package com.example.android.memoization.ui.features.stackscreen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.FileOpen
import androidx.annotation.StringRes
import com.example.android.memoization.ui.composables.dialog.AnkiImportOptions
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.android.memoization.R
import com.example.android.memoization.data.model.MemoStack
import com.example.android.memoization.data.model.PracticeSides
import com.example.android.memoization.data.model.ReminderTimes
import com.example.android.memoization.data.model.StackReminder
import com.example.android.memoization.ui.composables.components.TimePickerDialog
import com.example.android.memoization.ui.features.language.LanguagePickerSheet
import com.example.android.memoization.ui.features.language.LanguageSide
import com.example.android.memoization.ui.composables.dialog.FolderPickerDialog
import com.example.android.memoization.ui.composables.dialog.StackDialogViewModel
import com.example.android.memoization.ui.features.addnewpair.keyboardLocaleTag
import com.example.android.memoization.ui.features.folderscreen.SheetColors
import com.example.android.memoization.ui.features.folderscreen.StackListColors
import com.example.android.memoization.ui.features.folderscreen.sheetColors
import com.example.android.memoization.ui.features.folderscreen.stackListColors
import com.example.android.memoization.ui.features.language.LanguagesViewModel
import com.example.android.memoization.ui.features.settings.labelRes
import com.example.android.memoization.ui.features.settings.summary
import com.example.android.memoization.utils.LoadingState
import com.example.android.memoization.utils.SettingsDefaults
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

/**
 * A stack's settings in a bottom sheet over its screen (design handoff "Настройки колоды", 14b):
 * name, languages, practised sides, reminders, then what can be done to the stack as a whole.
 * Edits wait for Save; a swipe down, a tap outside or Cancel drops them. Pin acts at once; Reset
 * progress and Delete close the sheet and ask first, on the stack's screen.
 */
@Composable
fun StackSettingsSheet(
    stack: MemoStack,
    onSave: (MemoStack) -> Unit,
    onDismiss: () -> Unit,
    onPin: () -> Unit,
    onResetProgress: () -> Unit,
    onDelete: () -> Unit,
) = StackSheet(
    stack = stack,
    title = R.string.stack_settings,
    confirm = R.string.save,
    onConfirm = onSave,
    onDismiss = onDismiss,
    actions = StackActions(onPin, onResetProgress, onDelete),
)

/**
 * A new stack, in the same sheet as a stack's settings, without what only an existing stack can
 * have done to it. It starts in [folderId]: the folder it is added from, or the library's root.
 * From the library, a stack can also come whole from Anki ([onImportFromAnki]): the sides
 * chosen here go to the stacks the import makes.
 */
@Composable
fun NewStackSheet(
    onCreate: (MemoStack) -> Unit,
    onDismiss: () -> Unit,
    folderId: Long? = null,
    onImportFromAnki: ((AnkiImportOptions) -> Unit)? = null,
) = StackSheet(
    stack = MemoStack(name = "", folderId = folderId),
    title = R.string.new_stack,
    confirm = R.string.create,
    onConfirm = onCreate,
    onDismiss = onDismiss,
    actions = null,
    onImportFromAnki = onImportFromAnki,
)

/** Pin, reset progress and delete: what can be done to an existing stack as a whole. */
class StackActions(val onPin: () -> Unit, val onResetProgress: () -> Unit, val onDelete: () -> Unit)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun StackSheet(
    stack: MemoStack,
    @StringRes title: Int,
    @StringRes confirm: Int,
    onConfirm: (MemoStack) -> Unit,
    onDismiss: () -> Unit,
    actions: StackActions?,
    onImportFromAnki: ((AnkiImportOptions) -> Unit)? = null,
    languagesViewModel: LanguagesViewModel = hiltViewModel(),
    settings: StackDialogViewModel = hiltViewModel(),
) {
    val colors = stackListColors()
    val tokens = sheetColors()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // Animates the sheet away before it leaves the composition, as a swipe would.
    val close: (() -> Unit) -> Unit = { then ->
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss(); then() }
    }

    var name by rememberSaveable { mutableStateOf(stack.name) }
    var fromLanguage by rememberSaveable { mutableStateOf(stack.fromLanguage) }
    var toLanguage by rememberSaveable { mutableStateOf(stack.toLanguage) }
    var fromKeyboard by rememberSaveable { mutableStateOf(stack.fromKeyboard) }
    var toKeyboard by rememberSaveable { mutableStateOf(stack.toKeyboard) }
    var folderId by rememberSaveable { mutableStateOf(stack.folderId) }
    // The stack's own Practice sides by name; null follows the library's.
    var practice by rememberSaveable { mutableStateOf(stack.practiceSides) }
    // The stack's own reminders as StackReminder stores them; null follows the library's.
    var reminderStored by rememberSaveable { mutableStateOf(stack.reminder) }
    val reminder = StackReminder.fromStored(reminderStored)
    var resetAnkiProgress by rememberSaveable { mutableStateOf(false) }

    val libraryPractice by settings.libraryPractice.collectAsStateWithLifecycle()
    val libraryReminder by settings.libraryReminder.collectAsStateWithLifecycle()
    val folders by settings.folders.collectAsStateWithLifecycle()
    val languages by languagesViewModel.languages.collectAsStateWithLifecycle()
    val apiName: (String) -> String = { code ->
        (languages as? LoadingState.Collected)?.content?.firstOrNull { it.full_code == code }?.englishName ?: code
    }

    var pickerFor by remember { mutableStateOf<Side?>(null) }
    var pickingFolder by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        // Tall enough to fill the screen, the sheet still stops under the status bar.
        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.background,
        scrimColor = tokens.scrim,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 4.dp)
                    .background(tokens.handle, RoundedCornerShape(2.dp))
            )
            Text(
                text = stringResource(title),
                color = colors.text,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Section(stringResource(R.string.stack_settings_name), colors, gap = 6.dp) {
                    NameField(name, { name = it }, colors)
                }
                Section(stringResource(R.string.stack_settings_languages), colors, gap = 6.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LanguagePlate(fromLanguage, apiName, colors, tokens) { pickerFor = Side.From }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(role = Role.Button) {
                                    val from = fromLanguage
                                    fromLanguage = toLanguage
                                    toLanguage = from
                                    val keyboard = fromKeyboard
                                    fromKeyboard = toKeyboard
                                    toKeyboard = keyboard
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.SwapHoriz,
                                contentDescription = stringResource(R.string.swap_languages),
                                tint = tokens.swap,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        LanguagePlate(toLanguage, apiName, colors, tokens) { pickerFor = Side.To }
                    }
                }
                // Not in the handoff: where the stack lives, kept from the dialog it replaces.
                Section(stringResource(R.string.folder), colors, gap = 6.dp) {
                    Plate(colors, onClick = { pickingFolder = true }) {
                        Text(
                            text = folders.firstOrNull { it.folderId == folderId }?.name ?: stringResource(R.string.no_folder),
                            color = colors.text,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Section(stringResource(R.string.practice_section_stack), colors) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip(
                            label = stringResource(R.string.stack_settings_default, stringResource(libraryPractice.labelRes)),
                            selected = practice == null,
                            colors = colors,
                        ) { practice = null }
                        PracticeSides.entries.forEach { option ->
                            Chip(stringResource(option.labelRes), practice == option.name, colors) { practice = option.name }
                        }
                    }
                }
                Section(stringResource(R.string.notifications), colors) {
                    Segmented(tokens) {
                        Segment(
                            label = stringResource(
                                R.string.stack_settings_default,
                                libraryReminder?.summary() ?: stringResource(R.string.reminder_library_off),
                            ),
                            selected = reminder == StackReminder.Library,
                            colors = colors,
                            tokens = tokens,
                        ) { reminderStored = StackReminder.Library.stored() }
                        Segment(stringResource(R.string.reminder_off), reminder == StackReminder.Off, colors, tokens) {
                            reminderStored = StackReminder.Off.stored()
                        }
                        // An own schedule starts from the library's, so a small change is a small edit.
                        Segment(stringResource(R.string.stack_settings_own), reminder is StackReminder.Own, colors, tokens) {
                            if (reminder !is StackReminder.Own) {
                                reminderStored = StackReminder.Own(libraryReminder ?: ReminderTimes.DEFAULT).stored()
                            }
                        }
                    }
                    AnimatedVisibility(
                        visible = reminder is StackReminder.Own,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        // Kept through the exit animation, when the stored value no longer has times.
                        val times = (reminder as? StackReminder.Own)?.times
                        val last = remember { mutableStateOf(times ?: ReminderTimes.DEFAULT) }
                        if (times != null) last.value = times
                        ScheduleCard(
                            times = last.value,
                            colors = colors,
                            tokens = tokens,
                            onChange = { reminderStored = StackReminder.Own(it).stored() },
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                if (actions != null) {
                    ActionsCard(
                        pinned = stack.pinnedTime != null,
                        colors = colors,
                        tokens = tokens,
                        onPin = actions.onPin,
                        onResetProgress = { close(actions.onResetProgress) },
                        onDelete = { close(actions.onDelete) },
                    )
                }
                if (onImportFromAnki != null) {
                    AnkiCard(
                        resetProgress = resetAnkiProgress,
                        onResetProgressChange = { resetAnkiProgress = it },
                        colors = colors,
                        tokens = tokens,
                        onImport = { close { onImportFromAnki(AnkiImportOptions(practice, resetAnkiProgress)) } },
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SheetButton(stringResource(R.string.cancel), tokens.cancelFill, colors.text, enabled = true, modifier = Modifier.weight(1f)) {
                    close {}
                }
                SheetButton(stringResource(confirm), colors.accent, colors.onAccent, enabled = name.isNotBlank(), modifier = Modifier.weight(1f)) {
                    val edited = stack.copy(
                        name = name.trim(),
                        fromLanguage = fromLanguage,
                        toLanguage = toLanguage,
                        fromKeyboard = fromKeyboard,
                        toKeyboard = toKeyboard,
                        folderId = folderId,
                        practiceSides = practice,
                        reminder = reminderStored,
                    )
                    close { onConfirm(edited) }
                }
            }
        }
    }

    pickerFor?.let { side ->
        LanguagePickerSheet(
            side = if (side == Side.From) LanguageSide.From else LanguageSide.To,
            code = if (side == Side.From) fromLanguage else toLanguage,
            keyboard = if (side == Side.From) fromKeyboard else toKeyboard,
            onPicked = { code, keyboard ->
                when (side) {
                    Side.From -> { fromLanguage = code; fromKeyboard = keyboard }
                    Side.To -> { toLanguage = code; toKeyboard = keyboard }
                }
            },
            onDismiss = { pickerFor = null },
        )
    }
    if (pickingFolder) {
        FolderPickerDialog(
            folders = folders.map { it.folderId to it.name },
            selected = folderId,
            onPicked = { folderId = it; pickingFolder = false },
            onDismiss = { pickingFolder = false },
        )
    }
}

private enum class Side { From, To }

@Composable
private fun Section(title: String, colors: StackListColors, gap: androidx.compose.ui.unit.Dp = 8.dp, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        Text(text = title, color = colors.secondaryText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun NameField(value: String, onChange: (String) -> Unit, colors: StackListColors) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(14.dp)
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        interactionSource = interaction,
        textStyle = TextStyle(color = colors.text, fontSize = 17.sp),
        cursorBrush = SolidColor(colors.accent),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .background(colors.card, shape)
                    .then(if (focused) Modifier.border(2.dp, colors.accent, shape) else Modifier)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) { inner() }
        },
    )
}

@Composable
private fun Plate(colors: StackListColors, modifier: Modifier = Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .background(colors.card)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.Center,
    ) { content() }
}

/** One side's language: its name, and under it the script and region the code names. */
@Composable
private fun RowScope.LanguagePlate(
    code: String?,
    apiName: (String) -> String,
    colors: StackListColors,
    tokens: SheetColors,
    onClick: () -> Unit,
) {
    val (language, detail) = code?.let { languageParts(it, apiName(it)) } ?: (null to null)
    Plate(colors, modifier = Modifier.weight(1f), onClick = onClick) {
        Text(
            text = language ?: stringResource(R.string.choose_language),
            color = if (language == null) tokens.muted else colors.text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (detail != null) {
            Text(text = detail, color = tokens.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * "Serbian" and "Latin, Serbia" for "sr-Latn_RS", in the learner's own language. A code the
 * system cannot name keeps the api's [fallback] name, with nothing under it.
 */
internal fun languageParts(code: String, fallback: String, inLocale: Locale = Locale.getDefault()): Pair<String, String?> {
    val tag = keyboardLocaleTag(code) ?: return fallback to null
    val locale = Locale.forLanguageTag(tag)
    val name = locale.getDisplayLanguage(inLocale)
    if (name.isBlank() || name.equals(locale.language, ignoreCase = true)) return fallback to null
    val detail = listOf(locale.getDisplayScript(inLocale), locale.getDisplayCountry(inLocale))
        .filter { it.isNotBlank() }
        .joinToString(", ") { it.replaceFirstChar { c -> c.titlecase(inLocale) } }
    return name.replaceFirstChar { it.titlecase(inLocale) } to detail.ifEmpty { null }
}

@Composable
private fun Chip(label: String, selected: Boolean, colors: StackListColors, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    val tokens = sheetColors()
    Box(
        modifier = Modifier
            .height(40.dp)
            .clip(shape)
            .then(if (selected) Modifier.background(colors.accent) else Modifier.border(BorderStroke(1.5.dp, colors.addOutline), shape))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) colors.onAccent else tokens.chipText,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
        )
    }
}

@Composable
private fun Segmented(tokens: SheetColors, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(tokens.track, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        content = content,
    )
}

@Composable
private fun RowScope.Segment(label: String, selected: Boolean, colors: StackListColors, tokens: SheetColors, onClick: () -> Unit) {
    val shape = RoundedCornerShape(11.dp)
    Box(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 40.dp)
            .then(if (selected) Modifier.shadow(1.5.dp, shape, ambientColor = tokens.segmentShadow, spotColor = tokens.segmentShadow) else Modifier)
            .clip(shape)
            .background(if (selected) tokens.selectedSegment else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) colors.text else colors.secondaryText,
            fontSize = 14.sp,
            lineHeight = 16.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The stack's own schedule: how many times a day, at what times, on which days. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleCard(
    times: ReminderTimes,
    colors: StackListColors,
    tokens: SheetColors,
    onChange: (ReminderTimes) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.card, RoundedCornerShape(18.dp))
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.stack_settings_times_per_day), color = colors.text, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Stepper(
                value = times.times.size,
                range = SettingsDefaults.MIN_TIMES_A_DAY..SettingsDefaults.MAX_TIMES_A_DAY,
                colors = colors,
                tokens = tokens,
            ) { count ->
                val default = SettingsDefaults.DEFAULT_HOUR_NOTIFICATION to SettingsDefaults.DEFAULT_MINUTE_NOTIFICATION
                val resized = if (count <= times.times.size) times.times.take(count)
                else times.times + List(count - times.times.size) { default }
                onChange(times.copy(times = resized))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.stack_settings_at), color = colors.text, fontSize = 15.sp)
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                times.times.forEachIndexed { index, (hour, minute) ->
                    TimeChip(hour, minute, colors, tokens) { h, m ->
                        onChange(times.copy(times = times.times.toMutableList().also { it[index] = h to m }))
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            WEEK.forEach { (day, label) ->
                val selected = day in times.days
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .then(if (selected) Modifier.background(colors.accent) else Modifier.border(BorderStroke(1.5.dp, colors.addOutline), CircleShape))
                        // The last day left stays on: a schedule with no days would never remind.
                        .toggleable(value = selected, role = Role.Checkbox) {
                            if (!selected) onChange(times.copy(days = times.days + day))
                            else if (times.days.size > 1) onChange(times.copy(days = times.days - day))
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(label),
                        color = if (selected) colors.onAccent else colors.secondaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun Stepper(value: Int, range: IntRange, colors: StackListColors, tokens: SheetColors, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .background(tokens.track, RoundedCornerShape(14.dp))
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        StepButton(Icons.Filled.Remove, R.string.stack_settings_fewer, enabled = value > range.first, tokens) { onChange(value - 1) }
        Text(
            text = value.toString(),
            color = colors.text,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(28.dp),
        )
        StepButton(Icons.Filled.Add, R.string.stack_settings_more, enabled = value < range.last, tokens) { onChange(value + 1) }
    }
}

@Composable
private fun StepButton(icon: ImageVector, description: Int, enabled: Boolean, tokens: SheetColors, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else 0.35f),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = stringResource(description), tint = tokens.chipText, modifier = Modifier.size(18.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeChip(hour: Int, minute: Int, colors: StackListColors, tokens: SheetColors, onPicked: (Int, Int) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(tokens.track)
            .clickable(role = Role.Button) { picking = true }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("%02d:%02d".format(hour, minute), color = colors.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
    if (picking) {
        TimePickerDialog(
            dismiss = { picking = false },
            timePickerState = rememberTimePickerState(initialHour = hour, initialMinute = minute, is24Hour = true),
            onTimePicked = onPicked,
        )
    }
}

@Composable
private fun ActionsCard(
    pinned: Boolean,
    colors: StackListColors,
    tokens: SheetColors,
    onPin: () -> Unit,
    onResetProgress: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.card),
    ) {
        ActionRow(Icons.Outlined.PushPin, stringResource(if (pinned) R.string.unpin_stack else R.string.pin_stack), colors.text, onPin)
        Divider(tokens)
        ActionRow(Icons.Outlined.RestartAlt, stringResource(R.string.reset_progress), colors.text, onResetProgress)
        Divider(tokens)
        ActionRow(Icons.Outlined.Delete, stringResource(R.string.delete_stack), colors.danger, onDelete)
    }
}

/** A whole stack from an Anki package: the import, and whether it keeps the learning progress. */
@Composable
private fun AnkiCard(
    resetProgress: Boolean,
    onResetProgressChange: (Boolean) -> Unit,
    colors: StackListColors,
    tokens: SheetColors,
    onImport: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.card),
    ) {
        ActionRow(Icons.Outlined.FileOpen, stringResource(R.string.import_from_anki), tokens.accentText, onImport)
        Divider(tokens)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .toggleable(value = resetProgress, role = Role.Checkbox, onValueChange = onResetProgressChange)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val shape = RoundedCornerShape(6.dp)
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(shape)
                    .then(if (resetProgress) Modifier.background(colors.accent) else Modifier.border(2.dp, tokens.faint, shape)),
                contentAlignment = Alignment.Center,
            ) {
                if (resetProgress) Icon(Icons.Filled.Check, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(16.dp))
            }
            Text(stringResource(R.string.anki_reset_progress), color = colors.text, fontSize = 16.sp)
        }
    }
}

@Composable
private fun ActionRow(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Text(label, color = color, fontSize = 16.sp)
    }
}

@Composable
private fun Divider(tokens: SheetColors) {
    Spacer(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(tokens.divider)
    )
}

@Composable
private fun SheetButton(label: String, fill: Color, text: Color, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(52.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(RoundedCornerShape(16.dp))
            .background(fill)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

private val WEEK = listOf(
    Calendar.MONDAY to R.string.lbl_monday,
    Calendar.TUESDAY to R.string.lbl_tuesday,
    Calendar.WEDNESDAY to R.string.lbl_wednesday,
    Calendar.THURSDAY to R.string.lbl_thursday,
    Calendar.FRIDAY to R.string.lbl_friday,
    Calendar.SATURDAY to R.string.lbl_saturday,
    Calendar.SUNDAY to R.string.lbl_sunday,
)
