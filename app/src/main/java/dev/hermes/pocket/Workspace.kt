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
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val Amber=Color(0xFFFFBD94)

@Composable internal fun Workspace(s:Screen,vm:Pocket) {
    val notes by vm.notes.ui.collectAsStateWithLifecycle()
    val screens=rememberSaveableStateHolder()
    val keyboard=LocalSoftwareKeyboardController.current
    val onChat=s.tab==Tab.Chat
    BackHandler(!onChat){vm.navigate(Tab.Chat)}
    Column(Modifier.fillMaxSize()) {
        if(!onChat && s.challenge!=null) {
            TextButton({vm.navigate(Tab.Chat)},Modifier.fillMaxWidth()){Text("Hermes needs you · Review in chat")}
        }
        Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.TopCenter){
            screens.SaveableStateProvider(s.tab.name){
                when(s.tab){
                    Tab.Chat -> Chat(s,vm)
                    Tab.Skills -> SkillsPage(s,vm)
                    Tab.Vault -> VaultPage(s,vm,notes)
                    Tab.Setup -> SetupPage(s,vm)
                }
            }
        }
        if(WindowInsets.ime.getBottom(LocalDensity.current)==0){
            HorizontalDivider(color=Line)
            Row(Modifier.fillMaxWidth().background(Page).padding(vertical=4.dp,horizontal=8.dp)){
                Tab.entries.forEach { tab ->
                    val selected=s.tab==tab
                    val tint=if(selected)Lime else Muted
                    val icon=when(tab){
                        Tab.Chat -> Icons.Default.Home
                        Tab.Skills -> Icons.AutoMirrored.Filled.List
                        Tab.Vault -> Icons.Default.Edit
                        Tab.Setup -> Icons.Default.Settings
                    }
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                        .background(if(selected)Lime.copy(.075f) else Color.Transparent)
                        .clickable { keyboard?.hide();if(!selected)vm.navigate(tab) }.padding(vertical=8.dp),
                        horizontalAlignment=Alignment.CenterHorizontally){
                        Icon(icon,null,Modifier.size(21.dp),tint=tint)
                        Text(tab.name,color=tint,fontSize=12.sp,lineHeight=18.sp,fontWeight=FontWeight.Medium)
                    }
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
    Row(Modifier.fillMaxWidth().clickable(onClick=click).padding(vertical=15.dp),verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f)){
            Text(name,fontWeight=FontWeight.Medium,maxLines=2,overflow=TextOverflow.Ellipsis)
            if(detail.isNotBlank()) Text(detail,color=Muted,fontSize=13.sp,lineHeight=19.sp,maxLines=3,overflow=TextOverflow.Ellipsis)
        }
        if(tag.isNotEmpty()) Text(tag,Modifier.padding(start=8.dp),color=Lime,fontSize=12.sp)
    }
    HorizontalDivider(color=Line)
}

@Composable private fun Search(value:String,hint:String,change:(String)->Unit){
    OutlinedTextField(value,change,Modifier.fillMaxWidth().padding(bottom=10.dp),
        leadingIcon={Icon(Icons.Default.Search,null)},shape=RoundedCornerShape(17.dp),
        placeholder={ Text(hint) },singleLine=true)
}

@Composable private fun SkillsPage(s:Screen,vm:Pocket){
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
@Composable private fun Guide(anchor:String,label:String){
    val open=LocalUriHandler.current
    TextButton({open.openUri("$GUIDE#$anchor")}){Text(label)}
}

@Composable private fun VaultPage(s:Screen,vm:Pocket,v:Vault){
    val notes=vm.notes
    val n=v.note
    var search by rememberSaveable {mutableStateOf("")}
    var discard by remember {mutableStateOf(false)}
    val close={ if(n?.dirty==true) discard=true else notes.close() }
    BackHandler(n!=null){close()}
    LaunchedEffect(s.ready,n==null){
        if(s.ready && n==null && !v.loading) notes.list()
    }
    Column(Modifier.widthIn(max=720.dp).fillMaxSize().padding(horizontal=20.dp)){
        if(n==null){
            Heading("Obsidian",v.name.ifBlank {if(s.ready)"Personal vault" else "Offline"},"New note"){notes.create()}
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
            val filtered=v.paths.filter{it.contains(search,true)}
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                Text("${filtered.size} "+(if(filtered.size==1)"note" else "notes")+if(v.more)" loaded" else "",color=Muted)
                TextButton({notes.list()},enabled=s.ready && !v.loading){Text("Refresh")}
            }
            LazyColumn {
                items(filtered){path ->
                    Entry(path.substringAfterLast('/').substringBeforeLast('.'),path.substringBeforeLast('/',"")) {
                        if(s.ready && !v.loading) notes.read(path)
                    }
                }
                if(v.more)item{TextButton({notes.list(true)},enabled=!v.loading && s.ready){Text("Load more notes")}}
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
        Heading("Setup",if(s.preview)"Offline preview" else s.host,if(s.preview)"" else "Reconnect"){vm.check()}
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card).padding(18.dp)){
            Text(s.status,color=if(s.ready)Lime else Amber,fontWeight=FontWeight.SemiBold)
            if(!s.preview){
                Text("Hermes ${s.version.ifBlank{"—"}} · ${s.route.name}",Modifier.padding(top=6.dp))
                val profile=if(s.profile.endsWith("/.hermes")) "Default" else s.profile.substringAfterLast('/')
                Text("Profile · ${profile.ifBlank{"—"}}",color=Muted)
                Text("${s.commands} commands · ${s.capabilities.size} capabilities",color=Muted,fontSize=13.sp)
                if(s.error.isNotBlank()) Text(s.error,color=Amber)
                if(s.setup.isNotBlank()) Text(s.setup,Modifier.padding(top=8.dp))
                TextButton({vm.readiness()},enabled=s.ready){Text("Check provider and runtime")}
            }else Text("Sample data stays in memory.",color=Muted)
        }
        Entry("Model",s.model.ifBlank{"Choose an available provider"},"Choose"){vm.models()}
        if(!s.preview) Entry("Default for new chats","Save a provider and model on the Pi","Review"){vm.models(true)}
        Entry("Connected apps","Review connected services on your account"){vm.connectors()}
        Entry("Skills","Browse or enable skills for this profile"){vm.navigate(Tab.Skills)}
        Entry("Obsidian","Choose the vault on your Pi, then view and edit notes"){vm.navigate(Tab.Vault)}
        if(!s.preview){
            Row(Modifier.fillMaxWidth().padding(vertical=14.dp),verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text("Approval alerts",fontWeight=FontWeight.Medium)
                    Text("Watch an active turn for up to 30 minutes while locked. Tap the notification to review in chat.",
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
        Text("Earlier messages stay on this phone. Fresh context starts a separate mobile session.",color=Muted,fontSize=14.sp)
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
        text={Text("Remove the login, local history and unsaved note edits. The Pi keeps its sessions and any running work.")},
        confirmButton={TextButton({confirm=false;vm.forget()}){Text("Forget",color=Amber)}},
        dismissButton={TextButton({confirm=false}){Text("Cancel")}})
}
