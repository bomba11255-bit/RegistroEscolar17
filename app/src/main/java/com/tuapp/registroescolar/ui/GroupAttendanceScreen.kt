package com.tuapp.registroescolar.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tuapp.registroescolar.data.AttendanceStatus
import com.tuapp.registroescolar.viewmodel.SchoolViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupAttendanceScreen(
    groupId: Long,
    viewModel: SchoolViewModel,
    onBack: () -> Unit
) {
    val groupData by viewModel.observeGroup(groupId).collectAsState(initial = null)
    val current = groupData ?: return
    var date by remember { mutableStateOf(SimpleDateFormat("dd/MM/yyyy", Locale("es", "MX")).format(Date())) }
    val selections = remember { mutableStateMapOf<Long, AttendanceStatus>() }

    LaunchedEffect(current.students) {
        current.students.forEach { if (!selections.containsKey(it.student.id)) selections[it.student.id] = AttendanceStatus.PRESENTE }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pase de Lista â€¢ ${current.group.name}") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") } },
                actions = {
                    IconButton(onClick = { current.students.forEach { selections[it.student.id] = AttendanceStatus.PRESENTE } }) {
                        Icon(Icons.Default.DoneAll, contentDescription = "Marcar todos presentes")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    val entries = current.students.map { it.student.id to (selections[it.student.id] ?: AttendanceStatus.PRESENTE) }
                    viewModel.saveGroupAttendance(date, entries, onBack)
                },
                icon = { Icon(Icons.Default.Check, null) },
                text = { Text("Guardar Lista") }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
            OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Fecha (dd/mm/aaaa)") }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(10.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(current.students, key = { it.student.id }) { st ->
                    val status = selections[st.student.id] ?: AttendanceStatus.PRESENTE
                    val stColor = StatusColors.forAttendance(status)
                    ElevatedCard(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().background(stColor.containerColor.copy(alpha = 0.35f)).padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(st.student.fullName, fontWeight = FontWeight.Bold)
                                Text(st.student.enrollmentCode, style = MaterialTheme.typography.bodySmall)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AttendanceStatus.entries.forEach { option ->
                                    val style = StatusColors.forAttendance(option)
                                    val selected = status == option
                                    Box(
                                        modifier = Modifier.size(34.dp).clip(CircleShape)
                                            .background(if (selected) style.borderColor else style.containerColor)
                                            .clickable { selections[st.student.id] = option },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(option.shortCode, color = if (selected) Color.White else style.contentColor, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}