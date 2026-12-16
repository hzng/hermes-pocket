package dev.hermes.pocket

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle

// A reference is sent as plain text with the user's prompt. The model can use
// configured tools to look up the note. Never inject a note's contents here.
internal fun withReferences(draft:String,selected:List<String>):String {
    if(selected.isEmpty() || draft.trimStart().startsWith("/")) return draft
    return draft.trimEnd()+"\n\n"+selected.joinToString("\n"){ref ->
        if(ref.startsWith("skill:")) "Hermes skill: "+ref.removePrefix("skill:")
        else "Obsidian note: [["+ref.removePrefix("note:")+"]]"
    }
}

@Composable internal fun MentionChips(refs:List<String>,remove:(String)->Unit){
    val scroll=rememberLazyListState()
    LaunchedEffect(refs.size){scroll.animateScrollToItem(refs.lastIndex)}
    LazyRow(Modifier.fillMaxWidth(),state=scroll,horizontalArrangement=Arrangement.spacedBy(6.dp)){
        items(refs,key={it}){ref ->
            val note=ref.startsWith("note:")
            val tint=if(note)Color(0xffc0b1ff) else Lime
            val label=ref.substringAfter(':').removeSuffix(".md")
            Row(Modifier.animateItem().clip(RoundedCornerShape(12.dp)).background(tint.copy(.12f))
                .clickable(onClickLabel="Remove $label"){ remove(ref) }.padding(10.dp),verticalAlignment=Alignment.CenterVertically){
                Text(if(note)"# " else "✦ ",color=tint)
                Text(label,Modifier.widthIn(max=210.dp),color=tint,fontSize=13.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Default.Close,"Remove $label",Modifier.size(15.dp),tint=tint)
            }
        }
    }
}

@Composable internal fun MentionDeck(s:Screen,vm:Pocket,refs:List<String>,query:String,change:(String)->Unit,
    close:()->Unit,add:(String)->Unit){
    val vault by vm.notes.ui.collectAsStateWithLifecycle()
    val input=remember {FocusRequester()}
    val enter=remember { Animatable(0f) }
    BackHandler(onBack=close)
    LaunchedEffect(Unit){
        if(vault.name.isEmpty() && vault.note==null && !vault.loading)vm.notes.list()
        vm.skills(forMention=true)
        input.requestFocus()
        enter.animateTo(1f,tween(210))
    }
    val options=remember(query,refs,vault.paths,s.skills){
        val term=query.trim().removePrefix("@")
        val notes=vault.paths.filter{it.contains(term,true)}.map{"note:$it"}
        val skills=s.skills.filter{it.enabled && it.name.contains(term,true)}.map{"skill:${it.name}"}
        (notes.take(2)+skills+notes.drop(2)).filter{it !in refs}
    }
    val list=rememberLazyListState()
    LaunchedEffect(query){list.scrollToItem(0)}
    Column(Modifier.fillMaxWidth().heightIn(max=224.dp).graphicsLayer{
        alpha=enter.value
        translationY=(1f-enter.value)*14.dp.toPx()
    }.clip(RoundedCornerShape(20.dp)).background(Card).border(1.dp,Line,RoundedCornerShape(20.dp))){
        Row(Modifier.fillMaxWidth().padding(start=16.dp),verticalAlignment=Alignment.CenterVertically){
            Text("@",color=Lime,fontWeight=FontWeight.Bold,fontSize=19.sp)
            BasicTextField(query,change,Modifier.weight(1f).padding(10.dp).focusRequester(input),
                singleLine=true,textStyle=TextStyle(color=Color.White,fontSize=16.sp),cursorBrush=SolidColor(Lime),
                decorationBox={field->Box{if(query.isEmpty())Text("Find a note or skill",color=Muted);field()}})
            Text("${refs.size}/5",fontSize=12.sp,color=Muted)
            IconButton(close){Icon(Icons.Default.Close,"Close mentions",tint=Muted)}
        }
        HorizontalDivider(color=Line)
        LazyColumn(state=list,modifier=Modifier.weight(1f,fill=false)){
            items(options,key={it}) { ref ->
                val isNote=ref.startsWith("note:")
                val tint=if(isNote)Color(0xffc0b1ff) else Lime
                val label=ref.substringAfter(':')
                Row(Modifier.fillMaxWidth().clickable { add(ref) }.padding(horizontal=14.dp,vertical=7.dp),
                    verticalAlignment=Alignment.CenterVertically){
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(tint.copy(.14f)),contentAlignment=Alignment.Center){
                        Text(if(isNote)"#" else "✦",fontSize=18.sp,color=tint)
                    }
                    Column(Modifier.weight(1f).padding(horizontal=12.dp)){
                        Text(label.substringAfterLast('/').removeSuffix(".md"),maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=15.sp)
                        if(isNote && '/' in label)Text(label.substringBeforeLast('/'),color=Muted,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                    }
                    Text(if(isNote)"Note" else "Skill",color=tint,fontSize=12.sp)
                }
            }
            if(vault.more && vault.note==null)item{
                TextButton({vm.notes.list(true)},enabled=!vault.loading && s.ready){Text("Load more notes")}
            }
            if(options.isEmpty() || vault.problem.isNotEmpty() || vault.loading)item{
                Text(when{
                    vault.loading -> "Reading the library…"
                    vault.problem.isNotEmpty() -> vault.problem
                    vault.note!=null && vault.name.isEmpty() -> "Close the open draft to load notes."
                    s.skillStatus.isNotEmpty() -> s.skillStatus
                    else -> "No matching references"
                },Modifier.padding(16.dp),color=Muted,fontSize=13.sp)
            }
        }
    }
}
