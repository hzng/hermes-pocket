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
// Hermes exposes this small, unauthenticated list on the Webapp sign-in gate.
// Never negotiate a password provider over an Internet tunnel.
enum class Route { Internet, Private }
class PairingProblem(val explanation:String, cause:Throwable?=null): IOException(explanation,cause)
fun selectLogin(route:Route, providers:JSONObject, pinned:String=""):String {
    val listed=providers.rows("providers")
    val ids=listed.map { it.str("name") }
    if(route==Route.Internet && listed.any { it.str("name")=="basic" || it.optBoolean("supports_password") })
        throw PairingProblem("This host offers password sign-in. Keep it private or disable passwords on the Pi before exposing it.")
    val choices=if(route==Route.Internet) listOf("nous","self-hosted") else listOf("basic","nous","self-hosted")
    if(pinned.isNotBlank() && (pinned !in ids || pinned !in choices))
        throw PairingProblem("The original sign-in provider isn’t available on this gateway.")
    return pinned.ifBlank { choices.firstOrNull { it in ids }
        ?: throw PairingProblem(if(route==Route.Internet) "Enable Nous or owner-only OIDC on the gateway first."
            else "Enable Hermes Webapp sign-in on the Pi first.") }
}

fun pairingOrigin(raw:String,route:Route):String {
    val url=origin(raw)
    val h=url.toHttpUrl().host.trimEnd('.')
    if(h=="localhost" || h.endsWith(".localhost") || h=="::1" || h=="0.0.0.0" || h.startsWith("127."))
        throw PairingProblem("That address points to this phone. Enter the Pi’s HTTPS address.")
    if(route==Route.Internet && (h.endsWith(".local") || h.endsWith(".ts.net") ||
        Regex("""(?:10|192\.168|172\.(?:1[6-9]|2\d|3[01]))\.[\d.]+""").matches(h)))
        throw PairingProblem("This looks like a private address. Choose Private or enter your tunnel’s HTTPS address.")
    return url
}
class Status(val code:Int, val stage:String, val invalidHost:Boolean=false):IOException()
private fun stageFor(path:String)=when(path){
    "/api/health" -> "Gateway health check"
    "/api/auth/ws-ticket" -> "Chat ticket request"
    "/auth/native/refresh" -> "Sign-in refresh"
    "/api/skills", "/api/skills/content" -> "Skills request"
    else -> "Gateway request"
}
class Network(private val db:Store, val client:OkHttpClient=OkHttpClient.Builder()
    .followRedirects(false).retryOnConnectionFailure(false)
    .pingInterval(15,TimeUnit.SECONDS).callTimeout(30,TimeUnit.SECONDS).build()) {
    private fun post(path:String, data:JSONObject) = Request.Builder().url(path)
        .post(data.toString().toRequestBody("application/json".toMediaType()))
    private fun execute(builder:Request.Builder, transport:OkHttpClient=client):JSONObject = transport.newCall(builder.build()).execute().use {
        if(!it.isSuccessful) {
            // Never display response bodies, headers, query strings or one-time credentials.
            val hostError=it.code==400 && runCatching {
                JSONObject(it.peekBody(1024).string()).optString("detail").startsWith("Invalid Host header")
            }.getOrDefault(false)
            throw Status(it.code,stageFor(it.request.url.encodedPath),hostError)
        }
        val body=it.body!!.string().trimStart()
        if(body.startsWith("[")) obj("items" to org.json.JSONArray(body)) else JSONObject(body)
    }
    fun health()=execute(Request.Builder().url(db["host"]+"/api/health"))
    fun api(path:String,put:JSONObject?=null,assignment:JSONObject?=null):JSONObject {
        val host=db["host"]
        val token=db.login()
        fun request(t:JSONObject):JSONObject {
            val req=Request.Builder().url(host+path).header("Authorization","Bearer "+t.getString("access_token"))
            if(path=="/api/auth/ws-ticket") req.post(ByteArray(0).toRequestBody())
            if(put!=null) req.put(put.toString().toRequestBody("application/json".toMediaType()))
            if(assignment!=null){
                require(path=="/api/model/set")
                req.post(assignment.toString().toRequestBody("application/json".toMediaType()))
            }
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
        // Same native bearer flow as Desktop. runtime.describe checks the saved
        // profile before Pocket opens, resumes, or writes to any session.
        val ticket=api("/api/auth/ws-ticket").str("ticket")
        if(ticket.isBlank()) throw PairingProblem("The gateway returned an empty chat ticket.")
        val req=Request.Builder().url(db["host"]+"/api/ws")
            .header("Sec-WebSocket-Protocol","hermes-gateway-v1, hermes-gateway-ticket.$ticket").build()
        return client.newWebSocket(req,listener)
    }
    private fun b64(bytes:ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP or Base64.NO_PADDING or Base64.URL_SAFE)
    suspend fun signIn(host:String, socket:ServerSocket, route:Route, pinned:String,
                       beforeExchange:suspend ()->Unit={}, browser:(String)->Unit):JSONObject {
        val providers=execute(Request.Builder().url("$host/api/auth/providers"))
        val provider=selectLogin(route,providers,pinned)
        if(socket.isClosed) throw SocketException("Sign-in cancelled")
        val verifier=b64(ByteArray(48).also { SecureRandom().nextBytes(it) })
        val state=newId()
        val challenge=b64(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))
        val local="http://127.0.0.1:${socket.localPort}"
        val url="$host/auth/native/authorize".toHttpUrl().newBuilder()
            .addQueryParameter("provider",provider).addQueryParameter("state",state)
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
                val message=if(code.isNullOrBlank()) "Invalid callback." else
                    "Switch back to Hermes Pocket now using Android Recent apps. Keep Pocket open until you see Connected. You can close this tab."
                // The browser may close this tab as soon as the redirect arrives.
                // A broken response pipe must not discard a validated callback.
                try {
                    peer.getOutputStream().write(("HTTP/1.1 $status\r\nContent-Type: text/plain\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nConnection: close\r\n\r\n$message").toByteArray())
                } catch(_:IOException) { /* only the browser notice was lost */ }
                code
            }
            if(!code.isNullOrBlank()) {
                socket.close()
                beforeExchange()
                // Never reuse the discovery connection across the browser round trip.
                // Hermes consumes each code once, even on a failed redemption.
                val fresh=client.newBuilder().connectionPool(ConnectionPool(1,5,TimeUnit.SECONDS))
                    .followRedirects(false).retryOnConnectionFailure(false).callTimeout(25,TimeUnit.SECONDS).build()
                val credentials=try {
                    execute(post("$host/auth/native/token",obj("code" to code,"code_verifier" to verifier)),fresh)
                } catch(e:Status) {
                    throw PairingProblem(when(e.code){
                        400 -> "Sign-in code expired or was rejected. Start a new sign-in in Pocket."
                        else -> "Code exchange returned HTTP ${e.code}. Check the gateway’s native sign-in route."
                    })
                } catch(_:javax.net.ssl.SSLException){
                    throw PairingProblem("Couldn’t verify HTTPS when completing sign-in. Check the gateway certificate.")
                } catch(e:IOException){
                    val hint=if(route==Route.Private) "Check Tailscale or Wi-Fi" else "Check your tunnel"
                    val issue=when(e) {
                        is UnknownHostException -> "couldn’t resolve the gateway address"
                        is ConnectException -> "couldn’t open a new connection"
                        is java.io.InterruptedIOException -> "timed out contacting the gateway"
                        else -> "lost contact with the gateway"
                    }
                    throw PairingProblem("Pocket received the code but $issue. $hint and start a new sign-in.",e)
                } catch(_:org.json.JSONException) {
                    throw PairingProblem("Code exchange returned an unreadable response. Check the gateway address.")
                }
                if(credentials.str("provider")!=provider) throw PairingProblem("The gateway returned a different sign-in provider.")
                if(credentials.str("access_token").isBlank() || credentials.str("user_id").isBlank())
                    throw PairingProblem("The gateway returned an incomplete sign-in. Check the Webapp configuration.")
                return credentials
            }
        }
        throw SocketTimeoutException()
    }
}
