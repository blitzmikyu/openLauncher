package io.github.bonfiglioalessio.openlauncher.data.calendar

import android.provider.CalendarContract
import io.github.bonfiglioalessio.openlauncher.data.calendar.CalendarRepository.CanceledExceptionRecord
import io.github.bonfiglioalessio.openlauncher.data.calendar.CalendarRepository.EventRecord
import io.github.bonfiglioalessio.openlauncher.data.calendar.CalendarRepository.MasterLookup
import io.github.bonfiglioalessio.openlauncher.data.calendar.CalendarRepository.MasterState
import io.github.bonfiglioalessio.openlauncher.data.calendar.CalendarRepository.RawInstanceRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
class CalendarRepositoryTest {

    private val dayMs = 86_400_000L

    private fun utcMillis(year: Int, monthOneBased: Int, day: Int, hour: Int = 0, minute: Int = 0, second: Int = 0): Long =
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, monthOneBased - 1, day, hour, minute, second)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun zonedMillis(
        tzId: String,
        year: Int,
        monthOneBased: Int,
        day: Int,
        hour: Int,
        minute: Int = 0,
        second: Int = 0,
    ): Long =
        Calendar.getInstance(TimeZone.getTimeZone(tzId)).apply {
            clear()
            set(year, monthOneBased - 1, day, hour, minute, second)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun rawRow(
        instanceId: Long = 100L,
        eventId: Long = 10L,
        calendarId: Long? = 1L,
        title: String = "Jenny",
        rawBegin: Long = utcMillis(2026, 12, 22, 19, 0),
        rawEnd: Long = utcMillis(2026, 12, 22, 20, 0),
        allDay: Boolean = false,
    ) = RawInstanceRow(
        instanceId = instanceId,
        eventId = eventId,
        calendarId = calendarId,
        title = title,
        rawBegin = rawBegin,
        rawEnd = rawEnd,
        allDay = allDay,
        color = null,
        calName = "Personal",
    )

    private fun eventRecord(
        id: Long = 10L,
        calendarId: Long? = 1L,
        syncId: String? = "sync-10",
        deleted: Int? = 0,
        status: Int? = CalendarContract.Events.STATUS_CONFIRMED,
        lastSynced: Int? = 0,
        dtstart: Long? = utcMillis(2026, 12, 1, 19, 0),
        dtend: Long? = null,
        lastDate: Long? = null,
        rrule: String? = "FREQ=DAILY",
        rdate: String? = null,
        exdate: String? = null,
        eventTimezone: String? = "UTC",
        originalId: Long? = null,
        originalSyncId: String? = null,
    ) = EventRecord(
        id = id,
        calendarId = calendarId,
        syncId = syncId,
        deleted = deleted,
        status = status,
        lastSynced = lastSynced,
        dtstart = dtstart,
        dtend = dtend,
        lastDate = lastDate,
        rrule = rrule,
        rdate = rdate,
        exdate = exdate,
        eventTimezone = eventTimezone,
        originalId = originalId,
        originalSyncId = originalSyncId,
    )

    @Test
    fun `INSTANCES_SELECTION filters visible, non-deleted, non-canceled, and non-declined rows safely`() {
        val selection = CalendarRepository.INSTANCES_SELECTION

        assertTrue(selection.contains("${CalendarContract.Instances.VISIBLE} = 1"))
        assertTrue(selection.contains("${CalendarContract.Events.DELETED} IS NULL OR ${CalendarContract.Events.DELETED} = 0"))
        assertTrue(
            selection.contains(
                "${CalendarContract.Instances.STATUS} IS NULL OR ${CalendarContract.Instances.STATUS} != ${CalendarContract.Events.STATUS_CANCELED}",
            ),
        )
        assertTrue(
            selection.contains(
                "${CalendarContract.Instances.SELF_ATTENDEE_STATUS} IS NULL OR ${CalendarContract.Instances.SELF_ATTENDEE_STATUS} != ${CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED}",
            ),
        )
    }

    @Test
    fun `isActiveCalendar accepts active synced visible calendars and rejects hidden, deleted, or unsynced`() {
        assertTrue(CalendarRepository.isActiveCalendar(visible = 1, deleted = 0, syncEvents = 1))
        assertTrue(CalendarRepository.isActiveCalendar(visible = 1, deleted = null, syncEvents = null))

        assertFalse(CalendarRepository.isActiveCalendar(visible = 0, deleted = 0, syncEvents = 1))
        assertFalse(CalendarRepository.isActiveCalendar(visible = null, deleted = 0, syncEvents = 1))
        assertFalse(CalendarRepository.isActiveCalendar(visible = 1, deleted = 1, syncEvents = 1))
        assertFalse(CalendarRepository.isActiveCalendar(visible = 1, deleted = 0, syncEvents = 0))
    }

    @Test
    fun `isActiveCalendarInstance accepts active or null-status rows and rejects deleted, canceled, or declined`() {
        assertTrue(
            CalendarRepository.isActiveCalendarInstance(
                deleted = null,
                status = null,
                selfAttendeeStatus = null,
            ),
        )
        assertTrue(
            CalendarRepository.isActiveCalendarInstance(
                deleted = 0,
                status = CalendarContract.Events.STATUS_CONFIRMED,
                selfAttendeeStatus = CalendarContract.Attendees.ATTENDEE_STATUS_ACCEPTED,
            ),
        )
        assertTrue(
            CalendarRepository.isActiveCalendarInstance(
                deleted = 0,
                status = CalendarContract.Events.STATUS_TENTATIVE,
                selfAttendeeStatus = CalendarContract.Attendees.ATTENDEE_STATUS_TENTATIVE,
            ),
        )

        assertFalse(
            CalendarRepository.isActiveCalendarInstance(
                deleted = 1,
                status = CalendarContract.Events.STATUS_CONFIRMED,
                selfAttendeeStatus = CalendarContract.Attendees.ATTENDEE_STATUS_ACCEPTED,
            ),
        )
        assertFalse(
            CalendarRepository.isActiveCalendarInstance(
                deleted = 0,
                status = CalendarContract.Events.STATUS_CANCELED,
                selfAttendeeStatus = CalendarContract.Attendees.ATTENDEE_STATUS_ACCEPTED,
            ),
        )
        assertFalse(
            CalendarRepository.isActiveCalendarInstance(
                deleted = 0,
                status = CalendarContract.Events.STATUS_CONFIRMED,
                selfAttendeeStatus = CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED,
            ),
        )
    }

    @Test
    fun `isInstanceConsistentWithEvent rejects missing, deleted, canceled, or lastSynced event records`() {
        val raw = rawRow()
        val activeCalendars = setOf(1L)

        // Missing from Events (hard-deleted or LAST_SYNCED=1 filtered by provider)
        assertFalse(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = raw,
                activeCalendarIds = activeCalendars,
                eventsById = emptyMap(),
                canceledExceptions = emptyList(),
                masterLookup = null,
            ),
        )

        assertFalse(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = raw,
                activeCalendarIds = activeCalendars,
                eventsById = mapOf(10L to eventRecord(deleted = 1)),
                canceledExceptions = emptyList(),
                masterLookup = null,
            ),
        )
        assertFalse(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = raw,
                activeCalendarIds = activeCalendars,
                eventsById = mapOf(10L to eventRecord(status = CalendarContract.Events.STATUS_CANCELED)),
                canceledExceptions = emptyList(),
                masterLookup = null,
            ),
        )
        assertFalse(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = raw,
                activeCalendarIds = activeCalendars,
                eventsById = mapOf(10L to eventRecord(lastSynced = 1)),
                canceledExceptions = emptyList(),
                masterLookup = null,
            ),
        )
        // Inactive calendar rejected
        assertFalse(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = raw.copy(calendarId = 2L),
                activeCalendarIds = activeCalendars,
                eventsById = mapOf(10L to eventRecord(calendarId = 2L)),
                canceledExceptions = emptyList(),
                masterLookup = null,
            ),
        )
    }

    @Test
    fun `isInstanceConsistentWithEvent rejects stale instances past LAST_DATE and honors all-day tolerance`() {
        val timedBegin = utcMillis(2026, 12, 22, 19, 0)
        val timedRaw = rawRow(rawBegin = timedBegin, rawEnd = timedBegin + 3_600_000L, allDay = false)

        // Infinite recurring (lastDate = null) is accepted
        assertTrue(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = timedRaw,
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(10L to eventRecord(lastDate = null)),
                canceledExceptions = emptyList(),
                masterLookup = null,
            ),
        )
        // On/before LAST_DATE accepted
        assertTrue(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = timedRaw,
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(10L to eventRecord(lastDate = timedBegin)),
                canceledExceptions = emptyList(),
                masterLookup = null,
            ),
        )
        // Past LAST_DATE rejected
        assertFalse(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = timedRaw,
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(10L to eventRecord(lastDate = timedBegin - 1L)),
                canceledExceptions = emptyList(),
                masterLookup = null,
            ),
        )

        // All-day tolerance: within 1 day accepted, beyond 1 day rejected
        val allDayBegin = utcMillis(2026, 12, 22, 0, 0)
        val allDayRaw = rawRow(rawBegin = allDayBegin, rawEnd = allDayBegin + dayMs, allDay = true)
        assertTrue(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = allDayRaw,
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(10L to eventRecord(lastDate = allDayBegin - dayMs + 1_000L)),
                canceledExceptions = emptyList(),
                masterLookup = null,
            ),
        )
        assertFalse(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = allDayRaw,
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(10L to eventRecord(lastDate = allDayBegin - dayMs - 1_000L)),
                canceledExceptions = emptyList(),
                masterLookup = null,
            ),
        )
    }

    @Test
    fun `isInstanceConsistentWithEvent rejects stale instances past RRULE UNTIL`() {
        val begin = utcMillis(2026, 12, 22, 19, 0)
        val raw = rawRow(rawBegin = begin, rawEnd = begin + 3_600_000L)

        // Past UTC UNTIL
        assertFalse(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = raw,
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(10L to eventRecord(rrule = "FREQ=DAILY;UNTIL=20261221T235959Z")),
                canceledExceptions = emptyList(),
                masterLookup = null,
            ),
        )
        // On/before UTC UNTIL
        assertTrue(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = raw,
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(10L to eventRecord(rrule = "FREQ=DAILY;UNTIL=20261222T190000Z")),
                canceledExceptions = emptyList(),
                masterLookup = null,
            ),
        )
        // Past date-only UNTIL (with 1-day safety margin)
        val farAfter = utcMillis(2026, 12, 25, 19, 0)
        assertFalse(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = rawRow(rawBegin = farAfter),
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(10L to eventRecord(rrule = "FREQ=DAILY;UNTIL=20261222")),
                canceledExceptions = emptyList(),
                masterLookup = null,
            ),
        )
        // On date-only UNTIL
        assertTrue(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = raw,
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(10L to eventRecord(rrule = "FREQ=DAILY;UNTIL=20261222")),
                canceledExceptions = emptyList(),
                masterLookup = null,
            ),
        )
    }

    @Test
    fun `isInstanceConsistentWithEvent detects non-recurring start time drift`() {
        val dtstart = utcMillis(2026, 12, 22, 19, 0)
        val event = eventRecord(rrule = null, rdate = null, dtstart = dtstart)

        assertTrue(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = rawRow(rawBegin = dtstart),
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(10L to event),
                canceledExceptions = emptyList(),
                masterLookup = null,
            ),
        )
        assertFalse(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = rawRow(rawBegin = dtstart + 3_600_000L),
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(10L to event),
                canceledExceptions = emptyList(),
                masterLookup = null,
            ),
        )
    }

    @Test
    fun `isInstanceConsistentWithEvent filters EXDATE in UTC, comma-separated, TZID, and all-day formats`() {
        val utcBegin = utcMillis(2026, 12, 22, 19, 0)
        val nyBegin = zonedMillis("America/New_York", 2026, 12, 22, 14, 0)
        val allDayBegin = utcMillis(2026, 12, 22, 0, 0)

        // UTC Z comma-separated
        assertFalse(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = rawRow(rawBegin = utcBegin),
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(10L to eventRecord(exdate = "20261220T190000Z,20261222T190000Z")),
                canceledExceptions = emptyList(),
                masterLookup = null,
            ),
        )
        // Non-matching EXDATE
        assertTrue(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = rawRow(rawBegin = utcBegin),
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(10L to eventRecord(exdate = "20261220T190000Z,20261221T190000Z")),
                canceledExceptions = emptyList(),
                masterLookup = null,
            ),
        )
        // Android RecurrenceSet TZID;dates format
        assertFalse(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = rawRow(rawBegin = nyBegin),
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(10L to eventRecord(exdate = "America/New_York;20261222T140000")),
                canceledExceptions = emptyList(),
                masterLookup = null,
            ),
        )
        // All-day YYYYMMDD
        assertFalse(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = rawRow(rawBegin = allDayBegin, rawEnd = allDayBegin + dayMs, allDay = true),
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(10L to eventRecord(exdate = "20261222")),
                canceledExceptions = emptyList(),
                masterLookup = null,
            ),
        )
    }

    @Test
    fun `isInstanceConsistentWithEvent filters uncanceled recurring instances matching canceled exceptions`() {
        val begin = utcMillis(2026, 12, 22, 19, 0)
        val raw = rawRow(eventId = 10L, calendarId = 1L, rawBegin = begin)
        val event = eventRecord(id = 10L, calendarId = 1L, syncId = "master-sync")

        // Matched by originalId (AOSP CalendarInstancesHelper ignores originalId-only exceptions!)
        assertFalse(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = raw,
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(10L to event),
                canceledExceptions = listOf(
                    CanceledExceptionRecord(
                        calendarId = 1L,
                        originalId = 10L,
                        originalSyncId = null,
                        originalInstanceTime = begin,
                        originalAllDay = false,
                    ),
                ),
                masterLookup = null,
            ),
        )
        // Matched by (calendarId, originalSyncId)
        assertFalse(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = raw,
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(10L to event),
                canceledExceptions = listOf(
                    CanceledExceptionRecord(
                        calendarId = 1L,
                        originalId = null,
                        originalSyncId = "master-sync",
                        originalInstanceTime = begin,
                        originalAllDay = false,
                    ),
                ),
                masterLookup = null,
            ),
        )
        // Exception for different timestamp keeps the instance
        assertTrue(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = raw,
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(10L to event),
                canceledExceptions = listOf(
                    CanceledExceptionRecord(
                        calendarId = 1L,
                        originalId = 10L,
                        originalSyncId = "master-sync",
                        originalInstanceTime = begin + dayMs,
                        originalAllDay = false,
                    ),
                ),
                masterLookup = null,
            ),
        )
    }

    @Test
    fun `isInstanceConsistentWithEvent handles orphaned recurrence exceptions safely`() {
        val begin = utcMillis(2026, 12, 22, 19, 0)
        val raw = rawRow(eventId = 20L, calendarId = 1L, rawBegin = begin)

        // With originalId: missing master -> rejected
        val exceptionWithOrigId = eventRecord(
            id = 20L,
            rrule = null,
            dtstart = begin,
            originalId = 99L,
            originalSyncId = null,
        )
        assertFalse(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = raw,
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(20L to exceptionWithOrigId),
                canceledExceptions = emptyList(),
                masterLookup = MasterLookup(byId = emptyMap(), byCalendarAndSyncId = emptyMap()),
            ),
        )
        // With originalId: soft-deleted master -> rejected
        assertFalse(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = raw,
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(20L to exceptionWithOrigId),
                canceledExceptions = emptyList(),
                masterLookup = MasterLookup(
                    byId = mapOf(99L to MasterState(deleted = 1, status = CalendarContract.Events.STATUS_CONFIRMED, lastSynced = 0)),
                    byCalendarAndSyncId = emptyMap(),
                ),
            ),
        )
        // With originalId: canceled master -> rejected
        assertFalse(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = raw,
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(20L to exceptionWithOrigId),
                canceledExceptions = emptyList(),
                masterLookup = MasterLookup(
                    byId = mapOf(99L to MasterState(deleted = 0, status = CalendarContract.Events.STATUS_CANCELED, lastSynced = 0)),
                    byCalendarAndSyncId = emptyMap(),
                ),
            ),
        )
        // With originalId: active master -> accepted
        assertTrue(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = raw,
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(20L to exceptionWithOrigId),
                canceledExceptions = emptyList(),
                masterLookup = MasterLookup(
                    byId = mapOf(99L to MasterState(deleted = 0, status = CalendarContract.Events.STATUS_CONFIRMED, lastSynced = 0)),
                    byCalendarAndSyncId = emptyMap(),
                ),
            ),
        )

        // With originalSyncId only: absent master -> KEPT (single-occurrence invite safety)
        val exceptionWithSyncIdOnly = eventRecord(
            id = 20L,
            calendarId = 1L,
            rrule = null,
            dtstart = begin,
            originalId = null,
            originalSyncId = "missing-master",
        )
        assertTrue(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = raw,
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(20L to exceptionWithSyncIdOnly),
                canceledExceptions = emptyList(),
                masterLookup = MasterLookup(byId = emptyMap(), byCalendarAndSyncId = emptyMap()),
            ),
        )
        // With originalSyncId only: deleted/canceled master -> rejected
        assertFalse(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = raw,
                activeCalendarIds = setOf(1L),
                eventsById = mapOf(20L to exceptionWithSyncIdOnly),
                canceledExceptions = emptyList(),
                masterLookup = MasterLookup(
                    byId = emptyMap(),
                    byCalendarAndSyncId = mapOf(
                        (1L to "missing-master") to MasterState(deleted = 1, status = CalendarContract.Events.STATUS_CONFIRMED, lastSynced = 0),
                    ),
                ),
            ),
        )
    }

    @Test
    fun `isInstanceConsistentWithEvent falls back to keeping row when eventsById query failed`() {
        assertTrue(
            CalendarRepository.isInstanceConsistentWithEvent(
                raw = rawRow(),
                activeCalendarIds = null,
                eventsById = null,
                canceledExceptions = emptyList(),
                masterLookup = null,
            ),
        )
    }

    @Test
    fun `resolveCalendarDisplayName picks first non-blank fallback`() {
        assertEquals("Work", resolveCalendarDisplayName("  Work  ", "name", "me@example.com", 1L))
        assertEquals("Internal", resolveCalendarDisplayName("   ", "Internal", "me@example.com", 2L))
        assertEquals("me@example.com", resolveCalendarDisplayName(null, "", "me@example.com", 3L))
        assertEquals("#42", resolveCalendarDisplayName(null, " ", "  ", 42L))
    }

    @Test
    fun `sortDeviceCalendars and groupCalendarsByAccount order accounts, primary, and display name`() {
        val calendars = listOf(
            DeviceCalendar(id = 4L, displayName = "Local", accountName = null, color = null),
            DeviceCalendar(id = 2L, displayName = "Birthdays", accountName = "work@example.com", color = 1),
            DeviceCalendar(id = 1L, displayName = "Primary", accountName = "work@example.com", color = 2, isPrimary = true),
            DeviceCalendar(id = 3L, displayName = "Family", accountName = "Alpha@example.com", color = 3),
            DeviceCalendar(id = 5L, displayName = "Blank", accountName = "   ", color = null),
        )

        val sorted = sortDeviceCalendars(calendars)
        assertEquals(listOf(3L, 1L, 2L, 5L, 4L), sorted.map { it.id })

        val groups = groupCalendarsByAccount(calendars)
        assertEquals(listOf("Alpha@example.com", "work@example.com", null), groups.map { it.accountName })
        assertEquals(listOf(3L), groups[0].calendars.map { it.id })
        assertEquals(listOf(1L, 2L), groups[1].calendars.map { it.id })
        assertEquals(listOf(5L, 4L), groups[2].calendars.map { it.id })
    }

    @Test
    fun `filterCalendarEvents excludes hidden ids and keeps null calendarId rows`() {
        val events = listOf(
            CalendarEvent(1L, 10L, "Keep", 100L, 200L, false, calendarId = 1L),
            CalendarEvent(2L, 20L, "Hide", 100L, 200L, false, calendarId = 2L),
            CalendarEvent(3L, 30L, "Unknown", 100L, 200L, false, calendarId = null),
        )

        assertEquals(events, filterCalendarEvents(events, emptySet()))
        assertEquals(
            listOf(1L, 3L),
            filterCalendarEvents(events, setOf(2L, 99L)).map { it.instanceId },
        )
    }

    @Test
    fun `countShownCalendars ignores stale hidden calendar ids`() {
        val calendars = listOf(
            DeviceCalendar(id = 1L, displayName = "Personal", accountName = "a@b.com", color = null),
            DeviceCalendar(id = 2L, displayName = "Work", accountName = "a@b.com", color = null),
        )

        assertEquals(2, countShownCalendars(calendars, emptySet()))
        assertEquals(1, countShownCalendars(calendars, setOf(2L, 999L)))
        assertEquals(0, countShownCalendars(calendars, setOf(1L, 2L, 999L)))
    }
}
