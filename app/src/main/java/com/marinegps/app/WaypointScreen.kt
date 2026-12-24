package com.marinegps.app
import android.os.SystemClock
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.room.withTransaction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.util.Locale

private class WaypointAnchor {
    var visit = -1
    var fresh = false
    var first: Long? = null
}

// Both lists must release Compose's item-key scroll anchor on a new visible
// session or a recovered GPS fix, while leaving active user actions alone.
@Composable
internal fun FollowNearest(
    listState: LazyListState,
    firstId: Long?,
    fresh: Boolean,
    order: WaypointOrder,
    searching: Boolean,
    blocked: Boolean = false
) {
    var visit by remember { mutableIntStateOf(0) }
    LifecycleStartEffect(Unit) {
        visit++
        onStopOrDispose { }
    }
    val anchor = remember(listState) { WaypointAnchor() }
    SideEffect {
        if (resetNearest(order, searching, blocked || listState.isScrollInProgress,
                visit != anchor.visit, fresh && !anchor.fresh,
                !listState.canScrollBackward, firstId != anchor.first)) {
            listState.requestScrollToItem(0)
        }
        anchor.visit = visit
        anchor.fresh = fresh
        anchor.first = firstId
    }
}

@Composable internal fun GpsReading(s:GnssState, fix:android.location.Location?) {
    val age=s.location?.let { (SystemClock.elapsedRealtime()-it.elapsedRealtimeNanos/1_000_000L).coerceAtLeast(0)/1000 }
    val elapsed=if(age!=null) " • "+ltrValue(age.toString()+" "+tr("sec")) else ""
    val accuracy=fix?.takeIf { it.hasAccuracy() }?.accuracy
    val grade=gpsQuality(accuracy)
    val label=when {
        fix==null && age!=null -> tr("GPS updates stopped")
        fix==null -> tr(s.message)
        grade=="Unknown accuracy" -> "GPS • "+tr(grade)
        else -> "GPS "+ltrValue("± "+fmtPoint(accuracy!!.toDouble(),1)+" m")+" • "+tr(grade)
    }
    val ink=when {
        fix==null || grade=="Poor" -> MaterialTheme.colorScheme.error
        grade=="Good" -> MaterialTheme.colorScheme.primary
        MaterialTheme.colorScheme.background.luminance()<0.5f -> androidx.compose.ui.graphics.Color(0xFFFFC857)
        else -> androidx.compose.ui.graphics.Color(0xFF895000)
    }
    Text(label+elapsed,style=MaterialTheme.typography.bodySmall,color=ink)
}

private val categories=listOf("Fishing","Anchorage","Departure","Hazard","Other")
internal fun currentFix(s:GnssState)=s.location?.takeIf{freshFix(SystemClock.elapsedRealtime()-it.elapsedRealtimeNanos/1000000L)&&validCoordinates(it.latitude,it.longitude)}
internal fun fmtPoint(v:Double,n:Int)=String.format(Locale.US,"%."+n+"f",v)
@Composable fun WaypointScreen(s:GnssState,unit:String,format:String,importData:()->Unit,tools:(()->Unit)?=null,routes:(()->Unit)?=null,navigate:(Waypoint)->Unit){
 val context=LocalContext.current
 val dao=remember{WaypointDb.get(context).points()}
 val flow=remember(dao){dao.observe()}
 val points by flow.collectAsState(initial=emptyList())
 val scope=rememberCoroutineScope()
 var selection by remember{mutableStateOf(setOf<Long>())}
 var managing by rememberSaveable{mutableStateOf(false)}
 var actionsMenu by remember{mutableStateOf(false)}
 val listState=rememberLazyListState()
 var bulkDelete by remember{mutableStateOf(false)}
 val picked=points.filter{it.id in selection}
 var categoryFilter by rememberSaveable{mutableStateOf("")}
 var categoryMenu by remember{mutableStateOf(false)}
 var search by rememberSaveable{mutableStateOf("")}
 var order by rememberSaveable{mutableStateOf(WaypointOrder.NEAREST.name)}
 var sortMenu by remember{mutableStateOf(false)}
 var expanded by rememberSaveable{mutableStateOf<Long?>(null)}
 var edit by remember{mutableStateOf<Waypoint?>(null)}
 var remove by remember{mutableStateOf<Waypoint?>(null)}
 var error by remember{mutableStateOf("")}
 var busy by remember{mutableStateOf(false)}
 val fix=currentFix(s)
 val filtered=remember(points,categoryFilter,search){points.filter{(categoryFilter.isEmpty()||it.category==categoryFilter)&&(it.name.contains(search,true)||it.category.contains(search,true)||it.notes.contains(search,true))}}
 val ranked=remember(filtered,fix?.latitude,fix?.longitude,order){rankWaypoints(filtered,fix?.latitude,fix?.longitude,WaypointOrder.valueOf(order))}
 val nearest=ranked.filter{it.metrics!=null}.minByOrNull{it.metrics!!.meters}?.point?.id
 val scrolled by remember { derivedStateOf { listState.canScrollBackward } }
 val blocked = managing || busy || edit != null || remove != null || bulkDelete ||
     sortMenu || categoryMenu || actionsMenu
 FollowNearest(listState, ranked.firstOrNull()?.point?.id, fix != null,
     WaypointOrder.valueOf(order), search.isNotEmpty(), blocked)
 fun create(gps:Boolean){
  val loc=if(gps)currentFix(s) else null
  if(gps&&loc==null){error="No fresh GPS fix";return}
  edit=Waypoint(name=if(gps)"Fishing "+java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.US).format(java.util.Date()) else "",latitude=loc?.latitude?:Double.NaN,longitude=loc?.longitude?:Double.NaN,category="Fishing",notes="",createdAt=System.currentTimeMillis(),accuracy=loc?.takeIf{it.hasAccuracy()}?.accuracy)
 }
 Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(4.dp)){
 Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
 Column(Modifier.weight(1f)){
 Text(tr("saved waypoints")+" • "+points.size,style=MaterialTheme.typography.titleMedium)
 GpsReading(s,fix)
 }
 Box{IconButton(onClick={actionsMenu=true}){Text("⋮",style=MaterialTheme.typography.headlineSmall)}
 DropdownMenu(actionsMenu,{actionsMenu=false}){
 DropdownMenuItem(text={Text(tr("Save GPS"))},enabled=fix!=null&&!busy,onClick={actionsMenu=false;create(true)})
 DropdownMenuItem(text={Text(tr("Add manually"))},enabled=!busy,onClick={actionsMenu=false;create(false)})
 DropdownMenuItem(text={Text(tr("Import locations"))},onClick={actionsMenu=false;importData()})
 DropdownMenuItem(text={Text(tr(if(managing)"Exit management" else "Manage locations"))},onClick={actionsMenu=false;managing=!managing;selection=emptySet();expanded=null})
 if(tools!=null)DropdownMenuItem(text={Text(tr("Marine & fishing tools"))},onClick={actionsMenu=false;tools()})
 if(routes!=null)DropdownMenuItem(text={Text(tr("Routes & TrackBack"))},onClick={actionsMenu=false;routes()})
 }}
 }
 OutlinedTextField(search,{search=it;scope.launch{listState.scrollToItem(0)}},placeholder={Text(tr("Search waypoints"))},singleLine=true,modifier=Modifier.fillMaxWidth(),trailingIcon={Row(verticalAlignment=Alignment.CenterVertically){
 if(!managing && nearest!=null && (scrolled || order!=WaypointOrder.NEAREST.name)){
     FilledTonalButton(onClick={
         order=WaypointOrder.NEAREST.name
         expanded=null
         listState.requestScrollToItem(0)
     },contentPadding=PaddingValues(horizontal=8.dp)){Text("↑ "+tr("Back to nearest"))}
 }
 if(search.isNotEmpty())IconButton(onClick={search="";scope.launch{listState.scrollToItem(0)}}){Text("×")}}})
 Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
 Box(Modifier.weight(1f)){OutlinedButton(onClick={sortMenu=true},modifier=Modifier.fillMaxWidth(),contentPadding=PaddingValues(horizontal=8.dp)){Text(tr(WaypointOrder.valueOf(order).label())+" ▾",maxLines=1)};DropdownMenu(sortMenu,{sortMenu=false}){WaypointOrder.values().forEach{v->DropdownMenuItem(text={Text(tr(v.label()))},onClick={order=v.name;sortMenu=false;scope.launch{listState.scrollToItem(0)}})}}}
 Box(Modifier.weight(1f)){OutlinedButton(onClick={categoryMenu=true},modifier=Modifier.fillMaxWidth(),contentPadding=PaddingValues(horizontal=8.dp)){Text(tr(categoryFilter.ifBlank{"All categories"})+" ▾",maxLines=1,overflow=TextOverflow.Ellipsis)};DropdownMenu(categoryMenu,{categoryMenu=false}){(listOf("")+categories).forEach{v->DropdownMenuItem(text={Text(tr(v.ifBlank{"All categories"}))},onClick={categoryFilter=v;categoryMenu=false;scope.launch{listState.scrollToItem(0)}})}}}
 }
 if(error.isNotEmpty())Text(tr(error),color=MaterialTheme.colorScheme.error)
 if(fix==null&&(order==WaypointOrder.NEAREST.name||order==WaypointOrder.FARTHEST.name))Text(tr("Distance sorting waits for GPS; showing newest first"),style=MaterialTheme.typography.bodySmall)
 if(managing){
 Row{TextButton(onClick={selection=filtered.map{it.id}.toSet()}){Text(tr("Select all"))};TextButton(onClick={selection=emptySet();managing=false}){Text(tr("Close"))}}
 if(picked.isNotEmpty())SelectionActions(TransferData(picked.map{TransferPoint(it.name,it.latitude,it.longitude,it.notes,it.createdAt,it.category,it.accuracy)},emptyList()),{bulkDelete=true})
 }
 LazyColumn(Modifier.weight(1f).fillMaxWidth(),state=listState,verticalArrangement=Arrangement.spacedBy(4.dp),contentPadding=PaddingValues(bottom=8.dp)){
 if(ranked.isEmpty())item{Text(tr("No matching waypoints"))}
 items(ranked,key={it.point.id}){row->val p=row.point;val m=row.metrics
 val reliable=m?.let{usableBearing(it,fix?.takeIf{loc->loc.hasAccuracy()}?.accuracy,p.accuracy)}
 Card(Modifier.fillMaxWidth()){Column(Modifier.padding(horizontal=8.dp,vertical=3.dp)){
 Row(Modifier.fillMaxWidth().heightIn(min=52.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
 if(managing)Checkbox(p.id in selection,{checked->selection=if(checked)selection+p.id else selection-p.id}) else BearingGlyph(reliable)
 Column(Modifier.weight(1f).clickable{if(managing)selection=if(p.id in selection)selection-p.id else selection+p.id else expanded=if(expanded==p.id)null else p.id}){
 Text(p.name,style=MaterialTheme.typography.titleMedium,maxLines=2,overflow=TextOverflow.Ellipsis,color=if(p.category=="Hazard")MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
 Text((if(p.category=="Hazard")"⚠ " else "")+(if(p.id==nearest)tr("Nearest match") else tr(p.category))+(reliable?.let{" • "+tr(cardinalDirection(it))+" "+ltrValue(fmtPoint(it,0)+"°")}?: ""),style=MaterialTheme.typography.bodySmall,maxLines=2)
 }
 Text(m?.let{ltrValue(distanceLabel(it.meters,unit))}?:"—",style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
 if(!managing)IconButton(onClick={navigate(p)},enabled=!busy&&validCoordinates(p.latitude,p.longitude)){androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr){val ink=MaterialTheme.colorScheme.primary;Canvas(Modifier.size(24.dp)){drawPath(Path().apply{moveTo(size.width*.9f,size.height*.1f);lineTo(size.width*.58f,size.height*.9f);lineTo(size.width*.43f,size.height*.57f);lineTo(size.width*.1f,size.height*.42f);close()},ink)}}}
 }
 if(expanded==p.id&&!managing){
 Text(ltrValue(coordinate(p.latitude,true,format)+" / "+coordinate(p.longitude,false,format)))
 p.accuracy?.let{Text(tr("Saved GPS accuracy: ± ")+ltrValue(fmtPoint(it.toDouble(),1)+" m"))}
 if(p.notes.isNotBlank())Text(p.notes)
 Row{TextButton(onClick={edit=p},enabled=!busy){Text(tr("Edit"))};TextButton(onClick={remove=p},enabled=!busy){Text(tr("Delete"))};TextButton(onClick={expanded=null}){Text(tr("Close"))}}
 }
 }}}
 }
 }
 if(bulkDelete)AlertDialog(onDismissRequest={bulkDelete=false},title={Text(tr("Confirm deletion"))},text={Text(picked.size.toString())},confirmButton={TextButton(enabled=!busy,onClick={bulkDelete=false;busy=true;scope.launch{try{WaypointDb.get(context).withTransaction{picked.forEach{dao.delete(it)}};selection=emptySet();error=""}catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){error="Unable to delete waypoint"}finally{busy=false}}}){Text(tr("Delete"))}},dismissButton={TextButton(onClick={bulkDelete=false}){Text(tr("Cancel"))}})
 edit?.let{p->WaypointEditor(p,{edit=null},{updated->busy=true;scope.launch{try{if(updated.id==0L)dao.insert(updated)else dao.update(updated);edit=null;error=""}catch(e:kotlinx.coroutines.CancellationException){throw e}catch(e:Exception){error="Unable to save waypoint"}finally{busy=false}}},busy)}
 remove?.let{p->AlertDialog(onDismissRequest={if(!busy)remove=null},title={Text(tr("Delete waypoint?"))},text={Text(p.name)},confirmButton={TextButton(enabled=!busy,onClick={busy=true;scope.launch{try{dao.delete(p);remove=null;error=""}catch(e:Exception){error="Unable to delete waypoint"}finally{busy=false}}}){Text(tr("Delete"))}},dismissButton={TextButton(onClick={remove=null},enabled=!busy){Text(tr("Cancel"))}})}
}
@Composable internal fun BearingGlyph(bearing:Double?){
 val ink=MaterialTheme.colorScheme.primary
 val outline=MaterialTheme.colorScheme.outline
 Canvas(Modifier.size(32.dp)){
 drawCircle(outline,style=androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
 if(bearing!=null)rotate(bearing.toFloat()){drawPath(Path().apply{moveTo(center.x,size.height*.12f);lineTo(size.width*.76f,size.height*.78f);lineTo(center.x,size.height*.61f);lineTo(size.width*.24f,size.height*.78f);close()},ink)}
 else drawCircle(outline,2.dp.toPx(),center)
 }
}
@Composable private fun WaypointEditor(p:Waypoint,cancel:()->Unit,save:(Waypoint)->Unit,busy:Boolean){
 var name by remember(p){mutableStateOf(p.name)}
 var lat by remember(p){mutableStateOf(if(p.latitude.isFinite())fmtPoint(p.latitude,6) else "")}
 var lon by remember(p){mutableStateOf(if(p.longitude.isFinite())fmtPoint(p.longitude,6) else "")}
 var category by remember(p){mutableStateOf(p.category)}
 var notes by remember(p){mutableStateOf(p.notes)}
 var menu by remember{mutableStateOf(false)}
 val a=if(p.latitude.isFinite()&&lat==fmtPoint(p.latitude,6))p.latitude else parseCoordinateInput(lat);val b=if(p.longitude.isFinite()&&lon==fmtPoint(p.longitude,6))p.longitude else parseCoordinateInput(lon)
 val valid=name.isNotBlank()&&a!=null&&b!=null&&validCoordinates(a,b)
 AlertDialog(onDismissRequest={if(!busy)cancel()},title={Text(tr(if(p.id==0L)"New waypoint" else "Edit waypoint"))},text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
 OutlinedTextField(name,{name=it},label={Text(tr("Name"))},singleLine=true)
 OutlinedTextField(lat,{lat=it},label={Text(tr("Latitude (DD)"))},singleLine=true,keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Decimal))
 OutlinedTextField(lon,{lon=it},label={Text(tr("Longitude (DD)"))},singleLine=true,keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Decimal))
 Text(tr("Latitude -90 to 90; longitude -180 to 180"))
 Box{OutlinedButton(onClick={menu=true}){Text(tr(category)+" ▾")};DropdownMenu(expanded=menu,onDismissRequest={menu=false}){categories.forEach{c->DropdownMenuItem(text={Text(tr(c))},onClick={category=c;menu=false})}}}
 OutlinedTextField(notes,{notes=it},label={Text(tr("Notes"))})
 p.accuracy?.let{Text(tr("Captured GPS accuracy: ± ")+fmtPoint(it.toDouble(),1)+" m")}
 }},confirmButton={TextButton(enabled=valid&&!busy,onClick={save(p.copy(name=name.trim(),latitude=a!!,longitude=b!!,category=category,notes=notes.trim(),accuracy=if(a==p.latitude&&b==p.longitude)p.accuracy else null))}){Text(tr("Save"))}},dismissButton={TextButton(onClick=cancel,enabled=!busy){Text(tr("Cancel"))}})
}
