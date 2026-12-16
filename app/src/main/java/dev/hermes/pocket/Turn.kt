package dev.hermes.pocket

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

fun newId() = UUID.randomUUID().toString()
fun obj(vararg fields: Pair<String,Any?>) = JSONObject().apply { fields.forEach { put(it.first,it.second) } }
fun JSONObject.str(k: String) = (opt(k) as? String).orEmpty()
fun JSONObject.rows(k: String): List<JSONObject> {
    val a = optJSONArray(k) ?: return emptyList()
    return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
}
fun JSONObject.strings(k: String): List<String> {
    val a = optJSONArray(k) ?: return emptyList()
    return (0 until a.length()).mapNotNull { a.opt(it) as? String }
}

enum class Phase { Sending, Checking, Working, Unconfirmed, Unknown, Done, Failed }
data class Turn(
    val session:String, val question:String, val id:String=newId(),
    val admission:String="", val phase:Phase=Phase.Sending,
    val answer:String="", val tools:List<String> = emptyList(),
    val generation:Long = -1, val epoch:String="", val cursor:Long=0,
    val at:Long=System.currentTimeMillis()
) {
    val busy get() = phase != Phase.Done && phase != Phase.Failed
    val review get() = phase == Phase.Unconfirmed || phase == Phase.Unknown
    fun encode() = obj("session" to session,"question" to question,"id" to id,"admission" to admission,
        "phase" to phase.name,"answer" to answer,"tools" to JSONArray(tools),"generation" to generation,
        "epoch" to epoch,"cursor" to cursor,"at" to at).toString()
    companion object {
        fun decode(raw:String) = with(JSONObject(raw)) {
            Turn(getString("session"),getString("question"),getString("id"),str("admission"),
                Phase.valueOf(getString("phase")),str("answer"),strings("tools"),
                getLong("generation"),str("epoch"),getLong("cursor"),getLong("at"))
        }
    }
    // Only the initial send path constructs a submit frame. Recovery is read-only.
    fun submission(): JSONObject {
        check(phase==Phase.Sending && admission.isEmpty())
        return obj("session_id" to session,"submission_id" to id,"text" to question,"attachments" to JSONArray())
    }
    fun receiptQuery(): JSONObject? = if(admission.isEmpty() || !busy) null else
        obj("session_id" to session,"admission_id" to admission,"include_result" to true)

    fun receipt(r:JSONObject):Turn {
        val a = r.str("admission_id")
        if (!busy || r.optJSONObject("ref")?.str("session_id") != session || a.isBlank() ||
            (admission.isNotEmpty() && a != admission)) return this
        val accepted = copy(admission=a,generation=r.optLong("execution_generation",generation))
        return when(r.str("status")) {
            "unknown" -> accepted.copy(phase=Phase.Unknown)
            "terminal" -> {
                val result=r.optJSONObject("result")
                val reply=result?.str("final_response").orEmpty()
                val outcome=r.str("outcome")
                val failed=outcome in listOf("interrupted","failed","cancelled","error")
                if(reply.isBlank() && !failed && result==null) accepted.copy(phase=Phase.Unconfirmed)
                else accepted.copy(phase=if(failed) Phase.Failed else Phase.Done,
                    answer=reply.ifBlank { if(failed) "Turn $outcome." else "Finished without a text reply." })
            }
            "queued","started" -> accepted.copy(phase=Phase.Working)
            else -> this
        }
    }
    fun event(e:JSONObject):Turn {
        if(!busy || e.str("session_id")!=session) return this
        val p=e.optJSONObject("payload") ?: return this
        val a=e.str("admission_id").ifBlank { p.str("admission_id") }
        val own=p.optJSONObject("persisted_turn")?.str("submission_id")==id
        if (if(admission.isBlank()) !own else a!=admission && !(own && a.isBlank())) return this
        val active=copy(admission=a.ifBlank { admission },phase=Phase.Working,
            generation=e.optLong("execution_generation",generation))
        return when(e.str("type")){
            "message.delta" -> active.copy(answer=answer + p.str("text").ifEmpty { p.str("delta").ifEmpty { p.str("content") } })
            "message.complete" -> {
                val failed=p.str("status") in listOf("interrupted","failed","error","cancelled")
                active.copy(phase=if(failed) Phase.Failed else Phase.Done,
                    answer=p.str("text").ifBlank { p.str("content") }.ifBlank { p.str("warning") }
                        .ifBlank { answer }.ifBlank { if(failed) "Stopped." else "Finished without a text reply." })
            }
            "tool.start" -> active.copy(tools=tools+toolLabel(p),answer="")
            else -> active
        }
    }
    // A user row must match the immutable submission ID. Text and timestamps
    // are never sufficient evidence that Hermes received a particular send.
    fun reconcile(snapshot:JSONObject, replay:List<JSONObject>):Turn {
        require(snapshot.getString("session_id")==session)
        if(!busy) return this
        val pending=snapshot.rows("pending").firstOrNull { it.str("input_id")==id }
        val complete=replay.firstOrNull { it.str("session_id")==session &&
            it.optJSONObject("payload")?.optJSONObject("persisted_turn")?.str("submission_id")==id }
        val key=admission.ifEmpty { pending?.str("admission_id").orEmpty() }
            .ifEmpty { complete?.str("admission_id").orEmpty() }
        var t=copy(admission=key,phase=if(key.isEmpty()) Phase.Unconfirmed else Phase.Checking,
            answer="",tools=if(replay.isEmpty()) tools else emptyList())
        if(pending!=null) t=t.receipt(pending)
        val seen=mutableSetOf<Long>()
        for (e in replay) if(seen.add(e.optLong("seq"))) t=t.event(e)
        if(!t.busy || pending!=null || snapshot.optBoolean("running")) return t
        val messages=snapshot.rows("messages")
        val index=messages.indexOfFirst { row ->
            val meta=row.optJSONObject("display_metadata") ?: runCatching { JSONObject(row.str("display_metadata")) }.getOrNull()
            row.str("role")=="user" && meta?.str("submission_id")==id
        }
        if(index>=0) {
            val last=messages.drop(index+1).takeWhile { it.str("role")!="user" }.lastOrNull { it.str("role")=="assistant" }
            if(last!=null && last.str("content").isNotBlank() && (last.optJSONArray("tool_calls")?.length() ?: 0) == 0)
                return t.copy(phase=Phase.Done,answer=last.str("content"))
        }
        return t
    }
}

fun toolLabel(p:JSONObject):String {
    val name=p.str("tool_name").ifBlank { p.str("name") }
    val path=p.optJSONObject("args")?.str("path").orEmpty().substringAfterLast('/').substringAfterLast('\\').take(50)
    return when(name){
        "read_file","read" -> if(path.isEmpty()) "Reading a file" else "Reading $path"
        "web_search","search" -> "Searching the web"
        "web_extract","browse" -> "Reading a page"
        "terminal" -> "Running a command"
        else -> name.replace('_',' ').replaceFirstChar { it.uppercase() }.ifBlank { "Using a tool" }
    }
}
