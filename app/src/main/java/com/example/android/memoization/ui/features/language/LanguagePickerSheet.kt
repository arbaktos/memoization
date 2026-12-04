package com.example.android.memoization.ui.features.language

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.android.memoization.R
import com.example.android.memoization.ui.features.folderscreen.SheetColors
import com.example.android.memoization.ui.features.folderscreen.StackListColors
import com.example.android.memoization.ui.features.folderscreen.sheetColors
import com.example.android.memoization.ui.features.folderscreen.stackListColors
import com.example.android.memoization.utils.LoadingState
import kotlinx.coroutines.launch

/** Which side of a card the language is for. */
enum class LanguageSide { From, To }

/**
 * A side's language and its keyboard, in a sheet over the stack's settings (design handoff
 * "Выбор языка и клавиатуры", 15a and 15b): the languages with a search, then - for a language
 * with variants or a choice of keyboards - its script, region and the keyboard layout the
 * side's field hints. [onPicked] gets the api code and the layout to store, null for the one
 * the language brings up anyway.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguagePickerSheet(
    side: LanguageSide,
    code: String?,
    keyboard: String?,
    onPicked: (code: String, keyboard: String?) -> Unit,
    onDismiss: () -> Unit,
    viewModel: LanguagePickerViewModel = hiltViewModel(),
) {
    val colors = stackListColors()
    val sheet = sheetColors()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val keyboards by viewModel.keyboards.collectAsStateWithLifecycle()

    // A keyboard added in the system settings shows up on the way back.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshKeyboards() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val pick: (String, String?) -> Unit = { picked, layout ->
        viewModel.picked(picked)
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onPicked(picked, layout)
            onDismiss()
        }
    }

    // The language whose details are open, by group key, and the code it opened on.
    var detailsKey by rememberSaveable { mutableStateOf<String?>(null) }
    var detailsCode by rememberSaveable { mutableStateOf<String?>(null) }
    val details = detailsKey?.let { key -> detailsCode?.let { key to it } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.background,
        scrimColor = sheet.scrim,
        dragHandle = null,
    ) {
        // Inside the sheet, whose window gets the back press: from the details, back to the list.
        BackHandler(enabled = details != null) { detailsKey = null }
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 4.dp)
                    .background(sheet.handle, RoundedCornerShape(2.dp))
            )
            val loaded = (groups as? LoadingState.Collected)?.content
            AnimatedContent(
                targetState = details,
                transitionSpec = {
                    val forward = targetState != null
                    slideInHorizontally { if (forward) it else -it } togetherWith slideOutHorizontally { if (forward) -it else it }
                },
                label = "language-step",
                modifier = Modifier.weight(1f),
            ) { open ->
                val group = open?.let { (key, _) -> loaded?.firstOrNull { it.key == key } }
                if (group == null) {
                    LanguageList(
                        side = side,
                        state = groups,
                        recentCodes = recent,
                        current = code,
                        colors = colors,
                        sheet = sheet,
                        onRetry = viewModel::load,
                        onChoose = { chosen, variant ->
                            val needsDetails = chosen.variants.size > 1 ||
                                KeyboardChoice.matching(keyboards, variant.code).size > 1
                            if (needsDetails) { detailsKey = chosen.key; detailsCode = variant.code }
                            // One code, at most one keyboard for it: nothing more to ask.
                            else pick(variant.code, null)
                        },
                    )
                } else {
                    LanguageDetails(
                        side = side,
                        group = group,
                        startCode = open.second,
                        storedKeyboard = keyboard.takeIf { open.second == code },
                        keyboards = keyboards,
                        colors = colors,
                        sheet = sheet,
                        onBack = { detailsKey = null },
                        onDone = pick,
                    )
                }
            }
        }
    }
}

/** 15a: the title, the search, the recent languages and all of them, or what the search found. */
@Composable
private fun LanguageList(
    side: LanguageSide,
    state: LoadingState<List<LanguageGroup>>,
    recentCodes: List<String>,
    current: String?,
    colors: StackListColors,
    sheet: SheetColors,
    onRetry: () -> Unit,
    onChoose: (LanguageGroup, LanguageVariant) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(if (side == LanguageSide.From) R.string.label_from_language else R.string.label_to_language),
                color = colors.text,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(if (side == LanguageSide.From) R.string.word_to_learn else R.string.word2_label),
                color = sheet.muted,
                fontSize = 13.sp,
            )
        }
        SearchField(query, { query = it }, colors, sheet)
        when (state) {
            is LoadingState.Loading -> LinearProgressIndicator(color = colors.accent, modifier = Modifier.fillMaxWidth())
            is LoadingState.Error -> Text(
                text = stringResource(R.string.languages_load_failed) + " " + stringResource(R.string.retry),
                color = sheet.accentText,
                modifier = Modifier.clickable(onClick = onRetry),
            )
            is LoadingState.Collected -> {
                val all = state.content
                val found = LanguageChoice.search(all, query)
                LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
                    if (query.isNotBlank()) {
                        if (found.isEmpty()) {
                            item {
                                Text(stringResource(R.string.no_languages_found), color = sheet.muted, modifier = Modifier.padding(4.dp))
                            }
                        }
                        groupRows("found", found.map { it to (it.variant(current) ?: it.variants.first()) }, current, false, colors, sheet, onChoose)
                    } else {
                        val recent = LanguageChoice.recent(all, recentCodes)
                        if (recent.isNotEmpty()) {
                            item { Caption(stringResource(R.string.language_recent), sheet) }
                            groupRows("recent", recent, current, true, colors, sheet, onChoose)
                            item { Spacer(Modifier.height(16.dp)) }
                        }
                        item { Caption(stringResource(R.string.language_all), sheet) }
                        groupRows("all", all.map { it to (it.variant(current) ?: it.variants.first()) }, current, false, colors, sheet, onChoose)
                    }
                }
            }
        }
    }
}

@Composable
private fun Caption(text: String, sheet: SheetColors) {
    Text(
        text = text.uppercase(),
        color = sheet.muted,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.72.sp,
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
    )
}

/** Rows that read as one card: rounded at the group's ends, divided between. */
private fun LazyListScope.groupRows(
    section: String,
    rows: List<Pair<LanguageGroup, LanguageVariant>>,
    current: String?,
    showScript: Boolean,
    colors: StackListColors,
    sheet: SheetColors,
    onChoose: (LanguageGroup, LanguageVariant) -> Unit,
) {
    itemsIndexed(rows, key = { _, (group, _) -> "$section-${group.key}" }) { index, (group, variant) ->
        val shape = groupShape(index, rows.size)
        val selected = current != null && (if (showScript) variant.code == current else group.variant(current) != null)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (selected) colors.selectedRow else colors.card, shape),
        ) {
            if (index > 0) Divider(sheet)
            LanguageRow(group, variant, selected, showScript, colors, sheet) { onChoose(group, variant) }
        }
    }
}

private fun groupShape(index: Int, size: Int): Shape {
    val top = if (index == 0) 18.dp else 0.dp
    val bottom = if (index == size - 1) 18.dp else 0.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

@Composable
private fun LanguageRow(
    group: LanguageGroup,
    variant: LanguageVariant,
    selected: Boolean,
    showScript: Boolean,
    colors: StackListColors,
    sheet: SheetColors,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = group.name,
                color = colors.text,
                fontSize = 16.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // A recent language says which of its scripts was picked: "Srpski · Latin".
            val caption = listOfNotNull(group.selfName, variant.scriptName.takeIf { showScript && group.scripts.size > 1 })
                .joinToString(" · ")
            if (caption.isNotEmpty()) {
                Text(text = caption, color = sheet.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (group.variants.size > 1) {
            Text(
                text = pluralStringResource(R.plurals.language_variants, group.variants.size, group.variants.size),
                color = sheet.muted,
                fontSize = 12.sp,
            )
        }
        if (selected) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
        } else {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = sheet.faint, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, colors: StackListColors, sheet: SheetColors) {
    BasicTextField(
        value = query,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(color = colors.text, fontSize = 16.sp),
        cursorBrush = SolidColor(colors.accent),
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(colors.card, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = sheet.muted, modifier = Modifier.size(20.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text(stringResource(R.string.search_language), color = sheet.faint, fontSize = 16.sp)
                    inner()
                }
            }
        },
    )
}

/** 15b: script, region and the keyboard of one language, then Done. */
@Composable
private fun LanguageDetails(
    side: LanguageSide,
    group: LanguageGroup,
    startCode: String,
    storedKeyboard: String?,
    keyboards: List<KeyboardLayout>,
    colors: StackListColors,
    sheet: SheetColors,
    onBack: () -> Unit,
    onDone: (String, String?) -> Unit,
) {
    var code by rememberSaveable(group.key) { mutableStateOf(group.variant(startCode)?.code ?: group.variants.first().code) }
    val variant = group.variant(code) ?: group.variants.first()
    // The keyboard follows the variant: another script or region brings up its own layout.
    var layoutId by rememberSaveable(code, keyboards) {
        mutableStateOf(KeyboardChoice.selected(keyboards, code, storedKeyboard.takeIf { code == startCode })?.id)
    }
    val ranked = KeyboardChoice.ranked(keyboards, code)
    val matching = KeyboardChoice.matching(keyboards, code)

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .offset(x = (-10).dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = colors.icon)
            }
            Column(modifier = Modifier.offset(x = (-10).dp)) {
                Text(group.name, color = colors.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = stringResource(if (side == LanguageSide.From) R.string.label_from_language else R.string.label_to_language),
                    color = sheet.muted,
                    fontSize = 13.sp,
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (group.scripts.size > 1) {
                DetailSection(stringResource(R.string.language_script), colors) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        group.scripts.forEach { option ->
                            ScriptChip(
                                label = option.scriptName ?: option.code,
                                selected = option.script == variant.script,
                                colors = colors,
                                sheet = sheet,
                                modifier = Modifier.weight(1f),
                            ) {
                                if (option.script != variant.script) {
                                    // The same region in the other script, if the api has it.
                                    code = (group.regions(option.script).firstOrNull { it.region == variant.region } ?: option).code
                                }
                            }
                        }
                    }
                }
            }
            val regions = group.regions(variant.script)
            if (regions.size > 1) {
                DetailSection(stringResource(R.string.language_region), colors) {
                    Card(colors) {
                        regions.forEachIndexed { index, option ->
                            if (index > 0) Divider(sheet)
                            RadioRow(
                                selected = option.code == code,
                                colors = colors,
                                sheet = sheet,
                                onClick = { code = option.code },
                            ) {
                                Text(option.regionName ?: option.code, color = colors.text, fontSize = 16.sp)
                            }
                        }
                    }
                }
            }
            DetailSection(stringResource(R.string.language_keyboard), colors) {
                if (matching.isEmpty()) {
                    Text(
                        text = stringResource(R.string.language_no_keyboard, group.name),
                        color = sheet.muted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
                Card(colors) {
                    ranked.forEachIndexed { index, layout ->
                        if (index > 0) Divider(sheet)
                        RadioRow(
                            selected = layout.id == layoutId,
                            colors = colors,
                            sheet = sheet,
                            onClick = { layoutId = layout.id },
                        ) {
                            Column {
                                Text(layout.name, color = colors.text, fontSize = 16.sp)
                                Text(layout.app, color = sheet.muted, fontSize = 12.sp)
                            }
                        }
                    }
                    if (ranked.isNotEmpty()) Divider(sheet)
                    AddKeyboardRow(colors, sheet)
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.accent)
                .clickable(role = Role.Button) {
                    onDone(code, KeyboardChoice.stored(keyboards, code, keyboards.firstOrNull { it.id == layoutId }))
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(stringResource(R.string.done), color = colors.onAccent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun DetailSection(title: String, colors: StackListColors, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = colors.secondaryText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 4.dp))
        content()
    }
}

@Composable
private fun Card(colors: StackListColors, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.card),
        content = content,
    )
}

@Composable
private fun Divider(sheet: SheetColors) {
    Spacer(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .height(1.dp)
            .background(sheet.divider)
    )
}

@Composable
private fun ScriptChip(label: String, selected: Boolean, colors: StackListColors, sheet: SheetColors, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .then(if (selected) Modifier.background(colors.accent) else Modifier.border(BorderStroke(1.5.dp, colors.addOutline), shape))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) colors.onAccent else sheet.chipText,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
private fun RadioRow(
    selected: Boolean,
    colors: StackListColors,
    sheet: SheetColors,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .border(2.dp, if (selected) colors.accent else sheet.faint, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Box(Modifier.size(10.dp).background(colors.accent, CircleShape))
        }
        content()
    }
}

/** Android lets no app add or switch a keyboard; this opens the system's list of them. */
@Composable
private fun AddKeyboardRow(colors: StackListColors, sheet: SheetColors) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button) {
                try {
                    context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                } catch (_: ActivityNotFoundException) {
                    context.startActivity(Intent(Settings.ACTION_SETTINGS))
                }
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(Icons.Outlined.Keyboard, contentDescription = null, tint = sheet.accentText, modifier = Modifier.size(22.dp))
        Text(
            text = stringResource(R.string.language_add_keyboard),
            color = sheet.accentText,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = sheet.faint, modifier = Modifier.size(20.dp))
    }
}
