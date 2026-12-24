package com.marinegps.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun DestinationPicker(
    state: GnssState,
    points: List<Waypoint>,
    activeId: Long?,
    distanceUnit: String,
    onBack: () -> Unit,
    onSelect: (Waypoint) -> Unit
) {
    BackHandler(onBack = onBack)
    val listState = rememberLazyListState()
    var search by rememberSaveable { mutableStateOf("") }
    val arabic = LocalArabic.current
    val fix = currentFix(state)
    val rows = remember(points, fix?.latitude, fix?.longitude, search, arabic) {
        destinationChoices(points, fix?.latitude, fix?.longitude, search, arabic)
    }
    FollowNearest(listState, rows.firstOrNull()?.point?.id, fix != null,
        WaypointOrder.NEAREST, search.isNotBlank())

    fun filter(text: String) {
        search = text
        listState.requestScrollToItem(0)
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("Change destination"), style = MaterialTheme.typography.titleMedium)
                GpsReading(state, fix)
            }
            TextButton(onClick = onBack) { Text(tr("Back")) }
        }
        OutlinedTextField(
            value = search, onValueChange = { filter(it) },
            placeholder = { Text(tr("Search waypoints"), maxLines = 1) },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (fix != null && listState.canScrollBackward) {
                        TextButton(onClick = { listState.requestScrollToItem(0) }) {
                            Text("↑ " + tr("Back to nearest"))
                        }
                    }
                    if (search.isNotEmpty()) {
                        val clear = tr("Clear search")
                        IconButton(onClick = { filter("") },
                            modifier = Modifier.semantics { contentDescription = clear }) { Text("×") }
                    }
                }
            }
        )
        Text(
            if (fix == null) tr("Distance sorting waits for GPS; showing newest first")
            else tr("Nearest first") + " • " + tr("True north"),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(vertical = 4.dp)
        )
        LazyColumn(Modifier.fillMaxWidth().weight(1f), state = listState) {
            if (rows.isEmpty()) item { Text(tr("No matching waypoints")) }
            items(rows, key = { it.point.id }) { row ->
                val point = row.point
                val current = point.id == activeId
                val danger = point.category == "Hazard"
                val bearing = row.metrics?.let {
                    usableBearing(it, fix?.takeIf { loc -> loc.hasAccuracy() }?.accuracy, point.accuracy)
                }
                Row(
                    Modifier.fillMaxWidth()
                        .clickable(enabled = canSelectDestination(point, activeId), role = Role.Button) {
                            onSelect(point)
                        }
                        .heightIn(min = 56.dp).padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BearingGlyph(bearing)
                    Column(Modifier.weight(1f)) {
                        Text(
                            (if (danger) "⚠ " else "") + point.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                            color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            if (current) tr("Current destination") else tr(point.category),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(row.metrics?.let { ltrValue(distanceLabel(it.meters, distanceUnit)) } ?: "—",
                            style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        if (bearing != null) {
                            Text(tr(cardinalDirection(bearing)) + " " + ltrValue(fmtPoint(bearing, 0) + "°"),
                                style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                HorizontalDivider()
            }
        }
    }
}
