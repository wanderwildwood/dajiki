package com.wanderwildwood.dajiki.ui

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mudita.mmd.components.buttons.OutlinedButtonMMD
import com.mudita.mmd.components.divider.HorizontalDividerMMD
import com.mudita.mmd.components.text.TextMMD
import com.wanderwildwood.dajiki.R
import android.content.res.Configuration
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalConfiguration
import com.wanderwildwood.dajiki.write.Looking
import com.wanderwildwood.dajiki.write.PageState
import com.wanderwildwood.dajiki.write.Preview
import com.wanderwildwood.dajiki.write.Sheet
import com.wanderwildwood.dajiki.write.Showing
import java.time.LocalDate

/** What the folder screen can be asked to do, gathered so the screen and its three views share one list. */
class FolderActions(
    val chooseFolder: () -> Unit,
    val open: (Sheet, Int?) -> Unit,
    val newSheet: () -> Unit,
    val today: () -> Unit,
    val delete: (Sheet) -> Unit,
    val preview: (List<Sheet>) -> Unit,
    val settings: () -> Unit,
    val show: (Showing) -> Unit,
    val stepMonth: (Long) -> Unit,
    val pickDay: (LocalDate) -> Unit,
    val thisMonth: () -> Unit,
    val search: (String) -> Unit,
)

/**
 * The folder: what is in it, and a way to start something new.
 *
 * This screen carries the bar, and so it carries the cog. The page has neither, which is the
 * right way round — the folder is where you are between pieces of work, and the page is the
 * work.
 *
 * Three ways of looking at the one folder, as tabs: the sheets newest first, a month of days
 * with a mark on each day there is writing, and a search through every sheet. Held across, the
 * panel is short, so the tabs go up into the bar in the title's place (as Sky does) and the
 * views keep the rest; held upright there is room for both.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen(state: PageState, looking: Looking, previews: Map<Uri, Preview>, act: FolderActions) {
    val wide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val labels = listOf(
        stringResource(R.string.files_tab_sheets),
        stringResource(R.string.files_tab_days),
        stringResource(R.string.files_tab_search),
    )
    val tabs: @Composable (Modifier, Boolean) -> Unit = { modifier, rule ->
        StoneTabs(
            labels = labels,
            selected = looking.showing.ordinal,
            onSelect = { act.show(Showing.entries[it]) },
            modifier = modifier,
            rule = rule,
        )
    }
    val cog: @Composable () -> Unit = { BarButton(Icons.Settings, stringResource(R.string.files_cd_settings), act.settings) }
    // New sheet, on the Sheets tab, once there is a folder to put one in.
    val add: @Composable () -> Unit = {
        if (state.folder != null && looking.showing == Showing.SHEETS) {
            BarButton(Icons.Add, stringResource(R.string.files_new_sheet), act.newSheet)
        }
    }
    val wideBar: @Composable () -> Unit = {
        Column {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                tabs(Modifier.weight(1f), false)
                cog()
                add()
                Spacer(Modifier.width(8.dp))
            }
            HorizontalDividerMMD()
        }
    }
    // Held across, By day needs the full height for six weeks of days at least 48 dp tall, so
    // the bar moves down beside the month instead of across the top (see DaysView).
    val barBesideMonth = wide && state.folder != null && looking.showing == Showing.DAYS

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            when {
                state.folder == null -> TopAppBarMMD(
                    title = { TextMMD(text = stringResource(R.string.app_name)) },
                    actions = { cog() },
                )

                barBesideMonth -> Unit

                wide -> wideBar()

                else -> Column {
                    TopAppBarMMD(
                        title = { TextMMD(text = stringResource(R.string.app_name)) },
                        actions = {
                            cog()
                            add()
                        },
                    )
                    tabs(Modifier, true)
                }
            }
        },
    ) { contentPadding ->
        Box(Modifier.fillMaxSize().padding(contentPadding)) {
            when {
                state.folder == null -> NoFolder(act.chooseFolder)
                looking.showing == Showing.DAYS -> DaysView(state.sheets, looking, act, bar = if (barBesideMonth) wideBar else null)
                looking.showing == Showing.SEARCH -> SearchView(looking, act)
                else -> SheetList(state, previews, act)
            }
        }
    }
}

/**
 * Before there is anywhere to write.
 *
 * It says where the writing will live, because that is the one thing about this app a reader
 * cannot guess: most note apps keep their notes inside themselves, and this one does not.
 */
@Composable
private fun NoFolder(onChooseFolder: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        TextMMD(
            text = stringResource(R.string.files_no_folder_title),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.height(8.dp))
        TextMMD(
            text = stringResource(R.string.files_no_folder_body),
            style = MaterialTheme.typography.labelSmall,
        )
        Spacer(Modifier.height(20.dp))
        OutlinedButtonMMD(
            onClick = onChooseFolder,
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) { TextMMD(text = stringResource(R.string.files_choose_folder), style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
internal fun BarButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier.size(48.dp).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp),
        )
    }
}
