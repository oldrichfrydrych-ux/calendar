package cz.olda.doday.ui.plan

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.ui.format.CzechCount
import cz.olda.doday.ui.format.czechCount
import cz.olda.doday.ui.theme.DoDayShape
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors

/**
 * The store: everything waiting for a time, as chips a finger can pick up.
 *
 * Goals that are behind and *Někdy* items together, as the mockup draws them. A chip carries
 * only what a decision needs — the word, how long it needs, and for a goal how it is going.
 */
@Composable
fun PlanStrip(
    rows: List<Plannable>,
    modifier: Modifier = Modifier,
    chip: @Composable (Plannable) -> Modifier = { Modifier },
) {
    val colors = LocalDoDayColors.current

    Column(
        modifier = modifier
            .clip(DoDayShape.row)
            .background(colors.surface)
            .verticalScroll(rememberScrollState())
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(R.string.plan_strip),
            style = DoDayType.small,
            color = colors.textSecondary,
            modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
        )

        if (rows.isEmpty()) {
            Text(
                text = stringResource(R.string.plan_nothing_waiting),
                style = DoDayType.small,
                color = colors.textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        for (row in rows) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("plan-chip-${row.id}")
                    .clip(DoDayShape.chip)
                    .background(colors.background)
                    .semantics(mergeDescendants = true) {}
                    .then(chip(row))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Text(
                    text = row.title,
                    style = DoDayType.small,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = row.saying(),
                    style = DoDayType.small,
                    color = colors.textSecondary,
                    maxLines = 1,
                )
            }
        }
    }
}

/** "90 min", or "90 min · 1 ze 2" for a goal, with the preposition its target takes. */
@Composable
private fun Plannable.saying(): String {
    val length = stringResource(R.string.goal_length_minutes, lengthMinutes)
    if (target == null || done == null) return length
    val count = stringResource(
        when (czechCount(target)) {
            CzechCount.ONE -> R.string.plan_chip_count_one
            CzechCount.FEW -> R.string.plan_chip_count_few
            CzechCount.MANY -> R.string.plan_chip_count_many
        },
        done,
        target,
    )
    return "$length · $count"
}
