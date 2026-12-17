package dev.hermes.pocket

import org.json.JSONObject

internal const val EFFORT_PANEL="Reasoning effort"
private val levelNames=linkedMapOf(
    "none" to "Off", "minimal" to "Minimal", "low" to "Low", "medium" to "Medium",
    "high" to "High", "xhigh" to "Extra high", "max" to "Max", "ultra" to "Ultra"
)
internal fun effortLabel(level:String)=levelNames[level] ?: "Effort"
internal fun JSONObject.effectiveEffort()=str("reasoning_effort_wire").ifBlank { str("reasoning_effort") }

internal fun effortMenu(options:JSONObject?,model:String,provider:String,current:String):Panel {
    val active=options?.str("model").orEmpty().ifBlank { model }
    val route=options?.str("provider").orEmpty().ifBlank { provider }
    val caps=options?.rows("providers").orEmpty()
        .filter { route.isEmpty() || it.str("slug")==route }
        .mapNotNull { p -> p.optJSONObject("capabilities")?.let {
            it.optJSONObject(active) ?: it.optJSONObject(active.removePrefix(p.str("slug")+"/"))
        } }.singleOrNull()
    val declared=caps?.takeIf { it.optJSONArray("reasoning_efforts")!=null }?.strings("reasoning_efforts")
    val levels=if(caps?.optBoolean("reasoning",true)==false) emptyList()
        else levelNames.keys.filter { it in (declared ?: listOf("low","medium","high")) &&
            (it!="none" || caps?.optBoolean("can_disable_reasoning",true)!=false) }
    val items=levels.map { level ->
        val detail=when(level){
            "low","minimal" -> "Quick questions and everyday tasks"
            "medium" -> "Balance speed and depth"
            "none" -> "Request no extra reasoning"
            else -> "Deeper analysis · may take longer and cost more"
        }
        Item(effortLabel(level)+(if(current==level)"  ✓" else ""),detail,level)
    } + if(levels.isNotEmpty() || current.isNotEmpty())
        listOf(Item("Use profile default","Remove this chat’s override","reset")) else emptyList()
    val note=when {
        levels.isEmpty() -> "This model doesn’t advertise adjustable reasoning. Try another model."
        caps==null -> "Model limits are unknown. Hermes may adjust or ignore the requested level."
        else -> "Applies to this session only. The provider may limit the requested level."
    }
    return Panel(EFFORT_PANEL,items,note)
}

internal fun reasoningChange(session:String,level:String,revision:Long,generation:Long):JSONObject {
    require(level=="reset" || level in levelNames)
    return obj("session_id" to session,"request_id" to newId(),"operation" to "reasoning",
        "expected_revision" to revision,"expected_generation" to generation,
        "payload" to obj("effort" to if(level=="reset")JSONObject.NULL else level))
}
