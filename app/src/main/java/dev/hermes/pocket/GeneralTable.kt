package dev.hermes.pocket

import org.json.JSONArray

internal object GeneralTable {
    const val id = "general.table.v1"
    const val rule = "When an answer has rows of items with shared columns, regardless of topic."
    val capabilities = listOf(
        "View items in a table with one shared header row and cells aligned under their columns.",
        "See column headings and a column count that match each answer, without unused columns."
    )
    const val usage = "Use item for the first cell and column2 through column12 in numeric order. " +
        "End the Markdown answer with the same pipe table, including meaningful headings and a separator row. " +
        "Include only columns with data, in the same order. Keep keys consistent across items, omit missing cells, " +
        "and never put a header in the JSON rows. Prefer a topic-specific format when available."
    val fields = listOf(Field("item", "Item", "title", true)) +
        (2..12).map { Field("column$it", "Column $it", "text") }
    private val kinds = fields.associate { it.key to it.kind }

    fun component() = obj("id" to id, "version" to 1, "value" to "rows", "when" to rule,
        "fields" to JSONArray(fields.map { it.json() }), "capabilities" to JSONArray(capabilities),
        "usage" to usage)

    fun matches(layout:Format) = layout.id == id && layout.fields.any { it.key == "item" } &&
        layout.fields.all { kinds[it.key] == it.kind }

    fun supports(request:String) = capabilities.any {
        it.trimEnd('.').equals(request.trim().trimEnd('.'), true)
    }

    // Compute the union before paging. Never shift values left to fill a hole in one row.
    fun columns(layout:Format, rows:List<Values>):List<Field> {
        val declared = layout.fields.associateBy { it.key }
        return fields.mapNotNull { declared[it.key] }.filter { field ->
            rows.any { !it[field.key].isNullOrBlank() }
        }
    }

    private val divider = Regex(":?-+:?")
    private val pipe = Regex("(?<!\\\\)\\|")
    private fun cells(line:String) = line.trim().removePrefix("|").removeSuffix("|")
        .split(pipe).map { it.trim().replace("\\|", "|") }

    // The v1 block has no metadata keys. Only use labels from the adjacent Markdown
    // table, with a matching width. Never store answer-specific labels in the library.
    fun forAnswer(layout:Format, rows:List<Values>, markdown:String):Format {
        val active = columns(layout, rows)
        // Allow a short source note below the table, but don't fish through unrelated text.
        val lines = markdown.takeLast(128000).lines()
        val end = lines.indexOfLast { '|' in it }
        val start = end - rows.size - 1
        if (start < 0 || lines.lastIndex-end > 4 || (start..end).any { '|' !in lines[it] }) return layout
        val separators = cells(lines[start+1])
        if (!separators.all { divider.matches(it) }) return layout
        val labels = cells(lines[start]).map { it.removeSurrounding("**").removeSurrounding("`") }
        if (labels.size != separators.size || labels.any { it.isBlank() || it.length > 80 }) return layout
        val keys = when (labels.size) {
            active.size -> active
            fields.size -> fields
            else -> return layout
        }
        val names = keys.map { it.key }.zip(labels).toMap()
        return layout.copy(fields = layout.fields.map { field ->
            names[field.key]?.let { field.copy(label = it) } ?: field
        })
    }

    fun example():Format {
        val names = listOf("Pass", "Price", "Validity", "Includes")
        val sampleFields = fields.mapIndexed { i, f -> f.copy(label = names.getOrNull(i) ?: f.label) }
        return Format(id, "General table", "", rule, sampleFields, sampleFields, listOf(
            mapOf("item" to "Single", "column2" to "$3", "column3" to "90 min"),
            mapOf("item" to "Day", "column2" to "$8", "column3" to "24 hours", "column4" to "Bus, rail"),
            mapOf("item" to "Week", "column2" to "$28", "column3" to "7 days", "column4" to "All routes")
        ), emptyList())
    }
}
