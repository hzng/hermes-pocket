package dev.hermes.pocket

import org.json.JSONArray

internal object Transit {
    const val id = "travel.transit.timeline.v1"
    const val rule = "When a transit itinerary has timed legs, transfers, or a scheduled arrival."
    const val rowsHint = "One row per planned leg in travel order. Include known times and stops. " +
        "Put backup departures in fallback on the affected leg, never in subsequent rows. " +
        "Use note for trip advice, status for schedule caveats and source for the HTTPS timetable."
    val fields = listOf(
        Field("leg", "Leg", "title", true),
        Field("mode", "Transit mode", "badge"),
        Field("from", "From", "text"),
        Field("to", "To", "text"),
        Field("departure", "Departs", "step"),
        Field("arrival", "Arrives", "step"),
        Field("service", "Service", "text"),
        Field("boarding", "Boarding stop", "directions"),
        Field("note", "Trip note", "text"),
        Field("status", "Schedule status", "text"),
        Field("fallback", "Fallback", "text"),
        Field("source", "Timetable", "link")
    )
    private val kinds = fields.associate { it.key to it.kind }
    // Previous versions stored unmet requirements as prose. Resolve only the
    // capabilities this version supplies. Preserve unrelated requests for review.
    val capabilities = listOf(
        "View legs in a spaced vertical timeline, with backup departures shown as alternatives rather than consecutive stops.",
        "View each bus leg as a ticket with its route, stops, and times grouped together.",
        "Read trip notes, schedule caveats, fallback options, and timetable links in a separate section after the timeline."
    )
    fun component() = obj("id" to id, "version" to 1, "value" to "rows", "when" to rule,
        "fields" to JSONArray(fields.map { it.json() }), "capabilities" to JSONArray(capabilities),
        "usage" to rowsHint)

    fun matches(layout: Format) = layout.id == id && layout.fields.any { it.key == "leg" } &&
        layout.fields.all { kinds[it.key] == it.kind }

    fun supports(request: String) = capabilities.any {
        it.trimEnd('.').equals(request.trim().trimEnd('.'), ignoreCase = true)
    }

    // A backup normally lives in the fallback field. Handle explicitly labeled
    // alternative rows too, without inferring intent from two similar routes.
    private val alternative = Regex("""^(?:backup|fallback|alternative|alternate)(?:$|[\s:·#(–—-])""", RegexOption.IGNORE_CASE)
    private val statusMarker = Regex("""^(backup|fallback|alternative|alternate)( departure| option)?([:·–—-].*)?$""", RegexOption.IGNORE_CASE)
    fun isAlternative(row: Values) = alternative.containsMatchIn(row["leg"].orEmpty().trim()) ||
        alternative.containsMatchIn(row["mode"].orEmpty().trim()) ||
        statusMarker.matches(row["status"].orEmpty().trim())

    fun example(): Format = Format(id, "Transit timeline", "", rule, fields, fields, listOf(
        mapOf("leg" to "1", "mode" to "Bus", "service" to "12", "from" to "Old Town",
            "to" to "Central Station", "departure" to "8:05 AM", "arrival" to "8:22 AM",
            "boarding" to "Old Town · Bay A", "note" to "At Central, follow signs to Bay C."),
        mapOf("leg" to "2", "mode" to "Bus", "service" to "24", "from" to "Central Station",
            "to" to "Harbor Pier", "departure" to "8:30 AM", "arrival" to "8:47 AM",
            "boarding" to "Central Station · Bay C", "status" to "Weekdays only.",
            "fallback" to "If you miss the 8:30, take the 8:40 from Bay C. It reaches the pier at 8:57 AM.",
            "source" to "https://example.org/")
    ), emptyList())
}
