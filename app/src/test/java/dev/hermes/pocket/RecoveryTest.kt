package dev.hermes.pocket

import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test

class RecoveryTest {
    private val sent=Turn("local-phone","Check Kyoto",id="submission",epoch="e",cursor=2)
    private val receipt=obj("ref" to obj("session_id" to sent.session),"status" to "started",
        "execution_generation" to 3,"admission_id" to "server")
    private val snapshot=obj("session_id" to sent.session)
    @Test fun textOnlyOmitsAttachments(){
        val fields=sent.submission()
        assertEquals(setOf("session_id","submission_id","text"),fields.keys().asSequence().toSet())
        assertFalse(fields.has("attachments"))
    }
    @Test fun legacyFlagSurvivesReadOnlyChecks(){
        val old=Turn.decode(org.json.JSONObject(sent.encode()).apply { remove("legacyEmptyAttachments") }.toString())
        val checked=old.reconcile(snapshot,emptyList())
        assertTrue(Turn.decode(checked.encode()).legacyCandidate)
        assertFalse(Turn.decode(sent.encode()).reconcile(snapshot,emptyList()).legacyCandidate)
        assertFalse(checked.copy(admission="server").legacyCandidate)
        assertFalse(checked.copy(phase=Phase.Unknown).legacyCandidate)
    }
    @Test fun distinguishesRefusalFromMissingAck(){
        val failure=sent.rejected(obj("code" to 4001,"data" to obj("reason" to "invalid_params")))!!
        assertFalse(failure.busy)
        assertEquals(Phase.Failed,failure.phase)
        assertNull(sent.rejected(obj("code" to 5001,"message" to "storage_unavailable")))
        assertNull(sent.rejected(obj("code" to 4001,"message" to "admission_conflict")))
    }
    @Test fun transcriptUsesProjectedText(){
        val rows=JSONArray().put(obj("role" to "user","display_metadata" to obj("submission_id" to sent.id)))
            .put(obj("role" to "assistant","text" to "Back from the Pi"))
        assertEquals("Back from the Pi",sent.reconcile(snapshot.put("messages",rows),emptyList()).answer)
    }
    private fun complete()=obj("session_id" to sent.session,"admission_id" to "server","type" to "message.complete",
        "seq" to 5,"payload" to obj("persisted_turn" to obj("submission_id" to sent.id),"text" to "Kyoto"))
    @Test fun lostAckAndProcessDeath(){
        val durable=sent.encode()
        val submitted=mutableSetOf<String>()
        var invocations=0
        fun accept(){ submitted.add(sent.submission().getString("submission_id")); invocations++ }
        accept()
        val pending=receipt.put("input_id",submitted.single())
        val restored=Turn.decode(durable).reconcile(snapshot.put("pending",JSONArray().put(pending)), emptyList())
        assertEquals("server",restored.receiptQuery()!!.getString("admission_id"))
        assertTrue(runCatching { restored.submission() }.isFailure)
        val done=restored.event(complete())
        assertEquals(Phase.Done,done.phase)
        assertEquals("Kyoto",done.answer)
        assertEquals(done,done.event(complete()))
        assertEquals(1,invocations)
    }
    @Test fun lockedUntilCompletion(){
        val tool=obj("session_id" to sent.session,"admission_id" to "server","type" to "tool.start",
            "seq" to 4,"payload" to obj("tool_name" to "read_file","args" to obj("path" to "/vault/Trip.md")))
        val done=Turn.decode(sent.encode()).reconcile(snapshot,listOf(tool,tool,complete(),complete()))
        assertEquals(listOf("Reading Trip.md"),done.tools)
        assertEquals(Phase.Done,done.phase)
        assertNull(done.receiptQuery())
    }
    @Test fun foreignSessionAndStaleAdmissionIgnored(){
        val t=sent.receipt(receipt)
        assertEquals(t,t.event(complete().put("session_id","whatsapp")))
        assertEquals(t,t.event(complete().put("admission_id","old")))
        assertEquals(sent,sent.receipt(receipt.put("ref",obj("session_id" to "whatsapp"))))
    }
    @Test fun replayGapWithReceipt(){
        val restored=Turn.decode(sent.receipt(receipt).encode()).reconcile(snapshot,emptyList())
        val done=restored.receipt(receipt.put("status","terminal").put("result",obj("final_response" to "Confirmed")))
        assertEquals("Confirmed",done.answer)
        assertFalse(done.busy)
    }
    @Test fun restartNeverResubmits(){
        val t=sent.receipt(receipt.put("status","unknown"))
        assertTrue(t.review)
        assertTrue(t.busy)
        assertTrue(runCatching { t.submission() }.isFailure)
    }
    @Test fun identicalTextDoesNotProveAcceptance(){
        val messages=JSONArray().put(obj("role" to "user","content" to sent.question,
            "display_metadata" to obj("submission_id" to "another"))).put(obj("role" to "assistant","content" to "old"))
        val t=sent.reconcile(snapshot.put("messages",messages),emptyList())
        assertEquals(Phase.Unconfirmed,t.phase)
        assertNull(t.receiptQuery())
        assertTrue(runCatching { t.submission() }.isFailure)
    }
    @Test fun transcriptMatchesSubmission(){
        val messages=JSONArray().put(obj("role" to "user","display_metadata" to obj("submission_id" to sent.id).toString()))
            .put(obj("role" to "assistant","content" to "correct"))
        assertEquals("correct",sent.reconcile(snapshot.put("messages",messages),emptyList()).answer)
    }
    @Test fun neverUsePasswordOnTunnel(){
        fun providers(vararg names:String)=obj("providers" to JSONArray(names.map { obj("name" to it,"supports_password" to (it=="basic")) }))
        assertEquals("nous",selectLogin(Route.Internet,providers("nous")))
        assertEquals("self-hosted",selectLogin(Route.Internet,providers("self-hosted")))
        assertEquals("basic",selectLogin(Route.Private,providers("basic","nous")))
        for(p in listOf(providers("basic"),providers("basic","nous"),providers(),providers("other")))
            assertTrue(runCatching { selectLogin(Route.Internet,p) }.exceptionOrNull() is PairingProblem)
        assertTrue(runCatching { selectLogin(Route.Internet,providers("nous"),"self-hosted") }.isFailure)
    }
    @Test fun privateAddressesAndLoopback(){
        for(url in listOf("https://localhost","https://127.0.0.1:9120","https://[::1]"))
            Route.entries.forEach { assertTrue(runCatching { pairingOrigin(url,it) }.isFailure) }
        for(url in listOf("https://pi.example.ts.net","https://192.168.1.24","https://pi.local")){
            assertTrue(runCatching { pairingOrigin(url,Route.Internet) }.isFailure)
            assertEquals(url,pairingOrigin(url,Route.Private))
        }
        assertEquals("https://hermes.example.com",pairingOrigin("https://hermes.example.com/",Route.Internet))
    }
    @Test fun originIsHttpsOnly(){
        assertEquals("https://pi.test",origin("https://pi.test/"))
        for(raw in listOf("http://pi.test","https://id:pw@pi.test","https://pi.test/token","https://pi.test?key=abc"))
            assertTrue(runCatching { origin(raw) }.isFailure)
    }
}
