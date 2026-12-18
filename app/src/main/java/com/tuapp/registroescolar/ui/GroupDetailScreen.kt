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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tuapp.registroescolar.data.*
import com.tuapp.registroescolar.viewmodel.ExportFormat
import com.tuapp.registroescolar.viewmodel.SchoolViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupDetailScreen(
    groupId: Long,
    viewModel: SchoolViewModel,
    onBack: () -> Unit,
    onSelectStudent: (Long) -> Unit,
    onOpenRollCall: () -> Unit
) {
    val context = LocalContext.current
    val groupData by viewModel.observeGroup(groupId).collectAsState(initial = null)
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedLevel by remember { mutableStateOf<ValuationLevel?>(null) }
    var query by remember { mutableStateOf("") }
    var showAddStudent by remember { mutableStateOf(false) }
    var showEditGroup by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.importStudentsFromUri(context, it, defaultGroupId = groupId) }
    }

    val current = groupData ?: return

    val filteredStudents = remember(current.students, query, selectedLevel) {
        current.students.filter { st ->
            val matchesQ = query.isBlank() ||
                st.student.fullName.contains(query, ignoreCase = true) ||
                st.student.enrollmentCode.contains(query, ignoreCase = true)
            val matchesLvl = selectedLevel == null || st.valuationLevel(current.group) == selectedLevel
            matchesQ && matchesLvl
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${current.group.name} â€¢ ${current.group.subject}") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
                },
                actions = {
                    IconButton(onClick = onOpenRollCall) {
                        Icon(Icons.Default.FactCheck, contentDescription = "Pasar lista")
                    }
                    IconButton(onClick = { viewModel.exportOrPrintGroup(context, current, ExportFormat.PDF, printDirectly = true) }) {
                        Icon(Icons.Default.Print, contentDescription = "Imprimir estadÃ­sticas del grupo")
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) { Icon(Icons.Default.MoreVert, "Opciones") }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Exportar EstadÃ­sticas PDF") },
                                onClick = { showMenu = false; viewModel.exportOrPrintGroup(context, current, ExportFormat.PDF) }
                            )
                            DropdownMenuItem(
                                text = { Text("Exportar a Word (.docx)") },
                                onClick = { showMenu = false; viewModel.exportOrPrintGroup(context, current, ExportFormat.WORD) }
                            )
                            DropdownMenuItem(
                                text = { Text("Exportar a Excel (.xlsx)") },
                                onClick = { showMenu = false; viewModel.exportOrPrintGroup(context, current, ExportFormat.EXCEL) }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Importar alumnos a este grupo") },
                                onClick = {
                                    showMenu = false
                                    importLauncher.launch(arrayOf("text/*", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Editar grupo y escala") },
                                onClick = { showMenu = false; showEditGroup = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Eliminar grupo", color = StatusColors.RedMain) },
                                onClick = { showMenu = false; showDeleteConfirm = true }
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(onClick = { showAddStudent = true }) {
                    Icon(Icons.Default.PersonAdd, contentDescription = "Agregar alumno")
                }
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Alumnos (${current.students.size})") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("EstadÃ­sticas") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Escala") })
            }

            when (selectedTab) {
                0 -> {
                    Column(Modifier.fillMaxSize().padding(16.dp)) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Buscar alumno o matrÃ­cula") },
                            leadingIcon = { Icon(Icons.Default.Search, null) },
                            singleLine = true
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = selectedLevel == null, onClick = { selectedLevel = null }, label = { Text("Todos") })
                            ValuationLevel.entries.forEach { lvl ->
                                val st = StatusColors.forValuationLevel(lvl)
                                FilterChip(
                                    selected = selectedLevel == lvl,
                                    onClick = { selectedLevel = if (selectedLevel == lvl) null else lvl },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = st.containerColor, selectedLabelColor = st.contentColor),
                                    label = { Text(lvl.shortLabel) }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(filteredStudents, key = { it.student.id }) { st ->
                                val lvl = st.valuationLevel(current.group)
                                val style = StatusColors.forValuationLevel(lvl)
                                val scale = st.effectiveScale(current.group)
                                val score = st.weightedScore(current.group)

                                ElevatedCard(Modifier.fillMaxWidth().clickable { onSelectStudent(st.student.id) }) {
                                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                                        Box(Modifier.width(8.dp).fillMaxHeight().background(style.borderColor))
                                        Column(Modifier.padding(14.dp).weight(1f)) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Text(st.student.fullName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                                Box(Modifier.clip(RoundedCornerShape(10.dp)).background(style.containerColor).padding(horizontal = 8.dp, vertical = 3.dp)) {
                                                    Text(lvl.shortLabel, color = style.contentColor, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                            Text(
                                                "MatrÃ­cula: ${st.student.enrollmentCode}" + if (scale.isIndividual) " â€¢ Escala Individual" else "",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("Final: ${"%.2f".format(Locale.US, score)}/${scale.scaleMax.toInt()}", fontWeight = FontWeight.Bold, color = style.contentColor)
                                                Text("Asist: ${"%.0f".format(Locale.US, st.attendanceRate)}%")
                                                Text("Entregas: ${"%.0f".format(Locale.US, st.deliveryRate)}%")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        item {
                            ElevatedCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Resumen EstadÃ­stico del Grupo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Promedio grupal: ${"%.2f".format(Locale.US, current.averageGroupScore)} / ${current.group.scaleMax.toInt()}")
                                    Text("Mediana: ${"%.2f".format(Locale.US, current.medianGroupScore)}  |  MÃ¡x: ${"%.2f".format(Locale.US, current.highestScore)}  |  MÃ­n: ${"%.2f".format(Locale.US, current.lowestScore)}")
                                    Text("Porcentaje de aprobaciÃ³n: ${"%.1f".format(Locale.US, current.approvalRate)}%")
                                    Text("Asistencia promedio: ${"%.1f".format(Locale.US, current.averageAttendanceRate)}%")
                                    Spacer(Modifier.height(6.dp))
                                    Button(
                                        onClick = { viewModel.exportOrPrintGroup(context, current, ExportFormat.PDF, printDirectly = true) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.Print, null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Imprimir EstadÃ­sticas del Grupo")
                                    }
                                }
                            }
                        }
                        item {
                            ElevatedCard(Modifier.fillMaxWidth()) {
                                GroupScaleDistributionChart(current, Modifier.padding(16.dp))
                            }
                        }
                        item {
                            val alertas = current.students.filter {
                                val l = it.valuationLevel(current.group)
                                l == ValuationLevel.NIVEL_I || l == ValuationLevel.NIVEL_II
                            }
                            ElevatedCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Alumnos que Requieren Seguimiento (${alertas.size})", fontWeight = FontWeight.Bold)
                                    if (alertas.isEmpty()) {
                                        Text("Todos los alumnos se encuentran en nivel satisfactorio o sobresaliente.", color = StatusColors.GreenText)
                                    } else {
                                        alertas.forEach { st ->
                                            val style = StatusColors.forValuationLevel(st.valuationLevel(current.group))
                                            Text("â€¢ ${st.student.fullName}: ${st.diagnosticAlert(current.group)}", color = style.contentColor, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    val g = current.group
                    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ElevatedCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Escala de ValoraciÃ³n Base del Grupo", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Escala mÃ¡xima: 0 a ${g.scaleMax.toInt()}")
                                Text("CalificaciÃ³n mÃ­nima aprobatoria: ${g.passingGrade}")
                                Text("Asistencia mÃ­nima requerida: ${g.minAttendance.toInt()}%")
                                HorizontalDivider(Modifier.padding(vertical = 6.dp))
                                Text("PonderaciÃ³n de Rubros:", fontWeight = FontWeight.Bold)
                                Text("â€¢ Trabajos y Proyectos: ${g.weightAssignments}%")
                                Text("â€¢ ExÃ¡menes: ${g.weightExams}%")
                                Text("â€¢ ParticipaciÃ³n: ${g.weightParticipation}%")
                                Text("â€¢ Asistencia: ${g.weightAttendance}%")
                                Spacer(Modifier.height(8.dp))
                                Button(onClick = { showEditGroup = true }, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Default.Edit, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Modificar Escala del Grupo")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddStudent) {
        var name by remember { mutableStateOf("") }
        var code by remember { mutableStateOf("") }
        var contact by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddStudent = false },
            title = { Text("Agregar Alumno a ${current.group.name}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nombre completo*") })
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("MatrÃ­cula*") })
                    OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Contacto tutor") })
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Observaciones") })
                }
            },
            confirmButton = {
                Button(enabled = name.isNotBlank() && code.isNotBlank(), onClick = {
                    viewModel.addStudent(groupId, name, code, contact, notes)
                    showAddStudent = false
                }) { Text("Guardar") }
            },
            dismissButton = { TextButton(onClick = { showAddStudent = false }) { Text("Cancelar") } }
        )
    }

    if (showEditGroup) {
        GroupEditorDialog(
            initial = current.group,
            onDismiss = { showEditGroup = false },
            onSave = { updated -> viewModel.saveGroup(updated); showEditGroup = false }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Eliminar Grupo") },
            text = { Text("Â¿Seguro que deseas eliminar '${current.group.name}'? Se perderÃ¡n sus alumnos y registros.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = StatusColors.RedMain),
                    onClick = { showDeleteConfirm = false; viewModel.deleteGroup(current.group); onBack() }
                ) { Text("Eliminar") }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancelar") } }
        )
    }
}