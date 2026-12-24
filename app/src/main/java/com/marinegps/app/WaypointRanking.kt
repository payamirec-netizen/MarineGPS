package com.marinegps.app

internal enum class WaypointOrder { NEAREST, NAME, NEWEST, FARTHEST }
internal data class RankedWaypoint(val point:Waypoint,val metrics:TargetMetrics?)
internal fun rankWaypoints(points:List<Waypoint>,lat:Double?,lon:Double?,order:WaypointOrder):List<RankedWaypoint>{
 val valid=lat!=null&&lon!=null&&validCoordinates(lat,lon)
 val rows=points.map{p->RankedWaypoint(p,if(valid&&validCoordinates(p.latitude,p.longitude))targetMetrics(lat!!,lon!!,p.latitude,p.longitude) else null)}
 val newest=compareByDescending<RankedWaypoint>{it.point.createdAt}.thenByDescending{it.point.id}
 val name=compareBy<RankedWaypoint>{it.point.name.lowercase(java.util.Locale.ROOT)}.thenBy{it.point.id}
 return rows.sortedWith(when(order){
 WaypointOrder.NAME->name
 WaypointOrder.NEWEST->newest
 WaypointOrder.NEAREST->if(!valid)newest else compareBy<RankedWaypoint>{it.metrics?.meters?:Double.POSITIVE_INFINITY}.then(name)
 WaypointOrder.FARTHEST->if(!valid)newest else compareByDescending<RankedWaypoint>{it.metrics?.meters?:Double.NEGATIVE_INFINITY}.then(name)
 })
}
internal fun WaypointOrder.label()=when(this){WaypointOrder.NEAREST->"Nearest first";WaypointOrder.FARTHEST->"Farthest first";WaypointOrder.NAME->"By name";WaypointOrder.NEWEST->"Newest first"}
internal fun cardinalDirection(bearing:Double):String=listOf("N","NE","E","SE","S","SW","W","NW")[((bearing+22.5)/45).toInt()%8]

internal fun destinationChoices(
    points: List<Waypoint>, lat: Double?, lon: Double?, query: String, arabic: Boolean = false
): List<RankedWaypoint> {
    val term = query.trim()
    val eligible = points.filter { point ->
        validCoordinates(point.latitude, point.longitude) &&
            (term.isEmpty() || point.name.contains(term, ignoreCase = true) ||
                point.category.contains(term, ignoreCase = true) ||
                point.notes.contains(term, ignoreCase = true) ||
                (arabic && translateText(point.category, true).contains(term)))
    }
    return rankWaypoints(eligible, lat, lon, WaypointOrder.NEAREST)
}

internal fun canSelectDestination(point: Waypoint, activeId: Long?): Boolean =
    point.id != activeId && validCoordinates(point.latitude, point.longitude)
