package dev.hermes.pocket

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.*
import java.time.ZoneId

private val warning=Color(0xFFFFBD94)
private val surface=RoundedCornerShape(18.dp)
private fun cronError(e:Exception):String = when((e as? Status)?.code){
    401,403 -> "Hermes denied access. Check your signed-in profile."
    400,422 -> "Hermes rejected the request. Check the schedule and time zone."
    404 -> "Job or history unavailable on this Hermes profile. Refresh the list."
    else -> "Couldn’t load cron data. Check your connection and refresh."
}

@Composable internal fun CronPage(s:Screen,vm:Pocket){
    val client=remember(s.host,s.profile,s.preview){vm.scheduler(s)}
    val scope=rememberCoroutineScope()
    val ready=s.ready || s.preview
    var jobs by remember(client){mutableStateOf(emptyList<CronTask>())}
    var runs by remember(client){mutableStateOf(emptyList<CronRun>())}
    var replies by rememberSaveable {mutableStateOf(false)}
    var filter by rememberSaveable {mutableStateOf("")}
    var refresh by remember { mutableIntStateOf(0) }
    var count by remember {mutableIntStateOf(8)}
    var busy by remember {mutableStateOf(false)}
    var writing by remember {mutableStateOf(false)}
    var error by remember {mutableStateOf("")}
    var notice by remember {mutableStateOf("")}
    var editor by remember {mutableStateOf(false)}
    var change by remember {mutableStateOf<Pair<CronTask,CronAction>?>(null)}
    var opened by remember {mutableStateOf<CronRun?>(null)}
    val selected=jobs.firstOrNull{it.id==filter}
    val enabled=ready && !busy && !writing
    val zone=remember {ZoneId.systemDefault().id}
    val starters=remember(zone){starterJobs(zone)}
    val list=rememberLazyListState()
    fun switch(history:Boolean,id:String=""){
        filter=id
        replies=history
        count=8
        runs=emptyList()
        notice=""
        scope.launch { list.scrollToItem(0) }
    }
    BackHandler(replies){ switch(false) }

    LaunchedEffect(client,ready,refresh,replies,filter,count){
        if(!ready){busy=false;return@LaunchedEffect}
        busy=true
        error=""
        try{
            val current=withContext(Dispatchers.IO){client.jobs()}
            jobs=current
            if(replies){
                val targets=if(filter.isEmpty())current.sortedByDescending { it.last }.take(count)
                    else current.filter{it.id==filter}
                if(filter.isNotBlank() && targets.isEmpty()){filter="";return@LaunchedEffect}
                val results=mutableListOf<CronRun>()
                var failures=0
                for(job in targets){
                    ensureActive()
                    try{ results+=withContext(Dispatchers.IO){client.runs(job)} }
                    catch(e:CancellationException){throw e}
                    catch(e:Exception){ failures++;error=cronError(e) }
                }
                runs=results.sortedByDescending { it.at }
                if(failures>0)error="History unavailable for $failures of ${targets.size} jobs. $error"
            }
        }catch(e:CancellationException){throw e}
        catch(e:Exception){error=cronError(e)}
        finally{busy=false}
    }
    fun write(block:()->String){
        if(writing || !ready)return
        writing=true
        notice=""
        scope.launch {
            try{notice=withContext(Dispatchers.IO){block()}}
            catch(e:CancellationException){throw e}
            catch(e:Exception){
                notice=if(e is Status && e.code in 400..499)cronError(e)
                    else "Change unconfirmed. Check the refreshed jobs and replies before trying again."
            }finally{writing=false;refresh++}
        }
    }
    if(editor)CronSetup(starters,jobs,ready,s.preview,{editor=false}){specs ->
        editor=false
        switch(false)
        write {
            val added=client.add(specs)
            if(added==0)"Matching jobs already exist. Nothing changed."
            else "Created $added of ${specs.size} · Existing names skipped."
        }
    }
    change?.let { (job,action) ->
        AlertDialog(onDismissRequest={change=null},containerColor=Card,
            title={Text(action.title+" · "+job.name)},
            text={Text(when(action){
                CronAction.Pause -> "Stop future runs. A run already in progress may still finish."
                CronAction.Resume -> "Resume this schedule. Hermes may run a missed job. Delivery follows its existing settings."
                CronAction.Run -> "This starts a real run using the job’s configured tools and delivery destination. Model usage may be billed."
            }+"\n\nDelivery · "+job.delivery)},
            confirmButton={TextButton(enabled=enabled,onClick={
                change=null
                write{
                    client.change(job,action)
                    when(action){
                        CronAction.Pause -> "Schedule paused."
                        CronAction.Resume -> "Schedule resumed."
                        CronAction.Run -> "Run requested. Refresh Replies after the job finishes."
                    }
                }
            }){Text(action.title)}},dismissButton={TextButton({change=null}){Text("Cancel")}})
    }
    opened?.let{ run -> CronReply(run,client){opened=null} }
    Column(Modifier.fillMaxSize().padding(horizontal=18.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            Text("Cron",Modifier.weight(1f),fontSize=26.sp,fontWeight=FontWeight.SemiBold)
            IconButton({notice="";refresh++},enabled=enabled){Icon(Icons.Default.Refresh,"Refresh cron")}
            Button({editor=true},enabled=enabled && error.isBlank()){Text("＋ Add jobs")}
        }
        Row(Modifier.fillMaxWidth().padding(vertical=12.dp).background(Card,RoundedCornerShape(15.dp)).padding(4.dp)){
            for(history in listOf(false,true)){
                val active=history==replies
                TextButton({switch(history)},Modifier.weight(1f).heightIn(min=44.dp),enabled=!writing,
                    shape=RoundedCornerShape(12.dp),
                    colors=ButtonDefaults.textButtonColors(containerColor=if(active)Lime else Color.Transparent,
                        contentColor=if(active)Ink else Muted)){
                    Text(if(history)"Replies" else "Jobs  ·  ${jobs.size}",fontWeight=FontWeight.SemiBold)
                }
            }
        }
        if(busy || writing)LinearProgressIndicator(Modifier.fillMaxWidth(),color=Lime,trackColor=Line)
        LazyColumn(state=list,contentPadding=PaddingValues(top=6.dp,bottom=32.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp)){
            if(!ready)item{Text("Reconnect to Hermes to refresh cron jobs.",color=warning)}
            if(s.preview)item{Text("Offline samples · Changes are temporary",color=Muted,fontSize=13.sp)}
            if(notice.isNotBlank())item{ Text(notice,color=Lime) }
            if(error.isNotBlank())item{Text(error,color=warning)}
            if(!replies){
                if(jobs.isEmpty() && enabled && error.isEmpty())item{
                    Text("No jobs yet",fontSize=20.sp)
                    Text("Set up your morning inbox, calendar brief and weekly task review with Add jobs.",color=Muted)
                }
                items(jobs,key={it.id}){ job ->
                    JobCard(job,enabled,{switch(true,job.id)}){change=job to it}
                }
                if(jobs.isNotEmpty())item{
                    Text("Next run times use the phone’s time zone. Schedules stay in their configured zone.",fontSize=13.sp,color=Muted)
                }
            }else{
                if(selected!=null)item{TextButton({switch(true)}){ Text("All jobs  /  "+selected.name) }}
                if(runs.isEmpty() && enabled && error.isBlank())item{ Text("No completed replies yet.",color=Muted) }
                items(runs,key={it.job.id+"/"+it.id}){run ->
                    Column(Modifier.fillMaxWidth().background(Card,surface).clickable(enabled=ready){opened=run}.padding(16.dp)){
                        Text(cronWhen(run.at),color=Muted,fontSize=13.sp)
                        Text(run.job.name,fontWeight=FontWeight.SemiBold,fontSize=18.sp)
                        if(run.preview.isNotBlank())Text(run.preview,color=Muted,maxLines=3,fontSize=14.sp)
                        Text(run.status.replace('_',' ')+"  ·  "+if(run.document)"View output preview  ›" else "Read reply  ›",
                            Modifier.padding(top=9.dp),color=Lime,fontSize=14.sp)
                    }
                }
                if(filter.isEmpty() && jobs.size>count)item{
                    TextButton({count+=8},enabled=enabled){Text("Load more jobs  ·  ${jobs.size-count} left")}
                }
                if(runs.isNotEmpty())item{Text("Latest 20 runs per job · Tap to read",color=Muted,fontSize=13.sp)}
            }
        }
    }
}

@Composable private fun JobCard(job:CronTask,enabled:Boolean,history:()->Unit,change:(CronAction)->Unit){
    var expanded by rememberSaveable(job.id){mutableStateOf(false)}
    Column(Modifier.fillMaxWidth().background(Card,surface).padding(16.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            Text(job.name,Modifier.weight(1f),fontSize=18.sp,fontWeight=FontWeight.SemiBold)
            Text(job.state.replaceFirstChar { it.uppercase() },color=if(job.paused || job.finished)Muted else Lime,fontSize=13.sp)
        }
        Text(scheduleLabel(job.schedule)+if(job.zone.isBlank())"" else " · "+job.zone,
            Modifier.padding(vertical=6.dp),color=Muted,fontSize=14.sp)
        if(!job.paused && !job.finished && job.next>0)Text("Next  "+cronWhen(job.next),fontSize=15.sp)
        if(job.last>0)Text("Last  "+cronWhen(job.last)+"  "+job.status,color=Muted,fontSize=13.sp)
        if(job.error.isNotBlank())Text(job.error,color=warning,fontSize=14.sp)
        HorizontalDivider(Modifier.padding(top=12.dp),color=Line)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
            TextButton(history){Text("Replies  ›")}
            if(!job.finished)TextButton({expanded=!expanded}){Text(if(expanded)"Close" else "Manage")}
        }
        if(expanded && !job.finished){
            Text("Delivery · "+job.delivery,color=Muted,fontSize=13.sp)
            Row{
                for(a in if(job.paused)listOf(CronAction.Resume) else listOf(CronAction.Pause,CronAction.Run)){
                    TextButton({change(a)},enabled=enabled){Text(a.title)}
                }
            }
        }
    }
}

@Composable private fun CronReply(run:CronRun,client:CronClient,close:()->Unit){
    var answer by remember(run){mutableStateOf<String?>(null)}
    var error by remember(run){mutableStateOf("")}
    LaunchedEffect(run){
        try{answer=withContext(Dispatchers.IO){client.answer(run)}}
        catch(e:CancellationException){throw e}
        catch(e:Exception){error=cronError(e)}
    }
    Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)){
        Surface(Modifier.fillMaxSize(),color=Page){
            Column(Modifier.safeDrawingPadding().padding(horizontal=20.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(run.job.name,Modifier.weight(1f),fontWeight=FontWeight.SemiBold,fontSize=20.sp)
                    TextButton(close){Text("Close")}
                }
                Text(cronWhen(run.at)+" · "+run.status,color=Muted,fontSize=14.sp)
                HorizontalDivider(Modifier.padding(vertical=14.dp),color=Line)
                Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom=24.dp)){
                    if(run.document)Text("Output preview from Hermes",color=Lime)
                    when {
                        error.isNotBlank() -> Text(error,color=warning)
                        answer==null -> Text("Loading reply…",color=Muted)
                        answer.isNullOrBlank() -> Text("Hermes saved no final reply for this run.",color=Muted)
                        else -> RichReply(Turn("cron","",id=run.id,phase=Phase.Done,answer=answer.orEmpty()))
                    }
                }
            }
        }
    }
}
