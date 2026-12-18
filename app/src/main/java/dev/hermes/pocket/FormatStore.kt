package dev.hermes.pocket

import org.json.JSONArray
import org.json.JSONObject

internal fun Format.settingsChanged(rule:String,parent:String) =
    rule.isNotBlank() && (rule.trim()!=this.rule.trim() || parent!=this.parent)

internal data class Proposal(
    val key:String=newId(), val session:String="", val request:String=newId(),
    val layout:Format?=null,val feedback:List<String> = emptyList(),
    val pending:Turn?=null,val needsSession:Boolean=false,
    val problem:String="",val source:String="",val version:String="",
    val revision:String=newId(),val catalogHash:String=Components.hash,
    val separate:Boolean=false
){
    val name get()=layout?.title ?: source.removeSuffix(".md").ifBlank { "New format" }
    fun json(local:Boolean)=obj(
        "key" to key,"layout" to layout?.json(),"revision" to revision,
        "source" to source,"version" to version,"catalog" to catalogHash
    ).apply {
        if(separate)put("separate",true)
        if(local){
            put("session",session)
            put("request",request)
            put("feedback",JSONArray(feedback))
            put("pending",pending?.encode())
            put("needsSession",needsSession)
            put("problem",problem)
        }
    }
    companion object {
        fun parse(o:JSONObject,local:Boolean)=Proposal(
            key=o.getString("key"),layout=o.optJSONObject("layout")?.let{Format.parse(it,true)},
            revision=o.getString("revision"),source=o.str("source"),version=o.str("version"),catalogHash=o.str("catalog"),
            session=if(local)o.str("session") else "",
            request=if(local)o.str("request") else newId(),
            feedback=if(local)o.strings("feedback") else emptyList(),
            pending=if(local)o.str("pending").takeIf{it.isNotBlank()}?.let(Turn::decode) else null,
            needsSession=local && o.optBoolean("needsSession"),problem=if(local)o.str("problem") else "",
            separate=o.optBoolean("separate",false)
        )
    }
}

internal data class Archive(val area:String,val name:String,val body:String=""){
    fun json()=obj("area" to area,"name" to name,"text" to body)
    val title get()=name.substringBefore("--").removeSuffix(".md")
}

internal data class Shelf(
    val formats:Map<String,Format> = emptyMap(),
    val drafts:List<Proposal> = emptyList(),
    val writes:List<Archive> = emptyList(),
    val seen:Map<String,String> = emptyMap(),
    val history:List<Archive> = emptyList(),
    val status:String="",val online:Boolean=false,val demo:Boolean=false
){
    fun encode()=obj("formats" to JSONArray(formats.values.map{it.json()}),
        "drafts" to JSONArray(drafts.map{it.json(true)}),
        "writes" to JSONArray(writes.map{it.json()}),"seen" to JSONObject(seen)).toString()
    fun updated(draft:Proposal)=copy(drafts=listOf(draft)+drafts.filterNot{it.key==draft.key})
    fun queue(item:Archive):Shelf = if(demo) this else copy(writes=writes+item)
    // Keep the resolved fields on direct children so removing a parent never
    // cascades into deleting (or silently changing) an approved renderer.
    fun withoutFormat(id:String):Shelf {
        val removed = formats[id] ?: return this
        if(drafts.any { it.layout?.parent==id && (it.pending!=null || it.layout.fields.size>12) })
            return copy(status="Finish the linked draft before removing this parent.")
        fun Format.detach() = copy(parent="", own=fields, revision=newId())
        val remaining = (formats - id).mapValues { (_, f) -> if(f.parent==id) f.detach() else f }
        val reviews = drafts.map { draft ->
            val f = draft.layout
            if(f?.parent!=id || draft.pending!=null) draft
            else draft.copy(layout=f.detach(),revision=newId())
        }
        var result = copy(formats=remaining, drafts=reviews, status="Removed · "+removed.title)
        for(child in remaining.values.filter { it != formats[it.id] }) result=result.queue(child.backup())
        return result
    }
    // A settings edit has no draft to consume and keeps the active/off switch.
    fun approved(layout:Format,key:String?):Shelf{
        val resolved=layout.checkParent(formats)
        val (next,blocked)=inherit(formats,resolved.copy(missing=resolved.gaps,revision=newId(),enabled=key!=null || resolved.enabled))
        var result=copy(formats=next,drafts=drafts.filterNot{it.key==key},status="Applied · "+layout.title)
        for(f in next.values.filter{it!=formats[it.id]}){
            result=result.queue(f.backup())
            if(f.id+".md" !in seen) result=result.queue(Archive("Instructions",f.id+".md",f.instructions()))
        }
        for(id in blocked){
            val child=next.getValue(id)
            result=result.updated(Proposal(layout=child.resolve(next[child.parent]),
                problem="Parent updated. Refine the example and required fields before applying."))
        }
        return result
    }
    companion object{
        fun decode(text:String):Shelf{
            if(text.isEmpty())return Shelf()
            val root=JSONObject(text)
            val seen=root.getJSONObject("seen")
            return Shelf(formats=root.rows("formats").map {Format.parse(it,true)}.associateBy {it.id},
                drafts=root.rows("drafts").map{Proposal.parse(it,true)},
                writes=root.rows("writes").map {Archive(it.str("area"),it.str("name"),it.str("text"))},
                seen=seen.keys().asSequence().associateWith{seen.str(it)})
        }
    }
}

private fun archiveBody(title:String,json:JSONObject):String {
    return "# "+title.replace("\n"," ")+"\n\n```json\n"+json.toString(2)+"\n```\n"
}

internal fun Format.instructions()=buildString{
    appendLine("# $title")
    appendLine()
    appendLine("## When to use")
    appendLine(rule)
    appendLine()
    appendLine("## Include")
    fields.forEach { appendLine("- "+it.label+if(it.required)" (required)" else "") }
    appendLine()
    appendLine("## Preferences")
    appendLine("Describe any changes here.")
    appendLine("<!-- pocket-seed "+hashText(toString())+" -->")
}

internal fun Format.backup()=Archive("Backups","$id--$revision.md",
    archiveBody(title,obj("layout" to json(),"schema" to 1)))
internal fun Proposal.archive()=Archive("Drafts","${layout!!.id}--$revision.md",
    archiveBody(name,obj("draft" to json(false),"schema" to 1)))

internal fun parseObject(body:String):JSONObject {
    val raw=body.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
    require(raw.startsWith("{") && raw.endsWith("}") && raw.toByteArray().size<=192*1024)
    return JSONObject(raw)
}

internal fun optimizerInput(message:String,context:List<Turn>,base:Format?,formats:Map<String,Format>,
                            separate:Boolean=false):String{
    val examples=context.map {t ->
        obj("question" to t.question.take(2500),"reply" to renderReply(t.answer,formats).text.take(5000))
    }
    val direction=when {
        base!=null -> "Refine the supplied draft. Keep its exact id. "
        separate -> "Create a new independent format with an id unused in the library. "
        else -> ""
    }
    return "Propose a Pocket format using your skill. Return JSON only. " + direction +
        "Even if a UI interaction is missing, declare all data fields it needs using supported field kinds. " +
        "Give each value its own key, use one row per item and describe the missing interaction in missing.\n"+obj(
        "catalog" to JSONObject(Components.catalog),
        "library" to JSONArray(formats.values.map{it.contract()}),
        "draft" to base?.definition(),"reference" to JSONArray(examples),
        "feedback" to message
    )
}

internal fun demoFormat()=Format.parse(JSONObject("""
    {"id":"places.v1","title":"Places","rule":"When suggesting destinations or an itinerary",
    "fields":[{"key":"name","kind":"title","label":"Place"},{"key":"time","kind":"badge","label":"Time"},
    {"key":"tip","kind":"text","label":"Plan"},{"key":"where","kind":"directions","label":"Directions"}],
    "sample":[{"name":"Fushimi Inari","time":"7:30 am","tip":"Walk the torii gates before breakfast.","where":"Fushimi Inari Kyoto"},
    {"name":"Nishiki Market","time":"11 am","tip":"Try a few local snacks.","where":"Nishiki Market Kyoto"}],"missing":[]}
"""))
