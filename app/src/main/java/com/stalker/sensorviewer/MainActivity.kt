package com.stalker.sensorviewer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stalker.sensorviewer.data.SavedSensor
import com.stalker.sensorviewer.data.SensorData
import com.stalker.sensorviewer.data.TimeRange
import com.stalker.sensorviewer.ui.MainViewModel
import com.stalker.sensorviewer.ui.SensorChart
import com.stalker.sensorviewer.ui.UiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Magenta = Color(0xFFD946EF)
private val Purple = Color(0xFF8B5CF6)
private val TempColor = Color(0xFFFF8A65)
private val HumColor = Color(0xFF38BDF8)
private val PressColor = Color(0xFFC084FC)

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Magenta,
                secondary = Purple,
                background = Color(0xFF0B0D12),
                surface = Color(0xFF141821),
                onBackground = Color(0xFFF3F4F6),
                onSurface = Color(0xFFF3F4F6)
            )) {
                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0B0D12)) {
                    Dashboard(vm)
                }
            }
        }
    }
}

private sealed class DialogTarget {
    data object None : DialogTarget()
    data object Add : DialogTarget()
    data class Edit(val sensor: SavedSensor) : DialogTarget()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Dashboard(vm: MainViewModel) {
    val state by vm.state.collectAsState()
    val sensors by vm.sensors.collectAsState()
    val selected by vm.selected.collectAsState()
    val range by vm.range.collectAsState()
    val active = vm.selectedSensor

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var dialog by remember { mutableStateOf<DialogTarget>(DialogTarget.None) }
    val closeDrawer = { scope.launch { drawerState.close() } }

    LaunchedEffect(Unit) {
        while (true) {
            delay(5 * 60 * 1000L)
            vm.refresh()
        }
    }

    when (val d = dialog) {
        is DialogTarget.Add -> SensorDialog(
            sensor = null,
            onDismiss = { dialog = DialogTarget.None },
            onSave = { num, name -> vm.addSensor(num, name) }
        )
        is DialogTarget.Edit -> SensorDialog(
            sensor = d.sensor,
            onDismiss = { dialog = DialogTarget.None },
            onSave = { num, name -> vm.updateSensor(d.sensor.number, num, name) }
        )
        DialogTarget.None -> Unit
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Color(0xFF11151E),
                modifier = Modifier.width(300.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(16.dp)
                ) {
                    Text("MY SENSORS", color = Magenta, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("esp8266", color = Color(0xFF6B7280), fontSize = 12.sp)
                    Spacer(Modifier.height(14.dp))

                    Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        sensors.forEach { s ->
                            val isActive = s.number == selected
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isActive) Color(0xFF2A1B3D) else Color(0xFF181D28)
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            vm.selectSensor(s.number)
                                            closeDrawer()
                                        }
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier.size(8.dp).background(
                                            if (isActive) Magenta else Color(0xFF4B5563),
                                            RoundedCornerShape(4.dp)
                                        )
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(s.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(s.nodeId, color = Color(0xFF8A93A3), fontSize = 11.sp)
                                    }
                                    IconButton(onClick = { dialog = DialogTarget.Edit(s) }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color(0xFF9CA3AF), modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { vm.removeSensor(s.number) },
                                        enabled = sensors.size > 1
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Delete",
                                            tint = if (sensors.size > 1) Color(0xFFFF6B6B) else Color(0xFF4B5563),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { dialog = DialogTarget.Add },
                        colors = ButtonDefaults.buttonColors(containerColor = Magenta),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add sensor")
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("SensorCommunity · live data", color = Color(0xFF6B7280), fontSize = 11.sp)
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFF191027), Color(0xFF0B0D12), Color(0xFF0B0D12))))
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                    Icon(Icons.Default.Menu, contentDescription = "My sensors", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("SENSOR MONITOR", color = Magenta, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text(active.name, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(active.nodeId, color = Color(0xFF8A93A3), fontSize = 11.sp)
                }
                IconButton(onClick = { vm.refresh() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = Magenta)
                }
                FilledIconButton(onClick = { dialog = DialogTarget.Add }) {
                    Icon(Icons.Default.Add, contentDescription = "Add sensor", tint = Color.White)
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sensors.forEach { s ->
                    val isActive = s.number == selected
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isActive) Color(0xFF3B1D4F) else Color(0xFF141821))
                            .border(1.dp, if (isActive) Magenta else Color(0xFF2A303D), RoundedCornerShape(20.dp))
                            .clickable { vm.selectSensor(s.number) }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            s.name,
                            color = if (isActive) Color(0xFFF5D0FE) else Color(0xFFB8C0CC),
                            fontSize = 12.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeRange.entries.forEach { r ->
                    val activeRange = r == range
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (activeRange) Magenta else Color(0xFF141821))
                            .clickable { vm.setRange(r) }
                            .padding(horizontal = 13.dp, vertical = 7.dp)
                    ) {
                        Text(r.label, color = if (activeRange) Color.White else Color(0xFFB8C0CC), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    "live · 5m",
                    color = Color(0xFF6B7280),
                    fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.CenterVertically).padding(start = 2.dp)
                )
            }

            Spacer(Modifier.height(12.dp))
            when (val s = state) {
                is UiState.Loading -> LoadingView()
                is UiState.Error -> ErrorView(s.message) { vm.refresh() }
                is UiState.Ready -> ReadyView(s.data, range)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun LoadingView() {
    Box(Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = Magenta)
            Spacer(Modifier.height(12.dp))
            Text("Loading sensor data...", color = Color(0xFFB8C0CC), fontSize = 13.sp)
        }
    }
}

@Composable
private fun ErrorView(message: String, onRetry: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(20.dp)) {
            Text("Couldn't load data", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(message, color = Color(0xFFB8C0CC), fontSize = 13.sp)
            Spacer(Modifier.height(14.dp))
            Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = Magenta)) {
                Text("Retry")
            }
        }
    }
}

@Composable
private fun ReadyView(data: SensorData, range: TimeRange) {
    val l = data.latest
    val updated = l.timeMs?.let { "updated " + ago(System.currentTimeMillis() - it) } ?: "no recent readings"

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        MetricCard("TEMP", l.temperature, "°C", TempColor, updated, Modifier.weight(1f))
        MetricCard("HUMIDITY", l.humidity, "%", HumColor, updated, Modifier.weight(1f))
        MetricCard("PRESSURE", l.pressure, "hPa", PressColor, updated, Modifier.weight(1f))
    }

    Spacer(Modifier.height(8.dp))
    Text(
        text = if (l.pressure == null) "No pressure sensor on this chip — temperature & humidity shown" else "Pressure shown in hPa (Pa ÷ 100)",
        color = Color(0xFF6B7280),
        fontSize = 11.sp
    )
    Spacer(Modifier.height(12.dp))

    SensorChart("Temperature", "°C", TempColor, data.temperature, range, decimals = 1)
    Spacer(Modifier.height(10.dp))
    SensorChart("Humidity", "%", HumColor, data.humidity, range, decimals = 1)
    Spacer(Modifier.height(10.dp))
    SensorChart("Pressure", "hPa", PressColor, data.pressure, range, decimals = 0)
}

@Composable
private fun MetricCard(
    label: String,
    value: Double?,
    unit: String,
    color: Color,
    sub: String,
    modifier: Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF141821)),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).background(color, RoundedCornerShape(4.dp)))
                Spacer(Modifier.width(5.dp))
                Text(label, color = Color(0xFF9CA3AF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (value != null) "%.1f".format(value) else "—",
                color = if (value != null) Color.White else Color(0xFF6B7280),
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
            Text(unit, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(sub, color = Color(0xFF6B7280), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SensorDialog(
    sensor: SavedSensor?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> String?
) {
    var name by remember { mutableStateOf(sensor?.name ?: "") }
    var number by remember { mutableStateOf(sensor?.number ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141821),
        title = { Text(if (sensor == null) "Add sensor" else "Edit sensor", color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Name your sensor and enter only its number. Prefix esp8266- is added automatically.", color = Color(0xFFB8C0CC), fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    singleLine = true,
                    label = { Text("Sensor name") },
                    placeholder = { Text("Living room, Balcony...", color = Color(0xFF6B7280)) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Magenta, unfocusedBorderColor = Color(0xFF3A3F4B),
                        cursorColor = Magenta, focusedLabelColor = Magenta
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = number,
                    onValueChange = { number = it; error = null },
                    singleLine = true,
                    label = { Text("Number") },
                    prefix = { Text("esp8266-", color = Magenta, fontSize = 14.sp) },
                    placeholder = { Text("3941152", color = Color(0xFF6B7280)) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Magenta, unfocusedBorderColor = Color(0xFF3A3F4B),
                        cursorColor = Magenta, focusedLabelColor = Magenta
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(error!!, color = Color(0xFFFF6B6B), fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { error = onSave(number, name); if (error == null) onDismiss() }) {
                Text("SAVE", color = Magenta, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = Color(0xFF9CA3AF)) }
        }
    )
}

private fun ago(ms: Long): String {
    val min = ms / 60000
    return when {
        min < 1 -> "just now"
        min < 60 -> "$min min ago"
        min < 1440 -> "${min / 60} h ago"
        else -> "${min / 1440} d ago"
    }
}
