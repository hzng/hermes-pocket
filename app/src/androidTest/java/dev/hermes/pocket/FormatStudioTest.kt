package dev.hermes.pocket

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test

class FormatStudioTest {
    @Test fun changedSettingsKeepExistingDraftAndDisabledState() = runBlocking {
        val app=ApplicationProvider.getApplicationContext<Application>()
        val name="settings-${newId()}.db"
        val db=Store(app,name)
        val original=Transit.example().copy(enabled=false,revision="original")
        val pending=Proposal(layout=original.copy(rule="Still reviewing"))
        val studio=FormatStudio(db,this){_,_->error("Offline edit sent a request")}
        try {
            db.saveLibrary(Shelf(formats=mapOf(original.id to original),drafts=listOf(pending)).encode())
            studio.load()
            studio.applySettings(original,"Only airport trips","")
            withTimeout(4000){studio.ui.first { it.formats[original.id]?.rule=="Only airport trips" }}
            studio.load()
            assertFalse(studio.ui.value.formats.getValue(original.id).enabled)
            assertEquals(pending.key,studio.ui.value.drafts.single().key)
        }finally{
            db.close()
            app.deleteDatabase(name)
        }
    }

    @Test fun replyNotificationIsPrivateAndOpensChat(){
        val app=ApplicationProvider.getApplicationContext<Application>()
        org.junit.Assume.assumeTrue(TurnWatch.allowed(app))
        val manager=app.getSystemService(android.app.NotificationManager::class.java)
        try {
            TurnWatch.replyReady(app)
            val notification=runBlocking { withTimeout(4000){
                while(manager.activeNotifications.none { it.id==TurnWatch.REPLY })delay(50)
                manager.activeNotifications.single { it.id==TurnWatch.REPLY }.notification
            } }
            assertEquals("turn_reply",notification.channelId)
            assertEquals(android.app.Notification.VISIBILITY_PRIVATE,notification.visibility)
            assertEquals("Hermes replied",notification.extras.getString(android.app.Notification.EXTRA_TITLE))
            assertNotNull(notification.contentIntent)
        }finally{ TurnWatch.clearReply(app) }
    }

    @Test fun optimizingFormattedReplyPreservesApprovalAndGuardsSeparateIds() = runBlocking {
        val app=ApplicationProvider.getApplicationContext<Application>()
        val name="choice-${newId()}.db"
        val db=Store(app,name)
        val original=GeneralTable.example().copy(revision="approved")
        val updated=original.copy(rule="Compare fares")
        val separate=demoFormat()
        val context=listOf(Turn("main","Fare?",answer="The pass costs 8."))
        val requests=mutableListOf<String>()
        val studio=FormatStudio(db,this){method,p ->
            when(method){
                "plugin.pocketnotes.formats" -> when(p.str("op")){
                    "check" -> obj("hash" to Components.hash)
                    "index" -> obj("items" to JSONArray())
                    "store" -> obj("version" to hashText(p.str("text")))
                    else -> error("Unexpected operation")
                }
                "session.create" -> obj("session_id" to newId(),"replay_epoch" to "e","last_sequence" to 0)
                "prompt.submit" -> {
                    assertNotEquals("main",p.str("session_id"))
                    requests+=p.str("text")
                    val answer=when {
                        "Only compare fares" in requests.last() -> updated
                        "Separate design" in requests.last() -> original
                        else -> separate
                    }.definition().toString()
                    obj("admission_id" to "ack","ref" to obj("session_id" to p.str("session_id")),
                        "status" to "terminal","result" to obj("final_response" to answer))
                }
                else -> error(method)
            }
        }
        try{
            withTimeout(10000){
                db.saveLibrary(Shelf(formats=mapOf(original.id to original)).encode())
                studio.load()
                studio.applySettings(original,original.rule+" ",original.parent)
                kotlinx.coroutines.yield()
                assertTrue(studio.ui.value.drafts.isEmpty())
                assertTrue(studio.ui.value.writes.isEmpty())
                studio.propose("edit","Only compare fares",context,original)
                studio.ui.first { it.drafts.singleOrNull()?.pending!=null }
                studio.propose("collision","Separate design",context,separate=true)
                studio.ui.first { it.drafts.size==2 }
                studio.load()
                assertTrue(studio.ui.value.drafts.first().separate)
                studio.connect("main")
                val reviewed=studio.ui.first { it.drafts.all { draft -> draft.pending==null } }
                val edit=reviewed.drafts.single{it.key=="edit"}
                val collision=reviewed.drafts.single{it.key=="collision"}
                assertEquals(updated.rule,edit.layout?.rule)
                assertNull(collision.layout)
                assertTrue(collision.problem.contains("already in use"))
                assertEquals(original,reviewed.formats[original.id])
                assertTrue(requests.all { it.contains("The pass costs 8.") })
                assertTrue(requests.single { "Only compare fares" in it }.contains("\"draft\":"))
                assertFalse(requests.single { "Separate design" in it }.contains("\"draft\":"))
                studio.propose("new","A different layout",context,separate=true)
                val proposed=studio.ui.first { it.drafts.any { d -> d.layout?.id==separate.id } }
                assertEquals(1,proposed.formats.size)
                studio.apply("new",separate.rule,"",proposed.drafts.single { it.key=="new" }.revision)
                val added=studio.ui.first { it.formats.size==2 }
                assertEquals(original,added.formats[original.id])
                studio.apply("edit",updated.rule,"",edit.revision)
                studio.ui.first { it.formats[original.id]?.rule==updated.rule }
            }
            Unit
        }finally{
            studio.disconnect()
            db.close()
            app.deleteDatabase(name)
        }
    }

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
        verifyUpgrade(Transit.example().copy(missing=listOf(
            "Read trip notes, schedule caveats, fallback options, and timetable links in a separate section after the timeline."
        )),"v0.5.3")

    @Test fun inlineTransitDraftSurvivesUpgradeAndAwaitsApproval() =
        verifyUpgrade(Transit.example().copy(missing=listOf(
            "Read each leg’s notes, schedule caveats, and alternatives directly beneath that leg in the timeline before moving to the next leg, rather than in a separate section at the end."
        )),"v0.5.13")

    @Test fun flightDraftSurvivesUpgradeAndAwaitsApproval() =
        verifyUpgrade(Flights.example().copy(missing=listOf(Flights.capability)),"v0.5.5")

    @Test fun placesDraftSurvivesUpgradeAndAwaitsApproval() =
        verifyUpgrade(Places.example().copy(missing=listOf(Places.capability)),"v0.5.20")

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
                studio.propose("second","Real change",emptyList(),active)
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
