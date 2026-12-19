package dev.hermes.pocket

import android.content.Intent
import android.os.Bundle
import android.net.ConnectivityManager
import android.net.Network as AndroidNetwork
import androidx.activity.*
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import java.text.SimpleDateFormat
import java.util.*

internal val Page=Color(0xFF0D1011)
internal val Card=Color(0xFF1B2021)
internal val Line=Color(0xFF303739)
private val TextMain=Color(0xFFF5F6F2)
internal val Muted=Color(0xFFACB7B5)
private val Warning=Color(0xFFFFB49C)
private val Scheme=darkColorScheme(primary=Lime,onPrimary=Ink,surface=Page,background=Page,
    onSurface=TextMain,onBackground=TextMain,surfaceVariant=Card,onSurfaceVariant=Muted,outline=Line)

class MainActivity:ComponentActivity() {
    private val vm:Pocket by viewModels()
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle=SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle=SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        if(savedInstanceState==null) accept(intent)
        setContent {
            MaterialTheme(colorScheme=Scheme) {
                val s by vm.ui.collectAsStateWithLifecycle()
                Surface(Modifier.fillMaxSize()) {
                    Box(Modifier.safeDrawingPadding().imePadding(),contentAlignment=Alignment.Center){
                        if(s.host.isEmpty() && !s.preview) Welcome(s,vm) else Workspace(s,vm)
                    }
                }
            }
        }
    }
    override fun onNewIntent(intent:Intent){ super.onNewIntent(intent); accept(intent) }
    private fun accept(i:Intent){
        if(i.action=="dev.hermes.pocket.OPEN_TURN") vm.navigate(Tab.Chat)
        if(i.action==Intent.ACTION_SEND && i.type=="text/plain")
            i.getCharSequenceExtra(Intent.EXTRA_TEXT)?.let { vm.share(it.toString().take(64000)) }
    }
    private val connectivity by lazy { getSystemService(ConnectivityManager::class.java) }
    private var observer:ConnectivityManager.NetworkCallback?=null
    override fun onStart(){
        super.onStart()
        vm.foreground(true)
        val watcher=object:ConnectivityManager.NetworkCallback(){
            private var last=connectivity.activeNetwork
            override fun onAvailable(network:AndroidNetwork) {
                if(network!=last) vm.networkChanged()
                last=network
            }
            override fun onLost(network:AndroidNetwork){ if(network==last) last=null }
        }
        connectivity.registerDefaultNetworkCallback(watcher)
        observer=watcher
    }
    override fun onStop(){
        observer?.let { connectivity.unregisterNetworkCallback(it) }
        observer=null
        vm.foreground(false)
        super.onStop()
    }
}

@Composable private fun Orbit(mood:Mood) {
    Box(Modifier.fillMaxWidth().height(238.dp),contentAlignment=Alignment.Center){
        FloatingLines()
        Canvas(Modifier.fillMaxSize()){
            val u=size.minDimension/250
            drawCircle(Brush.radialGradient(listOf(Lime.copy(.105f),Color.Transparent),center,130*u),134*u)
            fun star(x:Float,y:Float,r:Float,color:Color){
                translate(center.x+x*u,center.y+y*u){
                    val a=r*u
                    drawPath(Path().apply {
                        moveTo(0f,-a)
                        quadraticTo(a*.1f,-.1f*a,a,0f)
                        quadraticTo(a*.1f,a*.1f,0f,a)
                        quadraticTo(-a*.1f,a*.1f,-a,0f)
                        quadraticTo(-a*.1f,-a*.1f,0f,-a)
                    },color)
                }
            }
            star(95f,-64f,12f,Lime)
            star(-107f,40f,7f,TextMain)
            star(-68f,-83f,5f,Lime.copy(.75f))
            drawCircle(Lime,3.5f*u,center+Offset(120*u,56*u))
            drawCircle(Lime.copy(.6f),2.5f*u,center+Offset(-132*u,-22*u))
        }
        var tap by remember { mutableIntStateOf(0) }
        Sprig(mood,Modifier.size(173.dp).clickable(
            interactionSource=remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            indication=null,enabled=mood==Mood.Idle || mood==Mood.Curious,
            onClickLabel="Make Sprig wink"){ tap++ },tap)
    }
}
@Composable private fun Welcome(s:Screen,vm:Pocket){
    var url by rememberSaveable { mutableStateOf("") }
    var route by rememberSaveable { mutableStateOf(Route.Private) }
    val keyboard=LocalSoftwareKeyboardController.current
    var help by remember { mutableStateOf(false) }
    val mood=when { s.error.isNotEmpty()->Mood.Error; s.login->Mood.Thinking; url.isNotEmpty()->Mood.Curious; else->Mood.Idle }
    Column(Modifier.widthIn(max=490.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical=18.dp),
        horizontalAlignment=Alignment.CenterHorizontally){
        Orbit(mood)
        Column(Modifier.fillMaxWidth().padding(horizontal=25.dp),horizontalAlignment=Alignment.CenterHorizontally){
            Wordmark()
            Spacer(Modifier.height(10.dp))
            Text("Your Hermes, on Wi-Fi or mobile data.",fontSize=16.sp,lineHeight=23.sp,color=Muted,textAlign=TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            PocketSwitch(listOf("Private · Tailscale","Internet"),if(route==Route.Private)0 else 1,enabled=!s.login){
                route=if(it==0)Route.Private else Route.Internet
                vm.clearError()
            }
            Spacer(Modifier.height(16.dp))
            Text(if(route==Route.Internet)"Tunnel address" else "Private Hermes address",fontSize=14.sp,fontWeight=FontWeight.Medium,modifier=Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            BasicTextField(url,{url=it;if(s.error.isNotEmpty())vm.clearError()},Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(Card).border(1.dp,Line,RoundedCornerShape(18.dp)).padding(horizontal=17.dp,vertical=18.dp),
                singleLine=true,enabled=!s.login,cursorBrush=SolidColor(Lime),textStyle=TextStyle(color=TextMain,fontSize=16.sp),
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Uri,autoCorrectEnabled=false),
                decorationBox={ field -> Box { if(url.isBlank()) Text(if(route==Route.Internet)"https://hermes.example.com" else "https://your-pi.tailnet.ts.net",color=Muted); field() } })
            Text(if(route==Route.Internet)"Use an HTTPS tunnel with Nous or OIDC. Disable password login on public hosts."
                else "Paste the HTTPS address from tailscale serve status. Use your Hermes Webapp login in the browser.",
                color=Muted,fontSize=13.sp,lineHeight=18.sp,modifier=Modifier.fillMaxWidth().padding(top=9.dp))
            if(s.login) Text(s.status,color=Lime,modifier=Modifier.padding(top=8.dp))
            if(s.error.isNotEmpty()) Text(s.error,color=Warning,modifier=Modifier.padding(top=8.dp))
            Spacer(Modifier.height(14.dp))
            Button({ keyboard?.hide();if(s.login) vm.cancelLogin() else vm.pair(url,route) },Modifier.fillMaxWidth().height(56.dp).starBorder(),shape=RoundedCornerShape(18.dp)){
                Text(if(s.login)"Cancel sign-in" else "Connect to Hermes",fontSize=16.sp,fontWeight=FontWeight.SemiBold)
                Spacer(Modifier.width(10.dp))
                Icon(if(s.login) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowForward,null,Modifier.size(20.dp))
            }
            TextButton({help=true}) { Text("How to connect",color=Muted) }
            Spacer(Modifier.height(16.dp))
            TextButton({vm.preview()},enabled=!s.login){Text("Try offline preview",color=TextMain,fontSize=15.sp)}
        }
    }
    if(help) AlertDialog(onDismissRequest={help=false},title={Text(if(route==Route.Internet)"Connect over the internet" else "Connect privately")},text={
        Column(Modifier.verticalScroll(rememberScrollState())){
            Text(if(route==Route.Internet)
                "1. Set up Nous or owner-only OIDC on the Pi and disable password sign-in.\n\n2. Point an outbound HTTPS tunnel at the local Hermes Webapp. Keep router ports closed."
                else "1. Connect your phone and Pi to the same Tailscale network.\n\n2. On the Pi, run tailscale serve status. Copy the HTTPS address ending in .ts.net. If there’s no address yet, use the setup guide below.")
            Text("\n3. Paste the address here and tap Connect to Hermes. Check the browser address before signing in.")
            if(route==Route.Private)Text("\nFor a username and password, use the account set with hermes webapp password. Your Pi SSH password is separate.")
            Text("\n4. Tap Open Hermes Pocket and wait for Connected. If needed, switch back through Android’s Recent apps.")
            val open=LocalUriHandler.current
            TextButton({open.openUri("https://github.com/hzng/hermes-pocket/blob/main/docs/remote-access.md")}){Text("Open setup guide ↗")}
            Text("\nYour login can run tools on the Pi. Only connect to a host you trust.",color=Muted)
        }
    },confirmButton={ TextButton({help=false}){ Text("Got it") } })
}

@Composable internal fun Chat(s:Screen,vm:Pocket){
    val shelf by vm.studio.ui.collectAsStateWithLifecycle()
    var optimize by rememberSaveable { mutableStateOf("") }
    var previewId by rememberSaveable { mutableStateOf("") }
    var target by rememberSaveable { mutableStateOf("") }
    var choosing by rememberSaveable { mutableStateOf("") }
    var separate by rememberSaveable { mutableStateOf(false) }
    fun startOptimizer(edit:Format?=null,createSeparate:Boolean=false){
        choosing=""
        separate=createSeparate
        optimize=newId()
        previewId=edit?.id.orEmpty()
    }
    if(choosing.isNotEmpty()){
        val applied=shelf.formats[choosing]?.takeIf { it.enabled && it.ready }
        if(applied!=null) FormatChoice(applied,
            edit={startOptimizer(edit=applied)},
            create={startOptimizer(createSeparate=true)},
            dismiss={choosing=""})
        else LaunchedEffect(choosing){choosing=""}
    }
    if(optimize.isNotEmpty()) Optimize(vm.studio,shelf,optimize,s.turns,target,separate,previewId){optimize=""}
    val scroll=rememberLazyListState()
    var draft by rememberSaveable { mutableStateOf("") }
    var references by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    val composer=remember {FocusRequester()}
    var deck by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    fun openMentions(){
        query=""
        deck=true
    }
    val keyboard=LocalSoftwareKeyboardController.current
    val last=s.last
    val mood=if(s.mood==Mood.Idle && draft.isNotEmpty()) Mood.Curious else s.mood
    LaunchedEffect(s.draftInsert){
        if(s.draftInsert.isNotBlank()){
            draft=listOf(draft,s.draftInsert).filter { it.isNotEmpty() }.joinToString("\n")
            vm.consumeInsert()
        }
    }
    LaunchedEffect(draft,s.ready){ vm.suggest(draft) }
    val end=s.turns.lastIndex
    var positioned by remember{mutableStateOf(false)}
    LaunchedEffect(last?.id) {
        if(last!=null){
            scroll.scrollToItem(end)
            positioned=true
        }
    }
    val nearStart by remember {derivedStateOf{scroll.firstVisibleItemIndex<=3}}
    val nearEnd by remember {derivedStateOf{
        !scroll.isScrollInProgress && scroll.layoutInfo.totalItemsCount>0 &&
            scroll.firstVisibleItemIndex>=scroll.layoutInfo.totalItemsCount-6
    }}
    LaunchedEffect(positioned,nearStart,s.ready,s.earlier){
        if(positioned && nearStart && s.earlier && !s.paging)vm.older()
    }
    LaunchedEffect(nearEnd){
        if(nearEnd && positioned && optimize.isEmpty())vm.releasePages()
    }
    LaunchedEffect(last?.answer,s.activity) {
        val visible=scroll.layoutInfo.visibleItemsInfo.lastOrNull()
        if(visible!=null && visible.index==end && !scroll.isScrollInProgress){
            val distance=visible.offset+visible.size-scroll.layoutInfo.viewportEndOffset
            if(distance in 1..180) scroll.scrollToItem(visible.index,(visible.size-scroll.layoutInfo.viewportEndOffset).coerceAtLeast(0))
        }
    }
    Column(Modifier.fillMaxSize().widthIn(max=720.dp).padding(horizontal=18.dp)){
        PocketHeader(s,vm,mood)
        if(s.error.isNotEmpty() || s.needsLogin) Row(Modifier.fillMaxWidth().padding(vertical=5.dp),verticalAlignment=Alignment.CenterVertically){
            Text(s.error.ifBlank { "Sign in again." },Modifier.weight(1f),color=Warning,fontSize=14.sp)
            TextButton({ when { s.login->vm.cancelLogin(); s.needsLogin->vm.pair(s.host); s.ready->vm.clearError(); else->vm.check() } }){
                Text(when {s.login->"Cancel"; s.needsLogin->"Sign in"; s.ready->"Close"; else->"Reconnect"})
            }
        }
        if(s.turns.isEmpty()) Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
            Orbit(mood)
            Text("What’s on your mind?",fontSize=25.sp,letterSpacing=(-.7).sp,fontWeight=FontWeight.Medium)
            Text("Type / to explore commands",Modifier.padding(top=8.dp),color=Muted)
        } else LazyColumn(Modifier.weight(1f),state=scroll,contentPadding=PaddingValues(vertical=24.dp),verticalArrangement=Arrangement.spacedBy(30.dp)){
            itemsIndexed(s.turns,key={_,t-> t.id}) { i,t ->
                // The anchor is always a real turn, even during a fast fling
                // to the top. Inserting a page preserves its stable item key.
                if(i==0 && s.earlier){
                    TextButton({vm.older()},Modifier.fillMaxWidth(),enabled=!s.paging){
                        Text(if(s.paging)"Loading earlier messages…" else s.pageError.ifBlank{"Load earlier messages"})
                    }
                }
                Exchange(t,s.turns.getOrNull(i-1),if(t==last)s.activity else "",s.ready,{vm.check()},
                    s.reviewId==t.id,{retry -> vm.reviewLegacy(t.id,retry)},shelf.formats,s.previews[t.id]){ formatId ->
                    target=t.id
                    if(formatId==null)startOptimizer() else choosing=formatId
                }
            }
        }
        val challenge=s.challenge
        if(challenge!=null) Approval(challenge,vm)
        if(deck) MentionDeck(s,vm,references,query,{query=it},{deck=false}){reference ->
            references=references+reference
            deck=false
            composer.requestFocus()
        }
        if(!deck && s.options.isNotEmpty() && s.attachmentCount==0 && !s.preparingAttachments) Suggestions(s.options) { item ->
            if(item.value in listOf("/model","/new","/skills","/connectors","/cron","/vault","/setup","/compress") && !s.busy){
                vm.send(item.value); draft=""; keyboard?.hide()
            } else draft=item.value+" "
        }
        Column(Modifier.padding(vertical=10.dp).fillMaxWidth().spotlight(
            if(s.busy)Mint else Lime,RoundedCornerShape(26.dp),draft.isNotBlank()).padding(10.dp)){
            if(s.attachmentCount>0 || s.preparingAttachments) AttachmentDraft(s,vm)
            if(references.isNotEmpty()) MentionChips(references){ref ->
                references=references-ref
            }
            BasicTextField(draft,{text ->
                if(s.ready && references.size<5 && text==draft+"@" && !draft.startsWith('/') &&
                    (draft.isEmpty() || draft.last().isWhitespace())) openMentions()
                else draft=text
            },Modifier.fillMaxWidth().focusRequester(composer).padding(horizontal=9.dp,vertical=12.dp),
                cursorBrush=SolidColor(Lime),textStyle=TextStyle(color=TextMain,fontSize=17.sp,lineHeight=23.sp),
                readOnly=s.uploading,maxLines=5,decorationBox={field-> Box {
                    if(draft.isEmpty()) Text(if(s.attachmentCount==0)"Message Hermes" else "Ask about the attachments…",color=Muted,fontSize=17.sp)
                    field()
                } })
            HorizontalDivider(Modifier.padding(start=7.dp,end=7.dp,bottom=5.dp),color=Color.White.copy(.075f))
            val idle=s.ready && !s.busy && !s.uploading && !s.changingSetting && !s.preparingAttachments
            val widthPx=LocalWindowInfo.current.containerSize.width
            val splitTools=with(LocalDensity.current){ widthPx<385.dp.roundToPx() || fontScale>1.12f }
            if(splitTools) Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                ModelControls(s,vm,idle)
            }
            Row(verticalAlignment=Alignment.CenterVertically){
                AttachmentPicker(vm,MAX_ATTACHMENTS-s.attachmentCount,!s.uploading && !s.preparingAttachments && !draft.trimStart().startsWith("/"))
                IconButton({draft=if(draft.startsWith('/')) "" else "/"},enabled=s.attachmentCount==0 && (draft.isEmpty() || draft.startsWith("/")),modifier=Modifier.width(38.dp).semantics { contentDescription="Slash commands" }){
                    Text("/",fontSize=22.sp,fontWeight=FontWeight.Medium)
                }
                IconButton({if(deck) deck=false else openMentions()},enabled=s.ready && !s.uploading && references.size<5 && !draft.startsWith("/"),
                    modifier=Modifier.width(38.dp).semantics {contentDescription="Mention notes or skills"}){
                    Text("@",fontSize=21.sp,color=if(deck)Lime else Muted)
                }
                if(splitTools) Spacer(Modifier.weight(1f)) else ModelControls(s,vm,idle)
                val stop=s.busy && last?.review==false
                val enabled=if(stop) s.ready && last!!.admission.isNotEmpty() else idle && (draft.isNotBlank() || s.attachmentCount>0)
                SubmitButton(stop,enabled) {
                    if(stop) vm.stop() else {
                        val command=draft.trimStart().startsWith("/")
                        val message=withReferences(draft,references)
                        if(s.attachmentCount>0){
                            vm.send(message){draft="";references=emptyList()}
                        }else{
                            vm.send(message)
                            if(!command) references=emptyList()
                            draft=""
                        }
                        deck=false
                        keyboard?.hide()
                    }
                }
            }
        }
    }
}

@Composable private fun RowScope.ModelControls(s:Screen,vm:Pocket,idle:Boolean){
    Box(Modifier.weight(1f)) {
        TextButton({vm.models()},enabled=idle,contentPadding=PaddingValues(horizontal=3.dp)){
            Text(if(s.changingModel)"Switching…" else s.model.substringAfterLast("/").ifBlank { "Model" },
                Modifier.weight(1f,fill=false),color=Muted,maxLines=1,overflow=TextOverflow.Ellipsis)
            Icon(Icons.Default.ArrowDropDown,null,tint=Muted)
        }
    }
    EffortButton(s.effort,s.changingEffort,idle){ vm.reasoning() }
}

@Composable private fun Exchange(t:Turn,previous:Turn?,activity:String,ready:Boolean,recheck:()->Unit,
    canReview:Boolean,review:(Boolean)->Unit,formats:Map<String,Format>,photos:List<android.graphics.Bitmap>?,optimize:(String?)->Unit){
    var selected by remember(t.id){mutableStateOf<Rendered?>(null)}
    selected?.let { message ->
        MessageActions(message.text,{selected=null}){optimize(message.layout?.id)}
    }
    var reviewing by remember(t.id,canReview){mutableStateOf(false)}
    Column(Modifier.fillMaxWidth()){
        if(previous==null || previous.session!=t.session || previous.at/86400000!=t.at/86400000){
            Text(if(previous!=null && previous.session!=t.session) "Fresh context" else
                SimpleDateFormat("EEE, MMM d  ·  h:mm a",Locale.getDefault()).format(Date(t.at)),
                Modifier.align(Alignment.CenterHorizontally).padding(bottom=24.dp),color=Muted,fontSize=12.sp)
        }
        if(t.question.isNotEmpty())Surface(Modifier.align(Alignment.End).padding(start=38.dp),
            shape=RoundedCornerShape(23.dp,23.dp,6.dp,23.dp),color=Color.Transparent){
            Column(Modifier.background(Brush.linearGradient(listOf(Color(0xFF233B36),Color(0xFF304431))))
                .border(1.dp,Lime.copy(.12f),RoundedCornerShape(23.dp,23.dp,6.dp,23.dp))
                .combinedClickable(onClick={},onLongClick={selected=Rendered(t.question)}).padding(horizontal=17.dp,vertical=13.dp)){
                if(t.photoCount>0)Row(Modifier.padding(bottom=6.dp),horizontalArrangement=Arrangement.spacedBy(4.dp)){
                    if(photos.isNullOrEmpty())Text(if(t.photoCount==1)"1 image" else "${t.photoCount} images",color=Lime,fontSize=13.sp)
                    else photos.forEach { Image(it.asImageBitmap(),"Attached image",Modifier.size(54.dp).clip(RoundedCornerShape(10.dp))) }
                }
                t.fileNames.forEach { name ->
                    Text(name,color=Lime,fontSize=13.sp,maxLines=2,overflow=TextOverflow.Ellipsis,
                        modifier=Modifier.padding(bottom=5.dp))
                }
                Text(t.question,fontSize=16.sp,lineHeight=23.sp)
            }
        }
        if(t.question.isNotEmpty())Spacer(Modifier.height(20.dp))
        ThoughtLine(t,activity,ready)
        if(t.answer.isNotEmpty()){
            val reply=remember(t.answer,t.busy,formats){renderReply(t.answer,formats,t.busy)}
            Column(Modifier.fillMaxWidth().combinedClickable(onClick={},onLongClick={
                if(reply.text.isNotEmpty())selected=reply
            })){
                if(reply.layout!=null){
                    FormatCards(reply.layout,reply.rows)
                    var expanded by rememberSaveable(t.id){ mutableStateOf(false) }
                    TextButton({expanded=!expanded}){Text(if(expanded)"Hide original" else "Show original")}
                    if(expanded)RichReply(t.copy(answer=reply.original))
                    if(reply.trailing.isNotEmpty())RichReply(t.copy(answer=reply.trailing))
                }else if(reply.text.isNotEmpty())RichReply(t.copy(answer=reply.text))
            }
        }
        if(t.review){
            Text(if(t.phase==Phase.Unknown)"Hermes lost the outcome. Check the Pi before continuing." else "Acceptance unconfirmed",color=Warning)
            Row {
                TextButton(recheck,enabled=ready){ Text("Check again") }
                if(canReview) TextButton({reviewing=true},enabled=ready){ Text("Review send",color=Lime) }
            }
        }
    }
    if(reviewing && canReview && ready) AlertDialog(
        onDismissRequest={reviewing=false},
        title={Text("Review earlier send")},
        text={Text("An older Pocket version sent an invalid attachment list. Pocket found no matching receipt. Check the Pi before retrying an action that could run twice. Retry uses the original request ID. Set aside keeps this message and unlocks the chat without sending it.")},
        confirmButton={TextButton({reviewing=false;review(true)}){Text("Retry send")}},
        dismissButton={TextButton({reviewing=false;review(false)}){Text("Set aside")}})
}

@Composable private fun Approval(q:org.json.JSONObject,vm:Pocket){
    val approval=q.str("kind")=="approval"
    Column(Modifier.fillMaxWidth().heightIn(max=260.dp).verticalScroll(rememberScrollState()).background(Card,RoundedCornerShape(18.dp)).padding(14.dp)){
        Text(if(approval)"Approval needed" else "Hermes needs your input",color=Lime)
        Text(q.str("command").ifBlank { q.str("question") },fontFamily=FontFamily.Monospace)
        Text(q.str("description"),color=Muted)
        if(approval && !q.has("edit")) Row {
            for(choice in listOf("deny","once")) if(choice in q.strings("choices"))
                TextButton({vm.approve(q,choice)}){ Text(if(choice=="once")"Allow once" else "Deny") }
        } else if(q.str("kind")=="clarify"){
            var answer by remember(q.str("prompt_id")){mutableStateOf("")}
            Row(Modifier.horizontalScroll(rememberScrollState())){
                q.strings("choices").forEach { option -> TextButton({answer=option}){ Text(option) } }
            }
            Row(verticalAlignment=Alignment.CenterVertically){
                OutlinedTextField(answer,{answer=it},Modifier.weight(1f),placeholder={Text("Your answer")},maxLines=3)
                TextButton({vm.clarify(q,answer)},enabled=answer.isNotBlank()){ Text("Reply") }
            }
        } else Text("Review this edit in Hermes Webapp.",color=Muted)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun Library(panel:Panel,vm:Pocket,s:Screen){
    var filter by remember(panel.title){ mutableStateOf("") }
    ModalBottomSheet(onDismissRequest={vm.closePanel()},containerColor=Card,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true)){
        if(panel.title==EFFORT_PANEL){
            EffortPicker(panel,s.model,s.effort,s.preview,{vm.closePanel()},{vm.reasoning(refresh=true)}){ vm.chooseEffort(it) }
            return@ModalBottomSheet
        }
        Column(Modifier.fillMaxWidth().padding(horizontal=22.dp)){
            Text(panel.title,fontSize=24.sp,fontWeight=FontWeight.SemiBold)
            Spacer(Modifier.height(14.dp))
            if(panel.title==CONFIRM_SESSION_MODEL){
                Text(panel.note,Modifier.heightIn(max=320.dp).verticalScroll(rememberScrollState()))
                Row(Modifier.fillMaxWidth().padding(vertical=14.dp),horizontalArrangement=Arrangement.End){
                    TextButton({vm.closePanel()}){Text("Cancel")}
                    Button({vm.confirmModel()},enabled=!s.busy && s.ready && !s.changingSetting){Text("Switch in this chat")}
                }
            } else if(panel.title=="Change profile default" || panel.title=="Confirm model cost"){
                Text(panel.note)
                Row {
                    TextButton({vm.closePanel()}){Text("Cancel")}
                    Button({vm.applyDefault()},enabled=!s.busy && s.ready){Text("Apply to profile")}
                }
            } else if(panel.title=="Compact context"){
                Text(panel.note)
                Button({vm.confirmCompress()},Modifier.padding(vertical=15.dp)){Text("Compact")}
            } else if(panel.title=="Fresh context") {
                Text(panel.note)
                Button({vm.renew()},Modifier.padding(vertical=15.dp)){ Text("Start fresh") }
            } else if(panel.note.isNotEmpty()) SelectionContainer {
                Text(panel.note,Modifier.verticalScroll(rememberScrollState()).padding(bottom=36.dp),color=Muted)
            } else {
                if(panel.items.size>7) OutlinedTextField(filter,{filter=it},Modifier.fillMaxWidth(),placeholder={Text("Search")},singleLine=true)
                LazyColumn(contentPadding=PaddingValues(bottom=24.dp)){
                    items(panel.items.filter { it.title.contains(filter,true) || it.detail.contains(filter,true) }){ item ->
                        Column(Modifier.fillMaxWidth().clickable(enabled=panel.title!="Connected apps"){
                            if(panel.title=="Models" || panel.title=="Default model") vm.choose(item)
                        }.padding(vertical=14.dp)){
                            Text(item.title,fontWeight=FontWeight.Medium)
                            Text(item.detail,color=Muted,fontSize=14.sp,maxLines=3,overflow=TextOverflow.Ellipsis)
                        }
                        HorizontalDivider(color=Line)
                    }
                }
            }
        }
    }
}
