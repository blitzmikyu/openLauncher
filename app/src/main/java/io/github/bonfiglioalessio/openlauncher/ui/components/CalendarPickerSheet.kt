package io.github.bonfiglioalessio.openlauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.bonfiglioalessio.openlauncher.R
import io.github.bonfiglioalessio.openlauncher.data.calendar.DeviceCalendar
import io.github.bonfiglioalessio.openlauncher.data.calendar.groupCalendarsByAccount
import io.github.bonfiglioalessio.openlauncher.ui.theme.SheetInk

@Composable
fun CalendarPickerSheet(
    calendars: List<DeviceCalendar>,
    hiddenCalendarIds: Set<Long>,
    onToggleCalendar: (calendarId: Long, shown: Boolean) -> Unit,
    onSetHiddenCalendarIds: (Set<Long>) -> Unit,
    onDismiss: () -> Unit,
) {
    NiagaraBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 6.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_calendars_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = SheetInk,
                    modifier = Modifier.weight(1f),
                )
                if (calendars.size > 1) {
                    val allShown = calendars.none { it.id in hiddenCalendarIds }
                    TextButton(
                        onClick = {
                            val listedIds = calendars.mapTo(HashSet()) { it.id }
                            val updated = if (allShown) {
                                hiddenCalendarIds + listedIds
                            } else {
                                hiddenCalendarIds - listedIds
                            }
                            onSetHiddenCalendarIds(updated)
                        },
                    ) {
                        Text(
                            text = stringResource(
                                if (allShown) R.string.settings_calendars_hide_all
                                else R.string.settings_calendars_show_all,
                            ),
                            color = SheetInk,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.settings_calendars_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = SheetInk.copy(alpha = 0.62f),
            )
            Spacer(modifier = Modifier.height(10.dp))
            if (calendars.isEmpty()) {
                Text(
                    text = stringResource(R.string.settings_calendars_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = SheetInk.copy(alpha = 0.62f),
                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                )
            } else {
                val groups = remember(calendars) { groupCalendarsByAccount(calendars) }
                groups.forEachIndexed { groupIndex, group ->
                    if (group.accountName != null || groups.size > 1) {
                        if (groupIndex > 0) {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        Text(
                            text = group.accountName ?: stringResource(R.string.settings_calendars_other_account),
                            style = MaterialTheme.typography.labelLarge,
                            color = SheetInk.copy(alpha = 0.62f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        )
                    }
                    group.calendars.forEach { calendar ->
                        val checked = calendar.id !in hiddenCalendarIds
                        val dotColor = calendar.color?.let { Color(it or 0xFF000000.toInt()) }
                            ?: SheetInk.copy(alpha = 0.4f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .toggleable(
                                    value = checked,
                                    role = Role.Checkbox,
                                    onValueChange = { shown -> onToggleCalendar(calendar.id, shown) },
                                )
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = calendar.displayName,
                                style = MaterialTheme.typography.bodyLarge,
                                color = SheetInk,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp),
                            )
                            Icon(
                                painter = painterResource(
                                    if (checked) R.drawable.ic_checkbox_checked else R.drawable.ic_checkbox_unchecked,
                                ),
                                contentDescription = null,
                                tint = SheetInk.copy(alpha = if (checked) 1f else 0.55f),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
