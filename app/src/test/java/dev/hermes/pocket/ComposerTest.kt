package dev.hermes.pocket

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ComposerTest {
    private fun catalog(caps:JSONObject) = obj("provider" to "one","model" to "model",
        "providers" to JSONArray().put(obj("slug" to "one","capabilities" to obj("model" to caps)))
            .put(obj("slug" to "two","capabilities" to obj("model" to obj("reasoning" to true)))))
    @Test fun scopedEffortsRespectTheSelectedProvider(){
        val options = catalog(obj("reasoning" to true,"reasoning_efforts" to JSONArray(listOf("none","low","xhigh")),
            "can_disable_reasoning" to false))
        val panel=effortMenu(options,"","","low")
        assertEquals(listOf("low","xhigh","reset"),panel.items.map{it.value})
        assertEquals("Low",panel.items.first().title)
        assertTrue(effortMenu(catalog(obj("reasoning" to false)),"","","").items.isEmpty())
        assertEquals(listOf("low","medium","high","reset"),effortMenu(null,"","","").items.map{it.value})
    }
    @Test fun pickerOnlyAppliesExplicitChangesAvailableOnThisModel(){
        val panel=effortMenu(null,"model","one","")
        assertEquals("reset",effortChoice(""))
        assertNull(panel.pendingEffort("","reset"))
        assertNull(panel.pendingEffort("low","low"))
        assertNull(panel.pendingEffort("low","ultra"))
        assertEquals("high",panel.pendingEffort("low","high"))
        assertEquals("reset",panel.pendingEffort("medium","reset"))
        val unavailable=effortMenu(catalog(obj("reasoning" to false)),"","","high")
        assertEquals(listOf("reset"),unavailable.items.map { it.value })
        assertEquals("reset",unavailable.pendingEffort("high","reset"))
        assertNull(unavailable.pendingEffort("high","medium"))
    }

    @Test fun segmentRowsKeepEveryChoiceInOrderAcrossFontSizes(){
        val all=listOf("none","minimal","low","medium","high","xhigh","max","ultra")
        for(n in 1..all.size){
            val levels=all.take(n)
            val items=effortMenu(catalog(obj("reasoning_efforts" to JSONArray(levels))),"","","").items
            for(width in 1..4){
                val rows=effortRows(items,width)
                assertEquals(listOf("reset")+levels,rows.flatten().map { it.value })
                assertTrue(rows.all { it.size in 1..width })
                assertTrue(rows.first().size-rows.last().size<=1)
            }
        }
    }

    @Test fun sessionMutationCanClearLevelWithoutEditingProfile(){
        val request=reasoningChange("mobile","reset",3,7)
        assertEquals("reasoning",request.str("operation"))
        assertEquals("mobile",request.str("session_id"))
        assertEquals(3,request.getInt("expected_revision"))
        assertEquals(7,request.getInt("expected_generation"))
        assertSame(JSONObject.NULL,request.getJSONObject("payload").get("effort"))
        assertTrue(runCatching{reasoningChange("mobile","global",3,7)}.isFailure)
        assertEquals("medium",obj("reasoning_effort" to "high","reasoning_effort_wire" to "medium").effectiveEffort())
    }
    @Test fun imageSubmissionRetainsOnlyCount(){
        val turn=Turn("s","describe",photoCount=2)
        val refs=listOf("one","two").map { uploadedPhoto(obj("ok" to true,"mime_type" to "image/jpeg","path" to "/images/$it.jpg")) }
        val result=turn.submission(refs)
        assertEquals(2,result.rows("attachments").size)
        assertEquals(turn.id,result.str("submission_id"))
        assertFalse(turn.encode().contains("/images/"))
        assertEquals(2,Turn.decode(turn.encode()).photoCount)
        assertTrue(runCatching {turn.submission()}.isFailure)
        assertFalse(Turn("s","Hello").submission().has("attachments"))
    }
    @Test fun rejectUnexpectedUploadReferences(){
        for(path in listOf("","content://photo","https://example.org/photo","/images/../bad","relative")){
            assertTrue(runCatching{uploadedPhoto(obj("ok" to true,"mime_type" to "image/jpeg","path" to path))}.isFailure)
        }
    }
}
