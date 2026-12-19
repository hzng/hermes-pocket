package dev.hermes.pocket

import org.junit.Assert.*
import org.junit.Test

class PlaceCameraTest {
    private val origin=PlaceCamera(4096.0,250.0,700.0)
    private val pivot=Pixel(118.0,90.0)
    private val still=Pixel(0.0,0.0)

    @Test fun fractionalPinchAnchorsAtPreviousCentroidAndAddsPan(){
        val target=Pixel((origin.left+pivot.x)/origin.world,(origin.top+pivot.y)/origin.world)
        val camera=origin.move(pivot,Pixel(20.0,-5.0),1.35,234)
        val position=camera.project(target,320)
        assertEquals(138.0,position.x,1e-8)
        assertEquals(85.0,position.y,1e-8)
        val back=camera.move(position,Pixel(-20.0,5.0),1/1.35,234)
        assertEquals(origin.left,back.left,1e-8)
        assertEquals(origin.top,back.top,1e-8)
    }

    @Test fun dragWrapsWorldClampsPolesAndLimitsTileLevels(){
        val camera=origin.move(pivot,Pixel(350.0,920.0),1.0,234)
        assertEquals(3996.0,camera.left,0.0)
        assertEquals(0.0,camera.top,0.0)
        val tiles=camera.visibleTiles(320,234)
        assertEquals(listOf("4/15/0","4/0/0"),tiles.map { it.path })
        assertEquals(100.0,camera.project(Pixel(0.0,0.0),320).x,1e-8)
        val min=origin.move(pivot,Pixel(0.0,-1000.0),.00001,234)
        assertEquals(22.0,min.top,0.0)
        assertEquals(setOf("0/0/0"),min.visibleTiles(320,234).map { it.path }.toSet())
        val max=origin.move(pivot,still,1e8,234)
        assertTrue(max.visibleTiles(320,234).all { it.level==19 })
    }

    @Test fun railBringsBackAnOffscreenLocationWithoutChangingZoom(){
        val point=PlacePoint(35.0037,135.7785)
        val camera=origin.centerOn(point,312,234)
        assertEquals(origin.world,camera.world,0.0)
        assertEquals(Pixel(156.0,117.0),camera.project(point.mercator(),312))
    }
}
