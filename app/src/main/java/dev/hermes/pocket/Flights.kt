package dev.hermes.pocket

import org.json.JSONArray

internal object Flights {
    const val id = "travel.flights.table.v1"
    const val rule = "When a reply summarizes or compares flight details in a table."
    const val capability = "View tabular replies in a dedicated table with labeled columns and one row per item, so values line up and are easy to scan."
    const val usage = "One row per flight in comparison order. Use flight for its identifier, " +
        "arrival for the expected arrival time and arrival_status for the reported status. " +
        "Keep known dates and time zones. Omit unknown details."
    val fields = listOf(
        Field("flight", "Flight", "title", true),
        Field("origin", "From", "text"),
        Field("destination", "To", "text"),
        Field("departure", "Departure", "text"),
        Field("arrival", "Expected arrival", "text"),
        Field("arrival_status", "Arrival status", "text")
    )
    private val kinds = fields.associate { it.key to it.kind }

    fun component() = obj("id" to id, "version" to 1, "value" to "rows", "when" to rule,
        "fields" to JSONArray(fields.map { it.json() }), "capabilities" to JSONArray().put(capability),
        "usage" to usage)

    fun matches(layout:Format) = layout.id == id && layout.fields.any { it.key == "flight" } &&
        layout.fields.all { kinds[it.key] == it.kind }

    fun supports(request:String) = capability.trimEnd('.').equals(request.trim().trimEnd('.'),true)

    // Look up by key, never by JSON insertion order or by the index of a present value.
    fun cells(row:Values) = fields.map { row[it.key]?.takeIf(String::isNotBlank) ?: "—" }

    fun example() = Format(id, "Flight comparison", "", rule, fields, fields, listOf(
        mapOf("flight" to "HP 214", "origin" to "SFO", "destination" to "SEA",
            "departure" to "08:20", "arrival" to "10:35", "arrival_status" to "On time"),
        mapOf("flight" to "HP 608", "origin" to "SFO", "destination" to "SEA",
            "departure" to "09:15", "arrival" to "11:50", "arrival_status" to "Delayed 20 min"),
        mapOf("flight" to "HP 332", "origin" to "OAK", "destination" to "SEA",
            "departure" to "11:05", "arrival" to "13:20"),
        mapOf("flight" to "HP 486", "origin" to "SJC", "destination" to "SEA",
            "departure" to "13:45", "arrival" to "15:55", "arrival_status" to "Scheduled")
    ), emptyList())
}
