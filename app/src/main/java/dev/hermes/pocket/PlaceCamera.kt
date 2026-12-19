package dev.hermes.pocket

import kotlin.math.*

// Fractional zoom keeps the point under the fingers fixed between tile levels.
// Coordinates use dp, including the viewport's origin in a wrapping Mercator world.
internal data class PlaceCamera(val world:Double,val left:Double,val top:Double) {
    fun move(pivot:Pixel,pan:Pixel,scale:Double,height:Int):PlaceCamera {
        val next=(world*scale).coerceIn(256.0,(256 shl 19).toDouble())
        val factor=next/world
        val x=(left+pivot.x)*factor-pivot.x-pan.x
        val y=(top+pivot.y)*factor-pivot.y-pan.y
        return PlaceCamera(next,x.mod(next),y.coerceIn(0.0,(next-height).coerceAtLeast(0.0)))
    }

    fun centerOn(point:PlacePoint,w:Int,h:Int):PlaceCamera {
        val p=point.mercator()
        return copy(left=(p.x*world-w/2.0).mod(world),
            top=(p.y*world-h/2.0).coerceIn(0.0,(world-h).coerceAtLeast(0.0)))
    }

    fun project(point:Pixel,width:Int):Pixel {
        val x=point.x*world-left
        return Pixel(x+round((width/2.0-x)/world)*world,point.y*world-top)
    }

    // Only load tiles intersecting the viewport. No background prefetch.
    fun visibleTiles(w:Int,h:Int):List<MapTile> {
        val level=log2(world/256).roundToInt().coerceIn(0,19)
        val side=1 shl level
        val tileSize=world/side
        val xs=floor(left/tileSize).toInt() until ceil((left+w)/tileSize).toInt()
        val ys=max(0,floor(top/tileSize).toInt()) until min(side,ceil((top+h)/tileSize).toInt())
        return buildList { for(y in ys) for(x in xs) add(MapTile(level,x,y)) }
    }
}

internal fun PlacePoint.mercator()=Pixel((lon+180)/360,(1-asinh(tan(Math.toRadians(lat)))/PI)/2)
internal fun MapFrame.camera()=PlaceCamera((256 shl zoom).toDouble(),left,top)
internal data class MapTile(val level:Int,val x:Int,val y:Int) {
    val path get()="$level/${Math.floorMod(x,1 shl level)}/$y"
}
