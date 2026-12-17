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
        assertEquals("Alternative",transit.rows("fields").single { it.str("key")=="fallback" }.str("label"))
        assertTrue(transit.strings("capabilities").any { it.contains("directly beneath that leg") })
        assertFalse(transit.strings("capabilities").any { it.contains("after the timeline") })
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

    @Test fun upgradeKeepsApprovedTicketsAndNewDraftIndependent(){
        val legacy="Read trip notes, schedule caveats, fallback options, and timetable links in a separate section after the timeline."
        val fields=trip.fields.map { if(it.key=="fallback") it.copy(label="Fallback") else it }
        val active=trip.copy(own=fields,fields=fields,missing=listOf(legacy))
        val request="Read each leg's notes, schedule caveats, and alternatives directly beneath that leg in the timeline before moving to the next leg, rather than in a separate section at the end."
        val draft=Proposal(layout=trip.copy(missing=listOf(request)),catalogHash="v0.5.13")
        val shelf=Shelf.decode(Shelf(formats=mapOf(trip.id to active),drafts=listOf(draft)).encode())
        assertNotNull(renderReply(reply(trip.sample),shelf.formats).layout)
        assertEquals(draft.key,formatGroups(shelf.formats,shelf.drafts).implemented.single().drafts.single().key)
        assertTrue(shelf.drafts.single().layout!!.ready)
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

    @Test fun groupNotesAndBackupsWithTheirTicketsBeforePaging(){
        val tickets=trip.sample+List(3){ mapOf("leg" to "${it+3}", "note" to "Note ${it+3}") }
        val first=tickets.first()+("leg" to "Backup 1")+("from" to " old town ")
        val last=mapOf("leg" to "Alternative","departure" to "10 AM")
        val groups=Transit.groupLegs(renderReply(reply(tickets+first+last),library).rows)
        assertEquals(tickets,groups.map { it.ticket })
        assertEquals(listOf(first),groups.first().alternatives)
        assertTrue(groups[1].alternatives.isEmpty())
        assertEquals(listOf(last),groups.last().alternatives)
        assertFalse(groups.take(4).toString().contains("Note 5"))
    }

    @Test fun standaloneAndLeadingBackupsRemainVisibleWithoutExtraStops(){
        val backup=mapOf("leg" to "Backup","service" to "24")
        assertEquals(listOf(Transit.Leg(null,listOf(backup))),Transit.groupLegs(listOf(backup)))
        assertEquals(listOf(backup),Transit.groupLegs(listOf(backup)+trip.sample).first().alternatives)
        assertTrue(Transit.groupLegs(emptyList()).isEmpty())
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
