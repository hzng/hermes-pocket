package dev.hermes.pocket

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.coroutines.resume

// Entry is explicit, even for library previews. No location permission, chat text,
// URLs or account headers are sent to a map provider.
@Suppress("DEPRECATION")
private suspend fun Geocoder.findPlace(query:String):List<Address> {
    if(Build.VERSION.SDK_INT<33) return withContext(Dispatchers.IO) {
        getFromLocationName(query,2).orEmpty()
    }
    return suspendCancellableCoroutine { continuation ->
        getFromLocationName(query,2,object:Geocoder.GeocodeListener {
            override fun onGeocode(addresses:MutableList<Address>) { continuation.resume(addresses) }
            override fun onError(errorMessage:String?) { continuation.resume(emptyList()) }
        })
    }
}

internal suspend fun locatePlaces(rows:List<Values>,lookup:suspend (String)->PlacePoint?):Map<Int,PlacePoint> =
    coroutineScope {
        val permits=Semaphore(3)
        val pins=rows.map { it.point() }
        val queries=rows.mapIndexed { i,r -> if(pins[i]!=null) "" else r.placeQuery() }
        val requests=queries.distinct().filter { it.length in 1..320 }.associateWith { query ->
            async {
                permits.withPermit {
                    try { withTimeoutOrNull(5000) { lookup(query)?.takeIf { it.valid } } }
                    catch(e:CancellationException){throw e}
                    catch(_:Exception){null}
                }
            }
        }
        rows.indices.mapNotNull { i ->
            (pins[i] ?: requests[queries[i]]?.await())?.let { i to it }
        }.toMap()
    }

internal suspend fun resolvePins(context:Context,rows:List<Values>):Map<Int,PlacePoint> =
    withContext(Dispatchers.IO) {
        locatePlaces(rows) { query ->
            if(!Geocoder.isPresent()) null else Geocoder(context).findPlace(query)
                .filter { it.hasLatitude() && it.hasLongitude() }
                .map { PlacePoint(it.latitude,it.longitude) }.distinct().singleOrNull()
        }
    }
