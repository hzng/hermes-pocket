package dev.hermes.pocket

import org.json.JSONObject

internal const val EFFORT_PANEL="Reasoning effort"
internal const val EFFORT_LOADING="Checking this model…"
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

// The session may name an aggregator route while its catalog uses a publisher-qualified ID.
// Only normalize known aliases; a matching basename in a different namespace is not enough.
private val metaRoutes=setOf("meta-ai","meta","muse","muse-spark","model-api","msl")
private fun String.routeName()=lowercase().let { if(it in metaRoutes)"meta-ai" else it }

internal fun effortRoute(options:JSONObject?,provider:String):String {
    val selected=options?.str("provider").orEmpty()
    return if(provider.isBlank() || (provider=="custom" && selected.startsWith("custom:"))) selected else provider
}

private fun modelKey(model:String,provider:String):String {
    val prefix=model.substringBefore('/',"")
    val id=if(prefix.isNotBlank() && prefix.routeName()==provider.routeName())model.substringAfter('/') else model
    val publisher=id.substringBefore('/')
    return if(publisher in setOf("meta","meta-ai","meta-llama") && id.substringAfter('/').startsWith("muse-"))
        id.substringAfter('/') else id
}

internal fun effortCaps(options:JSONObject?,model:String,provider:String):JSONObject? {
    val active=model.ifBlank { options?.str("model").orEmpty() }
    val route=effortRoute(options,provider)
    return options?.rows("providers").orEmpty()
        .filter { route.isEmpty() || it.str("slug").routeName()==route.routeName() }
        .mapNotNull { row ->
            val caps=row.optJSONObject("capabilities") ?: return@mapNotNull null
            val slug=row.str("slug")
            val key=modelKey(active,slug)
            caps.optJSONObject(active) ?: caps.keys().asSequence().filter { modelKey(it,slug)==key }
                .singleOrNull()?.let { caps.optJSONObject(it) }
        }.singleOrNull()
}

private fun JSONObject.reportedLevels():List<String> =
    strings("reasoning_efforts").ifEmpty { strings("supported_efforts") }
        .distinct().filter { levelId.matches(it) && it!="reset" }

internal fun JSONObject?.hasEffortInfo():Boolean =
    this!=null && (!optBoolean("reasoning",true) || reportedLevels().isNotEmpty())

internal fun effortMenu(options:JSONObject?,model:String,provider:String,current:String,extra:JSONObject?=null,
                        catalog:JSONObject?=null):Panel {
    val active=model.ifBlank { options?.str("model").orEmpty() }
    val route=effortRoute(options,provider)
    val caps=effortCaps(options,active,route)
    val supplement=extra?.takeIf { it.str("model")==active && it.str("provider")==route }
    val documented=catalog?.optJSONObject(modelKey(active,route))
    val disabled=caps?.optBoolean("reasoning",true)==false
    val live=caps?.reportedLevels().orEmpty().ifEmpty { supplement?.reportedLevels().orEmpty() }
    val fallback=live.isEmpty() && documented!=null && !disabled
    val levels=if(disabled)emptyList() else live.ifEmpty { documented?.reportedLevels().orEmpty() }
        .filter { it!="none" || (caps?.optBoolean("can_disable_reasoning",true)!=false &&
            (documented==null || "none" in documented.reportedLevels())) }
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
        disabled -> "Hermes reports that this model has no adjustable reasoning."
        levels.isEmpty() -> "No levels reported for this model. Refresh levels or check the provider in Setup."
        fallback -> "Using ${documented?.str("publisher")}’s published levels. Your provider may map them differently."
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
