package cz.olda.doday.ui.shell

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cz.olda.doday.R
import cz.olda.doday.ui.theme.DoDayType
import cz.olda.doday.ui.theme.LocalDoDayColors

/**
 * What a tab shows until its real screen is built: its own title, and one quiet line saying the
 * rest is coming. It carries the test tag every top-level screen carries, so the shell's tests
 * do not have to change when the real screens replace these.
 */
@Composable
fun PlaceholderScreen(destination: Destination, modifier: Modifier = Modifier) {
    val colors = LocalDoDayColors.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("screen-${destination.name}")
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(destination.labelRes),
            style = DoDayType.title,
            color = colors.text,
        )
        Text(
            text = stringResource(R.string.soon),
            style = DoDayType.bodySoft,
            color = colors.textSecondary,
        )
    }
}
