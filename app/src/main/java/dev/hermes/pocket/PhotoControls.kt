package dev.hermes.pocket

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

@Composable internal fun AttachmentPicker(vm:Pocket,remaining:Int,enabled:Boolean){
    val pickMultiple=rememberLauncherForActivityResult(PickMultipleVisualMedia(MAX_ATTACHMENTS),vm::addPhotos)
    val pickSingle=rememberLauncherForActivityResult(PickVisualMedia()){uri ->
        if(uri!=null)vm.addPhotos(listOf(uri))
    }
    val pickFiles=rememberLauncherForActivityResult(OpenMultipleDocuments(),vm::addFiles)
    var menuOpen by remember { mutableStateOf(false) }
    val canPick=enabled && remaining>0
    Box {
        IconButton({menuOpen=true},enabled=canPick,modifier=Modifier.width(42.dp).semantics{
            contentDescription="Add attachments"
        }){
            Canvas(Modifier.size(22.dp)){
                val unit=size.width/24
                val clip=Path().apply {
                    moveTo(8*unit,15*unit)
                    lineTo(15*unit,8*unit)
                    cubicTo(17*unit,6*unit,20*unit,9*unit,18*unit,11*unit)
                    lineTo(10*unit,19*unit)
                    cubicTo(5*unit,24*unit,0f,18*unit,4*unit,14*unit)
                    lineTo(14*unit,4*unit)
                    cubicTo(19*unit,-1*unit,26*unit,6*unit,21*unit,11*unit)
                    lineTo(12*unit,20*unit)
                }
                drawPath(clip,if(canPick)Lime else Muted.copy(.45f),
                    style=Stroke(width=1.65.dp.toPx(),cap=StrokeCap.Round))
            }
        }
        DropdownMenu(menuOpen && canPick,{menuOpen=false}){
            DropdownMenuItem(text={Text("Photos")},onClick={
                menuOpen=false
                if(remaining==1){
                    pickSingle.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                }else{
                    pickMultiple.launch(PickVisualMediaRequest.Builder()
                        .setMediaType(PickVisualMedia.ImageOnly)
                        .setMaxItems(remaining)
                        .setOrderedSelection(true)
                        .build())
                }
            })
            DropdownMenuItem(text={Text("Files")},onClick={
                menuOpen=false
                pickFiles.launch(arrayOf("*/*"))
            })
        }
    }
}

@Composable internal fun AttachmentDraft(s:Screen,vm:Pocket){
    if(s.photos.isNotEmpty())Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        s.photos.forEachIndexed { index,photo ->
            Box{
                Image(photo.thumbnail.asImageBitmap(),"Selected image ${index+1}",Modifier.size(71.dp)
                    .clip(RoundedCornerShape(14.dp)),contentScale=ContentScale.Crop)
                IconButton({vm.removePhoto(photo)},enabled=!s.uploading,modifier=Modifier.align(Alignment.TopEnd).size(40.dp)){
                    Icon(Icons.Default.Close,"Remove image ${index+1}",Modifier.background(Ink.copy(.85f),CircleShape)
                        .padding(4.dp).size(17.dp))
                }
            }
        }
    }
    s.files.forEach { file ->
        Row(Modifier.fillMaxWidth().padding(top=4.dp).background(Page,RoundedCornerShape(12.dp))
            .padding(start=12.dp),verticalAlignment=Alignment.CenterVertically){
            Text(file.name,Modifier.weight(1f),color=Lime,maxLines=1,overflow=TextOverflow.Ellipsis)
            IconButton({vm.removeFile(file)},enabled=!s.uploading){
                Icon(Icons.Default.Close,"Remove ${file.name}",Modifier.size(18.dp))
            }
        }
    }
    Text(when{
        s.uploading -> "Uploading to Hermes…"
        s.preparingAttachments -> "Preparing attachments…"
        s.preview -> "Offline preview · Attachments stay on this phone"
        else -> "Attachments go to Hermes on Send."
    },Modifier.padding(start=6.dp,top=5.dp),color=Muted,fontSize=12.sp,lineHeight=16.sp)
}
