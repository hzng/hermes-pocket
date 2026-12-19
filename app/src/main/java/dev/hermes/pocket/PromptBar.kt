package dev.hermes.pocket

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlin.math.*

internal fun appendDictation(draft:String,transcript:String?):String {
    val words=transcript?.trim().orEmpty()
    if(words.isEmpty())return draft
    return draft+(if(draft.isEmpty() || draft.last().isWhitespace())"" else " ")+words
}

internal fun voiceRequest()=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1)
    .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)

// Native adaptation of React Bits Prompt Bar. The system recognizer owns the microphone.
// Only an explicit Send submits text. Never give the recognizer the preceding draft.
@Composable internal fun PromptBar(
    s:Screen,draft:String,focus:FocusRequester,attachments:AttachmentActions,canMention:Boolean,
    change:(String)->Unit,mention:()->Unit,model:()->Unit,effort:()->Unit,stop:()->Unit,send:()->Unit,
    chips:@Composable ()->Unit
){
    val keyboard=LocalSoftwareKeyboardController.current
    var open by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    var voiceIssue by remember(draft){mutableStateOf("")}
    val voice=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()){result ->
        if(result.resultCode==Activity.RESULT_OK){
            val words=result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if(words.isNullOrBlank())voiceIssue="No speech detected. Try again."
            else change(appendDictation(draft,words))
        }
    }
    val dictate={
        voiceIssue=""
        try { voice.launch(voiceRequest()) }
        catch(_:ActivityNotFoundException){voiceIssue="Voice input unavailable. Try the microphone on your keyboard."}
        catch(_:SecurityException){voiceIssue="Check your Android speech recognition settings."}
    }
    val slash=draft.trimStart().startsWith("/")
    val ready=s.ready && !s.busy && !s.uploading && !s.changingSetting && !s.preparingAttachments
    val stopping=s.busy && s.last?.review==false
    val enabled=if(stopping)s.ready && !s.last?.admission.isNullOrEmpty()
        else ready && (draft.isNotBlank() || s.attachmentCount>0) && !(slash && s.attachmentCount>0)
    val sources=s.ready && !s.uploading && canMention && !slash
    val attach=!s.uploading && !s.preparingAttachments && !slash && s.attachmentCount<MAX_ATTACHMENTS
    val commands=s.ready && s.attachmentCount==0 && !s.preparingAttachments && draft.isEmpty()
    val motion=motionAllowed()
    val rotation by animateFloatAsState(if(open)45f else 0f,if(motion)tween(180) else snap(),label="Sources")
    var ceiling by remember(s.model,s.provider){ mutableStateOf<String?>(null) }
    val reported=s.panel?.takeIf { it.title==EFFORT_PANEL }?.items?.lastOrNull { it.value!="reset" }
    if(reported!=null)SideEffect { ceiling=reported.value }
    val maxed=if(ceiling!=null)s.effort==ceiling && s.effort!="none" else s.effort=="max" || s.effort=="ultra"
    val shape=RoundedCornerShape(23.dp)
    val rim=when { maxed->Lilac.copy(.48f);focused || open->Mint.copy(.33f);else->Color.White.copy(.11f) }
    Box(Modifier.fillMaxWidth().padding(vertical=9.dp)){
        Box(Modifier.fillMaxWidth().clip(shape).background(Color(0xFF1C2021)).border(1.dp,rim,shape)){
            if(maxed)PromptLight(draft.length,motion,Modifier.align(Alignment.BottomCenter))
            Column(Modifier.fillMaxWidth().padding(8.dp)){
                chips()
                if(voiceIssue.isNotEmpty())Row(Modifier.padding(start=9.dp),verticalAlignment=Alignment.CenterVertically){
                    Text(voiceIssue,Modifier.weight(1f).semantics {liveRegion=LiveRegionMode.Polite},
                        fontSize=13.sp,lineHeight=17.sp,color=Peach)
                    IconButton({voiceIssue=""}){ Icon(Icons.Default.Close,"Dismiss voice notice") }
                }
                // Keep the IME composition for typing and move to the end for external inserts.
                var field by remember { mutableStateOf(TextFieldValue(draft,TextRange(draft.length))) }
                val value=if(field.text==draft)field else TextFieldValue(draft,TextRange(draft.length))
                if(field!=value) SideEffect { field=value }
                BasicTextField(value,{ next ->
                    if(sources && next.text==draft+"@" && (draft.isEmpty() || draft.last().isWhitespace())){
                        mention()
                    }else{
                        field=next
                        if(next.text!=draft)change(next.text)
                    }
                },Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged {focused=it.isFocused}
                    .semantics {contentDescription="Message Hermes"}.padding(horizontal=10.dp,vertical=12.dp),
                    cursorBrush=SolidColor(Lime),textStyle=TextStyle(color=Color(0xFFF5F6F2),fontSize=17.sp,lineHeight=23.sp),
                    readOnly=s.uploading,maxLines=5,decorationBox={ input ->
                        Box {
                            if(draft.isEmpty())Text(if(s.attachmentCount==0)"Ask Hermes anything" else "Ask about the attachments…",
                                color=Muted,fontSize=17.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                            input()
                        }
                    })
                BoxWithConstraints(Modifier.fillMaxWidth()){
                    val split=maxWidth<283.dp || (maxWidth<345.dp && LocalDensity.current.fontScale>1.15f)
                    Column {
                        if(split)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            PromptPicks(s,ready,model,effort)
                        }
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            if(slash){
                                IconButton({change("")},enabled=!s.uploading,modifier=Modifier.size(48.dp)){
                                    Icon(Icons.Default.Close,"Clear slash command",Modifier.size(22.dp))
                                }
                            }else IconButton({open=true},enabled=attach || sources || commands,modifier=Modifier.size(48.dp)){
                                Icon(Icons.Default.Add,"Add files and sources",Modifier.rotate(rotation).size(25.dp),
                                    tint=when {open->Lime;attach || sources || commands->Color.White;else->Muted.copy(.45f)})
                            }
                            if(split)Spacer(Modifier.weight(1f)) else PromptPicks(s,ready,model,effort)
                            IconButton(dictate,enabled=!s.uploading && !slash,modifier=Modifier.size(48.dp)
                                .semantics {contentDescription="Dictate"}){
                                MicGlyph()
                            }
                            SubmitButton(stopping,enabled,if(stopping)stop else send)
                        }
                    }
                }
            }
        }
        PromptSources(open,{open=false},attachments,attach,sources,commands,mention){
            change("/")
            focus.requestFocus()
            keyboard?.show()
        }
    }
}

@Composable private fun RowScope.PromptPicks(s:Screen,idle:Boolean,model:()->Unit,effort:()->Unit){
    val name=s.model.substringAfterLast("/").ifBlank { "Model" }
    Box(Modifier.weight(1f)){
        Row(Modifier.clip(RoundedCornerShape(12.dp)).clickable(enabled=idle,role=Role.Button,onClick=model)
            .semantics {contentDescription="Choose model";stateDescription=name}
            .heightIn(min=48.dp).padding(start=4.dp),verticalAlignment=Alignment.CenterVertically){
            Text(if(s.changingModel)"Switching…" else name,Modifier.weight(1f,fill=false),
                fontWeight=FontWeight.Medium,fontSize=14.sp,color=if(idle)Color(0xFFE1E6E4) else Muted,
                maxLines=1,overflow=TextOverflow.Ellipsis)
            Icon(Icons.Default.KeyboardArrowDown,null,Modifier.size(18.dp),tint=Muted)
        }
    }
    EffortButton(s.effort,s.changingEffort,idle,effort)
}

@Composable private fun PromptSources(open:Boolean,close:()->Unit,actions:AttachmentActions,attach:Boolean,
                                     sources:Boolean,commands:Boolean,mention:()->Unit,slash:()->Unit){
    DropdownMenu(open,close,modifier=Modifier.width(270.dp),offset=DpOffset(0.dp,-9.dp),
        shape=RoundedCornerShape(20.dp),containerColor=Card,border=BorderStroke(1.dp,Line)){
        @Composable fun entry(name:String,detail:String,tone:Color,enabled:Boolean,action:()->Unit,icon:@Composable ()->Unit){
            DropdownMenuItem(enabled=enabled,onClick={close();action()},leadingIcon={
                Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(tone.copy(.11f)),
                    contentAlignment=Alignment.Center){
                    CompositionLocalProvider(LocalContentColor provides tone.copy(if(enabled)1f else .4f)){icon()}
                }
            },text={
                Column(Modifier.padding(vertical=6.dp)){
                    Text(name,fontSize=15.sp,lineHeight=20.sp,fontWeight=FontWeight.Medium)
                    Text(detail,fontSize=12.sp,lineHeight=17.sp,color=Muted.copy(if(enabled)1f else .58f))
                }
            })
        }
        entry("Photos","Choose images",Mint,attach,actions.photos){SourceGlyph(true)}
        entry("Files","PDFs and documents",Peach,attach,actions.files){SourceGlyph(false)}
        HorizontalDivider(Modifier.padding(horizontal=14.dp,vertical=4.dp),color=Line)
        entry("Notes & skills","Mention a source",Lilac,sources,mention){Text("@",fontSize=20.sp)}
        entry("Slash commands","Explore Hermes commands",Lime,commands,slash){Text("/",fontSize=20.sp)}
    }
}

@Composable private fun SourceGlyph(photo:Boolean){
    val tint=LocalContentColor.current
    Canvas(Modifier.size(19.dp)){
        val u=size.width/20
        val stroke=Stroke(1.55f*u,cap=StrokeCap.Round)
        drawRoundRect(tint,Offset(2*u,2*u),Size(16*u,16*u),CornerRadius(3*u),style=stroke)
        if(photo){
            drawCircle(tint,1.6f*u,Offset(7*u,7*u))
            drawPath(Path().apply {moveTo(2*u,15*u);lineTo(7*u,11*u);lineTo(10*u,13*u)
                lineTo(14*u,9*u);lineTo(18*u,13*u)},tint,style=stroke)
        }else for(i in 0..2)drawLine(tint,Offset(6*u,(6+i*4)*u),Offset((if(i==2)10 else 14)*u,(6+i*4)*u),
            stroke.width,StrokeCap.Round)
    }
}

@Composable private fun MicGlyph(){
    val color=LocalContentColor.current
    Canvas(Modifier.size(22.dp)){
        val u=size.width/24
        val stroke=Stroke(1.8f*u,cap=StrokeCap.Round)
        drawRoundRect(color,Offset(8.5f*u,2*u),Size(7*u,13*u),CornerRadius(3.5f*u),style=stroke)
        drawArc(color,0f,180f,false,Offset(5*u,5*u),Size(14*u,14*u),style=stroke)
        drawLine(color,Offset(12*u,19*u),Offset(12*u,22*u),stroke.width,StrokeCap.Round)
    }
}

// Cached, fluted light along the bottom edge at peak effort. Animate only the layer
// opacity on edits, with no shader, timer or continuous draw loop at rest.
@Composable private fun PromptLight(length:Int,motion:Boolean,modifier:Modifier){
    val pulse=remember { Animatable(0f) }
    LaunchedEffect(length,motion){
        if(length>0 && motion){
            pulse.snapTo(1f)
            pulse.animateTo(0f,tween(440))
        }else pulse.snapTo(0f)
    }
    Spacer(modifier.fillMaxWidth().height(78.dp).graphicsLayer {alpha=.68f+.32f*pulse.value}
        .drawWithCache {
            val glow=Brush.radialGradient(listOf(Color(0xff9763ee).copy(.72f),Color.Transparent),
                Offset(size.width*.66f,size.height*1.25f),size.height*1.16f)
            val flutes=List(58){ i ->
                val t=(i+.5f)/58
                val power=.5f+.5f*cos(t*15f+.8f)
                Brush.verticalGradient(listOf(Color.Transparent,Lilac.copy(.14f+power*.36f)),
                    size.height*(.83f-.54f*power),size.height)
            }
            onDrawBehind {
                drawRect(glow)
                val step=size.width/flutes.size
                flutes.forEachIndexed { i,brush ->
                    val x=step*(i+.5f)
                    drawLine(brush,Offset(x+(center.x-x)*.12f,0f),Offset(x,size.height),step*.76f)
                }
            }
        })
}
