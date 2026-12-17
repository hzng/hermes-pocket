package dev.hermes.pocket

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class TransitTest {
    private val trip = Transit.example()
    private val library = mapOf(trip.id to trip)
    private fun reply(rows:List<Values>, id:String=trip.id):String =
        "Change at Central.\n"+Components.prefix+"\n"+obj("id" to id,
            "rows" to JSONArray(rows.map { JSONObject(it) }))+"\n```"

    @Test fun catalogAndChatShareTheFormat(){
        val catalog=JSONObject(Components.catalog)
        assertTrue(Components.catalog.length<=16384)
        val transit=catalog.rows("components").single { it.str("id")==trip.id }
        assertEquals(trip.fields.map{it.key},transit.rows("fields").map{it.str("key")})
        assertEquals(Transit.rule,transit.str("when"))
        assertTrue(formatInstructions(listOf(trip)).contains(Transit.rowsHint))
        assertFalse(formatInstructions(listOf(trip)).contains("Harbor Pier"))
    }

    @Test fun previousDraftCanBePreviewedAndRequiresExplicitApproval(){
        val old=Proposal(layout=trip.copy(missing=Transit.capabilities),catalogHash="previous")
        val shelf=Shelf.decode(Shelf(drafts=listOf(old)).encode())
        val preview=shelf.drafts.single().layout!!
        assertTrue(preview.ready)
        assertTrue(Transit.matches(preview))
        assertTrue(shelf.formats.isEmpty())
        assertNull(renderReply(reply(trip.sample),shelf.formats).layout)
        val approved=shelf.approved(preview,old.key)
        assertTrue(approved.drafts.isEmpty())
        assertTrue(approved.formats.getValue(trip.id).missing.isEmpty())
        val rendered=renderReply(reply(trip.sample),approved.formats)
        assertNotNull(rendered.layout)
        assertEquals(trip.sample,rendered.rows)
        assertEquals("Change at Central.",rendered.text)
        assertEquals(2,rendered.rows.count { !Transit.isAlternative(it) })
        assertTrue(rendered.rows.last().containsKey("fallback"))
    }

    @Test fun keepUnknownControlsBlocked(){
        assertFalse(trip.copy(missing=Transit.capabilities+"Live location tracker").ready)
        assertFalse(trip.copy(id="other.v1",missing=Transit.capabilities).ready)
        assertFalse(Transit.matches(trip.copy(fields=trip.fields+Field("other","Other","text"))))
    }

    @Test fun explicitBackupsAreNeverConsecutiveStops(){
        val backup=trip.sample.last()+("leg" to "Alternative 2")
        val rows=trip.sample+backup
        val (alternatives,legs)=renderReply(reply(rows),library).rows.partition(Transit::isAlternative)
        assertEquals(trip.sample,legs)
        assertEquals(listOf(backup),alternatives)
        assertTrue(Transit.isAlternative(mapOf("leg" to "2","status" to "Backup departure")))
        assertFalse(Transit.isAlternative(mapOf("leg" to "2","status" to "Backup service unavailable")))
        assertFalse(Transit.isAlternative(mapOf("leg" to "1","status" to "Scheduled","fallback" to "Bus 4")))
    }

    @Test fun onlyLegIsRequiredAndLongTripsKeepTheirOrder(){
        val rows=List(40){ mapOf("leg" to (it+1).toString()) }
        assertEquals(rows,renderReply(reply(rows),library).rows)
        assertNull(renderReply(reply(rows+rows.first()),library).layout)
    }

    @Test fun markdownSurvivesInvalidTransitAndPartialStreaming(){
        val rows=trip.sample
        val answers=listOf(reply(rows,"unknown.v1"),reply(rows+mapOf("leg" to " ")),
            reply(rows+mapOf("leg" to "3","source" to "javascript:alert(1)")),
            reply(rows+mapOf("leg" to "3","source" to "https://user@example.org")),
            reply(rows).dropLast(2))
        for(text in answers) assertEquals(Rendered("Change at Central."),renderReply(text,library))
        assertEquals(Rendered("Change at Central."),renderReply(reply(rows),library,true))
        assertNull(renderReply(reply(rows),mapOf(trip.id to trip.copy(enabled=false))).layout)
    }

    @Test fun removeParentPreservesChildAndDraftWithoutReactivatingParent(){
        val child=trip.copy(id="travel.local.v1",parent=trip.id,own=emptyList())
        val shelf=Shelf(formats=library+(child.id to child),drafts=listOf(Proposal(layout=child)))
        val result=Shelf.decode(shelf.withoutFormat(trip.id).encode())
        assertFalse(result.formats.containsKey(trip.id))
        val detached=result.formats.getValue(child.id)
        assertEquals("",detached.parent)
        assertEquals(child.fields,detached.own)
        assertTrue(detached.ready)
        assertEquals("",result.drafts.single().layout!!.parent)
        assertEquals(Rendered("Change at Central."),renderReply(reply(trip.sample),result.formats))
    }
}
