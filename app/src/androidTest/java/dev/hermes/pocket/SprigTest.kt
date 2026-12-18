package dev.hermes.pocket

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class SprigTest {
    @Test fun nativeArtwork() {
        val app=ApplicationProvider.getApplicationContext<Application>()
        val poses=JSONArray(app.assets.open("sprig.json").bufferedReader().use { it.readText() })
        val art=SprigArt(poses)
        val icon=app.packageManager.getApplicationIcon(app.packageName)
        assertTrue(icon is AdaptiveIconDrawable)
        if(android.os.Build.VERSION.SDK_INT>=33) assertNotNull((icon as AdaptiveIconDrawable).monochrome)
        val bitmap=Bitmap.createBitmap(800,420,Bitmap.Config.ARGB_8888)
        val canvas=android.graphics.Canvas(bitmap)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign=Paint.Align.CENTER
            textSize=19f
            color=0xffd7e5da.toInt()
        }
        val scope=CanvasDrawScope()
        val draw=Canvas(canvas)
        val moods=listOf(Mood.Idle,Mood.Curious,Mood.Thinking,Mood.Working,Mood.Approval,Mood.Success,Mood.Error)
        val export=InstrumentationRegistry.getArguments().getString("sprigPreview")=="true"
        val frames=if(export)80 else 1
        for(frame in 0 until frames){
            bitmap.eraseColor(0xff101616.toInt())
            moods.forEachIndexed { i,mood ->
                val x=(i%4)*200+100
                val y=(i/4)*210+92
                canvas.save()
                canvas.translate(x-78f,y-78f)
                val weights=FloatArray(5){if(it==mood.mesh)1f else 0f}
                scope.draw(Density(1f),LayoutDirection.Ltr,draw,Size(156f,156f)){
                    val t=frame/20f
                    art.draw(this,mood,weights,mood.skin,t,if(mood==Mood.Curious && t in 1f..1.8f)t-1f else -1f)
                }
                canvas.restore()
                assertNotEquals(0xff101616.toInt(),bitmap.getPixel(x,y))
                canvas.drawText(mood.name,x.toFloat(),y+100f,paint)
            }
            icon.setBounds(629,231,771,373)
            icon.draw(canvas)
            canvas.drawText("App icon",700f,402f,paint)
            if(export){
                File(app.cacheDir,"sprig-$frame.png").outputStream().use {
                    bitmap.compress(Bitmap.CompressFormat.PNG,100,it)
                }
            }
        }
    }
}
