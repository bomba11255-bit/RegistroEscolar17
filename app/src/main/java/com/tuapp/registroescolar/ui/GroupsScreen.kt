package com.tuapp.registroescolar.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tuapp.registroescolar.data.GroupEntity
import com.tuapp.registroescolar.data.GroupWithStudents
import com.tuapp.registroescolar.data.ValuationLevel
import com.tuapp.registroescolar.viewmodel.ExportFormat
import com.tuapp.registroescolar.viewmodel.SchoolViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupsScreen(
    viewModel: SchoolViewModel,
    onSelectGroup: (Long) -> Unit,
    onOpenRollCall: (Long) -> Unit
) {
    val context = LocalContext.current
    val groups by viewModel.groups.collectAsState()
    var showCreateGroup by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.importStudentsFromUri(context, it) }
    }
    val backupSaveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { viewModel.saveBackupToUri(context, it) }
    }
    val backupRestoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.restoreBackupFromUri(context, it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mis Grupos Escolares") },
                actions = {
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Opciones generales")
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Descargar plantilla Excel") },
                                leadingIcon = { Icon(Icons.Default.TableView, null) },
                                onClick = { showMenu = false; viewModel.downloadTemplate(context) }
                            )
                            DropdownMenuItem(
                                text = { Text("Importar alumnos (Excel/CSV)") },
                                leadingIcon = { Icon(Icons.Default.UploadFile, null) },
                                onClick = {
                                    showMenu = false
                                    importLauncher.launch(arrayOf("text/*", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                                }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Respaldar en Drive / Archivo") },
                                leadingIcon = { Icon(Icons.Default.CloudUpload, null) },
                                onClick = { showMenu = false; backupSaveLauncher.launch("respaldo_grupos.json") }
                            )
                            DropdownMenuItem(
                                text = { Text("Restaurar respaldo JSON") },
                                leadingIcon = { Icon(Icons.Default.CloudDownload, null) },
                                onClick = { showMenu = false; backupRestoreLauncher.launch(arrayOf("application/json", "*/*")) }
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateGroup = true },
                icon = { Icon(Icons.Default.GroupAdd, null) },
                text = { Text("Nuevo Grupo") }
            )
        }
    ) { padding ->
        if (groups.isEmpty()) {
            Box(Modifier.padding(padding).fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text("AÃºn no tienes grupos.\nPulsa 'Nuevo Grupo' o importa una lista desde Excel.", style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(groups, key = { it.group.id }) { gData ->
                    GroupCard(
                        groupData = gData,
                        onOpen = { onSelectGroup(gData.group.id) },
                        onRollCall = { onOpenRollCall(gData.group.id) },
                        onPrintStats = { viewModel.exportOrPrintGroup(context, gData, ExportFormat.PDF, printDirectly = true) }
                    )
                }
            }
        }
    }

    if (showCreateGroup) {
        GroupEditorDialog(
            initial = null,
            onDismiss = { showCreateGroup = false },
            onSave = { newGroup ->
                viewModel.saveGroup(newGroup)
                showCreateGroup = false
            }
        )
    }
}

@Composable
private fun GroupCard(
    groupData: GroupWithStudents,
    onOpen: () -> Unit,
    onRollCall: () -> Unit,
    onPrintStats: () -> Unit
) {
    val g = groupData.group
    val accent = StatusColors.parseHex(g.colorHex)
    val counts = groupData.levelCounts()

    ElevatedCard(modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(Modifier.width(10.dp).fillMaxHeight().background(accent))
            Column(Modifier.padding(14.dp).weight(1f)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(g.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("${g.subject} â€¢ ${g.schoolCycle}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("${groupData.students.size} alumnos", fontWeight = FontWeight.SemiBold, color = accent)
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Prom: ${"%.1f".format(Locale.US, groupData.averageGroupScore)} / ${g.scaleMax.toInt()}", fontWeight = FontWeight.SemiBold)
                    Text("Aprob: ${"%.0f".format(Locale.US, groupData.approvalRate)}%")
                    Text("Asist: ${"%.0f".format(Locale.US, groupData.averageAttendanceRate)}%")
                }
                Spacer(Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ValuationLevel.entries.forEach { lvl ->
                        val c = counts[lvl] ?: 0
                        val st = StatusColors.forValuationLevel(lvl)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(9.dp).background(st.borderColor, CircleShape))
                            Spacer(Modifier.width(4.dp))
                            Text("$c", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onRollCall, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                        Icon(Icons.Default.FactCheck, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Asistencia")
                    }
                    OutlinedButton(onClick = onPrintStats, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                        Icon(Icons.Default.Print, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Imprimir EstadÃ­sticas")
                    }
                }
            }
        }
    }
}

@Composable
fun GroupEditorDialog(
    initial: GroupEntity?,
    onDismiss: () -> Unit,
    onSave: (GroupEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var subject by remember { mutableStateOf(initial?.subject ?: "") }
    var cycle by remember { mutableStateOf(initial?.schoolCycle ?: "2026-2027") }
    var colorHex by remember { mutableStateOf(initial?.colorHex ?: StatusColors.GroupPalette.first()) }
    var scaleMax by remember { mutableStateOf((initial?.scaleMax ?: 10f).toInt().toString()) }
    var passing by remember { mutableStateOf((initial?.passingGrade ?: 6f).toString()) }
    var minAtt by remember { mutableStateOf((initial?.minAttendance ?: 80f).toInt().toString()) }
    var wWork by remember { mutableStateOf((initial?.weightAssignments ?: 50).toString()) }
    var wExam by remember { mutableStateOf((initial?.weightExams ?: 30).toString()) }
    var wPart by remember { mutableStateOf((initial?.weightParticipation ?: 10).toString()) }
    var wAtt by remember { mutableStateOf((initial?.weightAttendance ?: 10).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nuevo Grupo y Escala" else "Editar Grupo y Escala") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre del grupo (ej. 3Â°A)*") })
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Materia*") })
                OutlinedTextField(value = cycle, onValueChange = { cycle = it }, label = { Text("Ciclo escolar") })
                Text("Color del grupo:", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusColors.GroupPalette.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(StatusColors.parseHex(hex))
                                .clickable { colorHex = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (colorHex == hex) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                HorizontalDivider()
                Text("Escala de ValoraciÃ³n del Grupo", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = scaleMax, onValueChange = { scaleMax = it }, label = { Text("MÃ¡x (10/100)") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = passing, onValueChange = { passing = it }, label = { Text("MÃ­n. aprob.") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = minAtt, onValueChange = { minAtt = it }, label = { Text("% Asistencia mÃ­nima") })
                Text("Pesos de evaluaciÃ³n (%):", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = wWork, onValueChange = { wWork = it }, label = { Text("Trab.") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = wExam, onValueChange = { wExam = it }, label = { Text("Exam.") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = wPart, onValueChange = { wPart = it }, label = { Text("Part.") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = wAtt, onValueChange = { wAtt = it }, label = { Text("Asist.") }, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && subject.isNotBlank(),
                onClick = {
                    onSave(
                        GroupEntity(
                            id = initial?.id ?: 0,
                            name = name.trim(),
                            subject = subject.trim(),
                            schoolCycle = cycle.trim(),
                            colorHex = colorHex,
                            scaleMax = scaleMax.toFloatOrNull() ?: 10f,
                            passingGrade = passing.toFloatOrNull() ?: 6f,
                            minAttendance = minAtt.toFloatOrNull() ?: 80f,
                            weightAssignments = wWork.toIntOrNull() ?: 50,
                            weightExams = wExam.toIntOrNull() ?: 30,
                            weightParticipation = wPart.toIntOrNull() ?: 10,
                            weightAttendance = wAtt.toIntOrNull() ?: 10
                        )
                    )
                }
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}