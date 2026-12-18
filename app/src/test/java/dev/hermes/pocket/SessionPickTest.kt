package dev.hermes.pocket

import org.junit.Assert.*
import org.junit.Test

class SessionPickTest {
    private val version=PickVersion(12,4)
    private val item=Item("example","Cloud","provider")
    @Test fun retriesRequireAnExplicitRefusalAndFreshOwnerCounters() {
        val data=obj("reason" to "revision_conflict","revision" to 13,"execution_generation" to 4)
        assertEquals(PickVersion(13,4),version.retryVersion(data))
        assertNull(version.retryVersion(data.put("reason","session_busy")))
        assertNull(version.retryVersion(data.put("reason","stale_generation").put("revision",11)))
        assertNull(version.retryVersion(data.put("revision",12)))
        assertNull(version.retryVersion(data.put("revision",16).put("execution_generation",3)))
        data.remove("execution_generation")
        assertNull(version.retryVersion(data))
    }
    @Test fun confirmationRequiresWarningAndKeepsItsTokenOutOfUi() {
        val result=obj("confirm" to "secret")
        assertNull(modelWarning("mobile",item,version,result))
        val warning=modelWarning("mobile",item,version,result.put("confirm_message","Higher cost"))!!
        assertTrue(warning.panel.note.contains("Higher cost"))
        assertFalse(warning.panel.toString().contains("secret"))
        assertFalse(modelChange("mobile",item,version).getJSONObject("payload").has("confirm"))
        val approved=modelChange("mobile",item,version,warning.token)
        assertEquals("secret",approved.getJSONObject("payload").str("confirm"))
        assertEquals("provider",approved.getJSONObject("payload").str("provider"))
        assertFalse(modelChange("mobile",item.copy(value=""),version).getJSONObject("payload").has("provider"))
    }
    @Test fun rawErrorsDoNotReachThePanel() {
        val error=obj("reason" to "provider rejected private-value","message" to "private-value")
        assertEquals("Model change refused (RPC -32000). Check the session in Hermes Webapp.",
            pickRefusal("model",error,-32000))
    }
}
