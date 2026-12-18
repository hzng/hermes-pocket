package dev.hermes.pocket

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable internal fun LibraryPage(s:Screen,vm:Pocket){
    var formats by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()){
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=8.dp)){
            listOf("Skills","Formats").forEachIndexed {i,name ->
                SegmentedButton(selected=formats==(i==1),onClick={formats=i==1},
                    colors=SegmentedButtonDefaults.colors(activeContainerColor=Lime.copy(.14f),activeContentColor=Lime),
                    shape=SegmentedButtonDefaults.itemShape(i,2)){Text(name)}
            }
        }
        if(formats)FormatsPage(vm.studio) else SkillsPage(s,vm)
    }
}

@Composable private fun FormatsPage(studio:FormatStudio){
    val shelf by studio.ui.collectAsStateWithLifecycle()
    var open by rememberSaveable {mutableStateOf("")}
    var previewId by rememberSaveable {mutableStateOf("")}
    var history by rememberSaveable {mutableStateOf(false)}
    var removing by remember { mutableStateOf<Format?>(null) }
    removing?.let { f ->
        AlertDialog(onDismissRequest={removing=null}, containerColor=Card,
            title={Text("Remove format?")},
            text={Text("Remove “"+f.title+"” from this phone? Chat falls back to text. Child formats keep their current fields. Drafts and Obsidian backups stay available.")},
            dismissButton={TextButton({removing=null}){Text("Cancel")}},
            confirmButton={TextButton({studio.remove(f.id,f.revision);removing=null}){Text("Remove format")}})
    }
    if(open.isNotEmpty())Optimize(studio,shelf,open,emptyList(),"",previewId=previewId){open="";previewId=""}
    val groups=remember(shelf.formats,shelf.drafts){formatGroups(shelf.formats,shelf.drafts)}
    val codes=remember(shelf.drafts){draftCodes(shelf.drafts)}
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        item{
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text("Formats",fontSize=25.sp,fontWeight=FontWeight.SemiBold)
                    Text(shelf.status.ifBlank{"Waiting for Hermes"},fontSize=13.sp,color=Muted)
                }
                if(!shelf.demo) TextButton({studio.retry()}){Text("Sync")}
            }
            if(shelf.writes.isNotEmpty())Text("Backup pending · ${shelf.writes.size} files",color=Lime)
            if(!shelf.online)Guide("optimize-agent","Set up Pocket Notes on your Pi")
            if(shelf.formats.isEmpty() && shelf.drafts.isEmpty()){
                Spacer(Modifier.height(24.dp))
                Text("Make a reply easier to scan",fontSize=19.sp)
                Text("Hold a message in Chat and choose Optimize Agent. Describe what you’d like to see, then preview the format here.",color=Muted)
            }
        }
        item { Text("Implemented",color=Lime) }
        if(groups.implemented.isEmpty())item{ Text("Supported formats will appear here.",color=Muted) }
        for(implemented in listOf(true,false)){
            if(!implemented) {
                item{Text("Drafts",color=Lime)}
                if(groups.drafts.isEmpty())item{Text("No unfinished drafts.",color=Muted)}
            }
            val section=if(implemented) groups.implemented else groups.drafts
            for(group in section){
                val indent=(12*minOf(group.depth,4)).dp
                item(key="group-$implemented-${group.id}"){
                    Text((if(group.depth>0)"└ " else "")+(group.id ?: "Awaiting format ID"),
                        Modifier.padding(start=indent),color=Muted,fontFamily=FontFamily.Monospace,fontSize=13.sp)
                }
                group.approved?.let { f ->
                    item(key="format-"+f.id){
                        Column(Modifier.padding(start=indent).fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp)).background(Card).padding(16.dp)){
                            Row(verticalAlignment=Alignment.CenterVertically){
                                Column(Modifier.weight(1f)){
                                    Text(if(f.enabled)"Active" else "Off",color=if(f.enabled)Lime else Muted,fontSize=13.sp)
                                    Text(f.title,fontSize=18.sp)
                                }
                                Switch(f.enabled,{studio.toggle(f.id)})
                            }
                            Text(f.rule,color=Muted)
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                                TextButton({previewId=f.id;open=newId()}){Text("Preview & edit")}
                                TextButton({removing=f}){Text("Remove format",color=Muted)}
                            }
                        }
                    }
                }
                items(group.drafts,key={"draft-"+it.key}){d ->
                    val code=codes.getValue(d.key)
                    Column(Modifier.padding(start=indent).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(Card).clickable{open=d.key}.padding(16.dp)){
                        Text("Draft $code",color=Muted,fontFamily=FontFamily.Monospace,fontSize=13.sp)
                        Text(d.name,fontWeight=FontWeight.Medium,fontSize=18.sp)
                        Text(when{
                            implemented->"Needs approval  ·  Review & apply   ›"
                            d.problem.isNotEmpty()->d.problem
                            d.pending!=null->if(shelf.online)"Working on a draft…" else "Waiting to reconnect"
                            d.layout?.gaps?.isNotEmpty()==true->"Needs an app update"
                            else->"Review draft   ›"
                        },color=if(implemented)Lime else Muted)
                        RemoveDraft(studio,d,code)
                    }
                }
            }
        }
        if(shelf.history.isNotEmpty())item{
            TextButton({history=!history}){Text(if(history)"Hide vault history" else "Vault history  ·  ${shelf.history.size}")}
        }
        if(history)items(shelf.history){a ->
            Column(Modifier.fillMaxWidth().clickable(enabled=shelf.online){studio.restore(a)}.padding(10.dp)){
                Text(a.title)
                Text(a.area+" · "+a.name.substringAfter("--").take(8)+"  ·  Restore for review",color=Muted,fontSize=13.sp)
            }
        }
    }
}

@Composable private fun RemoveDraft(studio:FormatStudio,draft:Proposal,code:String,after:()->Unit={}){
    var confirm by remember(draft.key,draft.revision){ mutableStateOf(false) }
    TextButton({confirm=true}){Text("Remove draft",color=Muted)}
    if(confirm) AlertDialog(onDismissRequest={confirm=false},containerColor=Card,
        title={Text("Remove draft?")},
        text={Text("Remove “"+draft.name+"” ($code) from this phone? Approved formats and existing Obsidian backups stay available."+
            if(draft.pending!=null)" Work already sent to Hermes may still finish on the Pi." else "")},
        dismissButton={TextButton({confirm=false}){Text("Cancel")}},
        confirmButton={TextButton({confirm=false;studio.discard(draft.key,draft.revision);after()}){Text("Remove draft")}})
}

@Composable internal fun Optimize(studio:FormatStudio,shelf:Shelf,id:String,history:List<Turn>,target:String,
                                 separate:Boolean=false,previewId:String="",close:()->Unit){
    val d=shelf.drafts.find{it.key==id}
    val code=remember(shelf.drafts,id){draftCodes(shelf.drafts)[id]}
    val base=if(d==null) shelf.formats[previewId] else d.layout
    val reviewContext=target.isNotEmpty() && d?.feedback.isNullOrEmpty() && d?.pending==null
    val editingReply=reviewContext && base!=null
    val initial=remember(id){selectedExchanges(history,target).flatMap{
        listOfNotNull(if(it.question.isNotBlank())it.id+"q" else null,if(it.answer.isNotBlank())it.id+"a" else null)
    }}
    var included by rememberSaveable(id){mutableStateOf(initial)}
    var expand by rememberSaveable(id){mutableStateOf(false)}
    var feedback by rememberSaveable(id){mutableStateOf("")}
    var includeSetup by rememberSaveable(id){mutableStateOf(false)}
    val revision=d?.revision ?: base?.revision
    var parent by rememberSaveable(id,revision){mutableStateOf(base?.parent.orEmpty())}
    var rule by rememberSaveable(id,revision){mutableStateOf(base?.rule.orEmpty())}
    var applying by rememberSaveable(id){mutableStateOf<String?>(null)}
    val layout=remember(base,parent,rule,shelf.formats){
        runCatching {base?.copy(parent=parent,rule=rule)?.checkParent(shelf.formats)}.getOrNull()
    }
    val pending=d?.pending!=null
    LaunchedEffect(applying,d,revision){
        if(applying!=null && d==null && (previewId.isBlank() || applying!=revision))close()
    }
    Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)){
        Surface(Modifier.fillMaxSize(),color=Page){
            Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal=18.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text("Optimize Agent",Modifier.weight(1f),fontSize=21.sp,fontWeight=FontWeight.SemiBold)
                    TextButton(close){Text("Close")}
                }
                HorizontalDivider(color=Line)
                LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(14.dp),
                    contentPadding=PaddingValues(vertical=14.dp)){
                    item{
                        if(code!=null){
                            Text("Draft $code",fontFamily=FontFamily.Monospace,color=Lime,fontSize=14.sp)
                            if(base!=null)Text(base.id,fontFamily=FontFamily.Monospace,color=Muted,fontSize=13.sp)
                        }else if(base!=null){
                            Text(base.title,color=Lime)
                            Text(base.id,fontFamily=FontFamily.Monospace,color=Muted,fontSize=13.sp)
                        }else Text(when {
                            separate -> "Create new format"
                            shelf.demo -> "Offline sample · Try “table”, “flights”, “timeline” or “places”"
                            else -> "Separate Hermes session"
                        },color=Lime)
                        if(!shelf.online){
                            Text(shelf.status.ifBlank{"Offline. Requests wait for the Pi."},color=Muted)
                            Guide("optimize-agent","Pi setup instructions")
                        }
                    }
                    if(reviewContext){
                        item{
                            TextButton({expand=!expand}){
                                Text(if(expand)"Done selecting  ·  ${included.size}/24" else "Review context  ·  ${included.size} messages  ›")
                            }
                            if(!expand){
                                val picked=history.find{it.id==target}
                                if(picked!=null)Text(excerpt(renderReply(picked.answer,shelf.formats).text.ifBlank{picked.question}),
                                    maxLines=4,overflow=TextOverflow.Ellipsis,color=Muted)
                            }
                        }
                        if(expand)items(history.asReversed(),key={it.id}){t ->
                            Column{
                                for((key,text) in listOf(t.id+"q" to t.question,t.id+"a" to renderReply(t.answer,shelf.formats).text)){
                                    if(text.isBlank())continue
                                    Row(Modifier.fillMaxWidth().clickable(enabled=key in included || included.size<24){
                                        included=if(key in included)included-key else included+key
                                    },verticalAlignment=Alignment.CenterVertically){
                                        Checkbox(key in included,null,Modifier.padding(10.dp))
                                        Text(excerpt(text),maxLines=3,overflow=TextOverflow.Ellipsis,fontSize=14.sp)
                                    }
                                }
                            }
                        }
                    }
                    if((pending || base==null) && !d?.feedback.isNullOrEmpty())item{ Text(d!!.feedback.last(),color=Muted,maxLines=5) }
                    if(d!=null && d.problem.isNotEmpty())item{Text(d.problem,color=Lime)}
                    if(pending)item{
                        if(d?.problem.isNullOrBlank() && shelf.online)LinearProgressIndicator(Modifier.fillMaxWidth())
                        TextButton({studio.retry()}){Text("Check request")}
                    }
                    if(editingReply)item{
                        OutlinedTextField(feedback,{feedback=it.take(4000)},Modifier.fillMaxWidth(),minLines=2,maxLines=6,
                            label={Text("What should change?")})
                    }
                    if(base!=null && !pending){
                        item{
                            when{
                                layout==null -> Text("Restore the parent first or choose a different category.")
                                layout.gaps.isNotEmpty() -> Text("Draft saved · Needs an app update", color=Lime)
                                layout.ready -> {
                                    Text(when {
                                        d!=null -> "Preview  ·  Needs approval"
                                        base.settingsChanged(rule,parent) -> "Preview  ·  Unsaved changes"
                                        base.enabled -> "Preview  ·  Active"
                                        else -> "Preview  ·  Off"
                                    },Modifier.padding(bottom=12.dp),color=Muted,fontSize=13.sp)
                                    FormatCards(layout,layout.sample)
                                }
                                else -> Text("This draft needs a rule and a complete example. Refine it below.")
                            }
                        }
                        if (layout != null) {
                            item {
                                val format = remember(layout.id, layout.fields) { layout.outputFormat() }
                                DraftText("Hermes output format", format, "Copy", monospaced=true)
                            }
                            item {
                                val editing=layout.id in shelf.formats
                                val prompt=remember(layout,includeSetup,editing) {
                                    layout.handoff(includeSetup,editing)
                                }
                                DraftText("Prompt",prompt,"Copy Codex prompt"){
                                    Row(Modifier.fillMaxWidth().toggleable(includeSetup,role=Role.Checkbox,
                                        onValueChange={includeSetup=it}).heightIn(min=52.dp),
                                        verticalAlignment=Alignment.CenterVertically){
                                        Checkbox(includeSetup,null)
                                        Spacer(Modifier.width(10.dp))
                                        Text("Include setup context for a new Codex session",
                                            fontSize=14.sp,lineHeight=19.sp)
                                    }
                                }
                            }
                        }
                        item{
                            var menu by remember {mutableStateOf(false)}
                            Box{
                                TextButton({menu=true}){Text("Parent  ·  "+parent.ifBlank{"None"}+"  ▾")}
                                DropdownMenu(expanded=menu,onDismissRequest={menu=false}){
                                    (listOf("")+shelf.formats.keys.filter{it!=base.id}).forEach{option ->
                                        DropdownMenuItem(text={Text(option.ifBlank{"None"})},onClick={parent=option;menu=false})
                                    }
                                }
                            }
                            OutlinedTextField(rule,{rule=it.take(600)},Modifier.fillMaxWidth(),label={Text("When to use this format")})
                        }
                    }
                    if(!pending && !editingReply)item{
                        OutlinedTextField(feedback,{feedback=it.take(4000)},Modifier.fillMaxWidth(),minLines=2,maxLines=6,
                            label={Text(if(d!=null)"Refine this draft" else if(base!=null)"What should change?" else "What would work better?")},
                            placeholder={Text("Show each place with a time and Directions.")})
                        if(d==null && base!=null)Text("Refine creates a draft for review.",color=Muted,fontSize=13.sp)
                        else if(d==null && !shelf.demo)Text("The preview and its sample data will be saved in your vault.",color=Muted,fontSize=13.sp)
                    }
                    if(d!=null && code!=null)item{
                        RemoveDraft(studio,d,code,close)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    if(!pending)OutlinedButton({
                        val context=if(!reviewContext)emptyList() else history.mapNotNull {t ->
                            val q=if(t.id+"q" in included)t.question else ""
                            val a=if(t.id+"a" in included)t.answer else ""
                            if(q.isEmpty() && a.isEmpty())null else t.copy(question=q,answer=a)
                        }
                        studio.propose(id,feedback,context,layout,separate)
                        feedback=""
                        expand=false
                    },Modifier.weight(1f),enabled=feedback.isNotBlank() && (base==null || layout!=null)){
                        Text(if(d==null && base==null)"Create preview" else "Refine")
                    }
                    if(base!=null && !pending)Button({
                        applying=revision
                        if(d==null)studio.applySettings(base,rule,parent)
                        else studio.apply(id,rule,parent,d.revision)
                    },Modifier.weight(1f),enabled=layout?.ready==true && feedback.isBlank() &&
                        (if(d==null)base.settingsChanged(rule,parent) else d.problem.isEmpty())){
                        Text(if(d==null)"Apply changes" else "Apply format")
                    }
                }
            }
        }
    }
}

@Composable private fun DraftText(title:String, content:String, copyLabel:String, monospaced:Boolean=false,
                                  options:@Composable ()->Unit={}) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(content) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            kotlinx.coroutines.delay(1500)
            copied = false
        }
    }
    Column(Modifier.fillMaxWidth().background(Card, RoundedCornerShape(16.dp)).padding(horizontal=14.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically){
            Text(title, Modifier.weight(1f), fontWeight=FontWeight.SemiBold)
            TextButton({clipboard.setText(AnnotatedString(content));copied=true}) {
                Crossfade(copied, animationSpec=tween(140), label="Copy confirmation") { done ->
                    Text(if (done) "✓ Copied" else copyLabel)
                }
            }
        }
        options()
        HorizontalDivider(color=Line)
        Text(content, Modifier.padding(top=10.dp,bottom=14.dp),
            fontSize=if (monospaced) 13.sp else 15.sp, lineHeight=if (monospaced) 18.sp else 22.sp,
            fontFamily=if (monospaced) FontFamily.Monospace else null)
    }
}
