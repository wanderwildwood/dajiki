package com.wanderwildwood.dajiki.ui

import android.content.res.Configuration
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mudita.mmd.components.buttons.OutlinedButtonMMD
import com.mudita.mmd.components.text.TextMMD
import com.mudita.mmd.components.text_field.TextFieldMMD
import com.wanderwildwood.dajiki.R
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/**
 * Give the sheet a name, or be rid of it: the bin beside the title asks "tap again".
 *
 * A dialog, which this shop otherwise avoids, because there is nowhere else to put a name
 * being typed: the row cannot ask this one, and the page is the thing being named.
 *
 * The field is **prefilled** with the current name rather than showing it as a placeholder.
 * A placeholder is drawn only while a field is empty *and* focused, so on an unfocused empty
 * box it renders nothing at all and reads as "this sheet has no name" — which is how a form
 * ends up lying about its own contents.
 *
 * The extension is left off what is offered and put back by the folder if the reader does not
 * type one, so renaming a sheet is typing a name rather than remembering to keep `.txt` on the
 * end of it.
 */
@Composable
fun RenameDialog(name: String, onRename: (String) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    val base = remember(name) { name.substringBeforeLast('.', name) }
    var value by remember(name) {
        mutableStateOf(TextFieldValue(base, TextRange(base.length)))
    }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    val commit = {
        onRename(value.text)
        onDismiss()
    }

    EInkDialog(onDismiss = onDismiss) {
        // A dialog is its own window, so it has its own armed scope, around all of it: a tap
        // anywhere else in the dialog takes the question back.
        ArmedScope {
            Column {
                // Asked from inside the dialog, a frame after it is drawn: the field lives in the
                // dialog's own window, which a request made from the screen beneath does not reach,
                // so the name opened without the cursor in it or the keyboard up.
                LaunchedEffect(Unit) {
                    withFrameNanos { }
                    runCatching { focus.requestFocus() }
                    keyboard?.show()
                }
                // Beside the title, so it stays above an on-screen keyboard.
                DeleteTitle(
                    onDelete = {
                        onDismiss()
                        onDelete()
                    },
                )

                // The keyboard's own key finishes this, not just the button.
                //
                // Held across, an on-screen keyboard takes most of a 480 tall panel, and it pushed
                // the Cancel and Rename buttons up behind itself: the dialog was unfinishable
                // without first dismissing the keyboard, which nothing on the screen said to do.
                // A writerdeck has a real keyboard and never sees this, but the phone it is a fork
                // of does, every time. Done also means Enter finishes it on a hardware keyboard,
                // which is what a typist's hands will do anyway.
                val field: @Composable (Modifier) -> Unit = { modifier ->
                    TextFieldMMD(
                        value = value,
                        onValueChange = { value = it },
                        modifier = modifier.focusRequester(focus),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { commit() }),
                    )
                }
                val cancel: @Composable (Modifier) -> Unit = { modifier ->
                    OutlinedButtonMMD(onClick = onDismiss, modifier = modifier.height(48.dp)) {
                        TextMMD(text = stringResource(R.string.rename_cancel), style = MaterialTheme.typography.bodySmall)
                    }
                }
                val rename: @Composable (Modifier) -> Unit = { modifier ->
                    OutlinedButtonMMD(onClick = commit, modifier = modifier.height(48.dp)) {
                        TextMMD(text = stringResource(R.string.rename_confirm), style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                    // Held across, the keyboard leaves room for one row under the title: the buttons go
                    // beside the field, so they stay above the keyboard and can be pressed.
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        field(Modifier.weight(1f))
                        Spacer(Modifier.width(10.dp))
                        cancel(Modifier.width(110.dp))
                        Spacer(Modifier.width(8.dp))
                        rename(Modifier.width(110.dp))
                    }
                } else {
                    Spacer(Modifier.height(14.dp))
                    field(Modifier.fillMaxWidth())
                    Spacer(Modifier.height(18.dp))
                    Row(Modifier.fillMaxWidth()) {
                        cancel(Modifier.weight(1f))
                        Spacer(Modifier.width(10.dp))
                        rename(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * The dialog's title with the bin at its end. Armed, the question takes the whole line, and the
 * next tap on it deletes; a tap anywhere else in the dialog, or Back, puts the title back.
 */
@Composable
private fun DeleteTitle(onDelete: () -> Unit) {
    var armed by rememberArmedFlag()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(
                if (armed) {
                    Modifier.clickable {
                        armed = false
                        onDelete()
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        TextMMD(
            text = stringResource(if (armed) R.string.files_delete_armed else R.string.rename_title),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(48.dp)
                .then(if (armed) Modifier else Modifier.clickable { armed = true }),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Delete,
                contentDescription = if (armed) null else stringResource(R.string.files_cd_delete),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
