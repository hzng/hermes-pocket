package dev.hermes.pocket

import android.content.ContentResolver
import android.graphics.*
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.Base64
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.math.roundToInt

internal const val MAX_ATTACHMENTS=4
private const val INPUT_LIMIT=24*1024*1024
private const val MAX_EDGE=2048

// Only the selected content URI is opened. Re-encoding pixels also drops GPS,
// camera metadata and the original filename. Never persist a picker URI.
class ChatPhoto internal constructor(internal val jpeg:ByteArray,val thumbnail:Bitmap) {
    internal fun uploadBody()=obj("filename" to "photo.jpg",
        "data_url" to "data:image/jpeg;base64,"+Base64.encodeToString(jpeg,Base64.NO_WRAP))
}

internal fun readPhoto(resolver:ContentResolver,uri:Uri):ChatPhoto {
    require(uri.scheme==ContentResolver.SCHEME_CONTENT)
    val bytes=requireNotNull(resolver.openInputStream(uri)).use { input ->
        val stream=ByteArrayOutputStream()
        val buf=ByteArray(65536)
        while(true){
            val n=input.read(buf)
            if(n<0)break
            require(stream.size()+n<=INPUT_LIMIT)
            stream.write(buf,0,n)
        }
        stream.toByteArray()
    }
    return preparePhoto(bytes)
}

internal fun preparePhoto(bytes:ByteArray):ChatPhoto {
    require(bytes.isNotEmpty() && bytes.size<=INPUT_LIMIT)
    val decoded=if(Build.VERSION.SDK_INT>=28){
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(bytes))) { decoder,info,_ ->
            val w=info.size.width
            val h=info.size.height
            val scale=minOf(1f,MAX_EDGE.toFloat()/maxOf(w,h))
            decoder.setTargetSize(maxOf(1,(w*scale).roundToInt()),maxOf(1,(h*scale).roundToInt()))
            decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } else {
        val options=BitmapFactory.Options().apply { inJustDecodeBounds=true }
        BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)
        require(options.outWidth>0 && options.outHeight>0)
        options.inJustDecodeBounds=false
        options.inSampleSize=1
        while(maxOf(options.outWidth,options.outHeight)/options.inSampleSize>MAX_EDGE)options.inSampleSize*=2
        val raw=requireNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size,options))
        val exif=runCatching { ExifInterface(bytes.inputStream()) }.getOrNull()
        val matrix=Matrix().apply {
            when(exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_NORMAL)){
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f,1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f,-1f)
                ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
                ExifInterface.ORIENTATION_TRANSPOSE -> {postRotate(90f);postScale(-1f,1f)}
                ExifInterface.ORIENTATION_TRANSVERSE -> {postRotate(90f);postScale(1f,-1f)}
            }
        }
        Bitmap.createBitmap(raw,0,0,raw.width,raw.height,matrix,true).also { if(it!==raw)raw.recycle() }
    }
    val image=if(decoded.hasAlpha()){
        Bitmap.createBitmap(decoded.width,decoded.height,Bitmap.Config.ARGB_8888).also {
            Canvas(it).apply { drawColor(Color.WHITE);drawBitmap(decoded,0f,0f,null) }
            decoded.recycle()
        }
    }else decoded
    val out=ByteArrayOutputStream()
    check(image.compress(Bitmap.CompressFormat.JPEG,88,out))
    require(out.size()<=4*1024*1024)
    val scale=minOf(1f,180f/maxOf(image.width,image.height))
    val thumb=Bitmap.createScaledBitmap(image,maxOf(1,(image.width*scale).roundToInt()),
        maxOf(1,(image.height*scale).roundToInt()),true)
    if(thumb!==image)image.recycle()
    return ChatPhoto(out.toByteArray(),thumb)
}

internal const val IMAGE_UPLOAD="/api/chat/image-upload"
internal fun uploadedPhoto(result:JSONObject):JSONObject {
    val path=result.str("path")
    require(result.optBoolean("ok") && result.str("mime_type")=="image/jpeg" &&
        (path.startsWith("/") || Regex("""[a-zA-Z]:[\\/].+""").matches(path)) &&
        path.length<=4096 && path.none { it.isISOControl() } &&
        path.replace('\\','/').split('/').none { it==".." })
    return obj("path" to path,"mime" to "image/jpeg")
}
