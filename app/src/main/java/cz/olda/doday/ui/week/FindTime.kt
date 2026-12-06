package cz.olda.doday.ui.week

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.ui.inbox.GoalRing
import cz.olda.doday.ui.inbox.Offer
import cz.olda.doday.ui.inbox.goalCounting
import cz.olda.doday.ui.inbox.slotSaying
import cz.olda.doday.ui.layout.ThumbTarget
import cz.olda.doday.ui.motion.rowMotion
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors
import java.time.LocalDateTime

/**
 * "Najdi čas tento týden" — what to do about the week the bands above have just shown.
 *
 * The bands answer "where is this week busy"; they have never answered "so when do I run". The
 * mockup has had this section under them all along and it was the last thing on Týden left
 * unbuilt, which is why the screen stopped a little over half way down.
 *
 * One row per goal that is behind, and never a row for one that is not: a heading over an empty
 * space says less than the space does, so an empty list draws nothing at all. The times come
 * from `offersFor`, which is `slots`' own answer — the chip here, the chip in the Inbox, the
 * ghosts in Den and Agenda and the home screen's cards can never name three different Tuesdays.
 *
 * Two chips rather than one where the week allows it. A single offer is a yes-or-no question
 * and a week is not; the second is always another day, so the pair is a choice rather than two
 * halves of one evening. The first is filled, because it is the one Do-day would pick.
 *
 * Nothing here scrolls the bands away: this is its own list, under them.
 */
@Composable
fun FindTime(
    offers: List<Offer>,
    onAccept: (Offer, LocalDateTime) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    if (offers.isEmpty()) return
    val colors = LocalDoDayColors.current

    LazyColumn(
        modifier = modifier.fillMaxWidth().testTag("find-time"),
        contentPadding = contentPadding,
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = stringResource(R.string.week_find_time),
                    style = DoDayType.heading,
                    color = colors.ink,
                    modifier = Modifier.weight(1f),
                )
                // What the dashed marks on the bands above are. Said once, quietly, rather than
                // left for him to work out from a capsule that is drawn differently.
                Text(
                    text = stringResource(R.string.week_find_time_hint),
                    style = DoDayType.small,
                    color = colors.quietInk,
                )
            }
        }

        itemsIndexed(offers, key = { _, offer -> offer.goal.id }) { index, offer ->
            Column(modifier = rowMotion()) {
                // A hairline between rows and none above the first: the mockup draws these on
                // the paper, not as cards, and a line under the heading would box it in.
                if (index > 0) HorizontalDivider(thickness = 1.dp, color = colors.lines)
                OfferRow(offer = offer, onAccept = onAccept)
            }
        }
    }
}

@Composable
private fun OfferRow(offer: Offer, onAccept: (Offer, LocalDateTime) -> Unit) {
    val colors = LocalDoDayColors.current
    val id = offer.goal.id

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("find-time-$id")
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GoalRing(done = offer.done, target = offer.goal.timesPerPeriod)

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = offer.goal.title,
                style = DoDayType.body,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = goalCounting(offer.goal, offer.done),
                style = DoDayType.small,
                color = colors.quietInk,
                modifier = Modifier.testTag("find-time-count-$id"),
            )
        }

        // Spaced tightly so two chips and a title share a narrow phone; the chips keep their
        // own 48 dp of room through `ThumbTarget`, which overlaps into this spacing.
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TimeChip(
                tag = "find-time-at-$id",
                at = offer.at,
                filled = true,
                onClick = { onAccept(offer, offer.at) },
            )
            offer.orElse?.let { other ->
                TimeChip(
                    tag = "find-time-else-$id",
                    at = other,
                    filled = false,
                    onClick = { onAccept(offer, other) },
                )
            }
        }
    }
}

/**
 * One time he can take, as a chip.
 *
 * Filled for the one Do-day would pick and soft for the other, which is the mockup's own way of
 * saying that the two are not equals without writing the word "nebo" on the screen.
 */
@Composable
private fun TimeChip(tag: String, at: LocalDateTime, filled: Boolean, onClick: () -> Unit) {
    val colors = LocalDoDayColors.current
    ThumbTarget(tag = tag, onClick = onClick) {
        Text(
            text = slotSaying(at),
            style = DoDayType.timeSmall,
            color = if (filled) colors.onAccent else colors.accentText,
            modifier = Modifier
                .clip(DoDayShape.chip)
                .background(if (filled) colors.accent else colors.accentSoft)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}
