package dev.hermes.pocket

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import okhttp3.*
import org.json.JSONObject
import java.net.*
import kotlin.math.min

data class Item(val title:String,val detail:String="",val value:String=title)
enum class Tab { Chat, Skills, Cron, Vault, Setup }
data class Skill(val name:String,val summary:String,val enabled:Boolean,val origin:String)
data class Panel(val title:String,val items:List<Item> = emptyList(),val note:String="")
data class Screen(
    val host:String="", val route:Route=Route.Private, val preview:Boolean=false, val ready:Boolean=false, val login:Boolean=false,
    val status:String="Starting…", val version:String="", val profile:String="", val model:String="",
    val turns:List<Turn> = emptyList(), val activity:String="", val success:Boolean=false,
    val earlier:Boolean=false,val paging:Boolean=false,val pageError:String="",
    val archiveStatus:String="Waiting for the Pi",val syncingHistory:Boolean=false,
    val options:List<Item> = emptyList(), val panel:Panel?=null, val challenge:JSONObject?=null,
    val error:String="", val needsLogin:Boolean=false, val pendingDraft:String="", val reviewId:String="",
    val tab:Tab=Tab.Chat,val capabilities:List<String> = emptyList(),val commands:Int=0,
    val skills:List<Skill> = emptyList(),val skillStatus:String="",val detail:Skill?=null,val skillBody:String="",
    val setup:String="",val alerts:Boolean=false,val draftInsert:String="",
    val photos:List<ChatPhoto> = emptyList(),val preparingAttachments:Boolean=false,val uploading:Boolean=false,
    val files:List<ChatFile> = emptyList(),
    val previews:Map<String,List<android.graphics.Bitmap>> = emptyMap(),
    val provider:String="",val effort:String="",val changingEffort:Boolean=false,val changingModel:Boolean=false
) {
    val changingSetting get() = changingModel || changingEffort
    val attachmentCount get() = photos.size + files.size
    val last get() = turns.lastOrNull()
    val busy get() = last?.busy==true
    val mood get() = when {
        error.isNotEmpty() || last?.review==true || last?.phase==Phase.Failed -> Mood.Error
        challenge!=null -> Mood.Approval
        uploading || preparingAttachments || (busy && activity.isNotEmpty()) -> Mood.Working
        busy || login -> Mood.Thinking
        success -> Mood.Success
        else -> Mood.Idle
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class Pocket @JvmOverloads constructor(app:Application, private val db:Store=Store(app),
    private val network:Network=Network(db),
    private val openBrowser:(String)->Unit={ url ->
        app.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }):AndroidViewModel(app) {
    private val io=Dispatchers.IO.limitedParallelism(1)
    private val state=MutableStateFlow(Screen())
    val ui=state.asStateFlow()
    private var s:Screen
        get()=state.value
        set(value){ state.value=value }
    private var socket:WebSocket?=null
    private var listener:ServerSocket?=null
    private var signInJob:Job?=null
    private val visible=MutableStateFlow(false)
    private var session=""
    private var epoch=""
    private var sequence=0L
    private var pendingConfirmation:ModelConfirmation?=null
    private var revision=0L
    private var generation=0L
    private var active=false
    private var watching=false
    private var watchTimer:Job?=null
    val notes=Notes { params,callback ->
        runIO {
            fun finish(value:JSONObject){ viewModelScope.launch(Dispatchers.Main){callback(value)} }
            if(!s.ready || s.preview) finish(obj("error" to "offline"))
            else if("plugin-rpc-v1" !in s.capabilities) finish(obj("error" to "unsupported"))
            else {
                params.put("session_id",session)
                rpc("plugin.pocketnotes.vault",params,onError={err ->
                    val reason=err.optJSONObject("data")?.str("reason").orEmpty()
                    finish(obj("error" to if(err.optInt("code")==-32601) "unknown_method" else reason.ifEmpty {"failed"}))
                }){ finish(it ?: obj("error" to "failed")) }
            }
        }
    }
    private fun stopWatch(){
        watchTimer?.cancel()
        if(watching) TurnWatch.end()
        watching=false
    }
    private fun watch(){
        if(s.preview || !s.alerts || !s.busy || s.last?.review==true) { stopWatch(); return }
        if(!watching && active){
            watching=TurnWatch.begin(getApplication())
            if(!watching){
                s=s.copy(error="Reply and approval alerts unavailable. Check Android notification permission.")
                return
            }
            watchTimer=viewModelScope.launch(io) {
                delay(30*60*1000L)
                stopWatch()
                if(!active) disconnect()
            }
        }
        if(watching) TurnWatch.display(s.challenge?.str("kind") ?: "working")
    }
    fun alerts(enabled:Boolean)=runIO {
        db["alerts"]=enabled.toString()
        s=s.copy(alerts=enabled)
        if(!enabled)TurnWatch.clearReply(getApplication())
        watch()
    }
    private var retries=0
    private var reconnect:Job?=null
    private var completion:Job?=null
    private var handshake:Job?=null
    private var polling:Job?=null
    private var catalog=listOf<Item>()
    private val early=mutableListOf<JSONObject>()
    private val callbacks=mutableMapOf<String,(JSONObject?)->Unit>()
    private val formatScope=CoroutineScope(viewModelScope.coroutineContext+io)
    private val pendingResults=mutableMapOf<String,CompletableDeferred<JSONObject>>()
    internal val studio=FormatStudio(db,formatScope,::awaitResult)
    private val timeline=Timeline(db,::awaitResult)
    private var syncJob:Job?=null
    private var pageJob:Job?=null

    private fun syncHistory(){
        if(!s.ready || s.preview || syncJob?.isActive==true)return
        if("plugin-rpc-v1" !in s.capabilities){
            s=s.copy(archiveStatus="History stays on this phone. Pi plugin support is unavailable.")
            return
        }
        syncJob=viewModelScope.launch(io){
            s=s.copy(syncingHistory=true,archiveStatus="Checking history on Pi…")
            try{
                val complete=timeline.sync(session){count ->
                    s=s.copy(archiveStatus="Verified $count exchanges on Pi…")
                }
                val status=when{
                    !complete -> "Waiting for an unfinished exchange. Originals kept on device."
                    s.busy -> "History synced · current request pending"
                    else -> "History synced · up to 100 messages cached"
                }
                s=s.copy(syncingHistory=false,archiveStatus=status)
            }catch(e:Exception){
                if(e is CancellationException)throw e
                s=s.copy(syncingHistory=false,archiveStatus="History sync paused. Local copies kept. Check Pocket Notes 1.2 on the Pi and retry.")
            }
        }
    }
    fun retryHistory()=runIO {syncHistory()}
    fun older()=runIO {
        val first=s.turns.firstOrNull() ?: return@runIO
        if(!s.earlier || s.paging || s.preview)return@runIO
        s=s.copy(paging=true,pageError="")
        pageJob=viewModelScope.launch(io){
            try{
                val page=timeline.older(session,first)
                if(first!=s.turns.firstOrNull()){
                    s=s.copy(paging=false)
                    return@launch
                }
                val keep=if(first.question.isEmpty())s.turns.drop(1) else s.turns
                val ids=page.turns.mapTo(mutableSetOf()){it.id}
                check(keep.none{it.id in ids})
                s=s.copy(turns=page.turns+keep,earlier=page.more,paging=false)
            }catch(e:Exception){
                if(e is CancellationException)throw e
                s=s.copy(paging=false,pageError=if(!s.ready)"Reconnect to load older messages" else "Couldn’t load older messages")
            }
        }
    }
    fun releasePages()=runIO {
        if(!s.preview && !s.paging && s.turns.size>50){
            val recent=recentPage(s.turns.asReversed().asSequence(),s.earlier)
            s=s.copy(turns=recent.turns,earlier=recent.more)
        }
    }

    // A timeout here only fails the operation waiting for this result.
    private suspend fun awaitResult(method:String,params:JSONObject):JSONObject {
        check(s.ready && !s.preview)
        val id=newId()
        val response=CompletableDeferred<JSONObject>()
        pendingResults[id]=response
        try {
            val frame=obj("jsonrpc" to "2.0","id" to id,"method" to method,"params" to params)
            check(socket?.send(frame.toString())==true)
            val received=withTimeoutOrNull(30000){response.await()} ?: error("timeout")
            return received.optJSONObject("result") ?: error("rpc")
        }finally{
            pendingResults.remove(id)
        }
    }

    private fun runIO(block:suspend ()->Unit)=viewModelScope.launch(io) {
        try { block() } catch(e:Exception) {
            if(e is CancellationException) throw e
            offline(reason(e),e !is IllegalArgumentException && e !is PairingProblem && (e !is Status || e.code in 500..599 || e.code==429))
        }
    }
    private fun reason(e:Exception) = when(e) {
        is Status -> when {
            e.invalidHost -> "${e.stage} (HTTP 400). Check that the address matches webapp.public_url on the Pi."
            e.code==401 || e.code==403 || (e.code==400 && e.stage=="Sign-in refresh") ->
                "Sign in again. ${e.stage} returned HTTP ${e.code}."
            else -> "${e.stage} returned HTTP ${e.code}."
        }
        is javax.net.ssl.SSLException -> "Couldn’t verify HTTPS. Check the host certificate."
        is PairingProblem -> e.explanation
        is java.io.IOException -> if(s.route==Route.Internet) "Can’t reach Hermes. Check the tunnel and mobile data." else "Can’t reach Hermes. Check your private network."
        is IllegalArgumentException -> "Check the HTTPS address, account and active profile."
        is android.database.SQLException -> "Couldn’t save this chat. Check phone storage."
        else -> "Couldn’t read the Hermes response. Check the server version."
    }
    init {
        runIO {
            session=db["session"]
            studio.load()
            val route=if(db["route"]==Route.Internet.name) Route.Internet else Route.Private
            val recent=db.recent()
            s=s.copy(host=db["host"],route=route,turns=recent.turns,earlier=recent.more,profile=db["profile"],model=db["model"],alerts=db["alerts"]=="true",
                status="Offline",needsLogin=db["host"].isNotEmpty() && db["login"].isEmpty())
            if(db["pairing"]=="started"){
                db["pairing"]=""
                if(s.host.isBlank() || s.needsLogin)
                    s=s.copy(error="Pocket closed during sign-in. Start again here and return through Recent apps.")
            }
        }
    }
    fun foreground(on:Boolean)=runIO {
        active=on
        if(on)TurnWatch.clearReply(getApplication())
        visible.value=on
        if(!s.preview && !s.login && s.host.isNotEmpty()){
            if(on && watching && s.ready){ studio.sync();syncHistory() }
            else if(on && !s.needsLogin) connect()
            else if(!on && !watching) disconnect()
        }
    }
    fun share(text:String)=runIO { s=s.copy(pendingDraft=text) }
    fun consumeShare()=runIO { s=s.copy(pendingDraft="") }
    fun consumeInsert()=runIO { s=s.copy(draftInsert="") }
    fun askShared()=runIO {
        val shared=s.pendingDraft
        s=s.copy(tab=Tab.Chat,draftInsert=if(shared.trimStart().startsWith("/")) "About this text\n$shared" else shared,pendingDraft="")
    }
    internal fun scheduler(screen:Screen):CronClient {
        if(screen.preview)return sampleCron()
        return CronClient(screen.profile){path,body ->
            check(s.ready && !s.preview && s.host==screen.host && s.profile==screen.profile)
            network.cron(screen.host,screen.profile,path,body)
        }
    }
    fun navigate(tab:Tab)=runIO {
        s=s.copy(tab=tab,panel=null,detail=null,skillBody="",options=emptyList())
        if(tab==Tab.Skills) skills()
    }

    // A default route switch invalidates old pooled TCP connections. A new
    // ticket resumes the durable session through the same read-only checks.
    fun networkChanged()=runIO {
        if((active || watching) && !s.preview && !s.login && !s.needsLogin && s.host.isNotBlank()){
            network.client.connectionPool.evictAll()
            connect()
        }
    }

    fun pair(raw:String,selected:Route?=null)=runIO {
        if(s.login || s.preview) return@runIO
        val route=if(s.host.isEmpty()) selected ?: Route.Private else s.route
        val host=try { pairingOrigin(raw,route) } catch(e:PairingProblem){
            s=s.copy(error=e.explanation)
            return@runIO
        } catch(_:IllegalArgumentException){ null }
        if(host==null || (s.host.isNotBlank() && host!=s.host)){
            s=s.copy(error="Enter only the HTTPS address of your Hermes server. Remove any path or sign-in parameters.")
            return@runIO
        }
        disconnect()
        val server=ServerSocket(0,4,InetAddress.getByName("127.0.0.1"))
        listener=server
        db["pairing"]="started"
        val pinned=db["provider"].ifEmpty { if(s.host.isNotBlank()) "basic" else "" }
        s=s.copy(login=true,route=route,error="",status="Checking sign-in options…")
        signInJob=viewModelScope.launch(Dispatchers.IO) {
            val result=runCatching { server.use {
                network.signIn(host,server,route,pinned,beforeExchange={
                    // On metered networks Android can block a background app's traffic.
                    // The code lives only in this coroutine. Hermes allows 120 seconds.
                    val received=android.os.SystemClock.elapsedRealtime()
                    if(withTimeoutOrNull(90_000L){ visible.first { it } }!=true ||
                        android.os.SystemClock.elapsedRealtime()-received>=90_000L)
                        throw PairingProblem("Sign-in timed out. Start again and switch back to Pocket right away.")
                    withContext(io) {
                        if(listener!==server) throw CancellationException()
                        s=s.copy(status="Finishing sign-in…")
                    }
                },browser={address ->
                    runIO {if(listener===server)s=s.copy(status="Finish in your browser, then tap Open Hermes Pocket.")}
                    openBrowser(address)
                })
            } }
            runIO {
                if(listener!==server) return@runIO
                listener=null
                signInJob=null
                db["pairing"]=""
                s=s.copy(login=false,status="Offline")
                result.onSuccess {
                    try { db.seal(host,it,route) }
                    catch(_:IllegalArgumentException){
                        s=s.copy(error="Use the same gateway and account as your saved chat.")
                        return@runIO
                    }
                    catch(_:java.security.GeneralSecurityException){
                        s=s.copy(error="Android couldn’t save sign-in securely. Unlock the phone and try again.")
                        return@runIO
                    }
                    s=s.copy(host=host,needsLogin=false)
                    if(active) connect()
                }.onFailure {
                    s=s.copy(error=when(it){
                        is PairingProblem -> it.explanation
                        is SocketTimeoutException -> "Sign-in timed out. Start again and finish in the browser within three minutes."
                        is Status -> if(it.invalidHost)"The Pi rejected this address. Check webapp.public_url on the Pi."
                            else "Gateway sign-in returned HTTP ${it.code}. Check the Webapp URL and sign-in settings."
                        is java.io.IOException -> reason(it)
                        else -> "Couldn’t start sign-in. Check that the address opens the Hermes Webapp."
                    })
                }
            }
        }
    }
    fun cancelLogin()=runIO {
        signInJob?.cancel()
        signInJob=null
        listener?.close()
        listener=null
        db["pairing"]=""
        s=s.copy(login=false,status="Offline")
    }
    fun forget()=runIO {
        stopWatch()
        notes.reset()
        studio.reset()
        disconnect()
        signInJob?.cancel()
        signInJob=null
        listener?.close()
        listener=null
        if(!s.preview) db.reset()
        session=""
        catalog=emptyList()
        s=Screen(status="Offline")
    }
    fun check()=runIO { if(!s.preview) connect() }
    private fun disconnect(){
        syncJob?.cancel()
        pageJob?.cancel()
        s=s.copy(syncingHistory=false,paging=false,archiveStatus="Waiting for the Pi")
        studio.disconnect()
        pendingResults.values.forEach { it.cancel() }
        pendingResults.clear()
        notes.interrupted()
        reconnect?.cancel()
        handshake?.cancel()
        polling?.cancel()
        completion?.cancel()
        socket?.cancel()
        socket=null
        callbacks.clear()
        pendingConfirmation=null
        early.clear()
        s=s.copy(ready=false,challenge=null,status="Offline",activity="",options=emptyList(),reviewId="",
            changingEffort=false,changingModel=false,panel=s.panel?.takeUnless { it.title in setOf(EFFORT_PANEL,CONFIRM_SESSION_MODEL,"Models") })
    }
    private fun offline(msg:String, retry:Boolean){
        disconnect()
        s=s.copy(error=msg,needsLogin=msg.startsWith("Sign in"),status=if(retry) "Reconnecting…" else "Offline")
        if(!retry) stopWatch()
        if((active || watching) && retry && s.host.isNotEmpty()) reconnect=viewModelScope.launch(io){
            delay(min(30000L,1500L shl min(retries++,5)))
            if(active || watching) check()
        }
    }
    private fun connect(){
        disconnect()
        s=s.copy(status=if(s.busy) "Checking delivery…" else "Connecting…",error="")
        val health=network.health()
        s=s.copy(version=health.str("version"))
        socket=network.socket(object:WebSocketListener(){
            override fun onMessage(webSocket:WebSocket,text:String) { runIO {
                if(socket===webSocket) receive(JSONObject(text))
            } }
            override fun onFailure(webSocket:WebSocket,t:Throwable,response:Response?) { runIO {
                if(socket!==webSocket) return@runIO
                val code=response?.code
                if(code!=null && code>=300) {
                    offline(reason(Status(code,"Chat WebSocket upgrade")),code>=500 || code==429)
                } else offline("Connection lost. Checking your chat…",true)
            } }
            override fun onClosing(webSocket:WebSocket,code:Int,reason:String) { runIO {
                if(socket===webSocket) offline("Connection closed.",true)
            } }
        })
        handshake=viewModelScope.launch(io){
            delay(30000)
            if(!s.ready) offline("Hermes didn’t finish connecting.",true)
        }
    }
    private fun rpc(method:String, params:JSONObject=obj(), onError:((JSONObject)->Unit)?=null, reply:(JSONObject?)->Unit){
        val id=newId()
        callbacks[id]={ frame ->
            val error=frame?.optJSONObject("error")
            if(error!=null && onError!=null) onError(error)
            else reply(frame?.optJSONObject("result"))
        }
        if(socket?.send(obj("jsonrpc" to "2.0","method" to method,"params" to params,"id" to id).toString())!=true){
            offline("Connection lost.",true)
            return
        }
        viewModelScope.launch(io){
            delay(30000)
            if(callbacks.containsKey(id)) offline("Hermes didn’t acknowledge $method.",true)
        }
    }
    private fun receive(frame:JSONObject){
        if(frame.str("method")!="event"){
            pendingResults.remove(frame.str("id"))?.let{ it.complete(frame); return }
            callbacks.remove(frame.str("id"))?.invoke(frame)
            return
        }
        val e=frame.getJSONObject("params")
        val p=e.optJSONObject("payload") ?: obj()
        if(e.str("type")=="gateway.ready"){
            if(!p.optBoolean("session_authority")) return offline("Enable Hermes session authority on this server.",false)
            rpc("runtime.describe"){ desc ->
                val caps=desc?.strings("capabilities").orEmpty()
                if(desc==null || "durable-admission-v1" !in caps || "event-replay-v1" !in caps ||
                    "gui" !in desc.getJSONObject("session_create").strings("sources"))
                    return@rpc offline("Hermes doesn’t support durable mobile chat.",false)
                val profile=desc.getString("profile_id")
                require(s.profile.isEmpty() || profile==s.profile)
                db["profile"]=profile
                s=s.copy(profile=profile,capabilities=caps)
                val label=obj("name" to "hermes-pocket","kind" to "mobile")
                val client=obj("server_requests" to false)
                if("client-identity-v1" in caps) client.put("client",label)
                rpc("client.capabilities",client) { answer ->
                    if(answer==null) offline("Client negotiation failed.",false)
                    else if(session.isBlank()) {
                        val request=db["create"].ifEmpty { newId().also { db["create"]=it } }
                        val fields=obj("request_id" to request,"source" to "gui")
                        if("session-client-v1" in caps) fields.put("client",label)
                        rpc("session.create",fields){ attach(it,emptyList()) }
                    } else restore()
                }
            }
            return
        }
        if(e.str("session_id")!=session || session.isBlank()) return
        if(e.str("type")=="session.replay_gap") return offline("Catching up…",true)
        if(!s.ready) { early.add(e); return }
        live(e)
    }
    private fun restore(){
        val t=s.last?.takeIf { it.busy }
        if(t==null) { resume(emptyList()); return }
        rpc("session.events.since",obj("session_id" to session,"last_sequence" to t.cursor,"replay_epoch" to t.epoch)){ r ->
            resume(if(r==null || r.optBoolean("snapshot_required") || r.str("replay_epoch")!=t.epoch)
                emptyList() else r.rows("events").map { it.optJSONObject("params") ?: it })
        }
    }
    private fun resume(events:List<JSONObject>) {
        rpc("session.resume",obj("session_id" to session,"omit_messages" to !s.busy)){ attach(it,events) }
    }
    private fun attach(snapshot:JSONObject?, events:List<JSONObject>){
        if(snapshot==null) return offline("Can’t open the mobile session. Check the Pi.",false)
        val id=snapshot.getString("session_id")
        require(id.isNotEmpty() && (session.isEmpty() || id==session))
        session=id
        db["session"]=id
        epoch=snapshot.getString("replay_epoch")
        sequence=snapshot.getLong("last_sequence")
        generation=snapshot.getLong("execution_generation")
        revision=snapshot.getLong("revision")
        val info=snapshot.optJSONObject("info") ?: obj()
        val model=info.str("model").ifBlank { s.model }
        db["model"]=model
        handshake?.cancel()
        retries=0
        s=s.copy(model=model,provider=info.str("provider"),effort=info.effectiveEffort(),ready=true,
            status="Connected",challenge=snapshot.rows("prompts").firstOrNull(),error="")
        val buffered=early.toList()
        early.clear()
        s.last?.takeIf { it.busy }?.let { last ->
            val replay=(events+buffered).filter { it.str("replay_epoch")==last.epoch && it.optLong("seq")>last.cursor && it.optLong("seq")<=sequence }
            val recovered=last.reconcile(snapshot,replay)
            update(recovered)
            if(recovered.busy && recovered.admission.isNotBlank()) poll(recovered.id)
            else if(recovered.phase==Phase.Unconfirmed && !snapshot.optBoolean("running")) {
                rpc("session.transcript",obj("session_id" to session,"order" to "latest","limit" to 120)) { page ->
                    val current=s.last
                    if(page!=null && page.str("session_id")==session && page.optJSONArray("rows")!=null &&
                        current?.id==recovered.id && current.phase==Phase.Unconfirmed){
                        val checked=current.reconcile(obj("session_id" to session,"messages" to page.optJSONArray("rows")),emptyList())
                        update(checked)
                        // v0.2.2 and older included attachments:[] in every text submit.
                        // Never grant a retry for new ambiguous sends, a partial history,
                        // outstanding work, or a recovered submission.
                        if(checked.legacyCandidate && snapshot.opt("running")==false &&
                            snapshot.optJSONArray("pending")?.length()==0 && page.isNull("next_cursor") &&
                            page.rows("rows").none { it.optBoolean("truncated") } && s.challenge==null)
                            s=s.copy(reviewId=checked.id)
                    }
                }
            }
        }
        buffered.forEach { if(it.optLong("seq")>sequence) live(it) }
        watch()
        syncHistory()
        if("plugin-rpc-v1" in s.capabilities)studio.connect(id)
        rpc("commands.catalog",obj("session_id" to id)){ r ->
            val pairs=r?.optJSONArray("pairs")
            catalog=List(pairs?.length() ?: 0){ i ->
                val pair=pairs!!.getJSONArray(i)
                Item("/"+pair.getString(0).removePrefix("/"),pair.optString(1))
            }
            s=s.copy(commands=catalog.size)
        }
    }
    private fun poll(turnId:String) {
        val t=s.last?.takeIf { it.id==turnId } ?: return
        val query=t.receiptQuery() ?: return
        rpc("prompt.receipt",query) { r ->
            val current=s.last?.takeIf { it.id==turnId && it.busy } ?: return@rpc
            val next=if(r==null || r.str("admission_id")!=current.admission || r.optJSONObject("ref")?.str("session_id")!=session) current.copy(phase=Phase.Unconfirmed) else current.receipt(r)
            update(next)
            if(next.busy && !next.review) schedulePoll(turnId)
        }
    }
    private fun schedulePoll(id:String) {
        val binding=socket
        polling?.cancel()
        polling=viewModelScope.launch(io){
            delay(8000)
            if(binding!=null && binding===socket) runIO { poll(id) }
        }
    }
    private fun live(e:JSONObject) {
        val p=e.optJSONObject("payload") ?: obj()
        val seq=e.optLong("seq",-1)
        if(seq>=0 && e.str("replay_epoch").isNotEmpty() && e.str("replay_epoch")!=epoch)
            return offline("Restoring the conversation…",true)
        if(seq>=0 && seq<=sequence) return
        sequence=maxOf(sequence,seq)
        generation=maxOf(generation,e.optLong("execution_generation"),p.optLong("execution_generation"))
        revision=maxOf(revision,e.optLong("revision"),p.optLong("revision"))
        when(e.str("type")){
            "approval.request","clarify.request" -> {
                val kind=e.str("type").substringBefore(".")
                p.put("kind",kind)
                if(!p.has("execution_generation")) p.put("execution_generation",generation)
                s=s.copy(challenge=p)
                watch()
            }
            "approval.settled","clarify.settled" -> if(p.str("prompt_id")==s.challenge?.str("prompt_id")) {
                s=s.copy(challenge=null)
                watch()
            }
            "session.updated" -> if(p.str("operation") in setOf("model","reasoning")){
                val operation=p.str("operation")
                val version=p.pickVersion()
                when(p.str("status")){
                    "refused" -> s=s.copy(error=pickRefusal(operation,p))
                    "confirmation_required" -> s=s.copy(error="Hermes needs your approval. Choose the model again to review it.")
                    "", "applied", "committed", "ok" -> if(version==pickVersion){
                        if(operation=="model" && p.str("model").isNotBlank()){
                            db["model"]=p.str("model")
                            s=s.copy(model=p.str("model"),provider=p.str("provider").ifBlank { s.provider },
                                effort=p.str("effort"),panel=s.panel?.takeUnless { it.title==EFFORT_PANEL })
                        }else if(operation=="reasoning" && p.has("effort"))s=s.copy(effort=p.str("effort"))
                    }
                }
            }
            "session.info" -> {
                val model=p.str("model").ifBlank { s.model }
                if(model.isNotBlank() && model!=s.model)db["model"]=model
                val provider=p.str("provider").ifBlank { s.provider }
                val changed=model!=s.model || provider!=s.provider
                s=s.copy(model=model,provider=provider,panel=s.panel?.takeUnless{changed && it.title==EFFORT_PANEL},
                    effort=if(p.has("reasoning_effort") || p.has("reasoning_effort_wire") || changed)
                        p.effectiveEffort() else s.effort)
            }
        }
        val t=s.last?.takeIf { it.busy } ?: return
        if(t.admission.isEmpty() && t.phase==Phase.Sending) { early.add(e); return }
        applyEvent(e)
    }
    private fun applyEvent(e:JSONObject){
        val t=s.last?.takeIf { it.busy } ?: return
        val next=t.event(e)
        if(e.str("type")=="tool.complete" && e.str("admission_id")==t.admission) s=s.copy(activity="")
        if(next==t) return
        s=s.copy(activity=if(e.str("type")=="tool.start") next.tools.last()+"…" else "")
        update(next,e.str("type")!="message.delta")
    }
    private fun update(t:Turn,persist:Boolean=true){
        if(!t.busy) polling?.cancel()
        if(persist && !s.preview) db.put(t)
        val previous=s.last
        val list=if(previous?.id==t.id) s.turns.dropLast(1)+t else s.turns+t
        val success=t.phase==Phase.Done && previous?.id==t.id && previous.busy
        if(success && watching && !active && s.alerts && !s.preview)
            runCatching { TurnWatch.replyReady(getApplication()) }
        s=s.copy(turns=list,success=success,activity=if(t.busy) s.activity else "",challenge=if(t.busy) s.challenge else null)
        if(!s.preview && persist && !t.busy)syncHistory()
        if(!s.preview && (previous?.id!=t.id || previous.messages!=t.messages && s.turns.size<=51))releasePages()
        if(t.busy!=previous?.busy || t.review!=previous?.review) watch()
        if(!t.busy && !active && !s.preview) viewModelScope.launch(io){if(!active && !s.busy) disconnect()}
        if(success) viewModelScope.launch(io){ delay(1750); if(s.last?.id==t.id) s=s.copy(success=false) }
    }

    fun addPhotos(uris:List<Uri>){
        loadPhotos(uris.distinct()) { uri -> readPhoto(getApplication<Application>().contentResolver,uri) }
    }

    fun addFiles(uris:List<Uri>){
        loadAttachments(uris.distinct(),{ uri -> readChatFile(getApplication<Application>().contentResolver,uri) },
            "Some files couldn’t be added. Select readable files up to $MAX_FILE_MIB MiB each.") { added ->
            copy(files=files+added)
        }
    }

    private var attachmentBatch=0L

    internal fun <T> loadPhotos(selection:List<T>,decode:(T)->ChatPhoto) =
        loadAttachments(selection,decode,"Some images couldn’t be read. Try a JPEG or PNG under 24 MB.") { added ->
            copy(photos=photos+added)
        }

    private fun <T,A> loadAttachments(selection:List<T>,decode:(T)->A,readError:String,
                                    append:Screen.(List<A>)->Screen)=runIO {
        val remaining=MAX_ATTACHMENTS-s.attachmentCount
        if(selection.isEmpty() || s.preparingAttachments || s.uploading || remaining<=0)return@runIO
        val batch=++attachmentBatch
        val owner=s.host
        val preview=s.preview
        // Android's document picker fallback can return more than the requested limit.
        val accepted=selection.take(remaining)
        s=s.copy(preparingAttachments=true,error="")
        // Decode sequentially to limit the number of full-size images in memory.
        val prepared=withContext(Dispatchers.IO){
            accepted.mapNotNull { source ->
                ensureActive()
                try { decode(source) } catch(e:Exception) {
                    if(e is CancellationException)throw e
                    null
                }
            }
        }
        if(batch!=attachmentBatch || owner!=s.host || preview!=s.preview || !s.preparingAttachments)return@runIO
        val error=buildList {
            if(prepared.size<accepted.size)add(readError)
            if(selection.size>accepted.size)add("Pocket can attach up to $MAX_ATTACHMENTS items per message.")
        }.joinToString(" ")
        s=s.append(prepared).copy(preparingAttachments=false,error=error)
    }
    fun removePhoto(photo:ChatPhoto)=runIO {
        if(!s.uploading)s=s.copy(photos=s.photos-photo)
    }
    fun removeFile(file:ChatFile)=runIO {
        if(!s.uploading)s=s.copy(files=s.files-file)
    }
    fun send(raw:String,onAttachmentsSent:(()->Unit)?=null)=runIO {
        val photos=s.photos
        val files=s.files
        val hasAttachments=s.attachmentCount>0
        val text=raw.trim().ifBlank {
            when {
                files.isNotEmpty() -> "Summarize the attached files."
                photos.isNotEmpty() -> "Describe the attached images."
                else -> ""
            }
        }
        if(!s.ready || s.busy || s.uploading || s.preparingAttachments || s.changingSetting || text.isBlank()) return@runIO
        s=s.copy(options=emptyList(),error="")
        if(text.startsWith('/')){
            if(hasAttachments){
                s=s.copy(error="Remove attachments before running a slash command.")
                return@runIO
            }
            when(text){
                "/model" -> models()
                "/skills" -> skills()
                "/new" -> fresh()
                "/connectors" -> connectors()
                "/vault" -> navigate(Tab.Vault)
                "/cron" -> navigate(Tab.Cron)
                "/setup" -> navigate(Tab.Setup)
                "/compress" -> compress()
                else -> command(text)
            }
            return@runIO
        }
        val attachments=mutableListOf<JSONObject>()
        val fileRefs=mutableListOf<String>()
        if(hasAttachments && !s.preview){
            val owner=socket
            val targetSession=session
            fun checkDestination(){
                if(socket!==owner || session!=targetSession || !s.ready || s.busy)throw java.io.IOException()
            }
            s=s.copy(uploading=true)
            try {
                val resolver=getApplication<Application>().contentResolver
                for(file in files){
                    checkDestination()
                    val staged=stagedFile(network.uploadFile(file.uploadBody(resolver)))
                    checkDestination()
                    fileRefs+=fileReference(awaitResult("file.attach",
                        obj("session_id" to targetSession,"name" to file.name,"staged_upload" to staged)))
                }
                for(photo in photos){
                    val body=withContext(Dispatchers.Default){photo.uploadBody()}
                    checkDestination()
                    // The Webapp's launch profile matches our socket. Its profile_id may be a path.
                    attachments+=uploadedPhoto(network.api(IMAGE_UPLOAD,assignment=body))
                }
                checkDestination()
            }catch(e:Exception){
                currentCoroutineContext().ensureActive()
                if(s.uploading)s=s.copy(error=when {
                    e is FileTooLarge -> "Files can be up to $MAX_FILE_MIB MiB each. Message not sent."
                    e is Status && e.code==413 -> "Attachment is too large for this server. Message not sent."
                    e is Status && e.code in listOf(401,403,404) -> "Upload unavailable. Check Webapp access and sign-in. Message not sent."
                    else -> "Couldn’t attach everything. Your draft is still here. Check the connection and try again."
                })
                return@runIO
            }finally{ if(s.uploading)s=s.copy(uploading=false) }
        }
        val turn=Turn(session,text,epoch=epoch,cursor=sequence,photoCount=photos.size,fileNames=files.map { it.name })
        update(turn)
        if(hasAttachments){
            val previews=s.previews.entries.toList().takeLast(11).associate { it.key to it.value }
            s=s.copy(photos=emptyList(),files=emptyList(),previews=previews+(turn.id to photos.map { it.thumbnail }))
            if(onAttachmentsSent!=null)viewModelScope.launch(Dispatchers.Main){onAttachmentsSent()}
        }
        if(s.preview){ simulate(turn); return@runIO }
        submit(turn,photos=attachments,fileRefs=fileRefs)
    }
    fun reviewLegacy(id:String,retry:Boolean)=runIO {
        val t=s.last ?: return@runIO
        if(!s.ready || s.preview || s.reviewId!=id || t.id!=id || t.session!=session ||
            !t.legacyCandidate || s.challenge!=null) return@runIO
        s=s.copy(reviewId="",error="")
        if(!retry) {
            update(t.copy(phase=Phase.SetAside,answer="Set aside on this phone. Delivery was never confirmed."))
            return@runIO
        }
        // Explicit user action only. Keep the same session and deduplication key.
        val corrected=t.copy(phase=Phase.Sending,epoch=epoch,cursor=sequence,at=System.currentTimeMillis(),
            legacyEmptyAttachments=false)
        update(corrected)
        submit(corrected,false)
    }
    private fun submit(turn:Turn,includeFormats:Boolean=true,photos:List<JSONObject> = emptyList(),
                       fileRefs:List<String> = emptyList()){
        val submission=turn.submission(photos)
        val instructions=formatInstructions(studio.ui.value.formats.values)
        val wireText=listOf(fileRefs.joinToString("\n"),turn.question,if(includeFormats)instructions else "")
            .filter(String::isNotBlank).joinToString("\n\n")
        submission.put("text",wireText)
        rpc("prompt.submit",submission,onError={ error ->
            val rejected=turn.rejected(error)
            if(rejected==null) offline("Checking delivery…",true)
            else {
                early.clear()
                update(rejected)
            }
        }){ receipt ->
            if(receipt==null) { offline("Checking delivery…",true); return@rpc }
            val accepted=turn.receipt(receipt)
            if(accepted.admission.isEmpty()){ offline("Checking the admission…",true); return@rpc }
            update(accepted)
            val held=early.toList()
            early.clear()
            held.forEach { applyEvent(it) }
            if(s.busy) schedulePoll(turn.id)
        }
    }
    fun stop()=runIO {
        val t=s.last?.takeIf { it.busy && !it.review } ?: return@runIO
        if(s.preview) update(t.copy(phase=Phase.Failed,answer="Stopped."))
        else if(t.admission.isNotEmpty() && s.ready) {
            s=s.copy(activity="Stopping…")
            rpc("prompt.cancel",obj("session_id" to session,"admission_id" to t.admission)){
                if(s.last?.id==t.id) poll(t.id)
            }
        }
    }
    fun approve(prompt:JSONObject,choice:String)=runIO {
        if(!s.ready || s.challenge!==prompt || prompt.str("kind")!="approval" ||
            choice !in listOf("once","deny") || choice !in prompt.strings("choices")) return@runIO
        s=s.copy(challenge=null)
        watch()
        rpc("approval.respond",obj("session_id" to session,"prompt_id" to prompt.getString("prompt_id"),
            "execution_generation" to prompt.getLong("execution_generation"),"choice" to choice)){
            if(it==null) connect()
        }
    }
    private var query=""
    fun suggest(input:String)=runIO {
        query=input
        completion?.cancel()
        val active=input.startsWith("/") && s.ready
        val local=listOf(Item("/model","Choose a provider and model"),Item("/new","Start a fresh context"),
            Item("/skills","Browse your library"),Item("/cron","Scheduled jobs and replies"),Item("/connectors","See connected apps"),
            Item("/vault","Open Obsidian"),Item("/setup","Manage Hermes"),Item("/compress","Summarize context"))
        val defaults=(local+catalog).distinctBy { it.title }.filter { it.title.startsWith(input,true) }.take(8)
        s=s.copy(options=if(active) defaults else emptyList())
        if(active && !s.preview) completion=viewModelScope.launch(io){
            delay(150)
            if(query!=input || !s.ready) return@launch
            rpc("complete.slash",obj("text" to input,"session_id" to session)){ result ->
                if(query!=input || result==null) return@rpc
                val from=result.optInt("replace_from",1).coerceIn(0,input.length)
                val matches=result.rows("items").map { item ->
                    val replacement=input.take(from)+item.str("text")
                    Item(item.str("display"),item.str("meta"),if(replacement.startsWith("/")) replacement else "/$replacement")
                }
                s=s.copy(options=(matches+defaults).distinctBy { it.value }.take(8))
            }
        }
    }
    fun closePanel()=runIO { pendingConfirmation=null; s=s.copy(panel=null) }
    fun clearError()=runIO { s=s.copy(error="") }
    fun fresh()=runIO { if(!s.busy && s.ready) s=s.copy(panel=Panel("Fresh context",note="Keep every message here and start the next turn with a new model context.")) }
    fun renew()=runIO {
        if(s.busy || !s.ready || s.uploading || s.changingSetting) return@runIO
        s=s.copy(panel=null,effort="",provider="")
        session=if(s.preview) newId() else ""
        if(!s.preview) {
            db["create"]=newId()
            db["session"]=""
            connect()
        }
    }
    private fun show(title:String,items:List<Item>,empty:String){
        if(s.panel?.title==title) s=s.copy(panel=Panel(title,items,if(items.isEmpty()) empty else ""))
    }
    private val effortCatalog by lazy {
        app.assets.open("effort-catalog.json").bufferedReader().use { JSONObject(it.readText()) }
    }

    fun reasoning(refresh:Boolean=false)=runIO {
        if(!s.ready || s.busy || s.changingSetting || s.uploading)return@runIO
        val loading=Panel(EFFORT_PANEL,note=EFFORT_LOADING)
        s=s.copy(panel=loading)
        val model=s.model
        val provider=s.provider
        if(s.preview){
            val sample=when{
                effortCatalog.has(model) -> emptyList()
                model.contains("Flash") -> listOf("minimal","high")
                else -> listOf("low","medium","high","max")
            }
            s=s.copy(panel=effortMenu(null,model,provider,s.effort,obj("model" to model,"provider" to provider,
                "reasoning_efforts" to org.json.JSONArray(sample)),effortCatalog))
            return@runIO
        }
        val request=obj("session_id" to session,"include_unconfigured" to false)
        if(refresh)request.put("refresh",true)
        rpc("model.options",request){ options ->
            if(s.panel!==loading)return@rpc
            val route=effortRoute(options,provider)
            val active=model.ifBlank { options?.str("model").orEmpty() }
            val caps=effortCaps(options,active,route)
            fun display(extra:JSONObject?){
                if(s.panel===loading && s.model==model && s.provider==provider)
                    s=s.copy(panel=effortMenu(options,active,route,s.effort,extra,effortCatalog))
            }
            if(caps.hasEffortInfo() || active.isBlank() || route.isBlank() ||
                "plugin-rpc-v1" !in s.capabilities)display(null)
            else rpc("plugin.pocketnotes.efforts",obj("session_id" to session,"provider" to route,"model" to active)){display(it)}
        }
    }
    fun chooseEffort(level:String)=runIO {
        if(!s.ready || s.busy || s.changingSetting || s.uploading || s.panel?.title!=EFFORT_PANEL ||
            s.panel?.items?.none { it.value==level }!=false)return@runIO
        val selected=level.takeUnless { it=="reset" }.orEmpty()
        val offered=s.panel?.items.orEmpty()
        s=s.copy(panel=null,error="")
        if(s.preview){s=s.copy(effort=selected);return@runIO}
        submitPick(reasoningChange(session,level,revision,generation,offered))
    }

    private val pickVersion get()=PickVersion(revision,generation)
    private fun adopt(v:PickVersion){
        revision=maxOf(revision,v.revision)
        generation=maxOf(generation,v.generation)
    }

    private fun submitPick(params:JSONObject,item:Item?=null,retry:Boolean=true) {
        val operation=params.str("operation")
        val source=params.str("session_id")
        val version=PickVersion(params.getLong("expected_revision"),params.getLong("expected_generation"))
        val originalModel=s.model
        val originalProvider=s.provider
        val startPanel=s.panel
        val label=if(item==null)"Reasoning effort" else "Model"
        fun finish(error:String=""){
            s=s.copy(changingEffort=false,changingModel=false,error=error)
        }
        fun unconfirmed()=finish("$label change unconfirmed. Check the active model in Setup before trying again.")
        fun rejected(data:JSONObject,code:Int=0) {
            if(source!=session)return
            val newer=version.retryVersion(data)
            if(newer!=null){
                val safe=pickVersion.accepts(newer) && originalModel==s.model && originalProvider==s.provider
                adopt(newer)
                if(retry && safe && s.ready && !s.busy && !params.getJSONObject("payload").has("confirm")){
                    // The exact earlier mutation was refused. A new revision needs a new request ID.
                    val next=JSONObject(params.toString()).put("request_id",newId())
                        .put("expected_revision",revision).put("expected_generation",generation)
                    submitPick(next,item,retry=false)
                    return
                }
            }
            finish(pickRefusal(operation,data,code))
        }
        s=s.copy(changingModel=item!=null,changingEffort=item==null,error="")
        rpc("session.mutate",params,onError={ error ->
            rejected(error.optJSONObject("data") ?: error,error.optInt("code"))
        }){ result ->
            if(source!=session)return@rpc
            if(result==null || result.str("session_id")!=source || result.str("operation")!=operation){
                unconfirmed()
                return@rpc
            }
            when(result.str("status")){
                "confirmation_required" -> {
                    val warning=item?.let { modelWarning(source,it,version,result) }
                    if(warning==null || version!=pickVersion || s.panel!==startPanel){
                        finish("Hermes needs confirmation. Reopen the model picker to review this change.")
                    }else{
                        finish()
                        pendingConfirmation=warning
                        s=s.copy(panel=warning.panel)
                    }
                    return@rpc
                }
                "refused" -> { rejected(result);return@rpc }
                "deferred" -> {
                    result.pickVersion()?.let { adopt(it) }
                    finish()
                    if(s.panel===startPanel)s=s.copy(panel=Panel("Change queued",
                        note="Hermes will check this setting after the current task finishes."))
                    return@rpc
                }
                "", "applied","committed","ok" -> Unit
                else -> { unconfirmed();return@rpc }
            }
            val receipt=result.pickVersion()
            if(receipt==null || !pickVersion.accepts(receipt)){
                unconfirmed()
                return@rpc
            }
            adopt(receipt)
            if(item==null){
                val selected=params.getJSONObject("payload").str("effort")
                if(!result.has("effort") || result.str("effort")!=selected ||
                    (selected.isEmpty() && !result.isNull("effort") && result.opt("effort")!="") ||
                    originalModel!=s.model || originalProvider!=s.provider)unconfirmed()
                else {finish();s=s.copy(effort=selected)}
            }else{
                val model=result.str("model")
                if(model.isBlank()){unconfirmed();return@rpc}
                val provider=result.str("provider").ifBlank { item.value }
                val effort=when{
                    result.has("effort")->result.str("effort")
                    model==s.model && provider==s.provider->s.effort
                    else->""
                }
                db["model"]=model
                finish()
                s=s.copy(model=model,provider=provider,effort=effort)
            }
        }
    }

    fun confirmModel()=runIO {
        val pending=pendingConfirmation ?: return@runIO
        if(s.panel!==pending.panel)return@runIO
        pendingConfirmation=null
        s=s.copy(panel=null)
        if(!s.ready || s.busy || s.changingSetting || session!=pending.session || pickVersion!=pending.version){
            s=s.copy(error="This session changed. Choose the model again to review the current warning.")
            return@runIO
        }
        submitPick(modelChange(session,pending.item,pending.version,pending.token),pending.item,retry=false)
    }

    fun models(forProfile:Boolean=false)=runIO {
        if(s.changingSetting)return@runIO
        val title=if(forProfile)"Default model" else "Models"
        s=s.copy(panel=Panel(title,note="Loading providers…"))
        if(s.preview) show(title,listOf(Item("Sonnet","Example provider"),Item("Gemini Flash","Example provider"),
            Item("muse-ember-1.1","Meta · preview","meta-ai")),"")
        else if(s.ready) rpc("model.options",obj("session_id" to session,"include_unconfigured" to false)){ r ->
            val options=r?.rows("providers").orEmpty().filter { it.optBoolean("authenticated",true) }.flatMap { provider ->
                provider.strings("models").filterNot { it in provider.strings("unavailable_models") }.map {
                    Item(it,provider.str("name"),provider.str("slug"))
                }
            }
            show(title,options,"No available models returned for this profile.")
        } else show(title,emptyList(),"Reconnect to load providers.")
    }
    fun choose(item:Item)=runIO {
        val panel=s.panel ?: return@runIO
        if(s.busy || !s.ready || s.changingSetting || panel.title !in setOf("Models","Default model") ||
            item !in panel.items)return@runIO
        if(panel.title=="Default model"){
            s=s.copy(panel=Panel("Change profile default",listOf(item),
                "Use ${item.title} via ${item.detail} for new sessions on this profile? This affects other clients. Your current chat keeps its model."))
            return@runIO
        }
        s=s.copy(panel=null)
        if(s.preview) { s=s.copy(model=item.title,effort=if(effortCatalog.has(item.title))"max" else ""); return@runIO }
        submitPick(modelChange(session,item,pickVersion),item)
    }
    fun applyDefault()=runIO {
        if(!s.ready || s.busy || s.preview) return@runIO
        val panel=s.panel ?: return@runIO
        if(panel.title!="Change profile default" && panel.title!="Confirm model cost") return@runIO
        val item=panel.items.single()
        s=s.copy(panel=Panel("Default model",note="Applying…"))
        val payload=obj("scope" to "main","model" to item.title,"provider" to item.value)
        if(panel.title=="Confirm model cost") payload.put("confirm_expensive_model",true)
        val r=runCatching {network.api("/api/model/set",assignment=payload)}.getOrNull()
        s=s.copy(panel=when {
            r?.optBoolean("confirm_required")==true -> Panel("Confirm model cost",listOf(item),
                r.str("confirm_message").ifBlank {"This model can cost more. Continue?"})
            r?.optBoolean("ok")==true -> Panel("Profile updated",note="New sessions will use ${item.title}.")
            else -> Panel("Change unconfirmed",note="Verify the profile default in Hermes Webapp before trying again.")
        })
    }
    fun connectors()=runIO {
        val title="Connected apps"
        s=s.copy(panel=Panel(title,note="Checking managed connectors…"))
        if(s.preview || !s.ready) show(title,emptyList(),"Connect to Hermes to check managed apps.")
        else rpc("connectors.list",obj("owner" to obj("type" to "account"))){ r ->
            val available=r?.optBoolean("available")==true
            show(title,r?.rows("connectors").orEmpty().filter { it.optBoolean("connected") }.map {
                Item(it.str("connector"),it.str("connection_status"))
            },if(available) "No connected managed apps." else "Managed connectors are unavailable for this account.")
        }
    }
    // The native socket uses the gateway's launch profile. Its profile_id can be
    // an absolute directory, not the profile name expected by the HTTP API.
    fun skills(forMention:Boolean=false)=runIO {
        if(!forMention) s=s.copy(tab=Tab.Skills,detail=null,skillBody="")
        s=s.copy(skillStatus="Reading the library…")
        if(s.preview){
            val samples=s.skills.ifEmpty { listOf(Skill("obsidian","Find and edit Markdown notes",true,"bundled"),
                Skill("web-research","Collect and compare sources",true,"bundled")) }
            s=s.copy(skills=samples,skillStatus="")
            return@runIO
        }
        val result=runCatching { network.api("/api/skills") }.getOrNull()
        val rows=result?.rows("items").orEmpty().map {
            Skill(it.str("name"),it.str("description"),it.optBoolean("enabled",true),it.str("provenance"))
        }.sortedBy { it.name.lowercase() }
        s=s.copy(skills=rows,skillStatus=when{
            result==null -> "Couldn’t load the library. Check your connection."
            rows.isEmpty() -> "No skills found in this profile."
            else -> ""
        })
    }
    fun skill(item:Skill)=runIO {
        s=s.copy(detail=item,skillBody="Opening…",skillStatus="")
        val text=if(s.preview) item.summary else runCatching {
            network.api("/api/skills/content?name="+URLEncoder.encode(item.name,"UTF-8")).getString("content")
        }.getOrDefault("Couldn’t open this skill.")
        s=s.copy(skillBody=text)
    }
    fun backToSkills()=runIO {s=s.copy(detail=null,skillBody="",skillStatus="")}
    fun toggleSkill(item:Skill)=runIO {
        if(!s.ready || s.busy || s.detail!=item) return@runIO
        val target=!item.enabled
        val ok=s.preview || runCatching {
            val r=network.api("/api/skills/toggle",obj("name" to item.name,"enabled" to target))
            r.optBoolean("ok") && r.str("name")==item.name && r.opt("enabled")==target
        }.getOrDefault(false)
        if(ok){
            val next=item.copy(enabled=target)
            s=s.copy(detail=next,skills=s.skills.map {if(it==item)next else it},skillStatus="Updated")
        } else s=s.copy(skillStatus="Change unconfirmed. Refresh to check the Pi.")
    }
    fun readiness()=runIO {
        if(!s.ready || s.preview) return@runIO
        s=s.copy(setup="Checking your provider…")
        rpc("setup.status"){status ->
            if(status?.opt("provider_configured")==false) s=s.copy(setup="Configure a provider in Hermes on the Pi.")
            else rpc("setup.runtime_check"){r ->
                s=s.copy(setup=if(r?.optBoolean("ok")==true) "Runtime ready · "+r.str("provider").ifBlank { "configured provider" }
                    else "Runtime check failed. Open Hermes Webapp or run hermes doctor on the Pi.")
            }
        }
    }
    fun clarify(prompt:JSONObject,text:String)=runIO {
        if(!s.ready || s.challenge!==prompt || prompt.str("kind")!="clarify" || text.isBlank()) return@runIO
        s=s.copy(challenge=null)
        watch()
        rpc("clarify.respond",obj("session_id" to session,"prompt_id" to prompt.getString("prompt_id"),
            "execution_generation" to prompt.getLong("execution_generation"),"answer" to text)){
            if(it==null) connect()
        }
    }
    fun compress()=runIO {
        if(s.ready && !s.busy) s=s.copy(panel=Panel("Compact context",note="Hermes will summarize older context. Your messages stay visible here. This can use model tokens."))
    }
    fun confirmCompress()=runIO {
        if(!s.ready || s.busy || s.changingSetting || s.panel?.title!="Compact context") return@runIO
        s=s.copy(panel=Panel("Compaction",note="Preparing a summary…"))
        if(s.preview){s=s.copy(panel=Panel("Compaction",note="Preview only. No changes made."));return@runIO}
        rpc("session.mutate",obj("session_id" to session,"operation" to "compress","payload" to obj(),
            "request_id" to newId(),"expected_revision" to revision,"expected_generation" to generation)){r ->
            if(r!=null){
                revision=r.optLong("revision",revision)
                generation=r.optLong("execution_generation",generation)
            }
            val message=when(r?.str("status")){
                "noop" -> "No compaction needed."
                null,"confirmation_required" -> "Compaction unconfirmed. Check the session on your Pi."
                else -> "Hermes returned "+r.str("status").ifBlank {"a response"}+". Local history kept."
            }
            if(s.panel?.title=="Compaction") s=s.copy(panel=Panel("Compaction",note=message))
        }
    }
    private fun command(text:String) {
        if(s.preview){ s=s.copy(error="Connect to use this command.");return }
        val name=text.substringBefore(" ").drop(1)
        if(name.isBlank()) return
        s=s.copy(panel=Panel("Command",note="Running /$name…"))
        rpc("command.dispatch",obj("session_id" to session,"name" to name,"arg" to text.substringAfter(" ",""))){r ->
            if(s.panel?.title!="Command") return@rpc
            val info=r?.str("output").orEmpty().ifBlank { r?.str("notice").orEmpty() }
            val insert=when(r?.str("type")){
                "alias" -> r.str("target")
                "send","prefill","skill" -> r.str("message")
                else -> ""
            }
            if(insert.isNotBlank()) s=s.copy(panel=null,draftInsert=insert)
            else s=s.copy(panel=Panel("Command",note=info.ifBlank {"Open this command in Hermes Webapp for more options."}))
        }
    }
    fun preview()=runIO {
        notes.preview=s.host.isEmpty()
        if(s.host.isNotEmpty() || s.login) return@runIO
        session="preview"
        studio.reset(preview=true)
        s=Screen(preview=true,ready=true,status="Offline preview",model="Sonnet",pendingDraft=s.pendingDraft,
            turns=listOf(Turn(session,"What’s the plan for Kyoto on Saturday?",phase=Phase.Done,
                tools=listOf("Reading Kyoto.md","Checking opening hours"),
                answer="## Saturday in Kyoto\n\n- **7:30 am** · Walk the torii gates at [Fushimi Inari](https://inari.jp/en/) before the crowds arrive.\n- **11:30 am** · Head back into town for lunch at [Nishiki Market](https://www.kyoto-nishiki.or.jp/).\n\n> Keep the afternoon open for a walk along the Kamo River.")))
    }
    private fun simulate(t:Turn){
        update(t.copy(phase=Phase.Working,admission=t.id,tools=listOf("Reading your trip note")))
        s=s.copy(activity="Reading your trip note…")
        viewModelScope.launch(io){
            delay(2200)
            val layout=studio.ui.value.formats.values.firstOrNull{it.enabled}
            val reply=if(layout==null)"## Offline preview\n\nPair your Pi to get a live answer from Hermes.\n\n> Your message stayed on this phone."
                else "Visit Fushimi Inari and Nishiki Market.\n\n"+Components.prefix+"\n"+
                    obj("id" to layout.id,"rows" to layout.definition().getJSONArray("sample"))+
                        "\n```\n\nThis example uses sample data."
            for(i in 1..reply.length step 3){
                if(s.last?.id!=t.id || !s.busy) return@launch
                s=s.copy(activity="")
                update(s.last!!.copy(answer=reply.take(i)),false)
                delay(38)
            }
            if(s.last?.id==t.id && s.busy) update(s.last!!.copy(phase=Phase.Done,answer=reply))
        }
    }
    override fun onCleared(){
        syncJob?.cancel()
        pageJob?.cancel()
        studio.disconnect()
        stopWatch()
        listener?.close()
        socket?.cancel()
        db.close()
    }
}
