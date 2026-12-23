package io.github.bonfiglioalessio.openlauncher.data.calendar

import androidx.compose.runtime.Immutable

@Immutable
data class CalendarEvent(
    val instanceId: Long,
    val eventId: Long,
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val allDay: Boolean,
    val displayColor: Int? = null,
    val calendarName: String? = null,
    val calendarId: Long? = null,
)

@Immutable
data class DeviceCalendar(
    val id: Long,
    val displayName: String,
    val accountName: String?,
    val color: Int?,
    val isPrimary: Boolean = false,
)

@Immutable
data class CalendarAccountGroup(
    val accountName: String?,
    val calendars: List<DeviceCalendar>,
)

fun resolveCalendarDisplayName(
    displayName: String?,
    name: String?,
    accountName: String?,
    id: Long,
): String =
    displayName?.trim()?.takeIf { it.isNotEmpty() }
        ?: name?.trim()?.takeIf { it.isNotEmpty() }
        ?: accountName?.trim()?.takeIf { it.isNotEmpty() }
        ?: "#$id"

fun sortDeviceCalendars(calendars: List<DeviceCalendar>): List<DeviceCalendar> =
    calendars.sortedWith(
        compareBy<DeviceCalendar> { it.accountName.isNullOrBlank() }
            .thenBy { it.accountName?.trim()?.lowercase().orEmpty() }
            .thenBy { !it.isPrimary }
            .thenBy { it.displayName.lowercase() }
            .thenBy { it.id },
    )

fun groupCalendarsByAccount(calendars: List<DeviceCalendar>): List<CalendarAccountGroup> {
    if (calendars.isEmpty()) return emptyList()
    val sorted = sortDeviceCalendars(calendars)
    val grouped = LinkedHashMap<String?, MutableList<DeviceCalendar>>()
    for (calendar in sorted) {
        val accountKey = calendar.accountName?.trim()?.takeIf { it.isNotEmpty() }
        grouped.getOrPut(accountKey) { ArrayList() }.add(calendar)
    }
    return grouped.map { (accountName, list) ->
        CalendarAccountGroup(accountName = accountName, calendars = list)
    }
}

fun filterCalendarEvents(
    events: List<CalendarEvent>,
    hiddenCalendarIds: Set<Long>,
): List<CalendarEvent> {
    if (hiddenCalendarIds.isEmpty()) return events
    return events.filterNot { it.calendarId != null && it.calendarId in hiddenCalendarIds }
}

fun countShownCalendars(
    calendars: List<DeviceCalendar>,
    hiddenCalendarIds: Set<Long>,
): Int = calendars.count { it.id !in hiddenCalendarIds }
