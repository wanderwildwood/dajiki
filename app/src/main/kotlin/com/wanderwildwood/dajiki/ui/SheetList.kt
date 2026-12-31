package com.wanderwildwood.dajiki.ui

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mudita.mmd.components.text.TextMMD
import com.wanderwildwood.dajiki.R
import com.wanderwildwood.dajiki.write.DatedName
import com.wanderwildwood.dajiki.write.LockScope
import com.wanderwildwood.dajiki.write.PageState
import com.wanderwildwood.dajiki.write.Preview
import com.wanderwildwood.dajiki.write.Reading
import com.wanderwildwood.dajiki.write.Sheet
import com.wanderwildwood.dajiki.write.datedName
import com.wanderwildwood.dajiki.write.isDiaryPage
import com.wanderwildwood.dajiki.write.isThisWeek
import com.wanderwildwood.dajiki.write.ownName
import com.wanderwildwood.dajiki.write.sheetsTab
import com.wanderwildwood.dajiki.write.todayPage
import android.net.Uri
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Date
import java.util.Locale

/**
 * The Sheets tab: today's page first, whether or not it is there yet, then the rest newest
 * first, each under the day or its own name with its first line.
 */
@Composable
internal fun SheetList(state: PageState, previews: Map<Uri, Preview>, act: FolderActions) {
    val today = LocalDate.now()
    val page = todayPage(state.sheets, today, state.format)
    val rest = sheetsTab(state.sheets, state.diaryFolder).filterNot { it.uri == page?.uri }
    // With the diary locked, a day's page is not read for the list: its first line is its writing.
    val locked = state.lock == LockScope.DIARY && !state.unlocked
    fun hidden(sheet: Sheet) = locked && isDiaryPage(sheet)
    LaunchedEffect(state.sheets, state.diaryFolder, locked) {
        act.preview((listOfNotNull(page) + rest).filterNot(::hidden))
    }
    // How many sheets each day has in the list, today's first row among them.
    val onDay = (rest.mapNotNull { datedName(it.name)?.day } + today).groupingBy { it }.eachCount()

    PagedColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 12.dp),
        showCutRow = true,
    ) {
        item {
            val preview = page?.takeUnless(::hidden)?.let { previews[it.uri] }
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable(onClick = act.today)
                    .padding(vertical = 14.dp),
            ) {
                RowTitle(stringResource(R.string.files_today))
                // Until there is something to show a line of, the date.
                RowLine(if (preview == null) longDay(today) else said(preview))
            }
            DottedRule(start = 0.dp, end = 0.dp)
        }

        if (rest.isEmpty() && page == null) {
            item {
                // Three states, not two. A cold start can take the better part of ten
                // seconds to get the folder back, and "nothing here" during those seconds
                // tells a writer their work is gone. A word rather than a spinner: nothing
                // on this panel animates.
                TextMMD(
                    text = when (state.reading) {
                        Reading.NOT_YET -> stringResource(R.string.files_reading)
                        Reading.DONE -> stringResource(R.string.files_empty)
                        Reading.FAILED -> stringResource(R.string.files_read_failed)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(vertical = 14.dp),
                )
            }
        }

        itemsIndexed(rest, key = { _, it -> it.uri.toString() }) { i, sheet ->
            val dated = datedName(sheet.name)
            val title = if (dated == null) {
                ownName(sheet.name)
            } else {
                dayTitle(dated, today, several = (onDay[dated.day] ?: 0) > 1)
            }
            Column {
                SheetRow(
                    uri = sheet.uri,
                    title = title,
                    preview = if (hidden(sheet)) null else previews[sheet.uri],
                    hidden = hidden(sheet),
                    onOpen = { act.open(sheet, null) },
                    onDelete = { act.delete(sheet) },
                )
                if (i < rest.lastIndex) DottedRule(start = 0.dp, end = 0.dp)
            }
        }
    }
}

/**
 * One sheet. Deleting is inside the sheet; only a sheet that cannot be read, and so cannot be
 * opened, keeps the bin on its row, asking "tap again" in the row as it always has.
 */
@Composable
private fun SheetRow(
    uri: Uri,
    title: String,
    preview: Preview?,
    hidden: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    var armed by rememberArmedFlag(uri)
    val unreadable = preview != null && preview.line == null

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { if (armed) armed = false else onOpen() }
            .padding(vertical = 14.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            RowTitle(if (armed) stringResource(R.string.files_delete_armed) else title)
            // A line's room is held while it is being read, so the rows do not move.
            if (!hidden) RowLine(if (preview == null) " " else said(preview))
        }
        if (unreadable) {
            // 48 dp to press, the 24 dp drawing in the middle of it.
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable { if (armed) onDelete() else armed = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Delete,
                    contentDescription = if (armed) stringResource(R.string.files_delete_armed) else stringResource(R.string.files_cd_delete),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun RowTitle(text: String) {
    TextMMD(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Bold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun RowLine(text: String) {
    TextMMD(text = text, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun said(preview: Preview): String = when {
    preview.line == null -> stringResource(R.string.files_unreadable)
    preview.line.isEmpty() -> stringResource(R.string.files_empty_sheet)
    else -> preview.line
}

/** "Today", "Saturday" or the date, with the time where the day has more than one sheet. */
@Composable
private fun dayTitle(dated: DatedName, today: LocalDate, several: Boolean): String {
    val zone = ZoneId.systemDefault()
    val day = when {
        dated.day == today -> stringResource(R.string.files_today)
        isThisWeek(dated.day, today) -> dated.day.dayOfWeek.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault())
        else -> {
            val skeleton = if (dated.day.year == today.year) "MMMMd" else "MMMMdyyyy"
            val pattern = DateFormat.getBestDateTimePattern(Locale.getDefault(), skeleton)
            java.text.SimpleDateFormat(pattern, Locale.getDefault())
                .format(Date.from(dated.day.atStartOfDay(zone).toInstant()))
        }
    }
    val time = dated.time?.takeIf { several }?.let {
        DateFormat.getTimeFormat(LocalContext.current).format(Date.from(dated.day.atTime(it).atZone(zone).toInstant()))
    }
    return (if (time == null) day else stringResource(R.string.files_day_time, day, time)) + dated.tail
}
