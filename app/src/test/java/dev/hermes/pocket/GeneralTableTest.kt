package dev.hermes.pocket

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class GeneralTableTest {
    private val preview = GeneralTable.example()
    private val table = preview.copy(own=GeneralTable.fields, fields=GeneralTable.fields)
    private val library = mapOf(table.id to table)
    private val fallback = "Here are **your options**."
    private fun answer(rows:List<Map<String,Any>>, markdown:String=fallback) =
        markdown+"\n\n"+Components.prefix+"\n"+obj("id" to table.id,
            "rows" to JSONArray(rows.map { JSONObject(it) }))+"\n```"

    @Test fun catalogAndApprovedContractDescribeTheWireFormat(){
        val entry=JSONObject(Components.catalog).rows("components").single { it.str("id")=="general.table.v1" }
        assertTrue(Components.catalog.toByteArray().size<=16384)
        assertEquals(GeneralTable.rule,entry.str("when"))
        assertEquals(listOf("item")+(2..12).map { "column$it" },entry.rows("fields").map { it.str("key") })
        assertEquals(listOf("item"),entry.rows("fields").filter { it.getBoolean("required") }.map { it.str("key") })
        assertEquals(GeneralTable.capabilities,entry.strings("capabilities"))
        val instructions=formatInstructions(listOf(table,Flights.example()))
        assertTrue(instructions.contains(GeneralTable.usage))
        assertTrue(instructions.contains(Flights.usage))
        assertFalse(instructions.contains("All routes"))
        assertEquals("",formatInstructions(listOf(table.copy(enabled=false))))
    }

    @Test fun savedDraftPreviewsBeforeExplicitApproval(){
        val old=Proposal(layout=table.copy(missing=GeneralTable.capabilities),catalogHash="0.5.7")
        val shelf=Shelf.decode(Shelf(drafts=listOf(old)).encode())
        val group=formatGroups(shelf.formats,shelf.drafts).implemented.single()
        assertNull(group.approved)
        val draft=group.drafts.single()
        assertEquals(old.key,draft.key)
        assertTrue(draft.layout!!.ready)
        assertEquals(table.sample,draft.layout.sample)
        assertEquals(listOf("Pass","Price","Validity","Includes"),
            GeneralTable.columns(preview,preview.sample).map { it.label })
        val text=answer(table.sample)
        assertEquals(Rendered(fallback),renderReply(text,shelf.formats))
        val applied=shelf.approved(draft.layout,draft.key)
        assertEquals(table.sample,renderReply(text,applied.formats).rows)
        assertFalse(table.copy(missing=GeneralTable.capabilities+"Export a PDF").ready)
        assertFalse(table.copy(fields=table.fields+Field("unexpected","More","text")).ready)
        assertFalse(table.copy(fields=table.fields.map { if(it.key=="column2")it.copy(kind="link") else it }).ready)
    }

    @Test fun sparseKeysRemainInNumericOrderAcrossPages(){
        val rows=List(39) { linkedMapOf("column10" to "A","item" to "Row $it","column4" to " ") }+
            mapOf("item" to "Last","column12" to "B","column2" to "C")
        val result=renderReply(answer(rows),library)
        val columns=GeneralTable.columns(result.layout!!,result.rows)
        assertEquals(listOf("item","column2","column10","column12"),columns.map { it.key })
        assertEquals(listOf("Row 0","—","A","—"),tableCells(columns,rows.first()))
        assertEquals(listOf("Last","C","—","B"),tableCells(columns,rows.last()))
        assertEquals(Rendered(fallback),renderReply(answer(rows+rows.first()),library))
    }

    @Test fun headersBelongToOneAnswerAndMatchVisibleColumns(){
        val rows=listOf(mapOf("item" to "A","column12" to "8"),mapOf("item" to "B"))
        val md="Compare\n\n| **Room** | Seats \\| max |\n| :--- | ---: |\n| A | 8 |\n| B | — |"
        val result=renderReply(answer(rows,md),library)
        assertEquals(md,result.text)
        assertEquals(listOf("Room","Seats | max"),GeneralTable.columns(result.layout!!,rows).map { it.label })
        val another=renderReply(answer(rows,md.replace("Room","Hall")+"\n\nSource note"),library)
        assertEquals("Hall",another.layout!!.fields.first().label)
        assertEquals(table,renderReply(answer(rows),library).layout)
        assertEquals(table,renderReply(answer(rows,md.replace("| **Room**","| Extra | Room")),library).layout)
        val single=listOf(mapOf("item" to "Only","column2" to "  "))
        val one=renderReply(answer(single,"| Name |\n| --- |\n| Only |"),library)
        assertEquals(listOf("Name"),GeneralTable.columns(one.layout!!,single).map { it.label })
        val all=table.fields.associate { it.key to it.label }
        assertEquals(12,GeneralTable.columns(table,renderReply(answer(listOf(all)),library).rows).size)
    }

    @Test fun invalidAndUnfinishedTablesStayMarkdown(){
        val text=answer(table.sample)
        val plain=Rendered(fallback)
        for(bad in listOf(mapOf("item" to " "),mapOf("column2" to "missing title"),
            mapOf("item" to true),mapOf("item" to "a","column13" to "b"),
            mapOf("item" to "a","column2" to listOf("b")))){
            assertEquals(plain,renderReply(answer(table.sample+bad),library))
        }
        assertEquals(plain,renderReply(answer(emptyList()),library))
        assertEquals(plain,renderReply(text,library,true))
        assertEquals(plain,renderReply(text.dropLast(2),library))
        assertEquals(plain,renderReply(text,mapOf(table.id to table.copy(enabled=false))))
        assertEquals(plain,renderReply(text.replace(table.id,"general.table.v2"),library))
    }
}
