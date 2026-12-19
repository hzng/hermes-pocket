package dev.hermes.pocket

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.doOnLayout
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.maps.*
import com.google.android.gms.maps.model.*

private fun pinIcon(number:Int,active:Boolean,density:Float):BitmapDescriptor {
    val size=(36*density).toInt()
    val bitmap=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888)
    val canvas=Canvas(bitmap)
    canvas.scale(size/36f,size/36f)
    val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color=Color.WHITE
    canvas.drawCircle(18f,18f,18f,paint)
    paint.color=if(active) 0xFFC3FB87.toInt() else 0xFF172523.toInt()
    canvas.drawCircle(18f,18f,16f,paint)
    paint.color=if(active) 0xFF14211B.toInt() else Color.WHITE
    paint.textAlign=Paint.Align.CENTER
    paint.textSize=14f
    paint.isFakeBoldText=true
    canvas.drawText(number.toString(),18f,18f-(paint.ascent()+paint.descent())/2,paint)
    return BitmapDescriptorFactory.fromBitmap(bitmap)
}

@Composable internal fun GooglePlacesMap(
    points:Map<Int,PlacePoint>,rows:List<Values>,selected:Int,onSelect:(Int)->Unit,
    modifier:Modifier
){
    val context=LocalContext.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val view=remember(context,lifecycle,points) { MapView(context).apply { onCreate(null) } }
    val active by rememberUpdatedState(selected)
    val choose by rememberUpdatedState(onSelect)
    val density=context.resources.displayMetrics.density
    val markers=remember(view){ mutableMapOf<Int,Marker>() }
    var previous by remember(view){ mutableIntStateOf(selected) }
    DisposableEffect(view) {
        var live=true
        val observer=LifecycleEventObserver { _,event ->
            when(event) {
                Lifecycle.Event.ON_START -> view.onStart()
                Lifecycle.Event.ON_RESUME -> view.onResume()
                Lifecycle.Event.ON_PAUSE -> view.onPause()
                Lifecycle.Event.ON_STOP -> view.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        view.getMapAsync { map ->
            if(!live) return@getMapAsync
            map.uiSettings.apply {
                isMapToolbarEnabled=false
                isRotateGesturesEnabled=false
                isTiltGesturesEnabled=false
                isScrollGesturesEnabled=false
                isZoomControlsEnabled=true
            }
            val bounds=LatLngBounds.builder()
            points.forEach { (i,p) ->
                val pos=LatLng(p.lat,p.lon)
                bounds.include(pos)
                map.addMarker(MarkerOptions().position(pos).anchor(.5f,.5f)
                    .title(rows[i]["name"]).icon(pinIcon(i+1,i==active,density))
                    .zIndex(if(i==active) 1f else 0f))?.let { it.tag=i; markers[i]=it }
            }
            map.setOnMarkerClickListener { marker ->
                val i=marker.tag as? Int
                if(i!=null) choose(i)
                true
            }
            // Supply explicit bounds once the view has a size. Never recenter on a pin tap.
            view.doOnLayout {
                if(live && view.width>80*density && view.height>80*density) {
                    val box=bounds.build()
                    map.moveCamera(if(box.northeast==box.southwest)
                        CameraUpdateFactory.newLatLngZoom(box.center,15f)
                    else CameraUpdateFactory.newLatLngBounds(box,view.width,view.height,(38*density).toInt()))
                }
            }
        }
        onDispose {
            live=false
            lifecycle.removeObserver(observer)
            if(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))view.onPause()
            if(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))view.onStop()
            markers.clear()
            view.onDestroy()
        }
    }
    LaunchedEffect(selected,view) {
        if(previous!=selected){
            markers[previous]?.apply { setIcon(pinIcon(previous+1,false,density));zIndex=0f }
            markers[selected]?.apply { setIcon(pinIcon(selected+1,true,density));zIndex=1f }
            previous=selected
        }
    }
    key(view){ AndroidView(factory={view},modifier=modifier) }
}
