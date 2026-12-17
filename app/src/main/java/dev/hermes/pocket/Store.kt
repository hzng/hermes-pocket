package dev.hermes.pocket

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.*
import android.security.keystore.*
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.*
import javax.crypto.spec.GCMParameterSpec

// Only the IO dispatcher owns the database. One row is one visible exchange.
// The pre-send row commits before WebSocket.send. No backup or host secrets.
class Store(ctx:Context,name:String="pocket.db"):SQLiteOpenHelper(ctx,name,null,2) {
    internal val assets=ctx.applicationContext.assets
    private fun createTurns(db:SQLiteDatabase){
        db.execSQL("CREATE TABLE turns(pos INTEGER PRIMARY KEY, id TEXT UNIQUE NOT NULL, body TEXT NOT NULL)")
    }
    override fun onCreate(db:SQLiteDatabase) {
        createTurns(db)
        db.execSQL("CREATE TABLE prefs(k TEXT PRIMARY KEY, v TEXT NOT NULL)")
    }
    override fun onUpgrade(db:SQLiteDatabase,oldVersion:Int,newVersion:Int){
        // SQLiteOpenHelper wraps this in one transaction. Preserve the original
        // bytes and order, assigning gapless positions that survive VACUUM.
        db.execSQL("ALTER TABLE turns RENAME TO legacy_turns")
        createTurns(db)
        db.execSQL("INSERT INTO turns(id,body) SELECT id,body FROM legacy_turns ORDER BY rowid")
        db.execSQL("DROP TABLE legacy_turns")
        db.execSQL("INSERT OR REPLACE INTO prefs VALUES('history.compact','yes')")
    }
    operator fun get(key:String):String = readableDatabase.rawQuery("SELECT v FROM prefs WHERE k=?", arrayOf(key)).use {
        if(it.moveToFirst()) it.getString(0) else ""
    }
    operator fun set(key:String,value:String) {
        writableDatabase.execSQL("INSERT OR REPLACE INTO prefs VALUES(?,?)",arrayOf(key,value))
    }
    fun history()=recent().turns
    fun put(t:Turn){
        val row=ContentValues().apply { put("id",t.id); put("body",t.encode()) }
        val db=writableDatabase
        if(db.update("turns",row,"id=?",arrayOf(t.id))==0) db.insertOrThrow("turns",null,row)
    }
    // Chunk larger libraries below Android's CursorWindow row size. Keep a
    // pending backup and the approved format in the same SQLite transaction.
    fun saveLibrary(data:String) {
        val db=writableDatabase
        db.beginTransaction()
        try {
            val oldCount=this["library.count"].toIntOrNull() ?: 0
            val chunks=data.codePointChunks()
            chunks.forEachIndexed { i,chunk -> this["library.$i"]=chunk }
            for(i in chunks.size until oldCount) db.delete("prefs","k=?",arrayOf("library.$i"))
            this["library.count"]=chunks.size.toString()
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    private fun String.codePointChunks()=buildList<String>{
        var start=0
        while(start<this@codePointChunks.length){
            var end=minOf(start+100000,this@codePointChunks.length)
            if(this@codePointChunks[end-1].isHighSurrogate() && end<this@codePointChunks.length) end--
            add(this@codePointChunks.substring(start,end))
            start=end
        }
    }
    fun library():String = (0 until (this["library.count"].toIntOrNull() ?: 0))
        .joinToString(""){ this["library.$it"] }
    fun reset() {
        writableDatabase.beginTransaction()
        try {
            writableDatabase.delete("turns",null,null)
            writableDatabase.delete("prefs",null,null)
            writableDatabase.setTransactionSuccessful()
        } finally { writableDatabase.endTransaction() }
    }

    private val key by lazy {
        val ks=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        ks.getKey("pocket",null) as? SecretKey ?: KeyGenerator.getInstance("AES","AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder("pocket",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build())
            generateKey()
        }
    }
    fun seal(host:String,data:JSONObject,route:Route?=null){
        require(data.str("access_token").isNotEmpty() && data.str("user_id").isNotBlank())
        val previous=this["account"]
        require(previous.isEmpty() || previous==data.str("user_id") && host==this["host"])
        val provider=data.str("provider")
        require(this["provider"].let { it.isEmpty() || it==provider })
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,key)
        cipher.updateAAD(host.toByteArray())
        val bytes=cipher.iv+cipher.doFinal(data.toString().toByteArray())
        writableDatabase.beginTransaction()
        try {
            this["account"]=data.str("user_id")
            this["host"]=host
            this["provider"]=provider
            if(route!=null) this["route"]=route.name
            this["login"]=Base64.encodeToString(bytes,Base64.NO_WRAP)
            writableDatabase.setTransactionSuccessful()
        } finally { writableDatabase.endTransaction() }
    }
    fun login():JSONObject {
        val bytes=Base64.decode(this["login"],Base64.NO_WRAP)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,key,GCMParameterSpec(128,bytes,0,12))
        cipher.updateAAD(this["host"].toByteArray())
        return JSONObject(String(cipher.doFinal(bytes,12,bytes.size-12)))
    }
}
