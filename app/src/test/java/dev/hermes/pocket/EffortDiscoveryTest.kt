package dev.hermes.pocket

import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test

class EffortDiscoveryTest {
    private val id="muse-ember-1.1"
    private val catalog=obj(id to obj("publisher" to "Meta",
        "reasoning_efforts" to JSONArray(listOf("minimal","low","medium","high","xhigh","max"))))
    private fun menuFor(model:String,provider:String="meta-ai") =
        effortMenu(null,model,provider,"max",catalog=catalog)

    @Test fun documentedModelFallbackIsScopedAndExplicit() {
        for(name in listOf(id,"meta/$id","meta-ai/$id","meta-llama/$id")){
            val menu=menuFor(name)
            assertEquals("medium",menu.pendingEffort("max","medium"))
            assertNull(menu.pendingEffort("max","none"))
            assertTrue(menu.note.contains("Meta"))
        }
        for(name in listOf("other/$id","muse-ember-1.12","muse-image-1.1")){
            assertEquals(listOf("reset"),menuFor(name).items.map { it.value })
        }
    }
    @Test fun exactRouteWinsAndEmptyLevelsCanBeSupplemented(){
        val empty=obj("reasoning_efforts" to JSONArray())
        assertFalse(empty.hasEffortInfo())
        val options=obj("providers" to JSONArray()
            .put(obj("slug" to "meta","capabilities" to obj(id to empty)))
            .put(obj("slug" to "elsewhere","capabilities" to obj(id to obj("supported_efforts" to JSONArray(listOf("max")))))))
        val extra=obj("model" to id,"provider" to "meta-ai","reasoning_efforts" to JSONArray(listOf("high","none")))
        val menu=effortMenu(options,id,"meta-ai","max",extra,catalog)
        assertEquals(listOf("high","reset"),menu.items.map { it.value })
        assertTrue(menu.note.isEmpty())
        empty.put("reasoning",false)
        assertEquals(listOf("reset"),effortMenu(options,id,"meta-ai","max",extra,catalog).items.map { it.value })
    }
    @Test fun namedCustomProviderAndPublishedModelCanBeMatched(){
        val options=obj("provider" to "custom:local","model" to id,"providers" to JSONArray().put(
            obj("slug" to "custom:local","capabilities" to obj("meta/$id" to obj("supported_efforts" to JSONArray(listOf("medium")))))))
        val menu=effortMenu(options,"","custom","",catalog=catalog)
        assertEquals(listOf("medium","reset"),menu.items.map { it.value })
        assertEquals("elsewhere",effortRoute(options,"elsewhere"))
    }
}
