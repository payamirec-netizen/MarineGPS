package com.marinegps.app

import org.junit.Assert.*
import org.junit.Test

class WaypointRefreshTest {
    private fun reset(enter:Boolean=false, recovery:Boolean=false, top:Boolean=false,
                      changed:Boolean=false, search:Boolean=false, busy:Boolean=false,
                      order:WaypointOrder=WaypointOrder.NEAREST) =
        resetNearest(order, search, busy, enter, recovery, top, changed)

    @Test fun returnFromBoatTrip() {
        val points=(1L..108L).map { Waypoint(it,"P$it",12.0+it/10000.0,45.0,"Fishing","",it) }
        fun ranked(lat:Double)=rankWaypoints(points,lat,45.0,WaypointOrder.NEAREST)
        val old=ranked(12.0)[34].point.id
        assertEquals(35L,old)
        assertTrue(reset(enter=true))
        val after=ranked(12.0108)
        assertEquals(108L,after.first().point.id)
        assertTrue(after.indexOfFirst { it.point.id==old } > 34)
    }
    @Test fun followOnlyAtTop() {
        assertTrue(reset(top=true,changed=true))
        assertFalse(reset(changed=true))
        assertFalse(reset(top=true))
    }
    @Test fun recoverOnce() {
        assertTrue(reset(recovery=true))
        assertFalse(reset())
    }
    @Test fun protectUserActions() {
        assertFalse(reset(enter=true,search=true))
        assertFalse(reset(recovery=true,busy=true))
        assertFalse(reset(enter=true,order=WaypointOrder.NAME))
        assertFalse(reset(recovery=true,order=WaypointOrder.FARTHEST))
    }
    @Test fun freshnessBoundary() {
        assertTrue(acceptGpsSample(6000,1000000000L,null))
        assertFalse(acceptGpsSample(6001,1000000000L,null))
        assertFalse(acceptGpsSample(999,1000000000L,null))
    }
    @Test fun staleCallbacksCannotRefreshClock() {
        assertFalse(acceptGpsSample(2000,1000000000L,1000000000L))
        assertFalse(acceptGpsSample(2000,1000000000L,1500000000L))
        assertTrue(acceptGpsSample(2000,2000000000L,1500000000L))
    }
    @Test fun qualityBands() {
        assertEquals("Good",gpsQuality(5f))
        assertEquals("Moderate",gpsQuality(15f))
        assertEquals("Poor",gpsQuality(107.2f))
        assertEquals("Unknown accuracy",gpsQuality(null))
        assertEquals("Unknown accuracy",gpsQuality(Float.NaN))
    }
}
