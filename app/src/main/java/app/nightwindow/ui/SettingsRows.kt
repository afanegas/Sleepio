package app.nightwindow.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.nightwindow.R

/** Rows that belong together, drawn as one rounded block. */
@Composable
fun SettingsGroup(title: String, rows: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            title,
            Modifier.padding(start = 4.dp, bottom = 5.dp).semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        rows()
    }
}

/** A setting with its current value below the name. */
@Composable
fun SettingsRow(
    @DrawableRes icon: Int,
    title: String,
    info: String,
    modifier: Modifier = Modifier,
    first: Boolean = false,
    last: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) = GroupRow({ IconCircle(icon) }, title, info, modifier, first, last, onClick, trailing)

@Composable
fun IconCircle(@DrawableRes icon: Int) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = null, Modifier.size(22.dp))
        }
    }
}

/** The background of one row of a group. [first] and [last] round its ends. */
@Composable
fun GroupSurface(first: Boolean, last: Boolean, content: @Composable () -> Unit) {
    val top = if (first) 20.dp else 6.dp
    val bottom = if (last) 20.dp else 6.dp
    Surface(
        shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        content = content,
    )
}

@Composable
fun GroupRow(
    leading: @Composable () -> Unit,
    title: String,
    info: String,
    modifier: Modifier = Modifier,
    first: Boolean = false,
    last: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    GroupSurface(first, last) {
        Row(
            modifier
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading()
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    info,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            trailing()
        }
    }
}

/** Shows that a row leads to another page. */
@Composable
fun Chevron() {
    Icon(
        painterResource(R.drawable.ic_back),
        contentDescription = null,
        Modifier.size(20.dp).scale(-1f, 1f),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
