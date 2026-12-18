package dev.hermes.pocket

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val Amber=Color(0xFFFFBD94)

@Composable internal fun PocketHeader(s:Screen,vm:Pocket,mood:Mood=s.mood){
    var expanded by remember(s.tab){ mutableStateOf(false) }
    val keyboard=LocalSoftwareKeyboardController.current
    val destinations=remember { listOf(Tab.Chat to Glyph.Chat, Tab.Skills to Glyph.Library,
        Tab.Cron to Glyph.Clock,Tab.Setup to Glyph.Sliders) }
    fun label(tab:Tab)=if(tab==Tab.Skills)"Library" else tab.name
    BackHandler(expanded){expanded=false}
    Row(Modifier.fillMaxWidth().padding(top=9.dp,bottom=6.dp),verticalAlignment=Alignment.CenterVertically){
        Box(Modifier.size(54.dp).clip(CircleShape).background(Lime.copy(.055f))
            .border(1.dp,Lime.copy(.17f),CircleShape).padding(3.dp)
            .clickable(onClickLabel="Open Obsidian vault"){keyboard?.hide();vm.navigate(Tab.Vault)}){
            Sprig(mood,Modifier.fillMaxSize())
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)){
            Text("Hermes",fontSize=23.sp,lineHeight=26.sp,letterSpacing=(-.8).sp,fontWeight=FontWeight.Bold)
            Row(verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.size(6.dp).background(if(s.preview)Amber else if(s.ready)Lime else Muted,
                    androidx.compose.foundation.shape.CircleShape))
                Spacer(Modifier.width(6.dp))
                Text(s.status,color=Muted,fontSize=13.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
        }
        if(s.tab==Tab.Chat)TextButton({vm.fresh()},enabled=s.ready && !s.busy,
            colors=ButtonDefaults.textButtonColors(containerColor=Card,contentColor=Mint),
            contentPadding=PaddingValues(horizontal=13.dp,vertical=8.dp)){
            Mark(Glyph.Pen,LocalContentColor.current,Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
            Text("Fresh context",fontSize=13.sp)
        }
    }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
        .semantics { stateDescription=if(expanded)"Expanded" else "Collapsed" }
        .clickable(onClickLabel=if(expanded)"Collapse navigation" else "Expand navigation"){
            keyboard?.hide()
            expanded=!expanded
        }.heightIn(min=46.dp),verticalAlignment=Alignment.CenterVertically){
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(Color.Transparent,Line))))
        Row(Modifier.padding(horizontal=9.dp).background(Raised,CircleShape).padding(horizontal=13.dp,vertical=5.dp),
            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
            Mark(destinations.first{it.first==s.tab}.second,Lime,Modifier.size(15.dp))
            Text(if(expanded)"Navigate" else label(s.tab),color=Color(0xFFEDF6E9),
                fontSize=13.sp,lineHeight=17.sp,fontWeight=FontWeight.Medium)
            Icon(if(expanded)Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,null,Modifier.size(16.dp),tint=Muted)
        }
        Box(Modifier.weight(1f).height(1.dp).background(Brush.horizontalGradient(listOf(Line,Color.Transparent))))
    }
    androidx.compose.animation.AnimatedVisibility(visible=expanded){
        Row(Modifier.fillMaxWidth().padding(bottom=8.dp).background(Card,Tile).padding(5.dp)){
            destinations.forEach { (tab,icon) ->
                val active=s.tab==tab
                val tint=if(active)Ink else Muted
                Column(Modifier.weight(1f).clip(RoundedCornerShape(17.dp))
                    .background(if(active)Lime else Color.Transparent)
                    .selectable(active,role=Role.Tab){expanded=false;if(!active)vm.navigate(tab)}
                    .padding(vertical=9.dp),horizontalAlignment=Alignment.CenterHorizontally,
                    verticalArrangement=Arrangement.spacedBy(4.dp)){
                    Mark(icon,tint)
                    Text(label(tab),color=tint,fontSize=13.sp,lineHeight=17.sp,fontWeight=FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable internal fun Workspace(s:Screen,vm:Pocket) {
    val notes by vm.notes.ui.collectAsStateWithLifecycle()
    val screens=rememberSaveableStateHolder()
    val onChat=s.tab==Tab.Chat
    BackHandler(!onChat){vm.navigate(Tab.Chat)}
    Column(Modifier.fillMaxSize()) {
        if(!onChat && s.tab!=Tab.Vault)Column(Modifier.padding(horizontal=18.dp)){PocketHeader(s,vm)}
        if(!onChat && s.challenge!=null) {
            TextButton({vm.navigate(Tab.Chat)},Modifier.fillMaxWidth()){Text("Hermes needs you · Review in chat")}
        }
        Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.TopCenter){
            screens.SaveableStateProvider(s.tab.name){
                when(s.tab){
                    Tab.Chat -> Chat(s,vm)
                    Tab.Skills -> LibraryPage(s,vm)
                    Tab.Cron -> CronPage(s,vm)
                    Tab.Vault -> VaultPage(s,vm,notes)
                    Tab.Setup -> SetupPage(s,vm)
                }
            }
        }
    }
    s.panel?.let {Library(it,vm,s)}
    if(s.pendingDraft.isNotBlank()){
        AlertDialog(onDismissRequest={vm.consumeShare()},title={Text("Shared with Pocket")},
            text={Column {
                Text(s.pendingDraft,maxLines=5,overflow=TextOverflow.Ellipsis,color=Muted)
                Spacer(Modifier.height(15.dp))
                Button({vm.askShared()},Modifier.fillMaxWidth()){Text("Ask Hermes")}
                OutlinedButton({
                    vm.notes.create(s.pendingDraft)
                    vm.consumeShare()
                    vm.navigate(Tab.Vault)
                },Modifier.fillMaxWidth(),enabled=notes.note==null && !notes.loading){Text("Save to Obsidian")}
                if(notes.note!=null) Text("Close the open note first to start a new one.",color=Amber)
                else Text("Review the draft before sending or saving.",color=Muted,fontSize=13.sp)
            }},
            confirmButton={TextButton({vm.consumeShare()}){Text("Cancel")}})
    }
}

@Composable private fun Heading(title:String,subtitle:String,action:String="",go:()->Unit={}){
    Row(Modifier.fillMaxWidth().padding(vertical=16.dp),verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f)){
            Text(title,fontSize=27.sp,fontWeight=FontWeight.SemiBold)
            Text(subtitle,color=Muted,fontSize=13.sp,lineHeight=19.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
        }
        if(action.isNotEmpty()) TextButton(go){Text(action)}
    }
}

@Composable private fun Entry(name:String,detail:String="",tag:String="",click:()->Unit){
    val (symbol,tone)=when(name.lowercase()){
        "model" -> Glyph.Spark to Lime
        "default for new chats" -> Glyph.Chat to Mint
        "connected apps" -> Glyph.Plug to Peach
        "skills" -> Glyph.Library to Lilac
        "obsidian" -> Glyph.Gem to Lilac
        "web-search" -> Glyph.Globe to Mint
        else -> Glyph.Layers to listOf(Mint,Peach,Lime,Lilac)[name.hashCode().ushr(1)%4]
    }
    Row(Modifier.fillMaxWidth().padding(bottom=9.dp).spotlight(tone,RoundedCornerShape(17.dp))
        .clickable(onClick=click).padding(horizontal=13.dp,vertical=14.dp),verticalAlignment=Alignment.CenterVertically){
        IconTile(symbol,tone)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)){
            Text(name,fontWeight=FontWeight.Medium,maxLines=2,overflow=TextOverflow.Ellipsis)
            if(detail.isNotBlank()) Text(detail,color=Muted,fontSize=13.sp,lineHeight=19.sp,maxLines=3,overflow=TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        if(tag.isNotEmpty()) Badge(tag,if(tag=="Off")Muted else tone)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight,null,tint=Muted,modifier=Modifier.size(20.dp))
    }
}

@Composable private fun Search(value:String,hint:String,change:(String)->Unit){
    OutlinedTextField(value,change,Modifier.fillMaxWidth().padding(bottom=10.dp),
        leadingIcon={Icon(Icons.Default.Search,null)},shape=RoundedCornerShape(17.dp),
        placeholder={ Text(hint) },singleLine=true)
}

@Composable internal fun SkillsPage(s:Screen,vm:Pocket){
    var search by rememberSaveable {mutableStateOf("")}
    var confirm by remember {mutableStateOf(false)}
    val skill=s.detail
    Column(Modifier.widthIn(max=680.dp).fillMaxSize().padding(horizontal=20.dp)){
        if(skill==null){
            Heading("Skills","${s.skills.count{it.enabled}} enabled · ${s.skills.size} installed","Refresh"){vm.skills()}
            Search(search,"Find a skill"){search=it}
            if(s.skillStatus.isNotBlank()) Text(s.skillStatus,color=Muted)
            val filtered=s.skills.filter {it.name.contains(search,true) || it.summary.contains(search,true)}
            if(filtered.isEmpty() && search.isNotBlank()) Text("No matching skills",color=Muted)
            LazyColumn {
                items(filtered){item ->
                    Entry(item.name,item.summary,if(item.enabled)item.origin.ifBlank {"On"} else "Off"){vm.skill(item)}
                }
            }
        }else{
            BackHandler {vm.backToSkills()}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                TextButton({vm.backToSkills()}){Text("‹  All skills")}
                TextButton({confirm=true},enabled=s.ready && !s.busy){Text(if(skill.enabled)"Disable" else "Enable")}
            }
            Heading(skill.name,skill.origin+" · "+if(skill.enabled)"Enabled" else "Disabled")
            if(s.skillStatus.isNotBlank()) Text(s.skillStatus,color=Lime)
            SelectionContainer{Text(s.skillBody,Modifier.verticalScroll(rememberScrollState()).padding(bottom=24.dp),
                color=Muted,fontSize=15.sp,lineHeight=23.sp)}
            if(confirm) AlertDialog(onDismissRequest={confirm=false},
                title={Text(if(skill.enabled)"Disable this skill?" else "Enable this skill?")},
                text={Text("This changes ${skill.name} for the current Hermes profile, including other clients.")},
                confirmButton={TextButton({confirm=false;vm.toggleSkill(skill)}){Text("Apply")}},
                dismissButton={TextButton({confirm=false}){Text("Cancel")}})
        }
    }
}

private const val GUIDE="https://github.com/hzng/hermes-pocket/blob/main/docs/phone-guide.md"
@Composable internal fun Guide(anchor:String,label:String){
    val open=LocalUriHandler.current
    TextButton({open.openUri("$GUIDE#$anchor")}){Text(label)}
}

@Composable private fun VaultPage(s:Screen,vm:Pocket,v:Vault){
    val notes=vm.notes
    val n=v.note
    val browserState=rememberSaveableStateHolder()
    var search by rememberSaveable {mutableStateOf("")}
    var discard by remember {mutableStateOf(false)}
    val close={ if(n?.dirty==true) discard=true else notes.close() }
    BackHandler(n!=null){close()}
    LaunchedEffect(s.ready){
        if(s.ready && n==null && !v.loading) notes.list()
    }
    Column(Modifier.widthIn(max=720.dp).fillMaxSize().padding(horizontal=20.dp)){
        if(n==null){
            Row(Modifier.fillMaxWidth().padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically){
                IconButton({vm.navigate(Tab.Chat)}){ Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft,"Back to chat") }
                Column(Modifier.weight(1f)){
                    Text("Vault",fontSize=24.sp,fontWeight=FontWeight.SemiBold)
                    Text(v.name.ifBlank {if(s.ready)"Obsidian" else "Offline"},color=Muted,fontSize=13.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
                IconButton({notes.list()},enabled=s.ready && !v.loading){Icon(Icons.Default.Refresh,"Refresh vault",tint=Muted)}
                TextButton({notes.create()},enabled=!v.loading){Text("New note")}
            }
            Search(search,"Find a note by path"){search=it}
        }else{
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                TextButton(close,enabled=!v.loading){Text("‹  Vault")}
                Text(when {v.loading->"Saving…";n.dirty->"Unsaved";else->v.notice},color=Muted,fontSize=13.sp)
                TextButton({notes.save()},enabled=n.dirty && !v.loading && s.ready && !v.conflict){Text("Save")}
            }
        }
        if(v.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(!s.ready) Text("Reconnect to the Pi to read or save notes.",color=Amber)
        if(v.problem.isNotBlank()){
            Text(v.problem,color=Amber,fontSize=14.sp,lineHeight=20.sp)
            if(v.conflict){
                Row {
                    TextButton({notes.copyDraft()}){Text("Save as copy")}
                    if(n!=null) TextButton({discard=true}){Text("Discard draft")}
                }
            }
            if(v.missing || v.name.isEmpty()) Guide("connect-obsidian","Set up the Pi plugin")
        }
        if(n!=null){
            if(n.version.isEmpty()){
                OutlinedTextField(n.path,{notes.edit(n.copy(path=it))},Modifier.fillMaxWidth(),
                    enabled=!v.loading,singleLine=true,label={Text("Note name or folder/name.md")})
            } else Text(n.path,fontWeight=FontWeight.Medium,maxLines=2,overflow=TextOverflow.Ellipsis)
            OutlinedTextField(n.text,{notes.edit(n.copy(text=it))},Modifier.fillMaxWidth().weight(1f).padding(vertical=12.dp),
                readOnly=v.loading,placeholder={Text("Write in Markdown…")},shape=RoundedCornerShape(18.dp))
            if(discard) AlertDialog(onDismissRequest={discard=false},title={Text("Discard unsaved edits?")},
                text={Text("The saved note on your Pi stays as it is.")},
                confirmButton={TextButton({discard=false;notes.close()}){Text("Discard")}},
                dismissButton={TextButton({discard=false}){Text("Keep editing")}})
        }else{
            browserState.SaveableStateProvider("browser"){
                VaultBrowser(notes,v,search,s.ready && !v.loading)
            }
        }
    }
}
@Composable private fun SetupPage(s:Screen,vm:Pocket){
    val context=LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){
        denied=!it
        vm.alerts(it)
    }
    Column(Modifier.widthIn(max=680.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=20.dp)){
        Heading("Setup",if(s.preview)"Explore your workspace" else s.host,if(s.preview)"" else "Reconnect"){vm.check()}
        Column(Modifier.fillMaxWidth().padding(bottom=16.dp).spotlight(Mint,strong=true)){
            Column(Modifier.fillMaxWidth().horizon().padding(start=17.dp,end=100.dp,top=18.dp,bottom=18.dp)){
                Text(s.status,color=if(s.ready)Lime else Peach,fontSize=18.sp,fontWeight=FontWeight.SemiBold)
                Text(if(s.preview)"Sample data stays in memory." else "Hermes ${s.version.ifBlank{"—"}} · ${s.route.name}",
                    color=Color(0xFFE1EDE6),fontSize=14.sp,lineHeight=20.sp)
            }
            if(!s.preview)Column(Modifier.padding(horizontal=16.dp,vertical=12.dp)){
                val profile=if(s.profile.endsWith("/.hermes")) "Default" else s.profile.substringAfterLast('/')
                Text("Profile · ${profile.ifBlank{"—"}}",color=Muted)
                Text("${s.commands} commands · ${s.capabilities.size} capabilities",color=Muted,fontSize=13.sp)
                if(s.error.isNotBlank()) Text(s.error,color=Amber)
                if(s.setup.isNotBlank()) Text(s.setup,Modifier.padding(top=8.dp))
                TextButton({vm.readiness()},enabled=s.ready){Text("Check provider and runtime")}
            }
        }
        Entry("Model",s.model.ifBlank{"Choose an available provider"},"Choose"){vm.models()}
        if(!s.preview) Entry("Default for new chats","Save a provider and model on the Pi","Review"){vm.models(true)}
        Entry("Connected apps","Review connected services on your account"){vm.connectors()}
        Entry("Skills","Browse or enable skills for this profile"){vm.navigate(Tab.Skills)}
        Entry("Obsidian","Browse and edit your vault"){vm.navigate(Tab.Vault)}
        if(!s.preview){
            Row(Modifier.fillMaxWidth().padding(vertical=14.dp),verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text("Reply & approval alerts",fontWeight=FontWeight.Medium)
                    Text("Get notified when Hermes replies in the background or needs approval. Watches each request for up to 30 minutes.",
                        fontSize=13.sp,lineHeight=19.sp,color=Muted)
                }
                Switch(s.alerts && TurnWatch.allowed(context),{enable ->
                    denied=false
                    when {
                        !enable -> vm.alerts(false)
                        TurnWatch.allowed(context) -> vm.alerts(true)
                        Build.VERSION.SDK_INT>=33 -> permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        else -> denied=true
                    }
                })
            }
            if(denied || s.alerts && !TurnWatch.allowed(context)){
                TextButton({context.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,context.packageName))}){Text("Open notification settings")}
            }
            HorizontalDivider(color=Line)
        }
        Text("Conversation",Modifier.padding(top=20.dp),color=Lime,fontWeight=FontWeight.Medium)
        Row{
            TextButton({vm.compress()},enabled=s.ready && !s.busy){Text("Compact context")}
            TextButton({vm.fresh()},enabled=s.ready && !s.busy){Text("Start fresh")}
        }
        Text("Fresh context starts a new Hermes session in the same timeline.",color=Muted,fontSize=14.sp)
        if(!s.preview){
            Text("Chat history",Modifier.padding(top=16.dp),color=Lime,fontWeight=FontWeight.Medium)
            Text(s.archiveStatus,Modifier.padding(top=6.dp))
            if(s.syncingHistory)LinearProgressIndicator(Modifier.fillMaxWidth().padding(top=6.dp))
            Text("Keep Pocket open for the first sync. Scroll up in Chat to load older messages.",color=Muted,fontSize=14.sp)
            Row{
                TextButton({vm.retryHistory()},enabled=s.ready && !s.syncingHistory){Text("Sync history")}
                Guide("chat-history","Pi setup")
            }
        }
        if(!s.preview){
            Text("Host settings",Modifier.padding(top=20.dp),color=Lime,fontWeight=FontWeight.Medium)
            Text("For accounts and provider credentials, use the Hermes Webapp directly. Keep SSH access for recovery.",color=Muted,fontSize=14.sp)
            TextButton({context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(s.host)))}){Text("Open Hermes Webapp ↗")}
            Guide("recover-access","Recover with SSH")
            SelectionContainer { Text("hermes webapp --status\ntailscale serve status",fontFamily=FontFamily.Monospace,color=Muted,fontSize=13.sp) }
        }
        Spacer(Modifier.height(16.dp))
        TextButton({if(s.preview)vm.forget() else confirm=true}){Text(if(s.preview)"Exit preview" else "Forget this device",color=Amber)}
        Spacer(Modifier.height(20.dp))
    }
    if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("Forget this phone’s chat?")},
        text={Text("Remove the login, local messages, unsynced data and the link to this phone’s archive. Copies already on the Pi remain there. Re-pairing starts a new timeline.")},
        confirmButton={TextButton({confirm=false;vm.forget()}){Text("Forget",color=Amber)}},
        dismissButton={TextButton({confirm=false}){Text("Cancel")}})
}
