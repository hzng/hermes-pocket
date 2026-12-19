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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

internal data class AttachmentActions(val photos:()->Unit,val files:()->Unit)

@Composable internal fun rememberAttachmentActions(vm:Pocket,remaining:Int):AttachmentActions {
    val pickMultiple=rememberLauncherForActivityResult(PickMultipleVisualMedia(MAX_ATTACHMENTS),vm::addPhotos)
    val pickSingle=rememberLauncherForActivityResult(PickVisualMedia()){uri ->
        if(uri!=null)vm.addPhotos(listOf(uri))
    }
    val pickFiles=rememberLauncherForActivityResult(OpenMultipleDocuments(),vm::addFiles)
    // Keep all launchers registered when the source menu closes.
    return AttachmentActions(photos={
        if(remaining==1)pickSingle.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
        else if(remaining>1)pickMultiple.launch(PickVisualMediaRequest.Builder()
            .setMediaType(PickVisualMedia.ImageOnly).setMaxItems(remaining)
            .setOrderedSelection(true).build())
    },files={ if(remaining>0)pickFiles.launch(arrayOf("*/*")) })
}

@Composable internal fun AttachmentDraft(s:Screen,vm:Pocket){
    LazyRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),
        verticalAlignment=Alignment.CenterVertically){
        itemsIndexed(s.photos) { index,photo ->
            Box{
                Image(photo.thumbnail.asImageBitmap(),"Selected image ${index+1}",Modifier.size(62.dp)
                    .clip(RoundedCornerShape(14.dp)),contentScale=ContentScale.Crop)
                IconButton({vm.removePhoto(photo)},enabled=!s.uploading,modifier=Modifier.align(Alignment.TopEnd).size(40.dp)){
                    Icon(Icons.Default.Close,"Remove image ${index+1}",Modifier.background(Ink.copy(.85f),CircleShape)
                        .padding(4.dp).size(17.dp))
                }
            }
        }
        items(s.files) { file ->
            Row(Modifier.widthIn(max=210.dp).background(Page,RoundedCornerShape(14.dp)).padding(start=12.dp),
                verticalAlignment=Alignment.CenterVertically){
                Text(file.name,Modifier.weight(1f,fill=false),color=Mint,maxLines=1,overflow=TextOverflow.Ellipsis)
                IconButton({vm.removeFile(file)},enabled=!s.uploading){
                    Icon(Icons.Default.Close,"Remove ${file.name}",Modifier.size(18.dp))
                }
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
