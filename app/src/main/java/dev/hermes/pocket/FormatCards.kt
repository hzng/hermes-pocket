package dev.hermes.pocket

import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable internal fun excerpt(text:String)=remember(text){
    blocks(text.take(900)).joinToString("\n"){formatReply(it.text).body.text}
}

@Composable internal fun MessageActions(text:String,dismiss:()->Unit,optimize:()->Unit){
    val clipboard=LocalClipboardManager.current
    AlertDialog(onDismissRequest=dismiss,containerColor=Card,
        title={Text("Message")},text={Text(excerpt(text),maxLines=4,color=Muted)},
        dismissButton={TextButton({clipboard.setText(AnnotatedString(text));dismiss()}){Text("Copy message")}},
        confirmButton={Button({dismiss();optimize()}){Text("Optimize Agent")}})
}

@Composable internal fun FormatChoice(applied:Format,edit:()->Unit,create:()->Unit,dismiss:()->Unit){
    AlertDialog(onDismissRequest=dismiss,containerColor=Card,
        title={Text("Optimize Agent")},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
                Column{
                    Text("This reply uses",color=Muted,fontSize=14.sp)
                    Text(applied.title,fontWeight=FontWeight.SemiBold,fontSize=19.sp)
                    Text(applied.id,color=Lime,fontFamily=androidx.compose.ui.text.font.FontFamily.Monospace,fontSize=13.sp)
                }
                Button(edit,Modifier.fillMaxWidth()){Text("Edit existing format")}
                OutlinedButton(create,Modifier.fillMaxWidth()){Text("Create new format")}
            }
        },
        confirmButton={TextButton(dismiss){Text("Cancel")}})
}

// A static spotlight in the corner replaces a continuously animated shader.
// Only the current page of cards is composed, including in preview.
@Composable internal fun FormatCards(layout:Format,rows:List<Values>){
    if (Places.matches(layout)) {
        ExplorePlaces(rows)
        return
    }
    if (Flights.matches(layout) || GeneralTable.matches(layout)) {
        ReplyTable(layout,rows)
        return
    }
    if (Transit.matches(layout)) {
        TransitTimeline(rows)
        return
    }
    var page by rememberSaveable(layout.revision,rows.hashCode()){mutableIntStateOf(0)}
    val shape=RoundedCornerShape(21.dp)
    val light=remember{ Brush.linearGradient(listOf(Lime.copy(.105f),Card,Card)) }
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
        rows.drop(page*4).take(4).forEachIndexed {index,row ->
            key(page,index,layout.revision,row){
                Column(Modifier.fillMaxWidth().background(light,shape).border(1.dp,Line,shape).padding(16.dp),
                    verticalArrangement=Arrangement.spacedBy(7.dp)){
                    val number=page*4+index+1
                    Text(layout.title+"   /   "+number.toString().padStart(2,'0'),color=Lime,fontSize=12.sp)
                    layout.fields.sortedBy{when(it.kind){"title"->0;"link","directions"->2;else->1}}.forEach{field ->
                        val value=row[field.key].orEmpty()
                        if(value.isNotBlank())FieldView(field,value,number)
                    }
                }
            }
        }
        if(rows.size>4) Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
            TextButton({page--},enabled=page>0){Text("Previous")}
            Text("${page*4+1}–${minOf(page*4+4,rows.size)} of ${rows.size}",Modifier.padding(top=12.dp),color=Muted)
            TextButton({page++},enabled=(page+1)*4<rows.size){Text("Next")}
        }
    }
}

@Composable internal fun FieldView(field:Field,value:String,number:Int){
    when(field.kind){
        "title"->Text(value,fontSize=22.sp,lineHeight=27.sp,fontWeight=FontWeight.SemiBold)
        "badge"->Text(value,Modifier.background(Lime.copy(.1f),RoundedCornerShape(10.dp))
            .padding(horizontal=10.dp,vertical=4.dp),color=Lime,fontSize=14.sp)
        "metric"->Column{
            Text(field.label,color=Muted,fontSize=13.sp)
            Text(value,fontWeight=FontWeight.Medium,fontSize=25.sp,lineHeight=30.sp)
        }
        "step"->Text("$number.  $value",fontWeight=FontWeight.Medium)
        "check"->{
            var checked by rememberSaveable(value){mutableStateOf(false)}
            Row(Modifier.fillMaxWidth().clickable{checked=!checked},verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                Checkbox(checked,{checked=it})
                Text(value,color=if(checked)Muted else Lime)
            }
        }
        "quote"->Text("“$value”",fontSize=18.sp,lineHeight=25.sp,color=Lime)
        "text"->Column{
            Text(field.label,color=Muted,fontSize=13.sp)
            Text(value,lineHeight=22.sp)
        }
        "link","directions"->{
            val handler=LocalUriHandler.current
            val url=if(field.kind=="directions")"https://www.google.com/maps/search/?api=1&query="+Uri.encode(value) else value
            var failed by remember { mutableStateOf(false) }
            OutlinedButton({failed=runCatching {handler.openUri(url)}.isFailure}){
                Text(field.label+"  ↗")
            }
            if(failed)Text("No app could open this link.",color=Muted)
        }
    }
}
