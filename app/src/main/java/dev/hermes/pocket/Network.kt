package dev.hermes.pocket

import android.util.Base64
import okhttp3.*
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.*
import java.security.*
import java.util.concurrent.TimeUnit

fun origin(raw:String):String {
    val uri=raw.trim().toHttpUrl()
    require(uri.isHttps && uri.username.isEmpty() && uri.password.isEmpty() &&
        uri.encodedPath=="/" && uri.query==null && uri.fragment==null)
    return uri.toString().removeSuffix("/")
}
class Status(val code:Int):IOException()
class Network(private val db:Store, val client:OkHttpClient=OkHttpClient.Builder()
    .followRedirects(false).retryOnConnectionFailure(false)
    .pingInterval(15,TimeUnit.SECONDS).callTimeout(30,TimeUnit.SECONDS).build()) {
    private fun post(path:String, data:JSONObject) = Request.Builder().url(path)
        .post(data.toString().toRequestBody("application/json".toMediaType()))
    private fun execute(builder:Request.Builder):JSONObject = client.newCall(builder.build()).execute().use {
        if(!it.isSuccessful) throw Status(it.code)
        val body=it.body!!.string().trimStart()
        if(body.startsWith("[")) obj("items" to org.json.JSONArray(body)) else JSONObject(body)
    }
    fun api(path:String, ticket:Boolean=false):JSONObject {
        val host=db["host"]
        val token=db.login()
        fun request(t:JSONObject):JSONObject {
            val req=Request.Builder().url(host+path).header("Authorization","Bearer "+t.getString("access_token"))
            if(ticket) req.post(ByteArray(0).toRequestBody())
            return execute(req)
        }
        return try { request(token) } catch(e:Status) {
            if(e.code!=401 || token.str("refresh_token").isEmpty()) throw e
            val fresh=execute(post("$host/auth/native/refresh",obj("refresh_token" to token.str("refresh_token"),"provider" to token.str("provider"))))
            db.seal(host,fresh)
            request(fresh)
        }
    }
    fun socket(listener:WebSocketListener):WebSocket {
        val profile=db["profile"]
        val scope=if(profile.isBlank()) "" else "&profile="+URLEncoder.encode(profile,"UTF-8")
        val ticket=api("/api/webapp/socket-ticket?socket=gateway$scope",true).getString("ticket")
        val req=Request.Builder().url(db["host"]+"/api/ws")
            .header("Sec-WebSocket-Protocol","hermes-gateway-v1, hermes-gateway-ticket.$ticket").build()
        return client.newWebSocket(req,listener)
    }
    private fun b64(bytes:ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP or Base64.NO_PADDING or Base64.URL_SAFE)
    fun signIn(host:String, socket:ServerSocket, browser:(String)->Unit):JSONObject {
        val verifier=b64(ByteArray(48).also { SecureRandom().nextBytes(it) })
        val state=newId()
        val challenge=b64(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))
        val local="http://127.0.0.1:${socket.localPort}"
        val url="$host/auth/native/authorize".toHttpUrl().newBuilder()
            .addQueryParameter("provider","basic").addQueryParameter("state",state)
            .addQueryParameter("code_challenge",challenge).addQueryParameter("code_challenge_method","S256")
            .addQueryParameter("redirect_uri","$local/callback").build()
        browser(url.toString())
        val until=System.nanoTime()+180_000_000_000L
        while(System.nanoTime()<until) {
            socket.soTimeout=((until-System.nanoTime())/1_000_000L).toInt().coerceAtLeast(1)
            val code=socket.accept().use { peer ->
                peer.soTimeout=3500
                val reader=peer.getInputStream().bufferedReader()
                val first=reader.readLine().orEmpty()
                // Consume the browser's headers before closing the loopback socket.
                var remaining=32768
                while(remaining>0) {
                    val line=reader.readLine() ?: break
                    if(line.isEmpty()) break
                    remaining-=line.length+2
                }
                val path=first.substringAfter("GET ","").substringBefore(" ")
                val callback=(local+path).toHttpUrlOrNull()
                val code=callback?.takeIf { it.encodedPath=="/callback" && it.queryParameter("state")==state }?.queryParameter("code")
                val status=if(code.isNullOrBlank()) "400 Bad Request" else "200 OK"
                val message=if(code.isNullOrBlank()) "Invalid callback." else "Return to Hermes Pocket to finish connecting."
                peer.getOutputStream().write(("HTTP/1.1 $status\r\nContent-Type: text/plain\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n$message").toByteArray())
                code
            }
            if(!code.isNullOrEmpty()) return execute(post("$host/auth/native/token",obj("code" to code,"code_verifier" to verifier)))
        }
        throw SocketTimeoutException()
    }
}
