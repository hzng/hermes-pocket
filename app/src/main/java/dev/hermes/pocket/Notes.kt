package dev.hermes.pocket

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject
import kotlinx.coroutines.*
import kotlin.coroutines.resume

data class Note(val path:String="", val text:String="", val version:String="",val dirty:Boolean=false)
data class Vault(val name:String="",val paths:List<String> = emptyList(),val more:Boolean=false,
                 val note:Note?=null,val loading:Boolean=false,val problem:String="",
                 val conflict:Boolean=false,val missing:Boolean=false,val notice:String="")

internal fun vaultError(reason:String)=when(reason){
    "vault_changed" -> "Hermes switched vaults. Copy any unsaved text, close the editor and refresh before continuing."
    "conflict" -> "This note changed on the Pi or the name is taken. Your draft is safe here. Save a copy or discard and reload."
    "missing" -> "The note no longer exists. Refresh the vault."
    "invalid_path" -> "Use a Markdown filename in an existing vault folder. Hidden paths and links are blocked."
    "encoding" -> "Only UTF-8 Markdown is supported."
    "too_large" -> "This editor supports notes up to 192 KiB."
    "unknown_method","unsupported" -> "Enable the Pocket Notes plugin on the Pi to connect a vault."
    "vault_unavailable" -> "Check the selected vault and folder permissions on your Pi."
    "permission_denied" -> "This account cannot edit the selected vault."
    "offline" -> "Connection interrupted. If saving, check the note on the Pi before retrying."
    else -> "Vault unavailable. Verify the Pocket Notes plugin on your Pi."
}

// One foreground edit buffer. Notes never enter the chat database or the model context.
class Notes(private val request:(JSONObject,(JSONObject)->Unit)->Unit){
    private val state=MutableStateFlow(Vault())
    val ui=state.asStateFlow()
    private var serial=0L
    private var vaultId=""
    private val samples=linkedMapOf(
        "Travel/Kyoto.md" to "# Kyoto\n\n- Fushimi Inari before breakfast\n- Nishiki Market at noon\n\n[[Japan]] · [[Food map]] · [[Packing list]] · [[Photo walk]]",
        "Travel/Japan.md" to "Stops: [[Kyoto]], [[Osaka]] and [[Tokyo]]. See [[Rail passes]] and [[Budget]].",
        "Travel/Osaka.md" to "[[Food map]] · [[Rail passes]]",
        "Travel/Tokyo.md" to "[[Photo walk]] · [[Rail passes]]",
        "Travel/Planning/Rail passes.md" to "[[Budget]]",
        "Travel/Planning/Packing list.md" to "[[Camera kit]] · [[Japan]]",
        "Travel/Planning/Budget.md" to "[[Food map]]",
        "Ideas/Food map.md" to "[Kyoto](../Travel/Kyoto.md) · [[Tokyo]]",
        "Ideas/Photo walk.md" to "[[Camera kit]] · [[Osaka]]",
        "Ideas/Camera kit.md" to "[[Tokyo]]",
        "Weekend.md" to "[[Kyoto]] · [[Japan]] · [[Photo walk]]"
    )
    private val links=object:LinkedHashMap<String,List<String>>(80,0.75f,true){
        override fun removeEldestEntry(eldest:MutableMap.MutableEntry<String,List<String>>?)=size>108
    }
    private var indexVersion=0L
    private fun invalidateLinks(){
        indexVersion++
        links.clear()
    }
    // Graph reads share the authenticated plugin but never touch the editor or chat.
    // Keep only the outgoing link targets in memory, with a small LRU limit.
    suspend fun targets(path:String):List<String>? {
        links[path]?.let { return it }
        val generation=indexVersion
        val body=if(preview) samples[path] else withTimeoutOrNull(12000) {
            suspendCancellableCoroutine<String?> { wait ->
                request(obj("op" to "read","path" to path,"vault_id" to vaultId)){response ->
                    if(wait.isActive) wait.resume(if(response.has("text"))response.str("text") else null)
                }
            }
        }
        if(body==null) return null
        val found=withContext(Dispatchers.Default){ noteTargets(body) }
        if(generation!=indexVersion) return null
        links[path]=found
        return found
    }
    var preview=false
    fun reset(){ serial++; vaultId=""; invalidateLinks(); state.value=Vault(); preview=false }
    fun interrupted(){
        if(state.value.loading){
            serial++
            state.update {it.copy(loading=false,problem=vaultError("offline"))}
        }
    }
    private fun call(p:JSONObject,done:(JSONObject)->Unit){
        if(state.value.loading) return
        val token=++serial
        state.update {it.copy(loading=true,problem="",notice="",conflict=false)}
        val callback:(JSONObject)->Unit={r ->
            if(token==serial){
                val error=r.str("error")
                if(error.isNotEmpty()) state.update {it.copy(loading=false,problem=vaultError(error),
                    conflict=error=="conflict",missing=error=="unknown_method" || error=="unsupported")}
                else done(r)
            }
        }
        if(!preview){
            if(vaultId.isNotBlank() && (p.str("op")!="list" || p.optInt("offset")>0))p.put("vault_id",vaultId)
            request(p,callback)
            return
        }
        val path=p.str("path")
        val original=samples[path]
        val hash=original?.hashCode()?.toString().orEmpty()
        callback(when(p.str("op")){
            "list" -> obj("vault" to "Preview vault","paths" to org.json.JSONArray(samples.keys.toList()))
            "read" -> obj("text" to original,"version" to hash)
            else -> if(p.str("version")!=hash) obj("error" to "conflict") else {
                samples[path]=p.str("text")
                obj("version" to p.str("text").hashCode().toString())
            }
        })
    }
    fun list(next:Boolean=false){
        val old=state.value
        if(old.note!=null || old.loading) return
        if(!next) invalidateLinks()
        val existing=if(next)old.paths else emptyList()
        call(obj("op" to "list","offset" to existing.size)){r ->
            vaultId=r.str("vault_id")
            state.update { it.copy(name=r.str("vault"),paths=(existing+r.strings("paths")).distinct(),
                more=r.optBoolean("more"),loading=false,missing=false) }
        }
    }
    fun read(path:String){
        call(obj("op" to "read","path" to path)){r ->
            if(r.has("vault_id"))vaultId=r.str("vault_id")
            if(r.str("version").isBlank()) state.update{it.copy(loading=false,problem="No note version returned.")}
            else state.update{it.copy(note=Note(path,r.str("text"),r.str("version")),loading=false,missing=false)}
        }
    }
    fun create(text:String=""){
        if(state.value.note!=null || state.value.loading) return
        state.update { it.copy(note=Note(text=text,dirty=text.isNotEmpty()),problem="",notice="",conflict=false) }
    }
    fun edit(note:Note){state.update { if(it.loading) it else it.copy(note=note.copy(dirty=true),notice="") }}
    fun copyDraft(){
        val n=state.value.note ?: return
        state.update {it.copy(note=Note(n.path.substringBeforeLast(".md")+" copy.md",n.text,dirty=true),problem="",conflict=false)}
    }
    fun close(){
        if(!state.value.loading) state.update{ it.copy(note=null,problem="",conflict=false,notice="") }
    }
    fun save(){
        val n=state.value.note ?: return
        val name=if(n.version.isEmpty())n.path.trim() else n.path
        val path=if(name.endsWith(".md",true))name else "$name.md"
        if(name.isBlank() || path.startsWith(".") || n.text.toByteArray().size>192*1024){
            state.update{it.copy(problem=vaultError(if(n.text.toByteArray().size>192*1024)"too_large" else "invalid_path"))}
            return
        }
        call(obj("op" to "save","path" to path,"text" to n.text,"version" to n.version)){r ->
            invalidateLinks()
            val v=r.str("version")
            if(v.isBlank()) state.update{it.copy(loading=false,problem="Save not confirmed. Check the vault first.")}
            else state.update {it.copy(note=Note(path,n.text,v),loading=false,notice=if(preview)"Saved in preview" else "Saved to Obsidian",
                paths=(listOf(path)+it.paths).distinct(),missing=false)}
        }
    }
}
