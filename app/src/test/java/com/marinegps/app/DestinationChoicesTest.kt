package com.marinegps.app

import org.junit.Assert.*
import org.junit.Test

class DestinationChoicesTest {
 private fun point(id:Long,latitude:Double,name:String="Spot "+id,category:String="Fishing")=
  Waypoint(id,name,latitude,45.0,category,"",id)

 @Test fun chooserKeepsAllValidSpotsSortedByLiveDistance(){
  val points=(1L..65L).reversed().map{point(it,12.0+it/10000.0)}
  assertEquals((1L..65L).toList(),destinationChoices(points,12.0,45.0,"").map{it.point.id})
  assertEquals(65L,destinationChoices(points,12.01,45.0,"").first().point.id)
 }

 @Test fun chooserSearchesNamesAndCategoriesWithoutShowingInvalidSpots(){
  val points=listOf(point(1,12.0,"Reef"),point(2,12.1,"Port","Harbor"),point(3,Double.NaN,"Reef north"))
  assertEquals(listOf(1L),destinationChoices(points,12.0,45.0,"  reEF ").map{it.point.id})
  assertEquals(listOf(2L),destinationChoices(points,12.0,45.0,"harbor").map{it.point.id})
 }

 @Test fun chooserDoesNotInventDistancesWithoutGps(){
  val points=listOf(point(1,12.0),point(2,12.1))
  val choices=destinationChoices(points,null,null,"")
  assertEquals(listOf(2L,1L),choices.map{it.point.id})
  assertTrue(choices.all{it.metrics==null})
 }
}
