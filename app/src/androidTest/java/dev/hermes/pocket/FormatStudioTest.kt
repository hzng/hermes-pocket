package dev.hermes.pocket

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test

class FormatStudioTest {
    @Test fun removingInFlightDraftIgnoresLateResponse() = runBlocking {
        val app=ApplicationProvider.getApplicationContext<Application>()
        val name="late-${newId()}.db"
        val db=Store(app,name)
        val submitted=CompletableDeferred<Unit>()
        val finish=CompletableDeferred<Unit>()
        val studio=FormatStudio(db,this){method,p ->
            when(method){
                "plugin.pocketnotes.formats" -> when(p.str("op")){
                    "check" -> obj("hash" to Components.hash)
                    "index" -> obj("items" to JSONArray())
                    else -> error("unexpected archive")
                }
                "session.create" -> obj("session_id" to "other","replay_epoch" to "e","last_sequence" to 0)
                "prompt.submit" -> {
                    submitted.complete(Unit)
                    finish.await()
                    obj("admission_id" to "ack","ref" to obj("session_id" to "other"),
                        "status" to "terminal","result" to obj("final_response" to Transit.example().definition().toString()))
                }
                else -> error(method)
            }
        }
        try{
            withTimeout(8000){
                studio.propose("pending","Timeline",emptyList())
                studio.connect("main")
                submitted.await()
                val d=studio.ui.value.drafts.single()
                studio.discard(d.key,d.revision)
                studio.ui.first { it.drafts.isEmpty() }
                finish.complete(Unit)
                studio.sync()
                studio.ui.first { it.status=="Synced with Obsidian" }
                studio.load()
                assertTrue(studio.ui.value.drafts.isEmpty())
                assertTrue(studio.ui.value.writes.isEmpty())
            }
        }finally{
            studio.disconnect()
            db.close()
            app.deleteDatabase(name)
        }
    }

    @Test fun existingTransitDraftSurvivesCatalogUpdateAndIndependentRemoval() =
        verifyUpgrade(Transit.example().copy(missing=Transit.capabilities),"v0.5.3")

    @Test fun flightDraftSurvivesUpgradeAndAwaitsApproval() =
        verifyUpgrade(Flights.example().copy(missing=listOf(Flights.capability)),"v0.5.5")

    @Test fun generalTableDraftSurvivesUpgradeAndAwaitsApproval() =
        verifyUpgrade(GeneralTable.example().copy(missing=GeneralTable.capabilities),"v0.5.7")

    private fun verifyUpgrade(layout:Format,oldCatalog:String) = runBlocking {
        val app=ApplicationProvider.getApplicationContext<Application>()
        val name="transit-${newId()}.db"
        val db=Store(app,name)
        val proposal=Proposal(layout=layout,catalogHash=oldCatalog)
        db.saveLibrary(Shelf(drafts=listOf(proposal)).encode())
        var published=false
        val studio=FormatStudio(db,this){method,p ->
            assertEquals("plugin.pocketnotes.formats",method)
            when(p.str("op")){
                "check" -> obj("missing" to true)
                "publish" -> {
                    assertTrue(p.str("catalog").contains(layout.id))
                    published=true
                    obj("hash" to hashText(p.str("catalog")))
                }
                "index" -> obj("items" to JSONArray())
                else -> error("unexpected")
            }
        }
        try{
            withTimeout(8000){
                studio.load()
                val local=studio.ui.value
                val beforeSync=formatGroups(local.formats,local.drafts)
                assertEquals(proposal.key,beforeSync.implemented.single().drafts.single().key)
                assertTrue(beforeSync.drafts.isEmpty())
                assertTrue(local.formats.isEmpty())
                studio.connect("main")
                val saved=studio.ui.first { it.status=="Synced with Obsidian" }
                assertEquals(beforeSync,formatGroups(saved.formats,saved.drafts))
                assertTrue(published)
                assertTrue(saved.formats.isEmpty())
                assertTrue(saved.drafts.single().layout!!.ready)
                assertEquals(proposal.revision,saved.drafts.single().revision)
                studio.disconnect()
                studio.apply(proposal.key,layout.rule,"",proposal.revision)
                val active=studio.ui.first { it.formats.containsKey(layout.id) }.formats.getValue(layout.id)
                studio.revise("second",active)
                val second=studio.ui.first { it.drafts.isNotEmpty() }.drafts.single()
                studio.discard("second",second.revision)
                studio.ui.first { it.drafts.isEmpty() }
                studio.load()
                assertEquals(active,studio.ui.value.formats[layout.id])
                studio.remove(active.id,active.revision)
                studio.ui.first { it.formats.isEmpty() }
                studio.load()
                assertTrue(studio.ui.value.formats.isEmpty())
                assertTrue(studio.ui.value.writes.any { it.area=="Backups" })
            }
        }finally{
            studio.disconnect()
            db.close()
            app.deleteDatabase(name)
        }
    }

    @Test fun lostAcknowledgementReconcilesBeforeBackupAndEdit() = runBlocking {
        val app=ApplicationProvider.getApplicationContext<Application>()
        val name="studio-${newId()}.db"
        val db=Store(app,name)
        val accepted=CompletableDeferred<Unit>()
        var submissions=0
        var published=false
        var submit=""
        val sample=demoFormat()
        val answer=sample.definition().toString()
        val edit="Show walking time"
        val archive=mutableMapOf<String,String>()
        val studio=FormatStudio(db,this){method,p ->
            when(method){
                "plugin.pocketnotes.formats" -> {
                    assertEquals("main",p.str("session_id"))
                    val key=p.str("name")
                    when(p.str("op")){
                        "check"->if(published)obj("hash" to Components.hash) else obj("missing" to true)
                        "publish"->{published=true;obj("hash" to hashText(p.str("catalog")))}
                        "index"->obj("items" to if(p.str("area")=="Instructions" && archive.containsKey("places.v1.md"))
                            JSONArray().put(obj("name" to "places.v1.md","version" to hashText(edit))) else JSONArray())
                        "fetch"->obj("text" to (if(p.str("area")=="Instructions")edit else archive[key]),"version" to hashText(edit))
                        "store"->{archive[key]=p.str("text");obj("version" to hashText(p.str("text")))}
                        else->error("unexpected")
                    }
                }
                "session.create"->{
                    assertEquals(listOf("pocket-optimizer"),p.strings("skills"))
                    assertEquals(0,p.getJSONArray("toolsets").length())
                    obj("session_id" to "other","replay_epoch" to "e","last_sequence" to 0)
                }
                "session.resume"->obj("session_id" to "other","messages" to JSONArray()
                    .put(obj("role" to "user","display_metadata" to obj("submission_id" to submit)))
                    .put(obj("role" to "assistant","text" to answer)))
                "session.events.since"->obj("replay_epoch" to "e")
                "prompt.submit"->{
                    submissions++
                    assertEquals("other",p.str("session_id"))
                    submit=p.str("submission_id")
                    if(submissions==1){accepted.complete(Unit);awaitCancellation()}
                    assertTrue(p.str("text").contains(edit))
                    obj("admission_id" to "ack","ref" to obj("session_id" to "other"),
                        "status" to "terminal","result" to obj("final_response" to answer))
                }
                else->error(method)
            }
        }
        try{
            withTimeout(8000){
                db.put(Turn("main","still here"))
                studio.connect("main")
                studio.propose("one","Places",listOf(Turn("main","Travel",answer="Kyoto")))
                accepted.await()
                studio.disconnect()
                studio.load()
                assertEquals(submit,studio.ui.value.drafts.single().pending?.id)
                studio.connect("main")
                val review=studio.ui.first{it.drafts.singleOrNull()?.layout!=null && it.writes.isEmpty()}
                assertEquals(1,submissions)
                assertTrue(review.formats.isEmpty())
                studio.disconnect()
                studio.apply("one",sample.rule,"",review.drafts.single().revision)
                studio.ui.first{it.writes.size==2}
                studio.load()
                val stored=studio.ui.value.formats.getValue(sample.id)
                val backup=stored.backup()
                studio.connect("main")
                studio.ui.first{it.drafts.singleOrNull()?.layout!=null && it.writes.isEmpty()}
                studio.disconnect()
                studio.connect("main")
                studio.ui.first{it.status=="Synced with Obsidian"}
                assertEquals(2,submissions)
                assertEquals(stored,studio.ui.value.formats[sample.id])
                assertEquals("still here",db.history().single().question)
                studio.restore(backup)
                studio.ui.first{it.drafts.size==2}
                assertEquals(stored,studio.ui.value.drafts.first().layout)
            }
            Unit
        }finally{
            studio.disconnect()
            db.close()
            app.deleteDatabase(name)
        }
    }
}
