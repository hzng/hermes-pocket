package dev.hermes.pocket

import kotlinx.coroutines.yield
import org.json.JSONArray
import org.json.JSONObject

internal const val CACHE_MESSAGES=100
internal data class HistoryPage(val turns:List<Turn>,val more:Boolean)
internal val Turn.messages get()=(if(question.isNotEmpty())1 else 0)+(if(answer.isNotEmpty())1 else 0)

internal fun recentPage(descending:Sequence<Turn>,moreOnPi:Boolean=false):HistoryPage{
    val rows=mutableListOf<Turn>()
    var left=CACHE_MESSAGES
    var more=moreOnPi
    for(t in descending){
        if(left==0){more=true;break}
        if(t.messages>left){
            rows+=t.copy(question="")
            more=true
            break
        }
        rows+=t
        left-=t.messages
    }
    return HistoryPage(rows.asReversed(),more)
}

internal fun Store.recent()=readableDatabase.rawQuery(
    "SELECT pos,body FROM turns ORDER BY pos DESC LIMIT 101",null).use { c ->
    val recent=recentPage(sequence {while(c.moveToNext()) yield(Turn.decode(c.getString(1)))})
    val prior=c.count>0 && c.moveToLast() && (c.getLong(0)>1 || recent.turns.firstOrNull()?.question=="")
    recent.copy(more=recent.more || prior)
}

private val Store.stream get()=this["history.stream"].ifBlank {newId().also {this["history.stream"]=it}}
private val Store.committed get()=this["history.through"].toLongOrNull() ?: 0L

private fun Store.batch(start:Long):List<String>{
    val rows=mutableListOf<String>()
    var size=0
    readableDatabase.rawQuery("SELECT pos,body FROM turns WHERE pos>=? ORDER BY pos LIMIT 20",
        arrayOf(start.toString())).use {c ->
        while(c.moveToNext()){
            check(c.getLong(0)==start+rows.size)
            val body=c.getString(1)
            if(Turn.decode(body).busy)break
            size+=body.toByteArray().size
            if(rows.isNotEmpty() && size>192*1024)break
            rows+=body
        }
    }
    return rows
}

private fun Store.commitBatch(start:Long,rows:List<String>){
    val db=writableDatabase
    db.beginTransaction()
    try{
        check(committed+1==start)
        db.rawQuery("SELECT body FROM turns WHERE pos>=? ORDER BY pos LIMIT ?",
            arrayOf(start.toString(),rows.size.toString())).use {c ->
            for(body in rows)check(c.moveToNext() && body==c.getString(0))
        }
        this["history.through"]=(start+rows.size-1).toString()
        this["history.digest"]=hashText(rows.last())
        db.setTransactionSuccessful()
    }finally{db.endTransaction()}
}

// Never trim a partially migrated timeline. A single pending request remains
// durable until its terminal result arrives, even while the app is offline.
private fun Store.trimConfirmed():Boolean{
    val db=writableDatabase
    val through=committed
    val page=recent()
    val first=page.turns.firstOrNull() ?: return true
    val latest=page.turns.last()
    val max=db.rawQuery("SELECT MAX(pos) FROM turns",null).use {it.moveToFirst();it.getLong(0)}
    if(max>through && !(max==through+1 && latest.busy)) return false
    val low=max-page.turns.size+1
    db.beginTransaction()
    try{
        check(low<=through+1)
        db.delete("turns","pos<? AND pos<=?",arrayOf(low.toString(),through.toString()))
        if(first.question.isEmpty() && low<=through){
            db.execSQL("UPDATE turns SET body=? WHERE pos=? AND id=?",arrayOf(first.encode(),low,first.id))
        }
        db.setTransactionSuccessful()
    }finally{db.endTransaction()}
    if(this["history.compact"]=="yes"){
        // Reclaim the old database's unused pages once after a migration.
        runCatching{db.execSQL("VACUUM");this["history.compact"]=""}
    }
    return true
}

internal class Timeline(private val db:Store,private val call:suspend (String,JSONObject)->JSONObject){
    private suspend fun rpc(session:String,op:String,vararg args:Pair<String,Any?>):JSONObject {
        val response=call("plugin.pocketnotes.history",obj("session_id" to session,"op" to op,"stream" to db.stream,*args))
        check(!response.has("error"))
        return response
    }
    suspend fun sync(session:String,progress:(Long)->Unit={}):Boolean{
        val check=rpc(session,"check")
        require(check.getInt("schema")==1)
        var host=check.getLong("last")
        var pos=db.committed
        require(host>=pos)
        if(pos>0){
            val prior=rpc(session,"verify","start" to pos,"count" to 1)
            require(prior.getLong("start")==pos && prior.strings("hashes")==listOf(db["history.digest"]))
        }
        while(true){
            val start=pos+1
            val batch=db.batch(start)
            if(batch.isEmpty()){
                check(host==pos)
                return db.trimConfirmed()
            }
            val rows=if(host>=start)batch.take(minOf(host-pos,batch.size.toLong()).toInt()) else batch
            val hashes=rows.map(::hashText)
            val result=if(start<=host)rpc(session,"verify","start" to start,"count" to rows.size)
                else rpc(session,"append","start" to start,"rows" to JSONArray(rows))
            check(result.getLong("start")==start && result.strings("hashes")==hashes)
            db.commitBatch(start,rows)
            pos+=rows.size
            host=maxOf(host,pos)
            progress(pos)
            yield()
        }
    }

    suspend fun older(session:String,first:Turn):HistoryPage{
        val inclusive=first.question.isEmpty()
        // Before setup or during migration the unverified originals stay readable.
        val local=mutableListOf<Turn>()
        var oldest=0L
        db.readableDatabase.rawQuery("SELECT pos,body FROM turns WHERE pos "+
            (if(inclusive)"<=" else "<")+" (SELECT pos FROM turns WHERE id=?) ORDER BY pos DESC LIMIT 20",
            arrayOf(first.id)).use{ c ->
            while(c.moveToNext()){
                oldest=c.getLong(0)
                val row=Turn.decode(c.getString(1))
                if(row.question.isEmpty() && row.id==first.id)break
                local+=row
            }
        }
        if(local.isNotEmpty())return HistoryPage(local.asReversed(),oldest>1 || local.last().question.isEmpty())
        val response=rpc(session,"older","anchor" to first.id,"inclusive" to inclusive)
        check(response.getString("anchor")==first.id)
        val rows=response.strings("rows").map(Turn::decode)
        check(rows.size in 1..20 && rows.none {it.busy} && rows.distinctBy{it.id}.size==rows.size)
        if(inclusive)check(rows.last().id==first.id && rows.last().answer==first.answer && rows.last().question.isNotEmpty())
        else check(rows.none{it.id==first.id})
        return HistoryPage(rows,response.getBoolean("more"))
    }
}
