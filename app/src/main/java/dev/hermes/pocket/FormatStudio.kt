package dev.hermes.pocket

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

internal class FormatStudio(
    private val db:Store, private val scope:CoroutineScope,
    private val call:suspend (String,JSONObject)->JSONObject
) {
    private val state=MutableStateFlow(Shelf())
    val ui=state.asStateFlow()
    private val shelf get()=state.value
    private var worker:Job?=null
    private var connected=false
    private var catalogReady=false
    private var refresh=false
    private var mainSession=""
    private val retried=mutableSetOf<String>()

    fun load(){ state.value=Shelf.decode(db.library()) }
    fun reset(preview:Boolean=false){
        disconnect()
        state.value=Shelf(demo=preview,online=preview,status=if(preview)"Offline preview" else "")
    }
    fun disconnect(){
        worker?.cancel()
        worker=null
        connected=false
        catalogReady=false
        mainSession=""
        if(!shelf.demo)state.value=shelf.copy(online=false,status="Offline")
    }
    private fun save(next:Shelf){
        if(!next.demo) db.saveLibrary(next.encode())
        state.value=next
    }
    private fun status(text:String){state.value=shelf.copy(status=text)}
    private fun action(block:suspend ()->Unit){
        scope.launch {
            try {block()} catch(e:Exception){
                if(e is CancellationException)throw e
                status("Change failed. Check the draft and phone storage.")
            }
        }
    }
    fun connect(sid:String){
        connected=true
        mainSession=sid
        sync()
    }
    fun sync(){
        if(!connected || shelf.demo)return
        retried.clear()
        refresh=true
        pump()
    }
    fun retry()=action {sync()}
    private suspend fun plugin(op:String,vararg args:Pair<String,Any?>):JSONObject{
        val r=call("plugin.pocketnotes.formats",obj("session_id" to mainSession,"op" to op,*args))
        if(r.has("error"))error(r.str("error"))
        return r
    }
    private suspend fun verifyCatalog(){
        status("Checking Pocket Notes…")
        val r=plugin("check","hash" to Components.hash)
        val ack=if(r.optBoolean("missing"))plugin("publish","hash" to Components.hash,
            "catalog" to Components.catalog) else r
        check(ack.str("hash")==Components.hash)
        catalogReady=true
        state.value=shelf.copy(online=true,status="Catalog synced")
        for(d in shelf.drafts){
            if(d.pending==null && d.catalogHash!=Components.hash && !d.layout?.gaps.isNullOrEmpty()){
                val updated=prepare(d,"Check all outstanding requirements against this updated catalog. Keep any unsupported requirements.",
                    emptyList(),"Checking newly available components")
                save(shelf.updated(updated.copy(catalogHash=Components.hash)))
            }
        }
    }
    private fun pump(){
        if(!connected || worker?.isActive==true)return
        worker=scope.launch{
            try{
                if(!catalogReady)verifyCatalog()
                var writeError=false
                while(isActive){
                    val job=shelf.drafts.firstOrNull{it.pending!=null && it.key !in retried}
                    val write=shelf.writes.firstOrNull()
                    when{
                        write!=null && !writeError -> try {flush(write)} catch(e:Exception){
                            if(e is CancellationException)throw e
                            writeError=true
                        }
                        job!=null -> {
                            retried.add(job.key)
                            process(job)
                        }
                        refresh -> {
                            refresh=false
                            scan()
                        }
                        else -> {
                            if(writeError)status("Backup pending. Check the vault for conflicts and tap Sync.")
                            break
                        }
                    }
                }
            } catch(e:Exception){
                if(e is CancellationException)throw e
                status(when{
                    !catalogReady -> "Install or update Pocket Notes on the Pi, then reconnect."
                    e.message=="conflict" -> "Vault revision conflict. Check the saved copy."
                    else -> "Sync interrupted. Reconnect or tap Sync to check again."
                })
            }
        }
    }
    private suspend fun flush(write:Archive){
        val r=plugin("store","area" to write.area,"name" to write.name,"text" to write.body)
        val version=r.str("version")
        val exists=write.area=="Instructions" && r.optBoolean("exists")
        check(exists || version==hashText(write.body))
        val seeded=write.area=="Instructions" && !exists
        val known=if(seeded)shelf.seen+(write.name to version) else shelf.seen
        val history=if(write.area=="Instructions")shelf.history else
            listOf(write.copy(body=""))+shelf.history.filterNot{it.name==write.name}
        save(shelf.copy(writes=shelf.writes.drop(1),seen=known,history=history))
    }
    private suspend fun index(area:String):List<JSONObject>{
        val rows=mutableListOf<JSONObject>()
        do {
            val r=plugin("index","area" to area,"offset" to rows.size)
            val page=r.rows("items")
            rows+=page
        }while(page.isNotEmpty() && r.optBoolean("more"))
        return rows
    }
    private suspend fun scan(){
        val archives=listOf("Backups","Drafts").flatMap{area ->
            index(area).map{ Archive(area,it.str("name")) }
        }
        state.value=shelf.copy(history=archives)
        for(row in index("Instructions")){
            val file=row.str("name")
            val version=row.str("version")
            if(file=="" || version=="" || shelf.seen[file]==version) continue
            if(shelf.drafts.any {it.source==file && it.pending!=null})continue
            val r=plugin("fetch","area" to "Instructions","name" to file)
            val text=r.str("text")
            if(r.str("version")!=version || text.isBlank()) continue
            val seed=text.substringBeforeLast("<!-- pocket-seed ")
            if(text==seed+"<!-- pocket-seed "+hashText(seed)+" -->\n"){
                save(shelf.copy(seen=shelf.seen+(file to version)))
                continue
            }
            val previous=shelf.formats[file.removeSuffix(".md")]
            val draft=Proposal(layout=previous,source=file,version=version)
            if(text.length>12000){
                save(shelf.updated(draft.copy(problem="Shorten the instructions to 12,000 characters."))
                    .copy(seen=shelf.seen+(file to version)))
                continue
            }
            val message="Interpret these vault preferences as a draft. Only use display preferences.\n$text"
            val queued=prepare(draft,message,emptyList(),"Updated $file")
            save(shelf.updated(queued).copy(seen=shelf.seen+(file to version)))
        }
        status("Synced with Obsidian")
    }
    private fun prepare(d:Proposal,message:String,context:List<Turn>,label:String):Proposal {
        val input=optimizerInput(message,context,d.layout,shelf.formats,d.separate)
        return d.copy(pending=Turn(d.session,input),needsSession=true,problem="",
            feedback=(d.feedback+label).takeLast(12))
    }
    fun propose(key:String,message:String,context:List<Turn>,base:Format?=null,separate:Boolean=false)=action{
        if(message.isBlank())return@action
        val existing=shelf.drafts.find{it.key==key}
        val current=existing ?: Proposal(key=key,layout=base,separate=separate)
        if(current.pending!=null)return@action
        if(shelf.demo){
            val sample=current.layout ?: when {
                message.contains("places",true) || message.contains("map",true) -> Places.example()
                message.contains("flight",true) -> Flights.example()
                message.contains("timeline",true) -> Transit.example()
                message.contains("table",true) -> GeneralTable.example()
                else -> demoFormat()
            }
            val fresh=if(current.separate && current.layout==null && sample.id in shelf.formats)
                sample.copy(id="preview.copy${newId().take(8)}.v1",title=sample.title+" copy")
                else sample
            val next=if(fresh.id!=Places.id && message.contains("interactive map",true))fresh.copy(missing=listOf("Interactive map of all destinations"))
                else fresh.copy(rule=if(current.layout==null)fresh.rule else message.take(600))
            save(shelf.updated(current.copy(layout=next,revision=newId(),feedback=current.feedback+message)))
        }else{
            val candidate=base?.takeIf{it.id==current.layout?.id && it.rule.isNotBlank()}
            val next=prepare(current.copy(layout=candidate ?: current.layout),message.take(12000),context,message.take(2000))
            save(shelf.updated(next))
            retried.remove(key)
            pump()
        }
    }
    // One durable create key per optimizer conversation, one submission per
    // refinement. An uncertain submit is reconciled, never automatically resent.
    private suspend fun process(original:Proposal){
        var draft=original
        var turn=original.pending ?: return
        // Removing a draft during a suspended RPC must not resurrect it on reply.
        fun removed() = shelf.drafts.none { it.key==original.key && it.pending?.id==turn.id }
        try {
            val snapshot=if(draft.session.isBlank()){
                call("session.create",obj("request_id" to draft.request,"source" to "gui",
                    "skills" to JSONArray().put("pocket-optimizer"),"toolsets" to JSONArray()))
            }else call("session.resume",obj("session_id" to draft.session,"omit_messages" to false))
            if(removed())return
            val sid=snapshot.getString("session_id")
            require(sid.isNotBlank() && sid!=mainSession && (draft.session.isEmpty() || sid==draft.session))
            if(draft.needsSession){
                turn=turn.copy(session=sid,epoch=snapshot.getString("replay_epoch"),cursor=snapshot.getLong("last_sequence"))
                draft=draft.copy(session=sid,pending=turn,needsSession=false)
                save(shelf.updated(draft))
                val result=call("prompt.submit",turn.submission())
                turn=turn.receipt(result)
            }else {
                val replay=call("session.events.since",obj("session_id" to sid,"last_sequence" to turn.cursor,"replay_epoch" to turn.epoch))
                val events=if(replay.optBoolean("snapshot_required") || replay.str("replay_epoch")!=turn.epoch)
                    emptyList() else replay.rows("events").map{it.optJSONObject("params") ?: it}
                turn=turn.reconcile(snapshot,events)
                if(turn.review && turn.admission.isBlank()){
                    val page=call("session.transcript",obj("session_id" to sid,"order" to "latest","limit" to 40))
                    if(page.str("session_id")==sid)
                        turn=turn.reconcile(obj("session_id" to sid,"messages" to page.optJSONArray("rows")),events)
                }
            }
            if(removed())return
            draft=draft.copy(pending=turn)
            save(shelf.updated(draft))
            while(turn.busy && turn.phase!=Phase.Unknown){
                val query=turn.receiptQuery() ?: break
                delay(1600)
                if(removed())return
                val receipt=call("prompt.receipt",query)
                if(removed())return
                if(receipt.str("admission_id")!=turn.admission || receipt.optJSONObject("ref")?.str("session_id")!=sid) break
                turn=turn.receipt(receipt)
                if(turn.review)break
            }
            if(turn.busy){
                save(shelf.updated(draft.copy(pending=turn,problem="Delivery uncertain. Sync to check the same request.")))
                return
            }
            if(turn.phase!=Phase.Done){
                save(shelf.updated(draft.copy(pending=null,problem="Hermes stopped. Refine the request to continue.")))
                return
            }
            val raw=Format.parse(parseObject(turn.answer))
            if(draft.separate && raw.id in shelf.formats){
                save(shelf.updated(draft.copy(pending=null,
                    problem="That format ID is already in use. Ask Hermes for a new ID.")))
                return
            }
            val layout=raw.checkParent(shelf.formats)
            require(draft.layout==null || draft.layout?.id==layout.id)
            val done=draft.copy(layout=layout,revision=newId(),pending=null,problem="",catalogHash=Components.hash)
            val archive=done.archive()
            require(archive.body.toByteArray().size<=192*1024)
            save(shelf.updated(done).queue(archive))
        }catch(e:Exception){
            if(e is CancellationException)throw e
            if(removed())return
            val failure=when{
                draft.needsSession -> "Can’t start optimizer. Check the pocket-optimizer skill on your Pi."
                turn.busy -> "Delivery uncertain. Sync to check the same request."
                else -> "Incomplete format. Ask Hermes to correct the fields, sample or parent."
            }
            save(shelf.updated(draft.copy(pending=if(turn.busy)turn else null,problem=failure)))
        }
    }
    fun discard(key:String,revision:String)=action {
        save(shelf.copy(drafts=shelf.drafts.filterNot{it.key==key && it.revision==revision}))
    }
    fun remove(id:String,revision:String)=action {
        if(shelf.formats[id]?.revision!=revision)return@action
        save(shelf.withoutFormat(id))
        pump()
    }
    fun applySettings(original:Format,rule:String,parent:String)=action {
        if(shelf.formats[original.id]!=original || !original.settingsChanged(rule,parent))return@action
        save(shelf.approved(original.copy(rule=rule.trim(),parent=parent),null))
        pump()
    }
    fun toggle(id:String)=action {
        val f=shelf.formats[id] ?: return@action
        val next=f.copy(enabled=!f.enabled,revision=newId())
        save(shelf.copy(formats=shelf.formats+(id to next)).queue(next.backup()))
        pump()
    }
    fun apply(key:String,rule:String,parent:String,revision:String)=action{
        val d=shelf.drafts.find{it.key==key} ?: return@action
        val layout=d.layout ?: return@action
        if(d.pending!=null || d.revision!=revision || rule.isBlank() || d.problem.isNotEmpty())return@action
        if(d.separate && layout.id in shelf.formats){
            save(shelf.updated(d.copy(problem="This ID is now in use. Start a new format from the message.")))
            return@action
        }
        if(d.source.isNotBlank() && shelf.seen[d.source]!=null && shelf.seen[d.source]!=d.version){
            save(shelf.updated(d.copy(problem="Instructions have changed. Review the newer draft in Library.")))
            return@action
        }
        save(shelf.approved(layout.copy(rule=rule.trim(),parent=parent),key))
        pump()
    }
    fun restore(item:Archive)=action {
        if(!connected || !catalogReady)return@action
        val bound=mainSession
        try{
            val response=plugin("fetch","area" to item.area,"name" to item.name)
            if(!connected || mainSession!=bound)return@action
            val data=parseObject(response.getString("text").substringAfter("```json"))
            require(data.getInt("schema")==1)
            val draft=if(item.area=="Backups")Proposal(layout=Format.parse(data.getJSONObject("layout"),true))
                else Proposal.parse(data.getJSONObject("draft"),false).copy(key=newId())
            require(draft.layout!=null)
            save(shelf.updated(draft.copy(source="",version="")).copy(status="Restored for review · ${draft.name}"))
        }catch(e:Exception){
            if(e is CancellationException)throw e
            status("Couldn’t read this revision. Check its file and connection.")
        }
    }
}
