package dev.hermes.pocket

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*

@Composable internal fun PhotoPicker(vm:Pocket,remaining:Int,enabled:Boolean){
    val pickMultiple=rememberLauncherForActivityResult(PickMultipleVisualMedia(MAX_PHOTOS),vm::addPhotos)
    val pickSingle=rememberLauncherForActivityResult(PickVisualMedia()){uri ->
        if(uri!=null)vm.addPhotos(listOf(uri))
    }
    val canPick=enabled && remaining>0
    IconButton({
        if(remaining==1){
            pickSingle.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
        }else{
            pickMultiple.launch(PickVisualMediaRequest.Builder()
                .setMediaType(PickVisualMedia.ImageOnly)
                .setMaxItems(remaining)
                .setOrderedSelection(true)
                .build())
        }
    },enabled=canPick,modifier=Modifier.width(42.dp).semantics{
        contentDescription=if(remaining==1)"Add image" else "Add images"
    }){
        Canvas(Modifier.size(21.dp)){
            val color=if(canPick)Lime else Muted.copy(.45f)
            val stroke=1.7.dp.toPx()
            val w=size.width
            drawRoundRect(color,cornerRadius=CornerRadius(4.dp.toPx()),style=Stroke(stroke))
            drawCircle(color,w*.085f,Offset(w*.31f,w*.31f))
            drawLine(color,Offset(0f,w*.79f),Offset(w*.28f,w*.53f),stroke)
            drawLine(color,Offset(w*.28f,w*.53f),Offset(w*.45f,w*.69f),stroke)
            drawLine(color,Offset(w*.45f,w*.69f),Offset(w*.74f,w*.38f),stroke)
            drawLine(color,Offset(w*.74f,w*.38f),Offset(w,w*.64f),stroke)
        }
    }
}

@Composable internal fun PhotoDraft(s:Screen,vm:Pocket){
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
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
    Text(when{
        s.uploading -> "Uploading to Hermes…"
        s.photoLoading -> "Preparing selected images…"
        s.preview -> "Offline preview · Images stay on this phone"
        else -> "Images go to Hermes on Send. Vision support depends on your setup."
    },Modifier.padding(start=6.dp,top=5.dp),color=Muted,fontSize=12.sp,lineHeight=16.sp)
}
