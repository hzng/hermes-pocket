package dev.hermes.pocket

import android.app.Application
import android.content.ContentValues
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import okhttp3.*
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import android.util.Base64
import okhttp3.HttpUrl.Companion.toHttpUrl

@RunWith(AndroidJUnit4::class)
class GatewayTest {
    @Test fun cronUsesCurrentProfileAndNativeAuthentication(){
        val app=ApplicationProvider.getApplicationContext<Application>()
        val file="cron-${newId()}.db"
        val db=Store(app,file)
        val cert=HeldCertificate.Builder().addSubjectAlternativeName("localhost").build()
        val tls=HandshakeCertificates.Builder().heldCertificate(cert).build()
        val trust=HandshakeCertificates.Builder().addTrustedCertificate(cert.certificate).build()
        val http=OkHttpClient.Builder().sslSocketFactory(trust.sslSocketFactory(),trust.trustManager)
            .retryOnConnectionFailure(false).build()
        val server=MockWebServer()
        server.useHttps(tls.sslSocketFactory(),false)
        try{
            val host=server.url("/").toString().removeSuffix("/")
            val profile="/home/test/.hermes/profiles/travel"
            db.seal(host,obj("user_id" to "test","access_token" to "fake"))
            db["profile"]=profile
            val network=Network(db,http)
            val client=CronClient(profile){path,body -> network.cron(host,profile,path,body)}
            val spec=starterJobs("UTC").first()
            val job=spec.payload().put("id","one")
            for(reply in listOf("[]",job.toString(),JSONArray().put(job).toString(),
                """{"runs":[{"id":"local-1","ended_at":123}]}""",
                """{"profile":"travel","messages":[{"role":"assistant","content":"The summary"}]}""")){
                server.enqueue(MockResponse().setBody(reply))
            }
            assertEquals(1,client.add(listOf(spec)))
            assertEquals("The summary",client.answer(client.runs(client.jobs().single()).single()))
            repeat(5){ i ->
                val request=server.takeRequest()
                assertEquals("Bearer fake",request.getHeader("Authorization"))
                assertEquals("travel",request.requestUrl!!.queryParameter("profile"))
                assertEquals(if(i==1)"POST" else "GET",request.method)
                if(i==1)assertEquals("local",JSONObject(request.body.readUtf8()).str("deliver"))
            }
            db["profile"]="default"
            assertTrue(runCatching{client.jobs()}.isFailure)
            assertEquals(5,server.requestCount)
        }finally{
            server.shutdown()
            db.close()
            app.deleteDatabase(file)
        }
    }
    @Test fun workspaceUsesSeparateSourcesAndNeverAutosends() = scenario(false,features=true)
    @Test fun optimizerUsesDedicatedSocketSessionAndWaitsForApproval() = scenario(false,optimizer=true)
    @Test fun chatPagesThroughAuthenticatedSocketWithoutResubmitting() = scenario(false,history=true)
    @Test fun approvalNotificationOpensWithoutPromptDetails() {
        val app=ApplicationProvider.getApplicationContext<Application>()
        org.junit.Assume.assumeTrue(TurnWatch.allowed(app))
        val manager=app.getSystemService(android.app.NotificationManager::class.java)
        // The animated sign-in scene continuously schedules frames. Observe resume
        // directly instead of waiting for the whole main queue to become idle.
        val instrument=androidx.test.platform.app.InstrumentationRegistry.getInstrumentation()
        val monitor=instrument.addMonitor(MainActivity::class.java.name,null,false)
        app.startActivity(android.content.Intent(app,MainActivity::class.java)
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        val activity=instrument.waitForMonitorWithTimeout(monitor,10000) ?: error("No activity")
        runBlocking {
            try {
                withTimeout(10000) { while(!withContext(Dispatchers.Main){activity.hasWindowFocus()}) delay(100) }
                assertTrue(TurnWatch.begin(activity))
                TurnWatch.display("approval")
                val notice=withTimeout(5000) {
                    while(manager.activeNotifications.none {it.id==42}) delay(100)
                    manager.activeNotifications.first {it.id==42}.notification
                }
                assertEquals("Hermes needs approval",notice.extras.getString(android.app.Notification.EXTRA_TITLE))
                assertEquals("Open Pocket to review this request",notice.extras.getString(android.app.Notification.EXTRA_TEXT))
                assertNotNull(notice.contentIntent)
            } finally {
                TurnWatch.end()
                withContext(Dispatchers.Main){activity.finish()}
            }
        }
    }
    @Test fun droppedAckWhileToolRuns() = scenario(true)
    @Test fun lockedAfterAckAndReplayGap() = scenario(false)
    @Test fun ambiguousGapIsReadOnlyEvenAfterCheckAgain() = scenario(true,true)

    @Test fun nativeSignInVerifiesStateAndProofKey()=loginThrough(Route.Private,"basic")
    @Test fun tunnelSignInWithNous()=loginThrough(Route.Internet,"nous")
    @Test fun tunnelSignInWithOidc()=loginThrough(Route.Internet,"self-hosted")
    @Test fun networkHandoffWhileRunning()=scenario(false,handoff=true)
    @Test fun browserReturnConnectsOnce()=scenario(false,login=Login.Return)
    @Test fun cancelBeforeReturnDoesNotRedeem()=scenario(false,login=Login.Cancel)
    @Test fun expiredCodeShowsRecoveryWithoutRetry()=scenario(false,login=Login.Expired)
    @Test fun healthRefusalNamesStage()=scenario(false,refusal="/api/health")
    @Test fun chatTicketRefusalNamesStage()=scenario(false,refusal="/api/auth/ws-ticket")
    @Test fun upgradeRefusalNamesStage()=scenario(false,refusal="/api/ws")
    @Test fun explicitInvalidParamsIsNotAnAmbiguousSend()=scenario(false,refusal="prompt.submit")
    @Test fun imageLostAckResumesWithoutReuploadOrDuplicate()=scenario(true,photos=true)
    @Test fun failedImageUploadKeepsSelectionAndNeverSendsText()=scenario(false,photos=true,refusal=IMAGE_UPLOAD)
    @Test fun documentBatchUsesHermesFileReferencesWithoutResubmitting(){
        assumeTrue(Build.VERSION.SDK_INT>=29)
        scenario(true,documents=true)
    }
    @Test fun failedDocumentUploadKeepsDraftAndNeverSubmits(){
        assumeTrue(Build.VERSION.SDK_INT>=29)
        scenario(false,documents=true,refusal=FILE_UPLOAD)
    }
    @Test fun museEmberMaxWithEmptyCatalogCanChangeAndRefresh()=scenario(false,reasoning=true,muse=true)
    @Test fun reasoningChangeIsSessionScoped()=scenario(false,reasoning=true)
    @Test fun oldInvalidSendCanBeSetAsideWithoutSubmitting()=scenario(false,legacyRetry=false)
    @Test fun oldInvalidSendReusesOriginalRequestOnlyWhenAsked()=scenario(false,legacyRetry=true)
    private enum class Login { Return, Cancel, Expired }

    private fun loginThrough(route:Route,provider:String)=runBlocking<Unit>{
        val app=ApplicationProvider.getApplicationContext<Application>()
        val db=Store(app,"pkce-test.db")
        val cert=HeldCertificate.Builder().addSubjectAlternativeName("localhost").build()
        val tls=HandshakeCertificates.Builder().heldCertificate(cert).build()
        val trust=HandshakeCertificates.Builder().addTrustedCertificate(cert.certificate).build()
        val client=OkHttpClient.Builder().sslSocketFactory(trust.sslSocketFactory(),trust.trustManager).build()
        val server=MockWebServer()
        server.useHttps(tls.sslSocketFactory(),false)
        server.enqueue(MockResponse().setBody(obj("providers" to JSONArray().put(obj("name" to provider,
            "supports_password" to (provider=="basic")))).toString()))
        server.enqueue(MockResponse().setBody(obj("provider" to provider,"user_id" to "mock","access_token" to "fake").toString()))
        server.start()
        try {
            val host=server.url("/").toString().removeSuffix("/")
            var challenge=""
            val token=ServerSocket(0,4,InetAddress.getByName("127.0.0.1")).use { callback ->
                Network(db,client).signIn(host,callback,route,""){ address ->
                    val url=address.toHttpUrl()
                    assertEquals("/auth/native/authorize",url.encodedPath)
                    assertEquals("S256",url.queryParameter("code_challenge_method"))
                    assertEquals(provider,url.queryParameter("provider"))
                    challenge=url.queryParameter("code_challenge")!!
                    val local=url.queryParameter("redirect_uri")!!.toHttpUrl()
                    assertEquals("127.0.0.1",local.host)
                    for(state in listOf("incorrect",url.queryParameter("state")!!)){
                        val socket=Socket(local.host,local.port)
                        val code=if(state=="incorrect") "must-ignore" else "right-code"
                        socket.getOutputStream().write(("GET /callback?state=$state&code=$code HTTP/1.1\r\nHost: 127.0.0.1:${local.port}\r\n\r\n").toByteArray())
                        kotlin.concurrent.thread { socket.use { it.getInputStream().readBytes() } }
                    }
                }
            }
            val check=server.takeRequest()
            assertEquals("/api/auth/providers",check.path)
            assertNull(check.getHeader("Authorization"))
            val request=server.takeRequest()
            assertEquals("/auth/native/token",request.path)
            assertEquals("Must use a new connection after browser login",0,request.sequenceNumber)
            val payload=JSONObject(request.body.readUtf8())
            assertEquals("right-code",payload.getString("code"))
            val digest=MessageDigest.getInstance("SHA-256").digest(payload.getString("code_verifier").toByteArray())
            assertEquals(challenge,Base64.encodeToString(digest,Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING))
            db.seal(host,token,route)
            assertEquals(route.name,db["route"])
            assertEquals(provider,db["provider"])
            assertEquals("fake",db.login().str("access_token"))
        } finally {
            db.close()
            server.shutdown()
            app.deleteDatabase("pkce-test.db")
        }
    }

    private suspend fun waitFor(vm:Pocket,condition:(Screen)->Boolean):Screen =
        withTimeoutOrNull(16000){ vm.ui.first(condition) } ?: error("Timed out at ${vm.ui.value}")

    private enum class Pick { Warning, Cancel, EffortConflict, Twice, Denied, WrongReceipt, Deferred, Lost }

    @Test fun modelRetriesConflictThenWaitsForConsent()=scenario(false,pick=Pick.Warning)
    @Test fun cancelModelWarningNeverForwardsConfirmation()=scenario(false,pick=Pick.Cancel)
    @Test fun effortRefreshesARejectedGenerationOnce()=scenario(false,pick=Pick.EffortConflict)
    @Test fun secondModelConflictIsSurfaced()=scenario(false,pick=Pick.Twice)
    @Test fun effortRefusalIsActionableAndPrivate()=scenario(false,pick=Pick.Denied)
    @Test fun unrelatedReceiptDoesNotChangeModel()=scenario(false,pick=Pick.WrongReceipt)
    @Test fun lostModelReceiptResumesWithoutResubmitting()=scenario(false,pick=Pick.Lost)
    @Test fun queuedModelIsNotYetActive()=scenario(false,pick=Pick.Deferred)

    private class PickerGateway(val pick:Pick) {
        val requests=java.util.concurrent.CopyOnWriteArrayList<JSONObject>()
        fun respond(params:JSONObject,sid:String,ws:WebSocket,frame:JSONObject):JSONObject? {
            requests.add(params)
            val n=requests.size
            val payload=params.getJSONObject("payload")
            val op=params.str("operation")
            val response=obj("session_id" to sid,"operation" to op)
            fun refuse(reason:String):JSONObject? {
                val data=obj("reason" to reason,"revision" to n+1,"execution_generation" to n+2)
                ws.send(obj("jsonrpc" to "2.0","id" to frame.getString("id"),"error" to
                    obj("code" to -32000,"message" to "private server detail","data" to data)).toString())
                return null
            }
            if(pick==Pick.Lost){
                ws.close(1001,"lost mutation reply")
                return null
            }
            if(pick==Pick.Denied)return refuse("permission_denied")
            if(n==1 && pick==Pick.EffortConflict)return refuse("stale_generation")
            if(pick==Pick.Twice || (n==1 && pick==Pick.Warning))return refuse("revision_conflict")
            if(pick==Pick.Deferred)return response.put("status","deferred").put("revision",1).put("execution_generation",1)
            if((pick==Pick.Warning || pick==Pick.Cancel) && !payload.has("confirm")){
                return response.put("status","confirmation_required").put("confirm","test-proof")
                    .put("confirm_message","This model costs more.").put("target_model","small").put("target_provider","demo")
            }
            if(pick==Pick.WrongReceipt)response.put("session_id","somebody-else")
            response.put("revision",3).put("execution_generation",4)
            return if(op=="reasoning")response.put("effort","high")
            else response.put("model","small-resolved").put("provider","demo")
        }
    }

    private suspend fun verifyPicker(first:Pocket,server:PickerGateway,sid:String) {
        val pick=server.pick
        val requests=server.requests
        val effort=pick==Pick.EffortConflict || pick==Pick.Denied
        if(effort){
            first.reasoning()
            waitFor(first){it.panel?.items?.any { item -> item.value=="high" }==true}
            first.chooseEffort("high")
        }else{
            first.models()
            val item=waitFor(first){it.panel?.items?.singleOrNull()?.title=="small"}.panel!!.items.single()
            first.choose(item)
        }
        when(pick){
            Pick.Warning,Pick.Cancel->{
                val waiting=waitFor(first){it.panel?.title==CONFIRM_SESSION_MODEL}
                assertEquals("test-model",waiting.model)
                assertTrue(waiting.panel!!.note.contains("costs more"))
                assertFalse(waiting.panel!!.note.contains("test-proof"))
                if(pick==Pick.Cancel){
                    first.closePanel().join()
                    first.confirmModel().join()
                    assertEquals(1,requests.size)
                    assertEquals("test-model",first.ui.value.model)
                }else{
                    assertEquals(2,requests.size)
                    first.confirmModel()
                    val done=waitFor(first){it.model=="small-resolved" && !it.changingSetting}
                    assertEquals("demo",done.provider)
                    assertEquals(3,requests.size)
                    assertEquals("test-proof",requests.last().getJSONObject("payload").str("confirm"))
                }
            }
            Pick.EffortConflict->{
                waitFor(first){it.effort=="high" && !it.changingSetting}
                assertEquals(2,requests.size)
            }
            Pick.Lost->{
                val restored=waitFor(first){it.ready && it.model=="recovered-model"}
                assertFalse(restored.changingSetting)
                assertEquals(1,requests.size)
            }
            Pick.Deferred->{
                val queued=waitFor(first){it.panel?.title=="Change queued"}
                assertEquals("test-model",queued.model)
                assertEquals(1,requests.size)
            }
            else->{
                val failed=waitFor(first){it.error.isNotEmpty() && !it.changingSetting}
                assertEquals("test-model",failed.model)
                assertEquals("",failed.effort)
                assertTrue(failed.ready)
                assertFalse(failed.error.contains("private server detail"))
                val reason=when(pick){
                    Pick.Denied -> "permission_denied"
                    Pick.Twice -> "revision_conflict"
                    else -> "unconfirmed"
                }
                assertTrue(failed.error,failed.error.contains(reason))
                assertEquals(if(pick==Pick.Twice)2 else 1,requests.size)
            }
        }
        assertEquals(requests.size,requests.map { it.getString("request_id") }.distinct().size)
        requests.forEachIndexed { index,request ->
            assertEquals(sid,request.getString("session_id"))
            assertEquals(if(index==0)1 else 2,request.getInt("expected_revision"))
            assertEquals(if(index==0)1 else 3,request.getInt("expected_generation"))
            val payload=request.getJSONObject("payload")
            if(effort)assertEquals("high",payload.getString("effort"))
            else {
                assertEquals("small",payload.getString("model"))
                assertEquals("demo",payload.getString("provider"))
            }
            if(index<2)assertFalse(payload.has("confirm"))
        }
    }

    private fun scenario(drop:Boolean,ambiguous:Boolean=false,handoff:Boolean=false,login:Login?=null,
                         refusal:String?=null,legacyRetry:Boolean?=null,features:Boolean=false,optimizer:Boolean=false,
                         history:Boolean=false,photos:Boolean=false,reasoning:Boolean=false,
                         documents:Boolean=false,pick:Pick?=null,muse:Boolean=false) = runBlocking {
        val picker=pick?.let { PickerGateway(it) }
        val app=ApplicationProvider.getApplicationContext<Application>()
        val file="test-"+newId()+".db"
        val cert=HeldCertificate.Builder().addSubjectAlternativeName("localhost").addSubjectAlternativeName("pi.test").build()
        val tls=HandshakeCertificates.Builder().heldCertificate(cert).build()
        val trust=HandshakeCertificates.Builder().addTrustedCertificate(cert.certificate).build()
        val client=OkHttpClient.Builder().sslSocketFactory(trust.sslSocketFactory(),trust.trustManager)
            .dns(object:Dns {
                override fun lookup(hostname:String)=listOf(InetAddress.getByName("127.0.0.1"))
            }).protocols(listOf(Protocol.HTTP_1_1)).build()
        val server=MockWebServer()
        server.useHttps(tls.sslSocketFactory(),false)
        val sid="local-mobile"
        val submitCount=AtomicInteger()
        val uploads=AtomicInteger()
        val documentUploads=AtomicInteger()
        val documentAttaches=AtomicInteger()
        val documentNames=listOf("Pocket test.pdf","Pocket test.csv")
        val documentContents=listOf("%PDF-1.4\nPocket document fixture","Name,Cost\nTrain,24\n")
        val deviceDocuments=mutableListOf<Uri>()
        fun stagedDocument(index:Int)=obj("install_id" to "test-install",
            "path" to "/home/test/uploads/web-test-$index","profile_home" to "/home/test")
        fun referencePath(index:Int)="/home/test/attachments/${documentNames[index]}"
        fun referenceText(index:Int)="@file:`${referencePath(index)}`"
        val photoCount=if(refusal==IMAGE_UPLOAD)1 else 3
        val mutations=AtomicInteger()
        val supplement=AtomicInteger()
        val ember="muse-ember-1.1"
        val optimized=AtomicInteger()
        val saved=mutableListOf<String>()
        val toolCount=AtomicInteger()
        val tickets=AtomicInteger()
        val valid=AtomicInteger()
        val checked=AtomicInteger()
        val exchanges=AtomicInteger()
        var submission=""
        val ref=obj("session_id" to sid)
        fun receipt()=obj("ref" to ref,"admission_id" to "owner-id","status" to "started","execution_generation" to 1)
        fun snapshot()=obj("session_id" to sid,"running" to false,"pending" to JSONArray(),"replay_epoch" to "one","last_sequence" to toolCount.get(),
            "execution_generation" to 1,"revision" to 1,"info" to if(muse)obj("model" to ember,"provider" to "meta-ai",
                "reasoning_effort_wire" to "max") else obj("model" to "test-model"))
        fun tool()=obj("type" to "tool.start","seq" to 1,"session_id" to sid,"admission_id" to "owner-id",
            "replay_epoch" to "one","payload" to obj("tool_name" to "read_file"))
        server.dispatcher=object:okhttp3.mockwebserver.Dispatcher(){
            override fun dispatch(request:RecordedRequest):MockResponse {
                val path=request.requestUrl!!.encodedPath
                if(documents && path==FILE_UPLOAD){
                    val index=documentUploads.getAndIncrement()
                    val body=request.body.readUtf8()
                    if(request.method!="POST" || request.getHeader("Authorization")!="Bearer fake" ||
                        request.getHeader("Content-Type")?.startsWith("multipart/form-data; boundary=")!=true ||
                        index !in documentNames.indices || !body.contains(documentContents[index]) ||
                        !body.contains("name=\"file\"; filename=\"${documentNames[index]}\""))
                        return MockResponse().setResponseCode(400)
                    if(refusal==FILE_UPLOAD)return MockResponse().setResponseCode(413)
                    val staged=stagedDocument(index)
                    return MockResponse().setBody(obj("ok" to true,"path" to staged.str("path"),
                        "staged_upload" to staged).toString())
                }
                if(photos && path==IMAGE_UPLOAD){
                    val number=uploads.incrementAndGet()
                    val data=JSONObject(request.body.readUtf8())
                    if(request.method!="POST" || request.getHeader("Authorization")!="Bearer fake" ||
                        data.str("filename")!="photo.jpg" || !data.str("data_url").startsWith("data:image/jpeg;base64,/9j/"))
                        return MockResponse().setResponseCode(400)
                    if(refusal==IMAGE_UPLOAD)return MockResponse().setResponseCode(413)
                    return MockResponse().setBody(obj("ok" to true,"path" to "/cache/images/photo-$number.jpg","mime_type" to "image/jpeg").toString())
                }
                if(features && request.getHeader("Authorization")=="Bearer fake"){
                    if(path=="/api/skills" && request.requestUrl!!.query==null)
                        return MockResponse().setBody("""{"items":[{"name":"trip","enabled":true}]}""")
                    if(path=="/api/model/set" && request.method=="POST"){
                        val change=JSONObject(request.body.readUtf8())
                        if(change.str("model")=="small" && change.str("provider")=="demo" && change.str("scope")=="main")
                            return MockResponse().setBody("""{"ok":true}""")
                    }
                }
                if(login!=null && path=="/api/auth/providers")
                    return MockResponse().setBody("""{"providers":[{"name":"basic","supports_password":true}]}""")
                if(login!=null && path=="/auth/native/token"){
                    exchanges.incrementAndGet()
                    if(login==Login.Expired) return MockResponse().setResponseCode(400)
                    return MockResponse().setBody("""{"provider":"basic","user_id":"test","access_token":"fake"}""")
                }
                if(path==refusal) return MockResponse().setResponseCode(400).setBody("""{"detail":"private response"}""")
                if(path=="/api/auth/ws-ticket"){
                    if(request.method!="POST" || request.getHeader("Authorization")!="Bearer fake" || request.requestUrl!!.query!=null)
                        return MockResponse().setResponseCode(401)
                } else if(request.getHeader("Authorization")!=null || request.requestUrl!!.query!=null)
                    return MockResponse().setResponseCode(400)
                return when(path){
                    "/api/health" -> MockResponse().setBody(obj("version" to "1.0.3").toString())
                    "/api/webapp/socket-ticket" -> MockResponse().setResponseCode(400)
                    "/api/auth/ws-ticket" -> MockResponse().setBody(obj("ticket" to "t"+tickets.incrementAndGet()).toString())
                    "/api/ws" -> {
                        val protocol=request.getHeader("Sec-WebSocket-Protocol")
                        if(protocol=="hermes-gateway-v1, hermes-gateway-ticket.t"+tickets.get()) valid.incrementAndGet()
                        MockResponse().withWebSocketUpgrade(object:WebSocketListener(){
                            fun event(ws:WebSocket,params:JSONObject){
                                ws.send(obj("jsonrpc" to "2.0","method" to "event","params" to params).toString())
                            }
                            override fun onOpen(webSocket:WebSocket,response:Response){
                                event(webSocket,obj("type" to "gateway.ready","payload" to obj("session_authority" to true)))
                            }
                            override fun onMessage(webSocket:WebSocket,text:String){
                                val frame=JSONObject(text)
                                val params=frame.getJSONObject("params")
                                val method=frame.getString("method")
                                val result=when(method){
                                    "runtime.describe" -> obj("profile_id" to "default","capabilities" to JSONArray(listOf(
                                        "durable-admission-v1","event-replay-v1","session-client-v1","plugin-rpc-v1")),
                                        "session_create" to obj("sources" to JSONArray().put("gui")))
                                    "plugin.pocketnotes.history" -> if(!history || params.str("session_id")!=sid)obj("error" to "unsupported")
                                        else when(params.str("op")){
                                            "check"->obj("schema" to 1,"last" to saved.size)
                                            "append"->{
                                                val rows=params.strings("rows")
                                                saved.addAll(rows)
                                                obj("start" to params.getLong("start"),"hashes" to JSONArray(rows.map(::hashText)))
                                            }
                                            "older"->{
                                                val anchor=params.getString("anchor")
                                                val index=saved.indexOfFirst{Turn.decode(it).id==anchor}
                                                val rows=saved.take(index).takeLast(20)
                                                obj("anchor" to anchor,"rows" to JSONArray(rows),"more" to (index>rows.size))
                                            }
                                            else->obj("error" to "unsupported")
                                        }
                                    "plugin.pocketnotes.formats" -> if(!optimizer || params.str("session_id")!=sid)obj("error" to "unsupported")
                                        else when(params.str("op")){
                                            "check"->obj("missing" to true)
                                            "publish"->obj("hash" to hashText(params.getString("catalog")))
                                            "store"->obj("version" to hashText(params.getString("text")))
                                            else->obj("items" to JSONArray())
                                        }
                                    "plugin.pocketnotes.vault" -> if(params.str("session_id")==sid && params.str("op")=="list")
                                        obj("vault" to "Travel","paths" to JSONArray().put("Trip.md")) else obj("error" to "invalid_path")
                                    "session.mutate" -> if(picker!=null){
                                        picker.respond(params,sid,webSocket,frame) ?: return
                                    }else{
                                        if(!reasoning || params.str("operation")!="reasoning" ||
                                            params.str("session_id")!=sid || params.optLong("expected_revision")!=1L ||
                                            params.optLong("expected_generation")!=1L ||
                                            params.getJSONObject("payload").str("effort")!="high")return
                                        mutations.incrementAndGet()
                                        obj("session_id" to sid,"revision" to 2,"execution_generation" to 2,
                                            "operation" to "reasoning","effort" to "high")
                                    }
                                    "plugin.pocketnotes.efforts" -> {
                                        if(params.str("model")==ember && params.str("provider")=="meta-ai")supplement.incrementAndGet()
                                        obj("model" to ember,"provider" to "meta-ai","reasoning_efforts" to JSONArray())
                                    }
                                    "model.options" -> if(muse){
                                        val reported=if(params.optBoolean("refresh"))listOf("low","high") else emptyList()
                                        obj("model" to ember,"provider" to "meta-ai","providers" to JSONArray().put(
                                            obj("slug" to "meta-ai","capabilities" to obj("meta/$ember" to obj(
                                                "reasoning" to true,"reasoning_efforts" to JSONArray(reported))))))
                                    }else obj("providers" to JSONArray().put(obj("slug" to "demo","name" to "Demo",
                                        "capabilities" to obj("test-model" to obj("reasoning" to true,
                                            "reasoning_efforts" to JSONArray(listOf("low","high")))),
                                        "models" to JSONArray().put("small").put("offline"),"unavailable_models" to JSONArray().put("offline"))))
                                    "connectors.list" -> obj("available" to true,"connectors" to JSONArray()
                                        .put(obj("connector" to "calendar","connected" to true)).put(obj("connector" to "mail","connected" to false)))
                                    "session.create" -> {
                                        if(params.str("source")!="gui" || params.has("title")) return
                                        if(optimizer && params.strings("skills")==listOf("pocket-optimizer"))
                                            snapshot().put("session_id","optimization") else snapshot()
                                    }
                                    "file.attach" -> {
                                        val index=documentAttaches.getAndIncrement()
                                        if(!documents || index !in documentNames.indices || params.str("session_id")!=sid ||
                                            params.str("name")!=documentNames[index] ||
                                            params.optJSONObject("staged_upload")?.toString()!=stagedDocument(index).toString())return
                                        obj("attached" to true,"ref_path" to referencePath(index),
                                            "ref_text" to referenceText(index))
                                    }
                                    "prompt.submit" -> {
                                        if(optimizer && params.str("session_id")=="optimization"){
                                            optimized.incrementAndGet()
                                            val accepted=obj("ref" to obj("session_id" to "optimization"),"admission_id" to "accepted",
                                                "status" to "terminal","result" to obj("final_response" to demoFormat().definition().toString()))
                                            webSocket.send(obj("jsonrpc" to "2.0","id" to frame.getString("id"),"result" to accepted).toString())
                                            return
                                        }
                                        if(params.str("session_id")!=sid) return
                                        submitCount.incrementAndGet()
                                        submission=params.getString("submission_id")
                                        // v1.0.3 gateway/session_ingress_media.py::admit_attachments
                                        val attachments=params.rows("attachments")
                                        if(documents && params.str("text")!=
                                            referenceText(0)+"\n"+referenceText(1)+"\n\nRead my note")return
                                        if(photos && (attachments.size!=photoCount || attachments.withIndex().any { (index,photo) ->
                                            photo.str("path")!="/cache/images/photo-${index+1}.jpg" ||
                                                photo.str("mime")!="image/jpeg" || photo.length()!=2
                                        }))return
                                        if((!photos && params.has("attachments")) || refusal=="prompt.submit"){
                                            val fault=obj("code" to 4001,"message" to "invalid_params",
                                                "data" to obj("reason" to "invalid_params"))
                                            webSocket.send(obj("jsonrpc" to "2.0","id" to frame.getString("id"),"error" to fault).toString())
                                            return
                                        }
                                        toolCount.incrementAndGet()
                                        if(legacyRetry==true){
                                            webSocket.send(obj("jsonrpc" to "2.0","id" to frame.getString("id"),"result" to receipt()).toString())
                                            event(webSocket,obj("session_id" to sid,"seq" to 1,"replay_epoch" to "one",
                                                "admission_id" to "owner-id","type" to "message.complete","payload" to obj("text" to "Confirmed")))
                                            return
                                        }
                                        event(webSocket,tool())
                                        if(drop){webSocket.close(1001,"lost acknowledgement");return}
                                        receipt()
                                    }
                                    "session.events.since" -> obj("replay_epoch" to "one","snapshot_required" to (!drop || ambiguous),
                                        "events" to JSONArray().put(tool()))
                                    "session.resume" -> if(pick==Pick.Lost && picker?.requests?.isNotEmpty()==true)
                                        snapshot().put("revision",2).put("execution_generation",2)
                                            .put("info",obj("model" to "recovered-model","provider" to "demo"))
                                    else if(drop && !ambiguous) snapshot().put("pending",JSONArray().put(receipt().put("input_id",submission))) else snapshot()
                                    "session.transcript" -> obj("session_id" to sid,"rows" to JSONArray(),"next_cursor" to JSONObject.NULL)
                                    "prompt.receipt" -> {
                                        if(params.str("admission_id")!="owner-id" || !params.optBoolean("include_result")) return
                                        checked.incrementAndGet()
                                        receipt().put("status","terminal").put("result",obj("final_response" to "One result"))
                                    }
                                    else -> obj()
                                }
                                webSocket.send(obj("jsonrpc" to "2.0","id" to frame.getString("id"),"result" to result).toString())
                            }
                            override fun onClosing(webSocket:WebSocket,code:Int,reason:String){webSocket.close(1000,null)}
                        })
                    }
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }
        server.start(InetAddress.getByName("127.0.0.1"),0)
        val db=Store(app,file)
        try {
            if(login==null) db.seal(server.url("/").toString().removeSuffix("/"),obj("user_id" to "test","access_token" to "fake"))
            val browser=CompletableDeferred<HttpUrl>()
            if(legacyRetry!=null){
                db["session"]=sid
                val raw=JSONObject(Turn(sid,"My original question",id="original-id",phase=Phase.Unconfirmed,epoch="one").encode())
                raw.remove("legacyEmptyAttachments")
                db.writableDatabase.execSQL("INSERT INTO turns(id,body) VALUES(?,?)",arrayOf("original-id",raw.toString()))
            }
            if(history){
                db["session"]=sid
                repeat(76){i->db.put(Turn(if(i<25)"old" else sid,"Question $i",answer="Reply $i",phase=Phase.Done))}
            }
            val first=Pocket(app,db,Network(db,client)){ browser.complete(it.toHttpUrl()) }
            first.foreground(true)
            if(history){
                val latest=waitFor(first){it.archiveStatus.startsWith("History synced")}
                assertEquals("Question 26",latest.turns.first().question)
                assertTrue(latest.earlier)
                first.older()
                val page=waitFor(first){it.turns.size==70}
                assertEquals("Question 6",page.turns.first().question)
                first.older()
                val all=waitFor(first){!it.earlier}
                assertEquals(76,all.turns.size)
                assertEquals(76,all.turns.distinctBy{it.id}.size)
                first.releasePages()
                assertEquals(latest.turns,waitFor(first){it.turns.size==50}.turns)
                assertEquals(0,submitCount.get())
                first.foreground(false)
                waitFor(first){it.status=="Offline"}
                return@runBlocking
            }
            if(optimizer){
                waitFor(first){it.ready}
                val studio=first.studio
                withTimeout(7000){studio.ui.first{it.online}}
                studio.propose("kyoto","Place cards",listOf(Turn(sid,"Kyoto",answer="Fushimi Inari")))
                val shelf=withTimeout(7000){studio.ui.first{it.drafts.singleOrNull()?.layout!=null && it.writes.isEmpty()}}
                assertTrue(shelf.formats.isEmpty())
                val d=shelf.drafts.single()
                studio.apply(d.key,"Trips","",d.revision)
                withTimeout(7000){studio.ui.first{it.formats["places.v1"]?.rule=="Trips" && it.writes.isEmpty()}}
                assertEquals(0,submitCount.get())
                assertEquals(1,optimized.get())
                assertTrue(first.ui.value.turns.isEmpty())
                first.foreground(false)
                waitFor(first){it.status=="Offline"}
                return@runBlocking
            }
            if(features){
                waitFor(first){it.ready}
                first.share("/new")
                first.askShared()
                val draft=waitFor(first){it.draftInsert.isNotEmpty()}.draftInsert
                assertTrue(draft.endsWith("/new") && !draft.startsWith("/"))
                first.notes.list()
                val vault=withTimeout(5000){first.notes.ui.first{!it.loading}}
                assertEquals("Trip.md",vault.paths.single())
                first.skills()
                waitFor(first){it.skills.singleOrNull()?.name=="trip"}
                first.connectors()
                waitFor(first){it.panel?.items?.singleOrNull()?.title=="calendar"}
                first.models(true)
                val model=waitFor(first){it.panel?.items?.singleOrNull()?.title=="small"}.panel!!.items.single()
                first.choose(model)
                waitFor(first){it.panel?.title=="Change profile default"}
                first.applyDefault()
                waitFor(first){it.panel?.title=="Profile updated"}
                assertEquals(0,submitCount.get())
                first.foreground(false)
                waitFor(first){it.status=="Offline"}
                return@runBlocking
            }
            if(legacyRetry!=null){
                waitFor(first){it.ready && it.reviewId=="original-id"}
                first.check()
                waitFor(first){it.ready && it.reviewId=="original-id" && tickets.get()>=2}
                assertEquals(0,submitCount.get())
                first.reviewLegacy("original-id",legacyRetry)
                first.reviewLegacy("original-id",legacyRetry)
                val terminal=waitFor(first){!it.busy}
                val row=terminal.turns.single()
                assertEquals("original-id",row.id)
                assertEquals(if(legacyRetry) Phase.Done else Phase.SetAside,row.phase)
                assertEquals(if(legacyRetry) "original-id" else "",submission)
                assertEquals(if(legacyRetry) 1 else 0,submitCount.get())
                assertEquals(submitCount.get(),toolCount.get())
                first.foreground(false)
                waitFor(first){it.status=="Offline"}
                return@runBlocking
            }
            if(refusal=="prompt.submit"){
                waitFor(first){it.ready}
                first.send("Send a text")
                val rejected=waitFor(first){it.last?.phase==Phase.Failed}
                assertTrue(rejected.ready && !rejected.busy)
                assertTrue(rejected.last!!.answer.contains("4001"))
                assertEquals(1,submitCount.get())
                assertEquals(0,toolCount.get())
                first.foreground(false)
                waitFor(first){it.status=="Offline"}
                return@runBlocking
            }
            if(refusal!=null && refusal !in listOf(IMAGE_UPLOAD,FILE_UPLOAD)){
                val error=waitFor(first){it.error.isNotEmpty()}
                val stage=when(refusal){
                    "/api/health" -> "Gateway health check"
                    "/api/auth/ws-ticket" -> "Chat ticket request"
                    else -> "Chat WebSocket upgrade"
                }
                assertEquals("$stage returned HTTP 400.",error.error)
                assertEquals("Offline",error.status)
                assertEquals(0,submitCount.get())
                assertEquals("fake",db.login().str("access_token"))
                return@runBlocking
            }
            if(login!=null) {
                first.pair("https://pi.test:${server.port}",Route.Private)
                val url=withTimeout(10000){browser.await()}
                // Finish the simulated background transition before sending the browser callback.
                first.foreground(false).join()
                val local=url.queryParameter("redirect_uri")!!.toHttpUrl()
                val state=url.queryParameter("state")
                Socket(local.host,local.port).use { socket ->
                    socket.soTimeout=5000
                    socket.getOutputStream().write(("GET /callback?state=$state&code=one-use HTTP/1.1\r\nHost: 127.0.0.1:${local.port}\r\n\r\n").toByteArray())
                    val notice=socket.getInputStream().bufferedReader().readText()
                    assertTrue(notice.contains("Recent apps"))
                    assertTrue(notice.contains("Content-Type: text/html"))
                    assertTrue(notice.contains("Cache-Control: no-store"))
                    assertTrue(notice.contains("Referrer-Policy: no-referrer"))
                    assertTrue(notice.contains("Content-Security-Policy: default-src 'none'"))
                    assertTrue(notice.contains("Open Hermes Pocket"))
                    assertTrue(notice.contains("history.replaceState"))
                    assertFalse(notice.contains("__NONCE__"))
                    assertFalse(notice.contains(state!!))
                    assertFalse(notice.contains("one-use"))
                }
                delay(400)
                assertTrue(first.ui.value.login)
                assertEquals(0,exchanges.get())
                if(login==Login.Cancel) first.cancelLogin()
                first.foreground(true)
                if(login!=Login.Return){
                    val end=waitFor(first){!it.login && (login==Login.Cancel || it.error.isNotEmpty())}
                    if(login==Login.Expired) assertTrue(end.error.contains("expired"))
                    assertEquals("",db["login"])
                    assertEquals(if(login==Login.Expired) 1 else 0,exchanges.get())
                    return@runBlocking
                }
                assertEquals("Connected",waitFor(first){it.ready}.status)
                assertEquals(1,exchanges.get())
                assertEquals(1,valid.get())
                assertEquals("fake",db.login().str("access_token"))
                first.foreground(false)
                waitFor(first){it.status=="Offline"}
                return@runBlocking
            }
            waitFor(first){it.ready}
            if(picker!=null){
                verifyPicker(first,picker,sid)
                assertEquals(0,submitCount.get())
                first.foreground(false)
                waitFor(first){it.status=="Offline"}
                return@runBlocking
            }
            if(reasoning){
                first.reasoning()
                val choices=waitFor(first){it.panel?.items?.isNotEmpty()==true}.panel!!.items
                if(muse){
                    assertEquals("max",first.ui.value.effort)
                    assertEquals(1,supplement.get())
                    assertEquals(listOf("minimal","low","medium","high","xhigh","max","reset"),choices.map{it.value})
                    assertTrue(first.ui.value.panel!!.note.contains("Meta"))
                }else assertEquals(listOf("low","high","reset"),choices.map{it.value})
                first.chooseEffort("high")
                waitFor(first){it.effort=="high" && !it.changingEffort}
                if(muse){
                    first.reasoning(refresh=true)
                    val refreshed=waitFor(first){it.panel?.items?.isNotEmpty()==true}.panel!!
                    assertEquals(listOf("low","high","reset"),refreshed.items.map { it.value })
                    assertEquals("",refreshed.note)
                    assertEquals(1,supplement.get())
                }
                assertEquals(1,mutations.get())
                assertEquals(0,submitCount.get())
                first.foreground(false)
                waitFor(first){it.status=="Offline"}
                return@runBlocking
            }
            if(photos){
                val decoded=mutableListOf<Int>()
                val selection=if(refusal==IMAGE_UPLOAD)listOf(0) else (0..4).toList()
                first.loadPhotos(selection){ index ->
                    decoded.add(index)
                    require(index!=1) // One unreadable photo does not discard the rest of the batch.
                    val bitmap=android.graphics.Bitmap.createBitmap(2500,500,android.graphics.Bitmap.Config.ARGB_8888)
                    val bytes=java.io.ByteArrayOutputStream()
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,bytes)
                    bitmap.recycle()
                    preparePhoto(bytes.toByteArray())
                }
                val draft=waitFor(first){it.photos.size==photoCount}
                assertTrue(draft.photos.all { it.thumbnail.width==180 })
                assertEquals(selection.take(MAX_ATTACHMENTS),decoded)
                if(photoCount>1){
                    assertTrue(draft.error.contains("couldn’t be read"))
                    assertTrue(draft.error.contains("up to 4"))
                }
                assertEquals(0,uploads.get())
                if(refusal==IMAGE_UPLOAD){
                    first.send("Keep my caption")
                    val failed=waitFor(first){it.error.contains("too large")}
                    assertEquals(1,uploads.get())
                    assertTrue(failed.turns.isEmpty())
                    assertEquals(1,failed.photos.size)
                    assertEquals(0,submitCount.get())
                    first.removePhoto(draft.photos.single())
                    waitFor(first){it.photos.isEmpty()}
                    first.foreground(false)
                    waitFor(first){it.status=="Offline"}
                    return@runBlocking
                }
            }
            if(documents){
                for((index,name) in documentNames.withIndex()){
                    val uri=requireNotNull(app.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        ContentValues().apply {
                            put(MediaStore.MediaColumns.DISPLAY_NAME,name)
                            put(MediaStore.MediaColumns.MIME_TYPE,if(index==0)"application/pdf" else "text/csv")
                        }))
                    deviceDocuments+=uri
                    requireNotNull(app.contentResolver.openOutputStream(uri)).use { it.write(documentContents[index].toByteArray()) }
                }
                first.addFiles(deviceDocuments)
                val draft=waitFor(first){it.files.size==2}
                assertEquals(documentNames,draft.files.map{it.name})
                assertEquals(0,documentUploads.get())
                if(refusal==FILE_UPLOAD){
                    first.send("Keep my question")
                    val failed=waitFor(first){it.error.contains("too large")}
                    assertEquals(documentNames,failed.files.map{it.name})
                    assertTrue(failed.turns.isEmpty())
                    assertEquals(0,documentAttaches.get())
                    assertEquals(0,submitCount.get())
                    first.foreground(false)
                    waitFor(first){it.status=="Offline"}
                    return@runBlocking
                }
            }
            first.send("Read my note")
            waitFor(first){ it.last!=null && (if(drop) !it.ready else it.last?.tools?.isNotEmpty()==true) }
            if(handoff){
                first.networkChanged()
                val done=waitFor(first){it.last?.phase==Phase.Done}
                assertEquals("One result",done.turns.single().answer)
                assertEquals(1,submitCount.get())
                assertEquals(1,toolCount.get())
                assertEquals(2,valid.get())
                first.foreground(false)
                waitFor(first){it.status=="Offline"}
                return@runBlocking
            }
            first.foreground(false)
            waitFor(first){it.status=="Offline"}
            val reopened=Store(app,file)
            val second=Pocket(app,reopened,Network(reopened,client))
            second.foreground(true)
            if(ambiguous){
                waitFor(second){it.ready && it.last?.phase==Phase.Unconfirmed}
                second.check()
                waitFor(second){it.ready && tickets.get()>=3 && it.last?.phase==Phase.Unconfirmed}
                second.send("Another message")
                delay(300)
                assertEquals(1,submitCount.get())
                assertEquals(1,second.ui.value.turns.size)
                assertEquals(0,checked.get())
                assertEquals("",second.ui.value.reviewId)
            } else {
            val result=waitFor(second){it.last?.phase==Phase.Done}
            assertEquals("One result",result.turns.single().answer)
            if(documents){
                assertEquals(documentNames,result.turns.single().fileNames)
                assertEquals("Read my note",result.turns.single().question)
                assertFalse(result.turns.single().encode().contains("/home/test/"))
                assertEquals(2,documentUploads.get())
                assertEquals(2,documentAttaches.get())
            }
            if(photos){
                assertEquals(photoCount,uploads.get())
                assertEquals(photoCount,result.turns.single().photoCount)
                assertFalse(result.turns.single().encode().contains("/cache/images/"))
            }
            assertEquals(submission,result.turns.single().id)
            assertEquals(1,result.turns.single().tools.size)
            assertEquals(1,submitCount.get())
            assertEquals(1,toolCount.get())
            assertEquals(1,checked.get())
            assertEquals(2,tickets.get())
            assertEquals(2,valid.get())
            }
            second.foreground(false)
            waitFor(second){it.status=="Offline"}
            reopened.close()
        } finally {
            deviceDocuments.forEach { app.contentResolver.delete(it,null,null) }
            db.close()
            server.shutdown()
            app.deleteDatabase(file)
        }
        Unit
    }
}
