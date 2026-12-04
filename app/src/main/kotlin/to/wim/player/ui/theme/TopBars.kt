package to.wim.player.ui.theme

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import to.wim.player.R

// Design kit for this app. It needs R.drawable.ic_arrow_back.

/**
 * A large top app bar with a bold title that shrinks into the bar on scroll. Once content
 * scrolls under it, the bar takes a tone between the page and the tiles.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoldLargeTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    val type = MaterialTheme.typography
    // The bar reads its title styles from the theme: headlineMedium when open, titleLarge when closed.
    // Headline Large is Player's wide display type, kept for the few big moments, so the open
    // title takes its size only and stays in the calm type of Headline Medium.
    val open =
        type.headlineMedium.copy(
            fontSize = type.headlineLarge.fontSize,
            lineHeight = type.headlineLarge.lineHeight,
            fontWeight = FontWeight.SemiBold,
        )
    MaterialTheme(
        typography =
            type.copy(
                headlineMedium = open,
                titleLarge = type.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            ),
    ) {
        LargeTopAppBar(
            title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier = modifier,
            navigationIcon = navigationIcon,
            actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            scrollBehavior = scrollBehavior,
        )
    }
}

/** The Back button of a page: an arrow in a round container, so it stands apart from the title. */
@Composable
fun BackButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalIconButton(
        onClick = onClick,
        modifier = modifier,
        colors =
            IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
    ) {
        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = label)
    }
}
