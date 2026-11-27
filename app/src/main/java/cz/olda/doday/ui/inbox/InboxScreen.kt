package cz.olda.doday.ui.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.data.InboxItem
import cz.olda.doday.ui.format.DayFormats
import cz.olda.doday.ui.shell.Destination
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors

/**
 * What Olda has captured and not yet given a time.
 *
 * A plain list, and nothing more. The Inbox proper — goals with progress rings, free time as
 * bars, suggestions in the gaps — is Phase 4, and Phase 5's Plán is what turns an item into a
 * real slot by dragging. This exists now because Phase 3 lets a line be saved without a
 * calendar, and something captured has to land somewhere he can see it.
 */
@Composable
fun InboxScreen(
    items: List<InboxItem>,
    onOpen: (InboxItem) -> Unit,
    onDelete: (InboxItem) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    val colors = LocalDoDayColors.current

    Box(modifier = modifier.fillMaxSize().testTag("screen-${Destination.INBOX.name}")) {
        if (items.isEmpty()) {
            Text(
                text = stringResource(R.string.inbox_empty),
                style = DoDayType.bodySoft,
                color = colors.textSecondary,
                modifier = Modifier.align(Alignment.Center).padding(32.dp),
            )
            return@Box
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.inbox_captured),
                    style = DoDayType.title,
                    color = colors.text,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
            items(items, key = { it.id }) { captured ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inbox-${captured.id}")
                        .clip(DoDayShape.row)
                        .background(colors.surface)
                        .clickable(role = Role.Button) { onOpen(captured) }
                        .semantics(mergeDescendants = true) {}
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = captured.title, style = DoDayType.body, color = colors.text)
                        Text(
                            text = captured.saying(),
                            style = DoDayType.small,
                            color = colors.textSecondary,
                        )
                    }
                    Text(
                        text = stringResource(R.string.inbox_delete),
                        style = DoDayType.small,
                        color = colors.textSecondary,
                        modifier = Modifier
                            .testTag("inbox-delete-${captured.id}")
                            .clip(DoDayShape.chip)
                            .clickable(role = Role.Button) { onDelete(captured) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

/** How long it needs, and the day it asked for if it asked for one. */
@Composable
private fun InboxItem.saying(): String {
    val length = stringResource(R.string.inbox_length, lengthMinutes / 60, lengthMinutes % 60)
    val wish = wishedFor ?: return length
    return DayFormats.dayHeader(wish.toLocalDate()) + " " + DayFormats.time(wish.toLocalTime()) +
        " · " + length
}
