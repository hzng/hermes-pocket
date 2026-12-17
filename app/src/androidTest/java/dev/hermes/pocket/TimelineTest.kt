package dev.hermes.pocket

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class TimelineTest {
    private val app=ApplicationProvider.getApplicationContext<Application>()
    private val original=List(128){i->Turn("session-${i/32}","Trip $i",id="id-$i",
        phase=if(i==17)Phase.Failed else Phase.Done,answer="Kyoto 🗺 $i",tools=listOf("search"))}
    private val archive=mutableListOf<String>()
    private var loseAck=false
    private var corrupt=false
    private var writes=0
    private fun respond(method:String,p:JSONObject):JSONObject{
        assertEquals("plugin.pocketnotes.history",method)
        assertEquals("active",p.getString("session_id"))
        assertEquals(36,p.getString("stream").length)
        val start=p.optInt("start")-1
        val count=when(p.str("op")){
            "check"->return obj("schema" to 1,"last" to archive.size)
            "verify"->p.getInt("count")
            "append"->{
                assertEquals(archive.size,start)
                writes++
                archive.addAll(p.strings("rows"))
                if(loseAck){loseAck=false;error("dropped reply")}
                p.strings("rows").size
            }
            "older"->{
                val key=p.str("anchor")
                val end=archive.indexOfFirst{Turn.decode(it).id==key}+if(p.getBoolean("inclusive"))1 else 0
                val low=maxOf(0,end-20)
                return obj("rows" to JSONArray(archive.subList(low,end)),"more" to (low>0),"anchor" to key)
            }
            else->error("unexpected")
        }
        return obj("start" to start+1,"hashes" to JSONArray(archive.subList(start,start+count).map{
            if(corrupt)"bad digest" else hashText(it)
        }))
    }

    private fun count(db:Store)=db.readableDatabase.rawQuery("SELECT count(*) FROM turns",null).use{
        it.moveToFirst()
        it.getInt(0)
    }
    private fun fixture(block:suspend (String,Store,Timeline)->Unit)=runBlocking {
        val file="timeline-${newId()}.db"
        app.openOrCreateDatabase(file,Context.MODE_PRIVATE,null).use { db ->
            db.execSQL("CREATE TABLE turns(id TEXT UNIQUE NOT NULL, body TEXT NOT NULL)")
            db.execSQL("CREATE TABLE prefs(k TEXT PRIMARY KEY, v TEXT NOT NULL)")
            db.execSQL("INSERT INTO prefs VALUES('session','active')")
            db.beginTransaction()
            try{
                for(t in original)db.execSQL("INSERT INTO turns VALUES(?,?)",arrayOf(t.id,t.encode()))
                db.version=1
                db.setTransactionSuccessful()
            }finally{db.endTransaction()}
        }
        val db=Store(app,file)
        try{
            assertEquals("active",db["session"])
            assertEquals(128,count(db))
            assertEquals(original.takeLast(50),db.history())
            block(file,db,Timeline(db,::respond))
        }finally{db.close();app.deleteDatabase(file)}
    }

    @Test fun upgradeDisconnectAndScrollThroughEverySession()=fixture {file,db,timeline ->
        loseAck=true
        assertTrue(runCatching {timeline.sync("active")}.isFailure)
        assertEquals(128,count(db))
        assertEquals(20,archive.size)
        db.close()
        Store(app,file).use { fresh ->
            val next=Timeline(fresh,::respond)
            assertTrue(next.sync("active"))
            assertEquals(50,count(fresh))
            assertEquals(7,writes)
            assertEquals(original,archive.map(Turn::decode))
            var page=fresh.recent()
            var all=page.turns
            while(page.more){
                page=next.older("active",all.first())
                all=page.turns+all
            }
            assertEquals(original,all)
            assertEquals(50,count(fresh))
            assertTrue(next.sync("active"))
            assertEquals(7,writes)
        }
    }
    @Test fun badChecksumKeepsAllRowsAndSupportsLocalPaging()=fixture {_,db,timeline ->
        corrupt=true
        assertTrue(runCatching{timeline.sync("active")}.isFailure)
        assertEquals(128,count(db))
        assertEquals(original.dropLast(50).takeLast(20),timeline.older("active",db.history().first()).turns)
        corrupt=false
        assertTrue(timeline.sync("active"))
        assertEquals(50,count(db))
        archive.clear()
        db.put(Turn("new","test",answer="done",phase=Phase.Done))
        assertTrue(runCatching{timeline.sync("active")}.isFailure)
        assertEquals(51,count(db))
    }
    @Test fun oddBoundaryAndPendingRequestSurvive()=fixture {_,db,timeline ->
        val pending=Turn("active","check trip")
        db.put(pending)
        assertTrue(timeline.sync("active"))
        assertEquals(128,archive.size)
        assertEquals(pending,db.history().last())
        assertEquals(100,db.history().sumOf{it.messages})
        assertEquals("",db.history().first().question)
        assertEquals(original[78],timeline.older("active",db.history().first()).turns.last())
        db.put(pending.copy(answer="complete",phase=Phase.Done))
        assertTrue(timeline.sync("active"))
        assertEquals(129,archive.size)
        assertEquals(50,count(db))
        assertEquals(100,db.history().sumOf{it.messages})
        assertEquals(original[79],db.history().first())
    }
}
