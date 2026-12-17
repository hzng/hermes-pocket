package dev.hermes.pocket

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class FlightsTest {
    private val table = Flights.example()
    private val library = mapOf(Flights.id to table)
    private val fallback = "Compare **HP 214** and HP 608."
    private fun answer(rows:List<Map<String,Any>>,id:String=table.id):String =
        fallback+"\n"+Components.prefix+"\n"+obj("id" to id,
            "rows" to JSONArray(rows.map { JSONObject(it) }))+"\n```"

    @Test fun catalogHasVersionedContractAndNoPrivateRows(){
        val catalog=JSONObject(Components.catalog)
        assertTrue(Components.catalog.length<=16384)
        val entry=catalog.rows("components").single { it.str("id")==Flights.id }
        assertEquals(1,entry.getInt("version"))
        assertEquals(Flights.rule,entry.str("when"))
        assertEquals(listOf("Flight","From","To","Departure","Expected arrival","Arrival status"),
            entry.rows("fields").map { it.str("label") })
        assertEquals(listOf("flight"),entry.rows("fields").filter { it.getBoolean("required") }.map { it.str("key") })
        assertTrue(formatInstructions(listOf(table)).contains(Flights.usage))
        assertFalse(formatInstructions(listOf(table)).contains("HP 214"))
        assertTrue(formatInstructions(listOf(table.copy(enabled=false))).isEmpty())
    }

    @Test fun savedDraftIsImplementedButNotActiveUntilApproved(){
        val previous=Proposal(layout=table.copy(missing=listOf(
            "View tabular replies in a dedicated table with labeled columns and one row per item, so values line up and are easy to scan."
        )),catalogHash="0.5.5")
        val shelf=Shelf.decode(Shelf(drafts=listOf(previous)).encode())
        val group=formatGroups(shelf.formats,shelf.drafts).implemented.single()
        assertNull(group.approved)
        val preview=group.drafts.single()
        assertEquals(previous.key,preview.key)
        assertTrue(preview.layout!!.ready)
        assertTrue(Flights.matches(preview.layout))
        assertEquals(table.sample,preview.layout.sample)
        val text=answer(table.sample)
        assertEquals(Rendered(fallback),renderReply(text,shelf.formats))
        val applied=shelf.approved(preview.layout,preview.key)
        assertTrue(applied.drafts.isEmpty())
        assertEquals(table.sample,renderReply(text,applied.formats).rows)
        assertTrue(applied.formats.getValue(Flights.id).missing.isEmpty())
    }

    @Test fun sparseRowsPreserveColumnOrderAndMissingCells(){
        val sparse=linkedMapOf("arrival_status" to "Delayed","flight" to "HP 101",
            "departure" to "00:15 +1","origin" to " ")
        val rows=listOf(sparse,mapOf("flight" to "HP 292"))
        val result=renderReply(answer(rows),library)
        assertEquals(table,result.layout)
        assertEquals(listOf("HP 101","—","—","00:15 +1","—","Delayed"),Flights.cells(result.rows.first()))
        assertEquals(listOf("HP 292","—","—","—","—","—"),Flights.cells(result.rows.last()))
        assertEquals(fallback,result.text)
    }

    @Test fun respectsRowLimitAndOriginalOrder(){
        val rows=List(40) { mapOf("flight" to "HP "+(40-it)) }
        assertEquals(rows,renderReply(answer(rows),library).rows)
        assertEquals(Rendered(fallback),renderReply(answer(rows+rows.first()),library))
    }

    @Test fun malformedRepliesUseMarkdown(){
        for(bad in listOf(mapOf("origin" to "SFO"),mapOf("flight" to " "),
            mapOf("flight" to true),mapOf("flight" to JSONObject.NULL),
            mapOf("flight" to "HP 210","arrival" to listOf(42)),
            mapOf("flight" to "HP 210","other" to "extra"))){
            assertEquals(Rendered(fallback),renderReply(answer(table.sample+bad),library))
        }
        val text=answer(table.sample)
        assertEquals(Rendered(fallback),renderReply(answer(emptyList()),library))
        assertEquals(Rendered(fallback),renderReply(answer(table.sample,"travel.flights.table.v2"),library))
        assertEquals(Rendered(fallback),renderReply(text,library,streaming=true))
        assertEquals(Rendered(fallback),renderReply(text.dropLast(2),library))
        assertEquals(Rendered(fallback),renderReply(text,mapOf(Flights.id to table.copy(enabled=false))))
    }

    @Test fun wrongKindOrAdditionalRequestStaysBlocked(){
        assertFalse(table.copy(fields=table.fields.map { if(it.key=="arrival")it.copy(kind="link") else it }).ready)
        assertFalse(table.copy(missing=listOf(Flights.capability,"Live flight tracking")).ready)
        assertFalse(table.copy(id="other.v1",missing=listOf(Flights.capability)).ready)
        assertFalse(Transit.example().copy(missing=listOf(Flights.capability)).ready)
    }
}
