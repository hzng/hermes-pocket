package dev.hermes.pocket

import org.json.JSONObject

internal const val CONFIRM_SESSION_MODEL="Confirm chat model"

// Only a typed refusal from the owner proves that this request wrote nothing.
// Older or incomplete replies must never move the session counters backwards.
internal data class PickVersion(val revision:Long,val generation:Long){
    fun accepts(other:PickVersion)=other.revision>=revision && other.generation>=generation

    fun retryVersion(data:JSONObject):PickVersion? {
        if(data.str("reason") !in setOf("revision_conflict","stale_generation"))return null
        val next=data.pickVersion() ?: return null
        return next.takeIf { accepts(it) && it!=this }
    }
}

internal fun JSONObject.pickVersion():PickVersion? {
    val rev=opt("revision") as? Number ?: return null
    val gen=opt("execution_generation") as? Number ?: return null
    return PickVersion(rev.toLong(),gen.toLong()).takeIf { it.revision>=0 && it.generation>=0 }
}

internal fun modelChange(session:String,item:Item,version:PickVersion,confirm:String?=null):JSONObject {
    val payload=obj("model" to item.title)
    if(item.value.isNotBlank())payload.put("provider",item.value)
    if(confirm!=null)payload.put("confirm",confirm)
    return obj("session_id" to session,"request_id" to newId(),"operation" to "model",
        "expected_revision" to version.revision,"expected_generation" to version.generation,"payload" to payload)
}

internal data class ModelConfirmation(val session:String,val item:Item,val version:PickVersion,
                                      val token:String,val panel:Panel)

internal fun modelWarning(session:String,item:Item,version:PickVersion,result:JSONObject):ModelConfirmation? {
    val token=result.str("confirm").takeIf { it.isNotBlank() } ?: return null
    val warning=result.str("confirm_message").ifBlank {
        result.rows("warnings").map { it.str("message") }.filter { it.isNotBlank() }.joinToString("\n")
    }
    if(warning.isBlank())return null
    val model=result.str("target_model").ifBlank { item.title }
    val provider=result.str("target_provider").ifBlank { item.detail }
    val note="Use $model via $provider in this chat?\n\n$warning"
    return ModelConfirmation(session,item,version,token,Panel(CONFIRM_SESSION_MODEL,note=note))
}

internal fun pickRefusal(operation:String,data:JSONObject,code:Int=0):String {
    val label=if(operation=="model")"Model" else "Reasoning effort"
    // Avoid showing raw server errors, which can contain URLs, credentials or request data.
    val reason=data.str("reason").takeIf { it.matches(Regex("[a-z][a-z0-9_]{1,63}")) }
    val hint=when(reason){
        "revision_conflict","stale_generation" -> "The session changed. Reopen the picker and choose again."
        "session_busy","turn_in_progress" -> "Wait for the current task to finish."
        "permission_denied","forbidden" -> "Check this account’s session permissions on the Pi."
        "invalid_params","unsupported_model","model_resolution_failed","reasoning_resolution_failed" ->
            if(operation=="model")"Check the model and provider in Setup." else "Choose a different level for this model."
        "provider_unavailable","provider_not_configured","missing_credentials" -> "Check provider sign-in on the Pi."
        else -> if(code==-32601)"This Hermes version doesn’t support this setting." else "Check the session in Hermes Webapp."
    }
    val diagnostic=reason ?: if(code!=0)"RPC $code" else "no reason supplied"
    return "$label change refused ($diagnostic). $hint"
}
