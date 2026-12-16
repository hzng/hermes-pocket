package dev.hermes.pocket

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

// Adapted for the Pocket message row from React Bits Thought Line,
// Source Stack, Animated List and Animated Content. See bundled license.
@Composable
internal fun ThoughtLine(t:Turn,activity:String,ready:Boolean) {
    val working=t.busy && !t.review
    if(!working && t.tools.isEmpty()) return
    var show by rememberSaveable(t.id,working) { mutableStateOf(false) }
    val angle by animateFloatAsState(if(show)180f else 0f,label="Trace")
    val canOpen=t.tools.isNotEmpty()
    val label=when {
        !ready -> "Checking delivery…"
        activity.isNotBlank() -> activity
        t.phase==Phase.Sending -> "Sending…"
        t.phase==Phase.Checking -> "Checking delivery…"
        t.answer.isNotEmpty() -> "Writing…"
        else -> "Thinking…"
    }
    Column(Modifier.fillMaxWidth().animateContentSize().padding(bottom=6.dp)){
        Row(Modifier.clip(RoundedCornerShape(9.dp)).then(if(canOpen) Modifier.clickable {show=!show}
                .semantics { stateDescription=if(show)"Expanded" else "Collapsed" } else Modifier)
            .heightIn(min=38.dp),verticalAlignment=Alignment.CenterVertically){
            if(working){
                ShinyStatus(label,Modifier.weight(1f,fill=false))
                Spacer(Modifier.width(9.dp))
                Elapsed(t.at)
            }else{
                Icon(if(t.phase==Phase.Done)Icons.Default.Check else Icons.Default.Info,null,Modifier.size(16.dp),tint=Muted)
                Spacer(Modifier.width(7.dp))
                Text(if(t.tools.size==1)"1 tool call" else "${t.tools.size} tool calls",fontSize=14.sp,color=Muted)
            }
            if(canOpen) Icon(Icons.Default.KeyboardArrowDown,null,Modifier.padding(start=3.dp).size(19.dp).rotate(angle),tint=Muted)
        }
        if(show) t.tools.forEachIndexed { n,step ->
            Row(Modifier.padding(start=6.dp),verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.width(2.dp).height(28.dp).background(Line))
                Text(step,Modifier.padding(start=14.dp),color=if(working && n==t.tools.lastIndex)Lime else Muted,fontSize=14.sp)
            }
        }
    }
}
@Composable private fun Elapsed(start:Long){
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(start){ while(true){ tick=((System.currentTimeMillis()-start)/1000).coerceAtLeast(0); delay(1000) } }
    Text(if(tick<60) "${tick}s" else "${tick/60}m ${tick%60}s",color=Muted,fontSize=12.sp)
}

private val token=Regex("""\x60([^\x60\n]+)\x60|\[([^\]\n]+)]\((https?://(?:[^\s()]|\([^\s()]*\))+)\)|(https?://[^\s<>]+)|\*\*([^*]+)\*\*""")
data class Source(val label:String,val host:String,val url:String)
data class Formatted(val body:AnnotatedString,val sources:List<Source>)

fun formatReply(body:String):Formatted {
    val refs=linkedMapOf<String,Source>()
    val result=buildAnnotatedString {
        var pos=0
        for (m in token.findAll(body)){
            append(body.substring(pos,m.range.first))
            val(code,label,url,raw,bold)=m.destructured
            val plain=raw.trimEnd('.',',','!','?',':',';',']').let {
                if(it.count { c->c==')' }>it.count { c->c=='(' }) it.dropLast(1) else it
            }
            val target=url.ifEmpty { plain }
            val parsed=target.toHttpUrlOrNull()
            when{
                code.isNotBlank()->withStyle(SpanStyle(fontFamily=FontFamily.Monospace,background=Line,color=Lime,fontSize=15.sp)){append(code)}
                bold.isNotEmpty()->withStyle(SpanStyle(fontWeight=FontWeight.SemiBold)){append(bold)}
                parsed!=null && parsed.username.isEmpty() && parsed.password.isEmpty()->{
                    val host=parsed.host.removePrefix("www.")
                    val title=label.takeUnless{it.isBlank() || it.startsWith("http",true)} ?: host
                    refs[parsed.toString()]=Source(title,host,parsed.toString())
                    withLink(LinkAnnotation.Url(parsed.toString(),TextLinkStyles(SpanStyle(color=Lime,textDecoration=TextDecoration.Underline)))){
                        append(title)
                    }
                    if(raw.isNotEmpty()) append(raw.drop(plain.length))
                }
                else -> append(m.value)
            }
            pos=m.range.last+1
        }
        append(body.substring(pos))
    }
    return Formatted(result,refs.values.toList())
}

data class Block(val kind:String,val text:String,val marker:String="")
fun blocks(text:String):List<Block> {
    val out=mutableListOf<Block>()
    val buffer=mutableListOf<String>()
    val listItem=Regex("""^([-+*]|\d+[.)])\s+(.+)""")
    var code=false
    var language=""
    fun flush(){
        if(buffer.isNotEmpty()){
            out.add(Block(if(code)"code" else "p",buffer.joinToString("\n"),language))
            buffer.clear()
        }
    }
    for(line in text.lines()){
        val trimmed=line.trim()
        val match=listItem.matchEntire(trimmed)
        when{
            trimmed.startsWith("```")-> { flush();code=!code;language=if(code)trimmed.drop(3) else "" }
            code -> buffer.add(line)
            trimmed.isEmpty() -> flush()
            Regex("""^#{1,6} .+""").matches(trimmed)->{ flush();out.add(Block("title",trimmed.substringAfter(" "))) }
            trimmed.startsWith("> ")->{ flush();out.add(Block("quote",trimmed.removePrefix("> "))) }
            match!=null -> {
                flush()
                val bullet=match.groupValues[1]
                out.add(Block("item",match.groupValues[2],if(bullet.first().isDigit()) bullet else "•"))
            }
            else -> buffer.add(line)
        }
    }
    flush()
    return out
}

@Composable internal fun RichReply(t:Turn) {
    val parts=remember(t.answer){ blocks(t.answer).map { it to if(it.kind!="code") formatReply(it.text) else null } }
    val sources=remember(parts) { parts.flatMap { it.second?.sources.orEmpty() }.distinctBy { it.url } }
    // One entrance per message, including across lazy-list recycling. Neither
    // arriving tokens nor scrolling back through history restart the animation.
    var entered by rememberSaveable(t.id){ mutableStateOf(!t.busy) }
    val rise=remember { Animatable(if(entered) 1f else 0f) }
    LaunchedEffect(t.id){
        entered=true
        rise.animateTo(1f,tween(260,easing=LinearOutSlowInEasing))
    }
    Column(Modifier.fillMaxWidth().graphicsLayer { alpha=rise.value;translationY=(1-rise.value)*10.dp.toPx() }){
        SelectionContainer {
            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(10.dp)){
                parts.forEach { (block,part) ->
                    when(block.kind){
                        "code" -> CodeBlock(block)
                        "title" -> Text(part!!.body,fontSize=21.sp,lineHeight=27.sp,fontWeight=FontWeight.SemiBold,letterSpacing=(-.45).sp)
                        "quote" -> Row(Modifier.height(IntrinsicSize.Min)){
                            Box(Modifier.width(3.dp).fillMaxHeight().background(Lime.copy(.6f),CircleShape))
                            Text(part!!.body,Modifier.padding(start=13.dp),color=Muted,fontSize=16.sp,lineHeight=24.sp)
                        }
                        "item" -> Row {
                            Text(block.marker,Modifier.widthIn(min=22.dp),color=Lime,fontWeight=FontWeight.Medium,fontSize=17.sp,lineHeight=25.sp)
                            Text(part!!.body,fontSize=17.sp,lineHeight=25.sp)
                        }
                        else -> Text(part!!.body,fontSize=17.sp,lineHeight=26.sp)
                    }
                }
            }
        }
        if(sources.isNotEmpty() && !t.busy) SourceStack(sources)
    }
}
@Suppress("DEPRECATION")
@Composable private fun CodeBlock(block:Block){
    val clipboard=LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied){if(copied){delay(1450);copied=false}}
    Column(Modifier.fillMaxWidth().background(Card,RoundedCornerShape(16.dp)).padding(horizontal=14.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            Text(block.marker.ifEmpty { "Code" },Modifier.weight(1f),color=Muted,fontSize=13.sp)
            TextButton({clipboard.setText(AnnotatedString(block.text));copied=true}){ Text(if(copied)"Copied" else "Copy") }
        }
        HorizontalDivider(color=Line)
        Text(block.text,Modifier.horizontalScroll(rememberScrollState()).padding(vertical=14.dp),fontFamily=FontFamily.Monospace,fontSize=14.sp,lineHeight=21.sp)
    }
}
private val badges=listOf(Color(0xFFB2E0D8),Color(0xFFFFD59A),Color(0xFFCFB9FE),Lime)
@Composable private fun SourceStack(sources:List<Source>){
    val uri=LocalUriHandler.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val rotation by animateFloatAsState(if(expanded)180f else 0f,label="Sources")
    val overlap by animateDpAsState(if(expanded)26.dp else 17.dp,label="Overlap")
    val icons=sources.distinctBy { it.host }.take(4)
    val message=LocalContext.current
    Column(Modifier.padding(top=10.dp).animateContentSize(tween(300))){
        Row(Modifier.clip(RoundedCornerShape(22.dp)).clickable { expanded=!expanded }
            .semantics { stateDescription=if(expanded)"Expanded" else "Collapsed" }
            .heightIn(min=44.dp).padding(end=9.dp),verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.width(27.dp+overlap*(icons.size-1)).height(27.dp)){
                icons.forEachIndexed { i,ref ->
                    Box(Modifier.offset(x=overlap*i).size(27.dp).background(badges[i],CircleShape)
                        .border(2.dp,Page,CircleShape).clearAndSetSemantics{},contentAlignment=Alignment.Center){
                        Text(ref.host.take(1).uppercase(),color=Ink,fontWeight=FontWeight.Bold,fontSize=12.sp)
                    }
                }
            }
            Text(if(sources.size==1)"1 source" else "${sources.size} sources",Modifier.padding(start=8.dp),fontSize=14.sp,color=Muted)
            Icon(Icons.Default.KeyboardArrowDown,null,Modifier.size(20.dp).rotate(rotation),tint=Muted)
        }
        if(expanded) Column(Modifier.fillMaxWidth().background(Card,RoundedCornerShape(18.dp))){
            sources.forEachIndexed { i,ref ->
                if(i>0) HorizontalDivider(color=Line)
                Row(Modifier.fillMaxWidth().clickable {
                    runCatching { uri.openUri(ref.url) }.onFailure {
                        android.widget.Toast.makeText(message,"No browser available",android.widget.Toast.LENGTH_SHORT).show()
                    }
                }.padding(horizontal=15.dp,vertical=11.dp),verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){
                        Text(ref.label,fontSize=15.sp,fontWeight=FontWeight.Medium,maxLines=2,overflow=TextOverflow.Ellipsis)
                        if(ref.label!=ref.host)Text(ref.host,fontSize=13.sp,color=Muted)
                    }
                    Text("↗",fontSize=20.sp,color=Lime)
                }
            }
        }
    }
}

@Composable internal fun Suggestions(options:List<Item>,select:(Item)->Unit){
    val enter=remember { Animatable(0f) }
    LaunchedEffect(Unit){enter.animateTo(1f,tween(285,easing=LinearOutSlowInEasing))}
    LazyColumn(Modifier.heightIn(max=216.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card)){
        itemsIndexed(options){ i,item->
            Row(Modifier.fillMaxWidth().graphicsLayer {
                val f=((enter.value-.08f*i.coerceAtMost(4))/.68f).coerceIn(0f,1f)
                alpha=f
                translationY=(1f-f)*10.dp.toPx()
            }.clickable {select(item)}.padding(horizontal=14.dp,vertical=11.dp),verticalAlignment=Alignment.CenterVertically){
                Text(item.title,color=Lime,fontWeight=FontWeight.Medium)
                Spacer(Modifier.width(12.dp))
                Text(item.detail,Modifier.weight(1f),color=Muted,fontSize=13.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text("↗",color=Muted,fontSize=17.sp)
            }
        }
    }
}
