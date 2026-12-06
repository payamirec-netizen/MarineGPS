package com.marinegps.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun DestinationPicker(
 state:GnssState,
 points:List<Waypoint>,
 activeId:Long?,
 distanceUnit:String,
 onBack:()->Unit,
 onSelect:(Waypoint)->Unit
){
 BackHandler(onBack=onBack)
 var search by rememberSaveable{mutableStateOf("")}
 val fix=currentFix(state)
 val choices=remember(points,fix?.latitude,fix?.longitude,search){
  destinationChoices(points,fix?.latitude,fix?.longitude,search)
 }
 val arabic=LocalArabic.current
 Column(Modifier.fillMaxSize()){
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
   Text(tr("Change destination"),style=MaterialTheme.typography.titleMedium,modifier=Modifier.weight(1f))
   TextButton(onClick=onBack){Text(tr("Back"))}
  }
  OutlinedTextField(search,{search=it},label={Text(tr("Search waypoints"))},singleLine=true,modifier=Modifier.fillMaxWidth())
  val status=if(fix==null)tr("Distance sorting waits for GPS; showing newest first") else tr("Nearest first")+" · "+tr("True north")
  Text(status,style=MaterialTheme.typography.labelMedium,modifier=Modifier.padding(vertical=8.dp))
  if(choices.isEmpty())Text(tr("No matching waypoints"),style=MaterialTheme.typography.bodyMedium)
  LazyColumn(Modifier.weight(1f)){
   items(choices,key={it.point.id}){row->
    val point=row.point
    val isCurrent=point.id==activeId
    val bearing=row.metrics?.let{usableBearing(it,fix?.takeIf{loc->loc.hasAccuracy()}?.accuracy,point.accuracy)}
    Row(
     Modifier.fillMaxWidth().clickable(enabled=!isCurrent,role=Role.Button){onSelect(point)}
      .heightIn(min=56.dp).padding(horizontal=8.dp,vertical=4.dp),
     verticalAlignment=Alignment.CenterVertically,
     horizontalArrangement=Arrangement.spacedBy(12.dp)
    ){
     Column(Modifier.weight(1f)){
      Text(point.name,maxLines=2,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleSmall,
       color=if(point.category=="Hazard")MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
      if(isCurrent)Text(tr("Current destination"),style=MaterialTheme.typography.labelSmall)
     }
     Column(horizontalAlignment=Alignment.End){
      Text(row.metrics?.let{ltrValue(distanceLabel(it.meters,distanceUnit))}?:"—",style=MaterialTheme.typography.titleSmall,
       color=MaterialTheme.colorScheme.primary)
      if(bearing!=null){
       val direction=cardinalDirection(bearing)
       val degrees=ltrValue(fmtPoint(bearing,0)+"°")
       val label=if(arabic)(arabicDestinationDirections[direction]?:direction)+" "+degrees else ltrValue(direction+" "+fmtPoint(bearing,0)+"°")
       Text(label,style=MaterialTheme.typography.labelSmall)
      }
     }
    }
    HorizontalDivider()
   }
  }
 }
}

private val arabicDestinationDirections=mapOf(
 "N" to "شمال","NE" to "شمال شرق","E" to "شرق","SE" to "جنوب شرق",
 "S" to "جنوب","SW" to "جنوب غرب","W" to "غرب","NW" to "شمال غرب"
)
