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

 @Test fun activeSpotStaysVisibleButCannotBeSelectedAgain() {
  val a = point(7, 12.0)
  val b = a.copy(id = 9)
  val choices = destinationChoices(listOf(b, a), 12.0, 45.0, "")
  assertEquals(listOf(7L, 9L), choices.map { it.point.id })
  assertFalse(canSelectDestination(a, 7L))
  assertTrue(canSelectDestination(b, 7L))
  assertTrue(canSelectDestination(a, null))
  assertFalse(canSelectDestination(a.copy(longitude = 181.0), null))
 }

 @Test fun pickerFindsArabicCategoriesAndNotes() {
  val fishing = point(4, 12.0)
  val other = point(5, 12.5, "Port", "Other").copy(notes = "جوار المنارة")
  val all = listOf(other, fishing)
  assertEquals(fishing, destinationChoices(all, null, null, " صيد ", true).single().point)
  assertEquals(other, destinationChoices(all, null, null, "المنارة", true).single().point)
  assertTrue(destinationChoices(all, null, null, "missing").isEmpty())
  assertEquals("الوجهة الحالية", translateText("Current destination", true))
  assertEquals("الشمال الحقيقي", translateText("True north", true))
 }

 @Test fun longTripWithLostFixReordersOnRecoveryWithoutInterruptingSearch() {
  val points = (1L..108L).map { point(it, 12.0 + it / 10000.0) }
  val start = destinationChoices(points, 12.0, 45.0, "")
  val stale = destinationChoices(points, null, null, "")
  val returned = destinationChoices(points, 12.0084, 45.0, "")
  assertEquals(1L, start.first().point.id)
  assertEquals(108L, stale.first().point.id)
  assertTrue(stale.all { it.metrics == null })
  assertEquals(84L, returned.first().point.id)
  fun reset(searching: Boolean = false, busy: Boolean = false) =
   resetNearest(WaypointOrder.NEAREST, searching, busy, entering = false, recovered = true,
    atTop = false, leaderChanged = stale.first().point.id != returned.first().point.id)
  assertTrue(reset())
  assertFalse(reset(searching = true))
  assertFalse(reset(busy = true))
 }

 @Test fun missingOrInvalidFixDoesNotCreateInventedBearings() {
  val pts = listOf(point(1, 12.1), point(2, 12.2), point(3, -95.0))
  for (lat in listOf(Double.NaN, 91.0, Double.POSITIVE_INFINITY)) {
   val rows = destinationChoices(pts, lat, 45.0, "")
   assertEquals(listOf(2L, 1L), rows.map { it.point.id })
   assertTrue(rows.all { it.metrics == null })
  }
 }
}
