package com.tuapp.registroescolar.data

import androidx.room.*

enum class ValuationLevel(val label: String, val shortLabel: String) {
    NIVEL_IV("Nivel IV: Sobresaliente", "Sobresaliente"),
    NIVEL_III("Nivel III: Satisfactorio", "Satisfactorio"),
    NIVEL_II("Nivel II: En Proceso", "En Proceso"),
    NIVEL_I("Nivel I: Requiere Apoyo", "Req. Apoyo")
}

enum class EvaluationCategory(val label: String) {
    TRABAJO("Trabajo / Tarea"),
    PROYECTO("Proyecto"),
    EXAMEN("Examen"),
    PARTICIPACION("ParticipaciÃ³n")
}

enum class AssignmentStatus(val label: String) {
    ENTREGADO("Entregado"),
    TARDE("Tarde"),
    PENDIENTE("No entregado")
}

enum class AttendanceStatus(val label: String, val shortCode: String) {
    PRESENTE("Presente", "P"),
    RETARDO("Retardo", "R"),
    FALTA("Falta", "F"),
    JUSTIFICADO("Justificado", "J")
}

@Entity(tableName = "groups")
data class GroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val subject: String = "General",
    val schoolCycle: String = "2026-2027",
    val colorHex: String = "#1E3A8A",
    val scaleMax: Float = 10f,
    val passingGrade: Float = 6f,
    val minAttendance: Float = 80f,
    val weightAssignments: Int = 50,
    val weightExams: Int = 30,
    val weightParticipation: Int = 10,
    val weightAttendance: Int = 10
)

@Entity(
    tableName = "students",
    foreignKeys = [ForeignKey(
        entity = GroupEntity::class,
        parentColumns = ["id"],
        childColumns = ["groupId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("groupId")]
)
data class StudentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val groupId: Long,
    val fullName: String,
    val enrollmentCode: String,
    val guardianContact: String = "",
    val notes: String = "",
    val useIndividualScale: Boolean = false,
    val indScaleMax: Float = 10f,
    val indPassingGrade: Float = 6f,
    val indMinAttendance: Float = 80f,
    val indWeightAssignments: Int = 50,
    val indWeightExams: Int = 30,
    val indWeightParticipation: Int = 10,
    val indWeightAttendance: Int = 10,
    val indScaleNote: String = ""
)

@Entity(
    tableName = "assignments",
    foreignKeys = [ForeignKey(
        entity = StudentEntity::class,
        parentColumns = ["id"],
        childColumns = ["studentId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("studentId")]
)
data class AssignmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studentId: Long,
    val title: String,
    val category: EvaluationCategory = EvaluationCategory.TRABAJO,
    val date: String,
    val status: AssignmentStatus,
    val grade: Float,
    val feedback: String = ""
)

@Entity(
    tableName = "attendance",
    foreignKeys = [ForeignKey(
        entity = StudentEntity::class,
        parentColumns = ["id"],
        childColumns = ["studentId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("studentId")]
)
data class AttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studentId: Long,
    val date: String,
    val status: AttendanceStatus,
    val note: String = ""
)

data class ValuationScale(
    val scaleMax: Float,
    val passingGrade: Float,
    val minAttendance: Float,
    val weightAssignments: Int,
    val weightExams: Int,
    val weightParticipation: Int,
    val weightAttendance: Int,
    val isIndividual: Boolean,
    val note: String
) {
    fun classify(finalScore: Float, attendanceRate: Float): ValuationLevel {
        val ratio = if (scaleMax > 0f) finalScore / scaleMax else 0f
        return when {
            finalScore < passingGrade || attendanceRate < minAttendance -> ValuationLevel.NIVEL_I
            ratio >= 0.92f && attendanceRate >= 95f -> ValuationLevel.NIVEL_IV
            ratio >= 0.78f && attendanceRate >= 88f -> ValuationLevel.NIVEL_III
            else -> ValuationLevel.NIVEL_II
        }
    }
}

data class StudentWithRecords(
    @Embedded val student: StudentEntity,
    @Relation(parentColumn = "id", entityColumn = "studentId")
    val assignments: List<AssignmentEntity>,
    @Relation(parentColumn = "id", entityColumn = "studentId")
    val attendanceList: List<AttendanceEntity>
) {
    fun effectiveScale(group: GroupEntity): ValuationScale {
        return if (student.useIndividualScale) {
            ValuationScale(
                scaleMax = student.indScaleMax,
                passingGrade = student.indPassingGrade,
                minAttendance = student.indMinAttendance,
                weightAssignments = student.indWeightAssignments,
                weightExams = student.indWeightExams,
                weightParticipation = student.indWeightParticipation,
                weightAttendance = student.indWeightAttendance,
                isIndividual = true,
                note = student.indScaleNote.ifBlank { "Escala individual personalizada" }
            )
        } else {
            ValuationScale(
                scaleMax = group.scaleMax,
                passingGrade = group.passingGrade,
                minAttendance = group.minAttendance,
                weightAssignments = group.weightAssignments,
                weightExams = group.weightExams,
                weightParticipation = group.weightParticipation,
                weightAttendance = group.weightAttendance,
                isIndividual = false,
                note = "Escala del grupo ${group.name}"
            )
        }
    }

    val assignmentsAvg: Float?
        get() = assignments
            .filter { it.category == EvaluationCategory.TRABAJO || it.category == EvaluationCategory.PROYECTO }
            .takeIf { it.isNotEmpty() }
            ?.map { it.grade }?.average()?.toFloat()

    val examsAvg: Float?
        get() = assignments
            .filter { it.category == EvaluationCategory.EXAMEN }
            .takeIf { it.isNotEmpty() }
            ?.map { it.grade }?.average()?.toFloat()

    val participationAvg: Float?
        get() = assignments
            .filter { it.category == EvaluationCategory.PARTICIPACION }
            .takeIf { it.isNotEmpty() }
            ?.map { it.grade }?.average()?.toFloat()

    val attendanceRate: Float
        get() {
            if (attendanceList.isEmpty()) return 100f
            val valid = attendanceList.count { it.status != AttendanceStatus.FALTA }
            return (valid * 100f) / attendanceList.size
        }

    val deliveryRate: Float
        get() {
            if (assignments.isEmpty()) return 100f
            val delivered = assignments.count { it.status != AssignmentStatus.PENDIENTE }
            return (delivered * 100f) / assignments.size
        }

    fun weightedScore(group: GroupEntity): Float {
        val scale = effectiveScale(group)
        var totalWeight = 0f
        var weightedSum = 0f

        assignmentsAvg?.let { avg ->
            weightedSum += avg * scale.weightAssignments
            totalWeight += scale.weightAssignments
        }
        examsAvg?.let { avg ->
            weightedSum += avg * scale.weightExams
            totalWeight += scale.weightExams
        }
        participationAvg?.let { avg ->
            weightedSum += avg * scale.weightParticipation
            totalWeight += scale.weightParticipation
        }
        if (attendanceList.isNotEmpty() && scale.weightAttendance > 0) {
            val attScore = (attendanceRate / 100f) * scale.scaleMax
            weightedSum += attScore * scale.weightAttendance
            totalWeight += scale.weightAttendance
        }

        return if (totalWeight > 0f) weightedSum / totalWeight else scale.scaleMax
    }

    fun valuationLevel(group: GroupEntity): ValuationLevel {
        val scale = effectiveScale(group)
        return scale.classify(weightedScore(group), attendanceRate)
    }

    fun isApproved(group: GroupEntity): Boolean {
        val scale = effectiveScale(group)
        return weightedScore(group) >= scale.passingGrade && attendanceRate >= scale.minAttendance
    }

    fun diagnosticAlert(group: GroupEntity): String {
        val scale = effectiveScale(group)
        val score = weightedScore(group)
        val alerts = mutableListOf<String>()
        if (assignments.isNotEmpty() && score < scale.passingGrade) {
            alerts.add("Promedio (${"%.1f".format(score)}) menor a mÃ­nima (${scale.passingGrade})")
        }
        if (attendanceList.isNotEmpty() && attendanceRate < scale.minAttendance) {
            alerts.add("Asistencia (${"%.0f".format(attendanceRate)}%) menor al mÃ­nimo (${"%.0f".format(scale.minAttendance)}%)")
        }
        if (assignments.isNotEmpty() && deliveryRate < 70f) {
            alerts.add("Baja entrega (${"%.0f".format(deliveryRate)}%)")
        }
        return when {
            alerts.isNotEmpty() -> "Requiere apoyo: ${alerts.joinToString(" â€¢ ")}"
            valuationLevel(group) == ValuationLevel.NIVEL_IV -> "DesempeÃ±o sobresaliente conforme a su escala."
            valuationLevel(group) == ValuationLevel.NIVEL_II -> "En proceso: reforzar rubros con menor puntaje."
            else -> "DesempeÃ±o satisfactorio dentro de la escala."
        }
    }
}

data class GroupWithStudents(
    @Embedded val group: GroupEntity,
    @Relation(
        entity = StudentEntity::class,
        parentColumn = "id",
        entityColumn = "groupId"
    )
    val students: List<StudentWithRecords>
) {
    val averageGroupScore: Float
        get() = if (students.isEmpty()) 0f
        else students.map { it.weightedScore(group) }.average().toFloat()

    val medianGroupScore: Float
        get() {
            if (students.isEmpty()) return 0f
            val sorted = students.map { it.weightedScore(group) }.sorted()
            val mid = sorted.size / 2
            return if (sorted.size % 2 == 0) (sorted[mid - 1] + sorted[mid]) / 2f else sorted[mid]
        }

    val highestScore: Float
        get() = students.maxOfOrNull { it.weightedScore(group) } ?: 0f

    val lowestScore: Float
        get() = students.minOfOrNull { it.weightedScore(group) } ?: 0f

    val approvalRate: Float
        get() = if (students.isEmpty()) 100f
        else (students.count { it.isApproved(group) } * 100f) / students.size

    val averageAttendanceRate: Float
        get() = if (students.isEmpty()) 100f
        else students.map { it.attendanceRate }.average().toFloat()

    val averageDeliveryRate: Float
        get() = if (students.isEmpty()) 100f
        else students.map { it.deliveryRate }.average().toFloat()

    fun levelCounts(): Map<ValuationLevel, Int> {
        val counts = ValuationLevel.entries.associateWith { 0 }.toMutableMap()
        students.forEach { st ->
            val lvl = st.valuationLevel(group)
            counts[lvl] = (counts[lvl] ?: 0) + 1
        }
        return counts
    }
}