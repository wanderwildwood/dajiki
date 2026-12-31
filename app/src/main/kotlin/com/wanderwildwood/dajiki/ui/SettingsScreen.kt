package com.wanderwildwood.dajiki.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import com.mudita.mmd.components.radio_button.RadioButtonMMD
import com.mudita.mmd.components.switcher.SwitchMMD
import com.mudita.mmd.components.text.TextMMD
import com.wanderwildwood.dajiki.R
import android.app.KeyguardManager
import com.wanderwildwood.dajiki.write.Format
import com.wanderwildwood.dajiki.write.LockScope
import com.wanderwildwood.dajiki.write.PageState
import com.wanderwildwood.dajiki.write.Size
import com.wanderwildwood.dajiki.write.next
import com.wanderwildwood.dajiki.write.Turn
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState

/**
 * What there is to set.
 *
 * Each row says what it is set to, and a press moves it on to the next value. These do not
 * want a screen each, and a picker is two full repaints to choose between three things that
 * already fit on the row. Orientation is the exception: each of its steps turns the whole
 * screen, so it is picked from a list in one go.
 *
 * The first page holds only as many rows as fit it; the diary's and the writing's settings are a
 * page each behind it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: PageState,
    onClose: () -> Unit,
    onChooseFolder: () -> Unit,
    onTurn: (Turn) -> Unit,
    onOpenToToday: () -> Unit,
    onSize: (Size) -> Unit,
    onSizePerSheet: () -> Unit,
    onWordCount: () -> Unit,
    onFormat: (Format) -> Unit,
    onDiaryFolder: () -> Unit,
    onLock: (LockScope) -> Unit,
) {
    // Saveable: turning the phone round to see how it looks must not leave Settings.
    var aboutOpen by rememberSaveable { mutableStateOf(false) }
    var turnOpen by rememberSaveable { mutableStateOf(false) }
    // Which page is up; null is the first.
    var page by rememberSaveable { mutableStateOf<Page?>(null) }
    BackHandler(enabled = page != null) { page = null }
    val context = LocalContext.current
    // The row is for a phone that has the page it opens; the manifest's <queries> lets this see it.
    val layoutPageHere = remember { Intent(Settings.ACTION_HARD_KEYBOARD_SETTINGS).resolveActivity(context.packageManager) != null }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBarMMD(
                title = {
                    TextMMD(
                        text = stringResource(
                            when (page) {
                                null -> R.string.settings_title
                                Page.DIARY -> R.string.settings_page_diary
                                Page.WRITING -> R.string.settings_page_writing
                            },
                        ),
                    )
                },
                navigationIcon = {
                    if (page == null) {
                        BarButton(Icons.Close, stringResource(R.string.settings_cd_close), onClose)
                    } else {
                        BarButton(Icons.Back, stringResource(R.string.settings_cd_back), { page = null })
                    }
                },
                actions = {
                    if (page == null) BarButton(Icons.Info, stringResource(R.string.settings_cd_about), { aboutOpen = true })
                },
            )
        },
    ) { contentPadding ->
        // A list rather than a plain Column: held across, or with the system font turned up, the
        // rows run past the panel, and a list carries them a page to a swipe. Keyed by page, so
        // each page starts at its top.
        key(page) {
            PagedColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
                contentPadding = PaddingValues(top = 8.dp),
            ) {
                when (page) {
                    null -> {
                        item {
                            Setting(
                                title = stringResource(R.string.settings_folder),
                                value = state.folder?.let(::folderName) ?: stringResource(R.string.settings_folder_none),
                                onClick = onChooseFolder,
                            )
                        }
                        item {
                            Setting(
                                title = stringResource(R.string.settings_turn),
                                value = when (state.turn) {
                                    Turn.ACROSS -> stringResource(R.string.settings_turn_across)
                                    Turn.AROUND -> stringResource(R.string.settings_turn_around)
                                    Turn.UPRIGHT -> stringResource(R.string.settings_turn_upright)
                                    Turn.DEVICE -> stringResource(R.string.settings_turn_device)
                                },
                                // A list to pick from, not a press that moves it on: every step is a whole
                                // turn of the screen, so going round four of them to reach one was up to
                                // three full repaints and a screen upside down on the way.
                                onClick = { turnOpen = true },
                            )
                        }
                        item {
                            val lock = stringResource(lockName(state.lock))
                            Setting(
                                title = stringResource(R.string.settings_page_diary),
                                value = stringResource(R.string.settings_page_diary_value, lock),
                                onClick = { page = Page.DIARY },
                                opens = true,
                            )
                        }
                        item {
                            Setting(
                                title = stringResource(R.string.settings_page_writing),
                                value = stringResource(
                                    if (DarkMode.phoneDecides(context)) R.string.settings_page_writing_value_no_size
                                    else R.string.settings_page_writing_value,
                                ),
                                onClick = { page = Page.WRITING },
                                opens = true,
                            )
                        }
                        if (DarkMode.ownSwitch(context)) item {
                            Toggle(
                                title = stringResource(R.string.settings_dark),
                                note = null,
                                checked = DarkMode.on,
                                onClick = { DarkMode.set(context, !DarkMode.on) },
                            )
                        }
                        if (layoutPageHere) item {
                            // Kompakt OS reads every Bluetooth keyboard as US QWERTY and its own settings
                            // have no way to say otherwise, so the keys printed å, ä and ö type [, ' and ;.
                            // The layouts are on the phone -- Nordic, German, Swiss and the rest -- behind
                            // Android's own Physical keyboard page, which nothing on the Kompakt links to.
                            // This is that link. The letters are the platform's to get right, not ours.
                            Setting(
                                title = stringResource(R.string.settings_keyboard_layout),
                                value = stringResource(R.string.settings_keyboard_layout_note),
                                onClick = {
                                    runCatching { context.startActivity(Intent(Settings.ACTION_HARD_KEYBOARD_SETTINGS)) }
                                },
                            )
                        }
                    }
                    Page.DIARY -> diaryRows(state, onOpenToToday, onDiaryFolder, onLock)
                    Page.WRITING -> writingRows(state, onSize, onSizePerSheet, onWordCount, onFormat, !DarkMode.phoneDecides(context))
                }
            }
        }
    }

    if (aboutOpen) AboutDialog(onDismiss = { aboutOpen = false })
    if (turnOpen) {
        TurnDialog(
            chosen = state.turn,
            onPick = { turn ->
                turnOpen = false
                if (turn != state.turn) onTurn(turn)
            },
            onDismiss = { turnOpen = false },
        )
    }
}

/** The pages behind Settings' first page. */
private enum class Page { DIARY, WRITING }

private fun lockName(lock: LockScope): Int = when (lock) {
    LockScope.OFF -> R.string.settings_lock_off
    LockScope.DIARY -> R.string.settings_lock_diary
    LockScope.APP -> R.string.settings_lock_app
}

private fun LazyListScope.diaryRows(
    state: PageState,
    onOpenToToday: () -> Unit,
    onDiaryFolder: () -> Unit,
    onLock: (LockScope) -> Unit,
) {
    item {
        // For keeping a diary: the app opens on today's page, made if need be, rather
        // than on whatever sheet was left open. Off by default.
        Toggle(
            title = stringResource(R.string.settings_open_to_today),
            note = null,
            checked = state.openToToday,
            onClick = onOpenToToday,
        )
    }
    item {
        // Asked for from the forum (t/16264): the diary apart from the other writing.
        Toggle(
            title = stringResource(R.string.settings_diary_folder),
            note = stringResource(R.string.settings_diary_folder_note),
            checked = state.diaryFolder,
            onClick = onDiaryFolder,
        )
    }
    item {
        val context = LocalContext.current
        // Asked for from the forum too. The note says what it does not do: the pages
        // are files in the reader's folder, open to any app that can see it.
        val phoneLocked = remember(state.lock) {
            context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true
        }
        Setting(
            title = stringResource(R.string.settings_lock),
            value = stringResource(lockName(state.lock)),
            note = when {
                state.lock == LockScope.APP -> stringResource(R.string.settings_lock_note_app)
                phoneLocked -> stringResource(R.string.settings_lock_note_diary)
                else -> stringResource(R.string.settings_lock_note_no_screen_lock)
            },
            onClick = { onLock(next(state.lock)) },
        )
    }
}

private fun LazyListScope.writingRows(
    state: PageState,
    onSize: (Size) -> Unit,
    onSizePerSheet: () -> Unit,
    onWordCount: () -> Unit,
    onFormat: (Format) -> Unit,
    sizeShown: Boolean,
) {
    if (sizeShown) item {
        Setting(
            title = stringResource(R.string.settings_text_size),
            value = when (state.size) {
                Size.SMALL -> stringResource(R.string.text_size_small)
                Size.MEDIUM -> stringResource(R.string.text_size_medium)
                Size.LARGE -> stringResource(R.string.text_size_large)
            },
            onClick = { onSize(next(state.size)) },
        )
    }
    if (sizeShown) item {
        Toggle(
            title = stringResource(R.string.settings_size_per_sheet),
            // The other setting whose cost a label cannot carry. What it does is
            // plain; what it is held against is not. A size belongs to the sheet's
            // address, so a rename here carries it and a sheet renamed by another
            // app comes back at the size above.
            note = stringResource(R.string.settings_size_per_sheet_note),
            checked = state.sizePerSheet,
            onClick = onSizePerSheet,
        )
    }
    item {
        Toggle(
            title = stringResource(R.string.settings_word_count),
            // The one setting whose reason a label cannot carry, so it gets the
            // second line the house style reserves for exactly that: the count is
            // runs of non-whitespace, and that is not what a word is in every
            // language.
            note = stringResource(R.string.settings_word_count_note),
            checked = state.wordCount,
            onClick = onWordCount,
        )
    }
    item {
        // Asked for from the forum: a folder that Notes also reads wants `.md`.
        // Only the name changes; the page writes the same plain text either way.
        Setting(
            title = stringResource(R.string.settings_format),
            value = when (state.format) {
                Format.PLAIN -> stringResource(R.string.settings_format_plain)
                Format.MARKDOWN -> stringResource(R.string.settings_format_markdown)
            },
            onClick = { onFormat(next(state.format)) },
        )
    }
}

/** The four ways the screen can be held, to pick one from. Pressing a row picks it and closes. */
@Composable
private fun TurnDialog(chosen: Turn, onPick: (Turn) -> Unit, onDismiss: () -> Unit) {
    val names = listOf(
        Turn.UPRIGHT to stringResource(R.string.settings_turn_upright),
        Turn.ACROSS to stringResource(R.string.settings_turn_across),
        Turn.AROUND to stringResource(R.string.settings_turn_around),
        Turn.DEVICE to stringResource(R.string.settings_turn_device),
    )
    EInkDialog(onDismiss = onDismiss) {
        TextMMD(
            text = stringResource(R.string.settings_turn),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(8.dp))
        for ((turn, name) in names) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .semantics { role = Role.RadioButton; selected = turn == chosen }
                    .clickable { onPick(turn) },
            ) {
                RadioButtonMMD(selected = turn == chosen, onClick = null)
                Spacer(Modifier.width(8.dp))
                TextMMD(text = name, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/**
 * The folder, said the way the reader named it rather than the way the provider did.
 *
 * A tree address ends in the document id, which for the ordinary storage provider is
 * `primary:Documents/Writing`. The part after the colon is the path the reader would
 * recognise; anything else is shown whole rather than guessed at.
 */
private fun folderName(folder: Uri): String {
    val last = folder.lastPathSegment ?: return folder.toString()
    return last.substringAfter(':', last).ifBlank { last }
}

/**
 * A setting that is on or off. A switch rather than a value to cycle, because that is what
 * this shop's library draws for a boolean; `onCheckedChange = null` is the documented way to
 * let the row around it take the press.
 */
@Composable
private fun Toggle(title: String, note: String?, checked: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { role = Role.Switch; toggleableState = ToggleableState(checked) }
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            TextMMD(text = title, style = MaterialTheme.typography.bodyMedium)
            if (note != null) TextMMD(text = note, style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.width(16.dp))
        SwitchMMD(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun Setting(title: String, value: String, onClick: () -> Unit, note: String? = null, opens: Boolean = false) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            TextMMD(text = title, style = MaterialTheme.typography.bodyMedium)
            TextMMD(text = value, style = MaterialTheme.typography.labelSmall)
            if (note != null) TextMMD(text = note, style = MaterialTheme.typography.labelSmall)
        }
        // Only a row with a page behind it carries the mark; it says nothing a reader needs read out.
        if (opens) TextMMD(text = "›", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 12.dp).clearAndSetSemantics { })
    }
}
