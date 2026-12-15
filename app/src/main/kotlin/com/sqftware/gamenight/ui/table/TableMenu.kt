package com.sqftware.gamenight.ui.table

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.sqftware.gamenight.R
import com.sqftware.gamenight.ui.Mark

class MenuItem(@get:StringRes val title: Int, val onPick: () -> Unit)

/** The settings that can be changed from the table on screen. */
val LocalSettings = staticCompositionLocalOf { emptyList<MenuItem>() }

/** The way to each of [items] from a table, which has no room for a mark of its own for each, under any [heading]. */
@Composable
fun TableMenu(items: List<MenuItem>, modifier: Modifier = Modifier, heading: String? = null) {
    var isOpen by remember { mutableStateOf(false) }

    Box(modifier) {
        Mark(stringResource(R.string.table_menu), R.drawable.ic_more, { isOpen = true })

        DropdownMenu(isOpen, onDismissRequest = { isOpen = false }) {
            heading?.let {
                DropdownMenuItem(text = { Text(it) }, onClick = {}, enabled = false)
                HorizontalDivider()
            }
            for (item in items) {
                DropdownMenuItem(
                    text = { Text(stringResource(item.title)) },
                    onClick = {
                        isOpen = false
                        item.onPick()
                    },
                )
            }
        }
    }
}
