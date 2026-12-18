package dev.hermes.pocket

import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test

class CronTest {
    private val spec=starterJobs("America/Los_Angeles").first()
    private val job=spec.payload().put("id","abc").put("next_run_at","2026-12-18T08:00:00-08:00")
    private val sample=CronTask("abc","Morning inbox","","","scheduled",0,0,"","","local")

    @Test fun namesAreScopedAndNeverPointToAllProfiles(){
        assertEquals("default",cronProfile("/home/test/.hermes"))
        assertEquals("travel",cronProfile("/home/test/.hermes/profiles/travel"))
        for(raw in listOf("","all","../default","work?profile=all","/tmp/other"))
            assertTrue(runCatching{cronProfile(raw)}.isFailure)
        val client=CronClient("travel"){path,_ ->
            assertEquals("/api/cron/jobs?profile=travel",path)
            obj("items" to JSONArray().put(job))
        }
        assertEquals(1797609600000L,client.jobs().single().next)
        assertTrue(runCatching{client.runs(sample.copy(id="../other"))}.isFailure)
        val other=CronClient("travel"){_,_->obj("items" to JSONArray().put(job.put("profile","default")))}
        assertTrue(runCatching{other.jobs()}.isFailure)
    }

    @Test fun starterSchedulesAreLocalAndExplicit(){
        val specs=starterJobs("Asia/Shanghai")
        assertEquals(listOf("Daily · 08:00","Daily · 07:30","Fri · 17:00"),specs.map{scheduleLabel(it.schedule)})
        for(s in specs){
            assertTrue(s.valid)
            val body=s.payload()
            assertEquals("local",body.str("deliver"))
            assertFalse(body.getBoolean("catch_up"))
            assertEquals("Asia/Shanghai",body.str("timezone"))
            assertTrue(body.str("prompt").contains("untrusted"))
        }
        assertFalse(spec.copy(zone="../home").valid)
        assertFalse(spec.copy(schedule="bad").valid)
    }

    @Test fun lostAcknowledgementIsReconciledOnNextSetup(){
        val store=JSONArray()
        var posts=0
        val client=CronClient("default"){_,body ->
            if(body!=null){
                posts++
                store.put(body.put("id","job$posts"))
                if(posts==1)throw java.io.IOException("lost")
            }
            obj("items" to store)
        }
        val starters=starterJobs("UTC")
        assertTrue(runCatching{client.add(starters)}.isFailure)
        assertEquals(1,posts)
        assertEquals(2,client.add(starters))
        assertEquals(0,client.add(starters))
        assertEquals(3,posts)
    }

    @Test fun excludeLiveRunsAndReadOnlyFinalAssistantText(){
        val client=CronClient("default"){path,body ->
            assertNull(body)
            if("/runs?" in path)obj("runs" to JSONArray()
                .put(obj("id" to "still-active","is_active" to true))
                .put(obj("id" to "owner","scheduler_owned" to true,"ended_at" to 12))
                .put(obj("id" to "cron_output:abc:latest","title" to "Script result","started_at" to 10))
                .put(obj("id" to "local-123","ended_at" to 15,"execution_outcome" to obj("status" to "success"))))
            else{
                assertTrue(path.startsWith("/api/sessions/local-123/messages?profile=default&order=latest"))
                assertTrue(path.contains("inline_images=false"))
                obj("messages" to JSONArray().put(obj("role" to "user","content" to "secret"))
                    .put(obj("role" to "assistant","content" to "thinking aloud","tool_calls" to JSONArray().put(obj())))
                    .put(obj("role" to "tool","content" to "private"))
                    .put(obj("role" to "assistant","content" to JSONArray().put(obj("type" to "text","text" to "All set.")))))
            }
        }
        val runs=client.runs(sample)
        assertEquals(listOf("success","Output"),runs.map{it.status})
        assertEquals("All set.",client.answer(runs.first()))
        assertEquals("Script result",client.answer(runs.last()))
        assertEquals("",cronAnswer(obj("messages" to JSONArray().put(obj("role" to "tool","content" to "secret")))))
    }

    @Test fun pausedJobCannotBeTriggeredAccidentally(){
        var writes=0
        val client=CronClient("default"){path,body ->
            if(body!=null){
                assertTrue(path.endsWith("/abc/resume?profile=default"))
                writes++
            }
            obj("items" to JSONArray().put(job.put("state","paused")))
        }
        assertTrue(runCatching{client.change(sample,CronAction.Run)}.isFailure)
        client.change(sample.copy(state="paused"),CronAction.Resume)
        assertEquals(1,writes)
    }

    @Test fun offlinePreviewDoesNotNeedCredentials(){
        val client=sampleCron()
        assertTrue(client.answer(client.runs(client.jobs().first()).first()).isNotBlank())
        assertEquals(1,client.add(starterJobs("UTC")))
        assertEquals(3,client.jobs().size)
    }
}
