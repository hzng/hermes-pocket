package dev.hermes.pocket

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONObject

data class Note(val path:String="", val text:String="", val version:String="",val dirty:Boolean=false)
data class Vault(val name:String="",val paths:List<String> = emptyList(),val more:Boolean=false,
                 val note:Note?=null,val loading:Boolean=false,val problem:String="",
                 val conflict:Boolean=false,val missing:Boolean=false,val notice:String="")

internal fun vaultError(reason:String)=when(reason){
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
    private val samples=mutableMapOf("Travel/Kyoto.md" to "# Kyoto\n\n- Fushimi Inari before breakfast\n- Nishiki Market at noon")
    var preview=false
    fun reset(){ serial++; state.value=Vault(); preview=false }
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
        if(!preview){request(p,callback);return}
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
        val existing=if(next)old.paths else emptyList()
        call(obj("op" to "list","offset" to existing.size)){r ->
            state.update { it.copy(name=r.str("vault"),paths=(existing+r.strings("paths")).distinct(),
                more=r.optBoolean("more"),loading=false,missing=false) }
        }
    }
    fun read(path:String){
        call(obj("op" to "read","path" to path)){r ->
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
            val v=r.str("version")
            if(v.isBlank()) state.update{it.copy(loading=false,problem="Save not confirmed. Check the vault first.")}
            else state.update {it.copy(note=Note(path,n.text,v),loading=false,notice=if(preview)"Saved in preview" else "Saved to Obsidian",
                paths=(listOf(path)+it.paths).distinct(),missing=false)}
        }
    }
}
