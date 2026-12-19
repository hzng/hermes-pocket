package dev.hermes.pocket

import org.json.JSONArray
import kotlin.math.*

internal object Places {
    const val id = "places.explore.v1"
    const val rule = "When recommending places to go, nearby attractions, date ideas, or things to do"
    const val capability = "View all places together as pins on an embedded Google Maps map and tap a pin to see that place's details without leaving the list"
    const val usage = "One row per destination. Include city and country in area. For where, use a verified decimal latitude,longitude pair if available, otherwise a precise address or place and city. Never guess coordinates. Omit unknown details."
    val fields = listOf(
        Field("name","Place","title",true), Field("area","Area","badge"),
        Field("category","Category","badge"), Field("why","Why it fits","text"),
        Field("idea","What to do","text"), Field("cost","Cost","text"),
        Field("where","Directions","directions"), Field("source","Website","link")
    )
    private val kinds = fields.associate { it.key to it.kind }
    fun component() = obj("id" to id, "version" to 1, "value" to "rows", "when" to rule,
        "fields" to JSONArray(fields.map { it.json() }), "capabilities" to JSONArray().put(capability),
        "usage" to usage)
    fun matches(f:Format) = f.id==id && f.fields.any { it.key=="name" } &&
        f.fields.all { kinds[it.key]==it.kind }
    fun supports(request:String) = capability.equals(request.trim().trimEnd('.').replace('’','\''),true)

    fun example() = Format(id,"Explore places","",rule,fields,fields,listOf(
        mapOf("name" to "Nishiki Market","area" to "Kyoto, Japan","category" to "Food",
            "why" to "A covered market for a rainy morning.","idea" to "Try fresh yuba and pickles.",
            "cost" to "Free entry","where" to "35.0050, 135.7648","source" to "https://www.kyoto-nishiki.or.jp/"),
        mapOf("name" to "Yasaka Shrine","area" to "Gion, Kyoto","category" to "Culture",
            "idea" to "Visit the lanterns at dusk.","where" to "35.0037, 135.7785"),
        mapOf("name" to "Kiyomizu-dera","area" to "Higashiyama, Kyoto","category" to "Views",
            "idea" to "Look across the rooftops from the terrace.","where" to "34.9949, 135.7850")
    ),emptyList())
}

internal data class PlacePoint(val lat:Double,val lon:Double) {
    val valid get() = lat in -85.05112878..85.05112878 && lon in -180.0..180.0
}

private val coordinatePair = Regex("""(?:geo:)?([+-]?\d{1,3}(?:\.\d+)?)\s*,\s*([+-]?\d{1,3}(?:\.\d+)?)""",RegexOption.IGNORE_CASE)
internal fun Values.point():PlacePoint? {
    val m=coordinatePair.matchEntire(get("where").orEmpty().trim()) ?: return null
    return PlacePoint(m.groupValues[1].toDouble(),m.groupValues[2].toDouble()).takeIf { it.valid }
}

internal fun Values.placeQuery():String {
    val address=get("where").orEmpty().trim()
    if(coordinatePair.matches(address) || "://" in address || address.startsWith("geo:",true)) return ""
    val subject=address.ifBlank { getValue("name").trim() }
    val area=get("area").orEmpty().trim()
    return if(area.isBlank() || subject.contains(area,true)) subject else "$subject, $area"
}

// A small Web Mercator viewport shared by the tile layer and native pin hit targets.
// Cut at the largest longitude gap so a trip across the date line stays together.
internal data class Pixel(val x:Double,val y:Double)
internal data class MapFrame(val zoom:Int,val left:Double,val top:Double,val pins:Map<Int,Pixel>)
internal fun overview(points:Map<Int,PlacePoint>,w:Int,h:Int,focus:Int?=null):MapFrame {
    val xs=points.values.map { (it.lon+180)/360 }.sorted()
    val cut=xs.indices.maxBy { (if(it==0) xs.last().let { x->xs[0]+1-x } else xs[it]-xs[it-1]) }
    val projected=points.mapValues { (_,p) ->
        val x=(p.lon+180)/360
        Pixel(if(x<xs[cut])x+1 else x, (1-asinh(tan(Math.toRadians(p.lat)))/PI)/2)
    }
    val minX=projected.values.minOf { it.x }
    val maxX=projected.values.maxOf { it.x }
    val minY=projected.values.minOf { it.y }
    val maxY=projected.values.maxOf { it.y }
    val center=projected[focus] ?: Pixel((minX+maxX)/2,(minY+maxY)/2)
    val zoom=if(focus in projected) 17 else (15 downTo 0).firstOrNull {
        (maxX-minX)*(256 shl it)<=w-68 && (maxY-minY)*(256 shl it)<=h-82
    } ?: 0
    val world=256 shl zoom
    val left=center.x*world-w/2.0
    val top=center.y*world-h/2.0
    return MapFrame(zoom,left,top,projected.mapValues { (_,v)-> Pixel(v.x*world-left,v.y*world-top) })
}
