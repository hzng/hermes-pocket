package dev.hermes.pocket

import kotlinx.coroutines.runBlocking
import org.json.*
import org.junit.Assert.*
import org.junit.Test

class PlacesTest {
    private val layout=Places.example()
    private val library=mapOf(Places.id to layout)
    private fun answer(rows:List<Map<String,Any>>)=
        "Kyoto **ideas**\n"+Components.prefix+"\n"+obj("id" to Places.id,
            "rows" to JSONArray(rows.map { JSONObject(it) }))+"\n```"

    @Test fun catalogAndDraftUpgradeRequireExplicitApproval(){
        val entry=JSONObject(Components.catalog).rows("components").single { it.str("id")==Places.id }
        assertEquals(Places.rule,entry.str("when"))
        assertEquals(listOf("name","area","category","why","idea","cost","where","source"),
            entry.rows("fields").map { it.str("key") })
        assertEquals(listOf("name"),entry.rows("fields").filter { it.optBoolean("required") }.map { it.str("key") })
        val old=Proposal(layout=layout.copy(missing=listOf(Places.capability+".")),catalogHash="0.5.20")
        val shelf=Shelf.decode(Shelf(drafts=listOf(old)).encode())
        val group=formatGroups(shelf.formats,shelf.drafts).implemented.single()
        assertNull(group.approved)
        val preview=group.drafts.single()
        assertEquals(old.key,preview.key)
        assertTrue(preview.layout!!.ready)
        assertEquals(layout.sample,preview.layout.sample)
        val text=answer(layout.sample)
        assertEquals(Rendered("Kyoto **ideas**"),renderReply(text,shelf.formats))
        val active=shelf.approved(preview.layout,preview.key)
        assertEquals(layout.sample,renderReply(text,active.formats).rows)
        assertTrue(formatInstructions(active.formats.values).contains(Places.usage))
        assertFalse(layout.copy(missing=listOf("Book a taxi")).ready)
        assertFalse(layout.copy(id="other.v1",missing=listOf(Places.capability)).ready)
    }

    @Test fun badRowsDisabledAndPartialAnswersKeepReadableMarkdown(){
        val plain=Rendered("Kyoto **ideas**")
        val ok=answer(listOf(mapOf("name" to "Cafe")))
        assertEquals(1,renderReply(ok,library).rows.size)
        assertEquals(plain,renderReply(ok,library,true))
        assertEquals(plain,renderReply(ok,library.mapValues { layout.copy(enabled=false) }))
        assertEquals(plain,renderReply(ok.replace(Places.id,"places.explore.v2"),library))
        listOf(mapOf("area" to "Kyoto"),mapOf("name" to " "),mapOf("name" to 7),
            mapOf("name" to "Park","source" to "javascript:alert(0)"),
            mapOf("name" to "Park","html" to "<div>")).forEach {
            assertEquals(plain,renderReply(answer(listOf(mapOf("name" to "Cafe"),it)),library))
        }
        assertEquals(plain,renderReply(answer(List(41){mapOf("name" to "Cafe")}),library))
        assertEquals("Later",renderReply(ok+"\nLater",library).trailing)
    }

    @Test fun lookupDeduplicatesAndPreservesOriginalIndices()=runBlocking {
        val rows=listOf(mapOf("name" to "Park","area" to "Osaka","why" to "private"),
            mapOf("name" to "Point","where" to "geo:-10.25, 155.4"),
            mapOf("name" to "Park","area" to "Osaka"),
            mapOf("name" to "Unresolved"),mapOf("name" to "Broken","where" to "99,180"),
            mapOf("name" to "Failure"),mapOf("name" to "Bad","where" to "https://example.org"))
        val seen=mutableListOf<String>()
        val pins=locatePlaces(rows){
            seen+=it
            when(it){
                "Park, Osaka"-> PlacePoint(34.6,135.5)
                "Failure"->error("offline")
                else ->null
            }
        }
        assertEquals(listOf("Failure","Park, Osaka","Unresolved"),seen.sorted())
        assertEquals(listOf(0,1,2),pins.keys.toList())
        assertEquals(pins[0],pins[2])
        assertEquals(PlacePoint(-10.25,155.4),pins[1])
    }

    @Test fun overviewIncludesAllPinsAndWrapsDateLine(){
        val points=layout.sample.mapIndexed { i,row->i to row.point()!! }.toMap()
        val frame=overview(points,312,234)
        assertEquals(3,frame.pins.size)
        assertTrue(frame.pins.values.all { it.x in 30.0..282.0 && it.y in 40.0..194.0 })
        val dateline=mapOf(0 to PlacePoint(10.0,179.9),1 to PlacePoint(10.0,-179.9))
        assertTrue(overview(dateline,312,234).zoom>=9)
        assertEquals(Pixel(156.0,117.0),overview(points,312,234,2).pins[2])
        assertEquals(15,overview(mapOf(1 to points.getValue(1)),312,234).zoom)
    }
}
