package dev.hermes.pocket

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable internal fun CronSetup(starters:List<CronSpec>,jobs:List<CronTask>,ready:Boolean,preview:Boolean,
                                  close:()->Unit,create:(List<CronSpec>)->Unit){
    var selected by remember{mutableStateOf<CronSpec?>(null)}
    var confirm by remember{mutableStateOf<List<CronSpec>?>(null)}
    fun exists(name:String)=jobs.any{it.name.trim().equals(name.trim(),true)}
    val remaining=starters.filterNot{exists(it.name)}
    val zone=starters.first().zone
    fun back(){if(selected!=null)selected=null else close()}
    Dialog(onDismissRequest=::back,properties=DialogProperties(usePlatformDefaultWidth=false)){
        Surface(Modifier.fillMaxSize(),color=Page){
            BackHandler{back()}
            Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal=18.dp)){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(if(selected==null)"Add jobs" else "Schedule job",Modifier.weight(1f),fontSize=22.sp,fontWeight=FontWeight.SemiBold)
                    TextButton(::back){Text(if(selected==null)"Close" else "Back")}
                }
                HorizontalDivider(color=Line)
                val edit=selected
                key(edit==null){
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical=14.dp),
                        verticalArrangement=Arrangement.spacedBy(12.dp)){
                        if(edit==null){
                            Text("Starter jobs",color=Lime,fontSize=16.sp)
                            Text("Scheduled in $zone. Tap a job to review or change its instructions. These checks need access to the corresponding service on your Pi.",color=Muted,fontSize=14.sp)
                            for(spec in starters){
                                val (mark,tone)=jobMark(spec.name)
                                Column(Modifier.fillMaxWidth().spotlight(tone).clickable{selected=spec}.padding(16.dp)){
                                    Row(Modifier.padding(bottom=10.dp),verticalAlignment=Alignment.CenterVertically,
                                        horizontalArrangement=Arrangement.spacedBy(12.dp)){
                                        IconTile(mark,tone)
                                        Column{
                                            Text(spec.name,fontWeight=FontWeight.SemiBold,fontSize=18.sp)
                                            Text(scheduleLabel(spec.schedule),color=tone,fontSize=14.sp)
                                        }
                                    }
                                    Text(spec.prompt.substringBefore(" Use only"),fontSize=14.sp,color=Muted)
                                    Text(if(exists(spec.name))"Already added" else "Review & customize  ›",Modifier.padding(top=8.dp),color=Lime)
                                }
                            }
                            OutlinedButton({selected=CronSpec("","0 9 * * *","",zone)},Modifier.fillMaxWidth()){Text("Custom job")}
                        }else{
                            OutlinedTextField(edit.name,{selected=edit.copy(name=it.take(100))},Modifier.fillMaxWidth(),singleLine=true,label={Text("Name")})
                            if(exists(edit.name))Text("Choose a different name. This one is in use.",color=Lime)
                            OutlinedTextField(edit.schedule,{selected=edit.copy(schedule=it.take(100))},Modifier.fillMaxWidth(),singleLine=true,label={Text("Cron schedule")})
                            Text(scheduleLabel(edit.schedule)+"\nMinute · Hour · Day · Month · Weekday\n0 9 * * 1-5 runs at 09:00 on weekdays.",fontSize=13.sp,color=Muted)
                            OutlinedTextField(edit.zone,{selected=edit.copy(zone=it.trim())},Modifier.fillMaxWidth(),singleLine=true,label={Text("Time zone")})
                            if(edit.zone !in java.time.ZoneId.getAvailableZoneIds())Text("Use an IANA zone such as Asia/Shanghai.",color=Lime)
                            OutlinedTextField(edit.prompt,{selected=edit.copy(prompt=it.take(4000))},Modifier.fillMaxWidth(),minLines=5,label={Text("Instructions for Hermes")})
                            Text("Replies stay in Hermes. Missed runs are skipped.",color=Muted,fontSize=14.sp)
                        }
                    }
                }
                Button({confirm=if(edit==null)remaining else listOf(edit)},Modifier.fillMaxWidth().padding(vertical=12.dp),
                    enabled=ready && if(edit==null)remaining.isNotEmpty() else edit.valid && !exists(edit.name)){
                    Text(when{
                        edit!=null -> "Review schedule"
                        remaining.isEmpty() -> "All starters added"
                        remaining.size==1 -> "Review 1 starter job"
                        else -> "Review ${remaining.size} starter jobs"
                    })
                }
            }
        }
        confirm?.let { specs ->
            AlertDialog(onDismissRequest={confirm=null},containerColor=Card,
                title={Text(if(preview)"Try in offline preview?" else "Start scheduled runs?")},
                text={Column(Modifier.verticalScroll(rememberScrollState())){
                    specs.forEach{
                        Text(it.name,fontWeight=FontWeight.SemiBold)
                        Text(scheduleLabel(it.schedule)+" · "+it.zone,color=Lime)
                        Spacer(Modifier.height(10.dp))
                    }
                    Text(if(preview)"These sample jobs only last during this preview." else
                        "Hermes will run these jobs repeatedly on the Pi using its configured model and tools. Runs may cost tokens. Results stay in Hermes. Starter prompts request read-only checks. Tool permissions come from the Pi.")
                }},
                confirmButton={TextButton({confirm=null;create(specs)},enabled=ready){Text(if(specs.size==1)"Start job" else "Start jobs")}},
                dismissButton={TextButton({confirm=null}){Text("Cancel")}})
        }
    }
}
