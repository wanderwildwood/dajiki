package com.wanderwildwood.dajiki.ui

import android.content.res.Configuration
import android.view.KeyCharacterMap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mudita.mmd.components.divider.HorizontalDividerMMD
import com.mudita.mmd.components.text.TextMMD
import com.wanderwildwood.dajiki.R
import com.wanderwildwood.dajiki.write.Opened
import com.wanderwildwood.dajiki.write.Size
import com.wanderwildwood.dajiki.write.next
import com.wanderwildwood.dajiki.write.countWords
import com.wanderwildwood.dajiki.write.fieldStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * The page. Everything else in the app exists to get here and then get out of the way.
 *
 * **There is no top bar**, which is the one place this app departs from the house style, and
 * the reason is the shape of the screen it is written for. Held across, the panel is about
 * 320dp tall; a 64dp bar is a fifth of it, and a fifth of a writing surface spent saying the
 * name of the app the reader just opened is the wrong trade on the one screen where the
 * content *is* the app. The single line at the foot carries the way back and the count, and
 * the cog lives on the folder screen, which has a bar to hang it from.
 *
 * The text field holds the text itself rather than reading it back out of the view model. A
 * keystroke has to land synchronously: put a flow between the key and the glyph and a fast
 * typist on a real keyboard loses characters, which on a writing app is the only unforgivable
 * bug there is.
 */
@Composable
fun PageScreen(
    opened: Opened,
    size: Size,
    unsaved: Boolean,
    showWordCount: Boolean,
    currentText: () -> String,
    onEdited: (String) -> Unit,
    onSaveNow: () -> Unit,
    onNew: () -> Unit,
    onToday: () -> Unit,
    onFiles: () -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onSize: (Size) -> Unit,
    fullScreen: Boolean,
    onFullScreen: () -> Unit,
) {
    /*
     * The text lives in a TextFieldState rather than in a value this screen hands back and
     * forth, and that is what brings undo with it: the state keeps its own edit history and
     * the field maps Ctrl-Z and Ctrl-Shift-Z onto it. A writing app that cannot take back the
     * last thing you typed is wrong, and an undo stack written by hand here would be a worse
     * copy of the one already in the library.
     *
     * Keyed on the opened sheet, so opening another one starts a fresh field with a fresh
     * history rather than carrying the last sheet's cursor, or its undo, into it. The cursor
     * starts at the end: a sheet is almost always opened to carry on, and the alternative is a
     * reader who types their next sentence into the top of the last one. A sheet opened from a
     * search is the exception, and starts at the word that was found.
     *
     * The words come from the view model as they are now, not from [opened]: the field is made
     * again each time the page comes back from under the lock screen or a rebuilt activity,
     * and [opened] still holds the sheet as it was when it opened. See [fieldStart].
     */
    val field = remember(opened) {
        val (text, at) = fieldStart(opened.text, opened.at, currentText())
        TextFieldState(text, TextRange(at))
    }

    // Every change out to the view model, which does its own waiting before it writes. A
    // change that leaves the text as it was is dropped there rather than here.
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.collectLatest(onEdited)
    }

    /**
     * The count trails the typing by a moment on purpose. Recomputing it per keystroke is
     * cheap, but *showing* it per keystroke is not: the foot of the screen would repaint on
     * every character, and a repaint on this panel is a visible flash. Keyed on the text, so
     * each keystroke restarts the wait and the count lands once the writer pauses.
     */
    var words by remember(opened) { mutableIntStateOf(countWords(field.text.toString())) }
    // Keyed on the setting as well, so that turning the count off also stops the counting.
    LaunchedEffect(field, showWordCount) {
        if (!showWordCount) return@LaunchedEffect
        snapshotFlow { field.text.toString() }.collectLatest { text ->
            delay(WORD_COUNT_PAUSE)
            words = countWords(text)
        }
    }

    val focus = remember { FocusRequester() }
    LaunchedEffect(opened) { focus.requestFocus() }

    var renaming by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            // No keyboard inset is applied here: the manifest asks for adjustResize, so
            // the window has already shrunk by the time a soft keyboard is up, and
            // padding it again would leave a second gap the same size. This app expects
            // a real keyboard anyway, and then there is no inset at all.
            .background(MaterialTheme.colorScheme.surface),
    ) {
        BasicTextField(
            state = field,
            lineLimits = TextFieldLineLimits.MultiLine(),
            /*
             * Three steps of the house scale, taken far enough apart to be worth choosing
             * between. The body ramp is not: bodySmall, bodyMedium and bodyLarge are 16 (the
             * house floor, raised from 15), 18 and 20sp; at 15, 18 and 20 this panel measured
             * 17, 20 and 21 pixels of cap height — one pixel between Medium and Large, and a reader who moved the setting and saw
             * nothing move reported the setting as broken. That ramp sizes a label beside a
             * switch; this is the text somebody reads at arm's length for an afternoon.
             */
            textStyle = when (size) {
                Size.SMALL -> MaterialTheme.typography.bodySmall
                Size.MEDIUM -> MaterialTheme.typography.bodyLarge
                Size.LARGE -> MaterialTheme.typography.headlineLarge
            }.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .focusRequester(focus)
                .onPreviewKeyEvent { event -> shortcut(event, onSaveNow, onNew, onToday, onFiles) }
                .textActions(field),
        )

        // Full screen is the text field and nothing else: no foot, no count, no way out on the
        // glass. Back (and Escape) leave it, which MainActivity handles.
        if (!fullScreen) HorizontalDividerMMD()
        if (!fullScreen) Foot(
            name = opened.sheet.name,
            words = words.takeIf { showWordCount },
            unsaved = unsaved,
            size = size,
            onFiles = onFiles,
            onRename = { renaming = true },
            onSize = { onSize(next(size)) },
            onFullScreen = onFullScreen,
        )
    }

    if (renaming) {
        RenameDialog(
            name = opened.sheet.name,
            onRename = onRename,
            onDelete = onDelete,
            onDismiss = { renaming = false },
        )
    }
}

/**
 * The keyboard shortcuts, which are the point of a writing app on a device with a real
 * keyboard: a writer who has both hands on the keys should not have to reach for the screen
 * to save, start a page or go back to the folder.
 *
 * Ctrl-S, Ctrl-N and Ctrl-O because those are what a writer's fingers already do, Ctrl-T for
 * today's page because a diary is opened every day, and Escape
 * because a keyboard case has one and nothing else here uses it. Anything not claimed here
 * falls through untouched, which is what leaves the text field's own Home, End, page keys,
 * shift-selection and word-wise arrows working — none of that is reimplemented, because the
 * platform's text field already does all of it correctly the moment a hardware key reaches it.
 */
private fun shortcut(
    event: androidx.compose.ui.input.key.KeyEvent,
    onSaveNow: () -> Unit,
    onNew: () -> Unit,
    onToday: () -> Unit,
    onFiles: () -> Unit,
): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    // A key held down repeats; a shortcut acts on the first press only, or a held Ctrl+N
    // would start a new sheet for every repeat. The repeats are still taken here.
    val first = event.nativeKeyEvent.repeatCount == 0
    if (event.key == Key.Escape) {
        if (first) onFiles()
        return true
    }
    // Ctrl, and NOT Alt. On a good many layouts AltGr arrives as Ctrl+Alt together, and
    // without the second half of this test the shortcuts eat the reader's own alphabet: on
    // the Polish programmer's layout AltGr+S is ś, AltGr+N is ń and AltGr+O is ó, which is
    // all three of these letters. A Polish writer would have pressed for an accent and been
    // sent to the folder instead - and Polish is the first language in the store's own list.
    // Anything held with Alt belongs to the text field, whatever else is held with it.
    if (!event.isCtrlPressed || event.isAltPressed) return false
    return when (printed(event)) {
        's' -> { if (first) onSaveNow(); true }
        'n' -> { if (first) onNew(); true }
        'o' -> { if (first) onFiles(); true }
        't' -> { if (first) onToday(); true }
        else -> false
    }
}

/**
 * The letter printed on the key, under whatever layout the reader is using.
 *
 * Matching the key *code* would bind these shortcuts to positions on a US keyboard rather
 * than to letters. That happens to survive AZERTY, where S, N and O sit where they do on
 * QWERTY, and it does not survive Dvorak, where Ctrl-S would fall on whichever key happens
 * to occupy the QWERTY S position and the key marked S would do nothing at all.
 *
 * Asked with no modifiers, so that the answer is the letter on the keycap rather than
 * whatever Shift or anything else held at the time would have produced. A key that prints
 * nothing, and a dead key - which comes back with the combining flag set rather than as a
 * character - are both "not a letter", which is the right answer for a shortcut.
 */
private fun printed(event: androidx.compose.ui.input.key.KeyEvent): Char? {
    val code = event.nativeKeyEvent.getUnicodeChar(0)
    if (code == 0 || (code and KeyCharacterMap.COMBINING_ACCENT) != 0) return null
    return code.toChar().lowercaseChar()
}

/**
 * One line at the foot: the way back on the left, what the sheet is called and how long it is
 * on the right. Held upright there is not the width for the name in that line, so it has a
 * line of its own above: it is the way to renaming and deleting, and must always be there.
 *
 * The word "Files" is there rather than a bare chevron because this is the only door out of
 * the page, and a door nobody finds is a door that is not there.
 */
@Composable
private fun Foot(
    name: String,
    words: Int?,
    unsaved: Boolean,
    size: Size,
    onFiles: () -> Unit,
    onRename: () -> Unit,
    onSize: () -> Unit,
    onFullScreen: () -> Unit,
) {
    val upright = LocalConfiguration.current.orientation != Configuration.ORIENTATION_LANDSCAPE
    if (upright) Box(Modifier.fillMaxWidth().padding(horizontal = 9.dp)) { FootName(name, onRename) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clickable(onClick = onFiles)
                .padding(start = 16.dp, end = 8.dp),
        ) {
            Icon(
                imageVector = Icons.Back,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            TextMMD(text = stringResource(R.string.page_files), style = MaterialTheme.typography.labelSmall)
        }

        // The size, where the text it sizes is on the screen to judge it by. Settings has
        // the same three steps and is where a reader who has not found this one will look,
        // but the size of a page is a question you can only answer while looking at the page.
        // The word rather than a glyph: a row here says what it is, the same as any other.
        if (!DarkMode.phoneDecides(LocalContext.current)) TextMMD(
            text = when (size) {
                Size.SMALL -> stringResource(R.string.text_size_small)
                Size.MEDIUM -> stringResource(R.string.text_size_medium)
                Size.LARGE -> stringResource(R.string.text_size_large)
            },
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clickable(onClick = onSize)
                .padding(horizontal = 7.dp)
                .wrapContentHeight(Alignment.CenterVertically),
        )

        // Hides the status bar and everything of the app's own but the words. Back comes out.
        TextMMD(
            text = stringResource(R.string.page_full_screen),
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clickable(onClick = onFullScreen)
                .padding(horizontal = 7.dp)
                .wrapContentHeight(Alignment.CenterVertically),
        )

        if (upright) {
            Spacer(Modifier.weight(1f))
        } else {
            // It takes what room is left and gives way first. Where that is less than a
            // tappable line takes (48 dp) it spilled over the word count, so it is left out.
            BoxWithConstraints(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                if (maxWidth >= FOOT_NAME_MIN) FootName(name, onRename)
            }
        }
        val wordCount = words?.let { pluralStringResource(R.plurals.page_word_count, it, it) }
        val notSaved = stringResource(R.string.page_not_saved)
        TextMMD(
            text = buildString {
                if (wordCount != null) {
                    append("· ")
                    append(wordCount)
                }
                // Said in words rather than shown as a dot. A dot on a panel with sixteen
                // greys is a speck the reader has to learn the meaning of, and this is the
                // one thing on the screen they might need to act on.
                if (unsaved) append(" $notSaved")
            },
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(end = 16.dp, top = 10.dp, bottom = 10.dp),
        )
    }
}

/**
 * The sheet's name, the way in to renaming or deleting it. A sheet is named for the minute it
 * was started, which is no name at all by the third one, and the place a reader looks for what
 * a thing is called is the place it is written. One line, ending in "…" rather than pushing
 * anything off the edge; where even that is too long, the extension goes first:
 * "2026-11-08" says which page this is, ".txt" does not.
 */
@Composable
private fun FootName(name: String, onClick: () -> Unit) {
    var stemOnly by remember(name) { mutableStateOf(false) }
    TextMMD(
        text = if (stemOnly) name.substringBeforeLast('.', name) else name,
        style = MaterialTheme.typography.labelSmall,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (it.hasVisualOverflow && !stemOnly) stemOnly = true },
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clickable(onClickLabel = stringResource(R.string.page_cd_sheet), onClick = onClick)
            .padding(start = 7.dp, end = 4.dp)
            .wrapContentHeight(Alignment.CenterVertically),
    )
}

private const val WORD_COUNT_PAUSE = 400L

/** The least room the sheet's name is drawn in at the foot: one tappable line. */
private val FOOT_NAME_MIN = 48.dp
