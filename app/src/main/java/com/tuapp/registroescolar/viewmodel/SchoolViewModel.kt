package com.tuapp.registroescolar.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tuapp.registroescolar.data.*
import com.tuapp.registroescolar.export.BackupAndImportManager
import com.tuapp.registroescolar.export.ReportExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ExportFormat(val mime: String, val ext: String) {
    PDF("application/pdf", "pdf"),
    WORD("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "docx"),
    EXCEL("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "xlsx")
}

class SchoolViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = SchoolDatabase.getInstance(app).schoolDao()

    val groups: StateFlow<List<GroupWithStudents>> = dao.getAllGroupsWithStudents()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    fun observeGroup(groupId: Long): Flow<GroupWithStudents?> = dao.getGroupWithStudents(groupId)
    fun observeStudent(studentId: Long): Flow<StudentWithRecords?> = dao.getStudentWithRecords(studentId)

    fun saveGroup(group: GroupEntity) {
        viewModelScope.launch {
            dao.insertGroup(group)
            _toastMessage.emit("Grupo '${group.name}' guardado")
        }
    }

    fun deleteGroup(group: GroupEntity) {
        viewModelScope.launch {
            dao.deleteGroup(group)
            _toastMessage.emit("Grupo '${group.name}' eliminado")
        }
    }

    fun addStudent(groupId: Long, name: String, code: String, contact: String, notes: String) {
        viewModelScope.launch {
            dao.insertStudent(
                StudentEntity(
                    groupId = groupId,
                    fullName = name.trim(),
                    enrollmentCode = code.trim(),
                    guardianContact = contact.trim(),
                    notes = notes.trim()
                )
            )
        }
    }

    fun updateStudentScale(student: StudentEntity) {
        viewModelScope.launch {
            dao.insertStudent(student)
            _toastMessage.emit(
                if (student.useIndividualScale) "Escala individual activada para ${student.fullName}"
                else "Escala grupal restaurada para ${student.fullName}"
            )
        }
    }

    fun deleteStudent(student: StudentEntity) = viewModelScope.launch { dao.deleteStudent(student) }

    fun addAssignment(
        studentId: Long, title: String, category: EvaluationCategory, date: String,
        status: AssignmentStatus, grade: Float, feedback: String
    ) {
        viewModelScope.launch {
            dao.insertAssignment(
                AssignmentEntity(
                    studentId = studentId, title = title.trim(), category = category,
                    date = date.trim(), status = status, grade = grade, feedback = feedback.trim()
                )
            )
        }
    }

    fun deleteAssignment(item: AssignmentEntity) = viewModelScope.launch { dao.deleteAssignment(item) }

    fun addAttendance(studentId: Long, date: String, status: AttendanceStatus, note: String) {
        viewModelScope.launch {
            dao.insertAttendance(AttendanceEntity(studentId = studentId, date = date.trim(), status = status, note = note.trim()))
        }
    }

    fun deleteAttendance(item: AttendanceEntity) = viewModelScope.launch { dao.deleteAttendance(item) }

    fun saveGroupAttendance(date: String, entries: List<Pair<Long, AttendanceStatus>>, onDone: () -> Unit) {
        viewModelScope.launch {
            dao.saveGroupAttendance(date, entries)
            _toastMessage.emit("Asistencia guardada (${entries.size} alumnos)")
            onDone()
        }
    }

    fun exportOrPrintGroup(context: Context, groupData: GroupWithStudents, format: ExportFormat, printDirectly: Boolean = false) {
        viewModelScope.launch {
            val safeName = "Estadisticas_${groupData.group.name}".replace(Regex("[^a-zA-Z0-9_-]"), "_") + ".${format.ext}"
            val file = withContext(Dispatchers.IO) {
                when (format) {
                    ExportFormat.PDF -> ReportExporter.exportGroupStatsPdf(context, groupData, safeName)
                    ExportFormat.WORD -> ReportExporter.exportGroupToWord(context, groupData, safeName)
                    ExportFormat.EXCEL -> ReportExporter.exportGroupToExcel(context, groupData, safeName)
                }
            }
            if (printDirectly && format == ExportFormat.PDF) {
                ReportExporter.printPdfFile(context, file, "EstadÃ­sticas ${groupData.group.name}")
            } else {
                ReportExporter.shareFile(context, file, format.mime)
            }
        }
    }

    fun printOrExportStudentPdf(context: Context, record: StudentWithRecords, groupData: GroupWithStudents, printDirectly: Boolean) {
        viewModelScope.launch {
            val safeName = "Boleta_${record.student.fullName}".replace(Regex("[^a-zA-Z0-9_-]"), "_") + ".pdf"
            val file = withContext(Dispatchers.IO) {
                ReportExporter.exportStudentPdf(context, record, groupData, safeName)
            }
            if (printDirectly) {
                ReportExporter.printPdfFile(context, file, "Boleta ${record.student.fullName}")
            } else {
                ReportExporter.shareFile(context, file, ExportFormat.PDF.mime)
            }
        }
    }

    fun downloadTemplate(context: Context) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) { ReportExporter.exportStudentTemplateExcel(context) }
            ReportExporter.shareFile(context, file, ExportFormat.EXCEL.mime)
        }
    }

    fun importStudentsFromUri(context: Context, uri: Uri, defaultGroupId: Long? = null) {
        viewModelScope.launch {
            val count = withContext(Dispatchers.IO) {
                val mime = context.contentResolver.getType(uri).orEmpty()
                val name = uri.lastPathSegment.orEmpty().lowercase()
                val rows = context.contentResolver.openInputStream(uri)?.use { stream ->
                    if (name.endsWith(".xlsx") || mime.contains("spreadsheet")) {
                        BackupAndImportManager.parseXlsx(stream)
                    } else {
                        BackupAndImportManager.parseCsv(stream)
                    }
                } ?: emptyList()

                var imported = 0
                rows.forEach { row ->
                    val targetGroupId = if (defaultGroupId != null && row.groupName == "General") {
                        defaultGroupId
                    } else {
                        dao.findGroupByName(row.groupName)?.id
                            ?: dao.insertGroup(GroupEntity(name = row.groupName))
                    }
                    dao.insertStudent(
                        StudentEntity(
                            groupId = targetGroupId,
                            fullName = row.fullName,
                            enrollmentCode = row.enrollmentCode,
                            guardianContact = row.contact,
                            notes = row.notes
                        )
                    )
                    imported++
                }
                imported
            }
            _toastMessage.emit(if (count > 0) "Se importaron $count alumnos en sus grupos" else "Archivo sin alumnos vÃ¡lidos")
        }
    }

    fun saveBackupToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val json = BackupAndImportManager.serializeBackup(groups.value)
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                }.isSuccess
            }
            _toastMessage.emit(if (ok) "Respaldo completo guardado" else "Error al guardar respaldo")
        }
    }

    fun restoreBackupFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val count = withContext(Dispatchers.IO) {
                runCatching {
                    val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                    val payload = BackupAndImportManager.parseBackup(json)
                    dao.restoreFullBackup(payload.groups, payload.students, payload.assignments, payload.attendances)
                    payload.groups.size
                }.getOrDefault(-1)
            }
            _toastMessage.emit(if (count >= 0) "Respaldo restaurado ($count grupos)" else "Archivo de respaldo invÃ¡lido")
        }
    }
}