package dev.hermes.pocket

import org.json.*
import org.junit.Assert.*
import org.junit.Test

class FormatsTest {
    private val root=demoFormat()
    private val library=mapOf(root.id to root)
    private fun block(key:String,data:JSONObject)=
        "Ordinary text\n"+Components.prefix+"\n"+obj("id" to key,"rows" to JSONArray().put(data))+"\n```"

    @Test fun contextCountsBackFromTheTarget(){
        val turns=List(10){Turn("main","Q$it",answer="A$it")}
        assertEquals(turns.subList(2,6),selectedExchanges(turns,turns[5].id))
        assertEquals(turns.take(2),selectedExchanges(turns,turns[1].id))
        assertTrue(selectedExchanges(turns,"gone").isEmpty())
    }
    @Test fun rendererChecksContractAndKeepsReadableText(){
        val msg=block(root.id,obj("name" to "Kyoto"))
        assertEquals(root,renderReply(msg,library).layout)
        assertEquals("Ordinary text",renderReply(msg,library,true).text)
        assertNull(renderReply(msg,library,true).layout)
        assertNull(renderReply(msg,emptyMap()).layout)
        assertNull(renderReply(msg,library.mapValues{root.copy(enabled=false)}).layout)
        assertNull(renderReply(block(root.id,obj("tip" to "No title")),library).layout)
        assertEquals("Ordinary text",renderReply("Ordinary text\n```pocket\n{bad}```",library).text)
        assertFalse(formatInstructions(listOf(root)).contains("Fushimi"))
        assertTrue(formatInstructions(listOf(root.copy(enabled=false))).isEmpty())
    }
    @Test fun formattedReplyWithTrailingMarkdownStillOffersItsFormat(){
        val note="**Tip** · Bring cash.\n\n```text\nPlatform 2\n```"
        val mixed=block(root.id,obj("name" to "Kyoto"))+"\n\n"+note
        val reply=renderReply(mixed,library)
        assertEquals(root.id,reply.layout?.id)
        assertEquals("Ordinary text",reply.original)
        assertEquals(note,reply.trailing)
        assertEquals("Ordinary text\n\n"+note,reply.text)
        val context=optimizerInput("Add prices",listOf(Turn("main","Where?",answer=mixed)),root,library)
        assertTrue(context.contains("Bring cash"))
        assertFalse(context.contains(Components.prefix))
    }

    @Test fun noteAfterPocketFenceSurvivesFallbackAndStreaming(){
        val mixed=block(root.id,obj("name" to "Kyoto"))+"\n\nOpening hours vary."
        val readable="Ordinary text\n\nOpening hours vary."
        val valid=renderReply(mixed,library)
        assertEquals(root.id,valid.layout?.id)
        assertEquals("Opening hours vary.",valid.trailing)
        for(reply in listOf(renderReply(mixed,library,true),renderReply(mixed,emptyMap()),
            renderReply(mixed,library.mapValues{root.copy(enabled=false)}),
            renderReply(mixed.replace("Kyoto",""),library))){
            assertNull(reply.layout)
            assertEquals(readable,reply.text)
        }
    }

    @Test fun cardWithoutIntroRetainsItsNoteAndReadableCopy(){
        val mixed=block(root.id,obj("name" to "Kyoto")).substringAfter("\n")
            .replace("\n","\r\n")+"\r\n**Tip** · Bring cash."
        val reply=renderReply(mixed,library)
        assertEquals(root.id,reply.layout?.id)
        assertEquals("Kyoto",reply.original)
        assertEquals("Kyoto\n\n**Tip** · Bring cash.",reply.text)
    }

    @Test fun onlyHttpsActions(){
        val f=root.copy(fields=root.fields+Field("url","Link","link"))
        assertTrue(f.validRow(mapOf("name" to "A","url" to "https://example.org")))
        for(link in listOf("http://a","file:///a","javascript:bad","https://user@host"))
            assertFalse(f.validRow(mapOf("name" to "A","url" to link)))
    }
    @Test fun inheritancePreservesOverridesAndBlocksIncompatibleChanges(){
        val child=root.copy(id="places.food.v1",parent=root.id,rule="Food",
            own=listOf(Field("time","Lunch","badge"))).checkParent(library)
        val shelf=Shelf(formats=library+(child.id to child))
        val new=root.copy(own=root.own+Field("walk","Walk","metric"))
        val next=shelf.approved(new,"x")
        val updated=next.formats.getValue(child.id)
        assertEquals("Food",updated.rule)
        assertEquals("Lunch",updated.fields.first{it.key=="time"}.label)
        assertEquals("walk",updated.fields.last().key)
        val blocked=next.approved(new.copy(own=new.own.dropLast(1)+Field("walk","Walk","metric",true),
            sample=new.sample.map{it+("walk" to "10 min")}),"y")
        assertEquals(updated,blocked.formats[child.id])
        assertEquals(child.id,blocked.drafts.single().layout?.id)
        assertTrue(runCatching{root.copy(parent=child.id).checkParent(shelf.formats)}.isFailure)
    }
    @Test fun unsupportedLayoutSurvivesAnUpgrade(){
        val pending=root.copy(missing=listOf("Interactive map"))
        val d=Proposal(layout=pending,feedback=listOf("Personal message"),pending=Turn("other","private"))
        val next=Shelf.decode(Shelf(formats=library,drafts=listOf(d)).encode())
        assertEquals(d,next.drafts.single())
        assertTrue(runCatching{next.approved(pending,d.key)}.isFailure)
        assertTrue(pending.handoff().contains("Interactive map"))
        assertFalse(pending.handoff().contains("Fushimi"))
        assertFalse(d.archive().body.contains("Personal message"))
    }
    @Test fun approvalAndBackupCommitTogether(){
        val next=Shelf.decode(Shelf().approved(root,"new").encode())
        val saved=next.formats.getValue(root.id)
        val backup=next.writes.single{it.area=="Backups"}
        assertEquals(saved,Format.parse(parseObject(backup.body.substringAfter("```json")).getJSONObject("layout"),true))
        assertTrue(next.writes.any{it.area=="Instructions"})
    }
    @Test fun savedTimelineDraftGetsPromptWithoutAnotherHermesRequest(){
        val shelf = Shelf.decode("""
            {"formats":[],"seen":{},"writes":[],"drafts":[{
              "key":"saved","revision":"old","session":"existing","request":"prior",
              "layout":{"id":"travel.itinerary.v1","title":"Trip","parent":"","rule":"Timed legs",
                "fields":[{"key":"origin","kind":"title"},{"key":"arrival","kind":"text"}],
                "sample":[{"origin":"Private station","arrival":"12:17"}],
                "missing":["Vertical timeline with stops and times"]}
            }]}
        """.trimIndent())
        val draft = shelf.drafts.single()
        val layout = requireNotNull(draft.layout)
        assertNull(draft.pending)
        assertFalse(layout.ready)
        val prompt = layout.handoff()
        assertTrue(prompt.contains("travel.itinerary.v1"))
        assertTrue(prompt.contains("Vertical timeline with stops and times"))
        assertTrue(prompt.contains("<arrival>"))
        assertFalse(prompt.contains("Private station"))
        assertFalse(prompt.contains("12:17"))
    }
    @Test fun promptIncludesTheDisplayedFormatAndInheritedFieldsWithoutSampleValues(){
        val child = root.copy(id="places.food.v1", parent=root.id, rule="Dining",
            own=listOf(Field("menu","Menu","link"))).checkParent(library)
        val output = child.outputFormat()
        val rendered = renderReply(output, mapOf(child.id to child))
        assertEquals(child, rendered.layout)
        assertEquals(child.fields.map { it.key }.toSet(), rendered.rows.single().keys)
        val prompt = child.copy(missing=listOf("Interactive map")).handoff()
        assertTrue(prompt.contains(output))
        assertTrue(prompt.contains(child.id))
        assertTrue(prompt.contains("Interactive map"))
        assertTrue(prompt.contains(child.rule))
        assertTrue(prompt.contains("updated APK"))
        assertTrue(prompt.contains("\$react-bits"))
        assertTrue(prompt.contains("Jetpack Compose"))
        assertFalse(prompt.contains(root.sample.first().getValue("name")))
    }

    @Test fun newSessionContextIsOptionalAndKeepsTheSameContract(){
        val table=GeneralTable.example()
        val concise=table.handoff()
        val expanded=table.handoff(includeSetup=true)
        assertFalse(concise.contains("github.com/hzng/hermes-pocket"))
        assertTrue(expanded.contains("github.com/hzng/hermes-pocket"))
        assertTrue(expanded.contains("FormatCards.kt"))
        assertTrue(expanded.contains("Components.catalog"))
        assertTrue(expanded.contains(":app:assemblePreview"))
        assertEquals(concise.substringAfter("Hermes output format\n"),expanded.substringAfter("Hermes output format\n"))
        assertFalse(expanded.contains("All routes"))
        assertTrue(table.handoff(includeSetup=true,editing=true).contains("update the existing UI"))
    }
}
