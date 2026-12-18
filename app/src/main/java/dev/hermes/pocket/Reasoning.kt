package dev.hermes.pocket

import org.json.JSONObject

internal const val EFFORT_PANEL="Reasoning effort"
private val levelNames=linkedMapOf(
    "none" to "Off", "minimal" to "Minimal", "low" to "Low", "medium" to "Medium",
    "high" to "High", "xhigh" to "Extra high", "max" to "Max", "ultra" to "Ultra"
)
private val levelId=Regex("[a-z][a-z0-9_-]{0,31}")
internal fun effortLabel(level:String)=levelNames[level] ?: level.replace('_',' ').replaceFirstChar { it.uppercase() }.ifBlank { "Effort" }
internal fun effortChoice(current:String)=current.ifBlank { "reset" }

// Keep the current value separate from the preview. No API calls until Apply.
internal fun Panel.pendingEffort(current:String,choice:String):String? =
    choice.takeIf { title==EFFORT_PANEL && it!=effortChoice(current) && items.any { item -> item.value==it } }

internal fun effortRows(items:List<Item>,capacity:Int):List<List<Item>> {
    if(items.isEmpty()) return emptyList()
    val ordered=items.sortedBy { it.value!="reset" }
    val count=(items.size+capacity-1)/capacity
    // Balance the last two tracks so there isn't a lone segment on a wide row.
    return List(count) { i ->
        val size=items.size/count
        val extra=items.size%count
        val start=i*size+minOf(i,extra)
        ordered.subList(start,start+size+if(i<extra)1 else 0)
    }
}
internal fun JSONObject.effectiveEffort()=str("reasoning_effort_wire").ifBlank { str("reasoning_effort") }

internal fun effortCaps(options:JSONObject?,model:String,provider:String):JSONObject? {
    val active=model.ifBlank { options?.str("model").orEmpty() }
    val route=provider.ifBlank { options?.str("provider").orEmpty() }
    return options?.rows("providers").orEmpty()
        .filter { route.isEmpty() || it.str("slug")==route }
        .mapNotNull { p -> p.optJSONObject("capabilities")?.let {
            val prefix=p.str("slug")+"/"
            it.optJSONObject(active) ?: it.optJSONObject(active.removePrefix(prefix)) ?: it.optJSONObject(prefix+active)
        } }.singleOrNull()
}

internal fun effortMenu(options:JSONObject?,model:String,provider:String,current:String,extra:JSONObject?=null):Panel {
    val caps=effortCaps(options,model,provider)
    val source=caps?.takeIf { it.optJSONArray("reasoning_efforts")!=null } ?:
        extra?.takeIf { it.str("model")==model && it.str("provider")==provider }
    val declared=source?.strings("reasoning_efforts").orEmpty()
    val levels=if(caps?.optBoolean("reasoning",true)==false) emptyList()
        else declared.distinct().filter { levelId.matches(it) && it!="reset" &&
            (it!="none" || caps?.optBoolean("can_disable_reasoning",true)!=false) }
    val items=levels.map { level ->
        val detail=when(level){
            "none" -> "Skip extra reasoning."
            "minimal" -> "Quick lookups and simple edits."
            "low" -> "Fast answers for everyday questions."
            "medium" -> "A balance of speed and depth."
            "high" -> "More time for complex problems."
            "xhigh" -> "Deeper analysis for multi-step tasks."
            "max" -> "Extensive reasoning for difficult tasks."
            "ultra" -> "Most intensive reasoning for this model."
            else -> "Reasoning level offered by this model."
        }
        Item(effortLabel(level),detail,level)
    } + if(levels.isNotEmpty() || current.isNotEmpty())
        listOf(Item("Default","Follow your Hermes profile.","reset")) else emptyList()
    val note=when {
        caps?.optBoolean("reasoning",true)==false -> "This model has no adjustable reasoning."
        levels.isEmpty() -> "Hermes hasn’t reported effort levels for this model. Check Pocket Notes 1.3 on the Pi or the provider’s model settings."
        else -> ""
    }
    return Panel(EFFORT_PANEL,items,note)
}

internal fun reasoningChange(session:String,level:String,revision:Long,generation:Long,offered:List<Item> = emptyList()):JSONObject {
    require(level=="reset" || levelId.matches(level) && offered.any { it.value==level })
    return obj("session_id" to session,"request_id" to newId(),"operation" to "reasoning",
        "expected_revision" to revision,"expected_generation" to generation,
        "payload" to obj("effort" to if(level=="reset")JSONObject.NULL else level))
}
