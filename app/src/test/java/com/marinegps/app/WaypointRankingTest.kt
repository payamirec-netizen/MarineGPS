package com.marinegps.app
import org.junit.Test
import org.junit.Assert.*
class WaypointRankingTest {
 private fun p(id:Long,lat:Double,name:String="P$id")=Waypoint(id,name,lat,45.0,"Fishing","",id)
 @Test fun sixtyPointsNearest(){val rows=(1L..65L).map{p(it,12.0+it/10000.0)}.reversed();assertEquals((1L..65L).toList(),rankWaypoints(rows,12.0,45.0,WaypointOrder.NEAREST).map{it.point.id})}
 @Test fun movingChangesNearest(){val rows=listOf(p(1,12.0),p(2,12.01));assertEquals(1L,rankWaypoints(rows,12.0,45.0,WaypointOrder.NEAREST).first().point.id);assertEquals(2L,rankWaypoints(rows,12.01,45.0,WaypointOrder.NEAREST).first().point.id)}
 @Test fun noFixFallsBack(){val rows=rankWaypoints(listOf(p(1,12.0),p(2,13.0)),null,null,WaypointOrder.NEAREST);assertEquals(2L,rows.first().point.id);assertTrue(rows.all{it.metrics==null})}
 @Test fun nameAndFarthest(){val rows=listOf(p(1,12.0,"Z"),p(2,13.0,"A"));assertEquals(2L,rankWaypoints(rows,12.0,45.0,WaypointOrder.NAME).first().point.id);assertEquals(2L,rankWaypoints(rows,12.0,45.0,WaypointOrder.FARTHEST).first().point.id)}
 @Test fun invalidCoordinatesLast(){val rows=rankWaypoints(listOf(p(1,Double.NaN),p(2,12.0)),12.0,45.0,WaypointOrder.NEAREST);assertEquals(2L,rows.first().point.id);assertNull(rows.last().metrics)}
}
