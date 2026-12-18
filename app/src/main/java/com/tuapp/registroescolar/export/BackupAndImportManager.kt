package com.tuapp.registroescolar.export

import android.util.Xml
import com.tuapp.registroescolar.data.*
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.io.StringReader
import java.util.zip.ZipInputStream

data class ImportedStudentRow(
    val enrollmentCode: String,
    val fullName: String,
    val groupName: String,
    val contact: String,
    val notes: String
)

data class FullBackupPayload(
    val groups: List<GroupEntity>,
    val students: List<StudentEntity>,
    val assignments: List<AssignmentEntity>,
    val attendances: List<AttendanceEntity>
)

object BackupAndImportManager {

    fun serializeBackup(groups: List<GroupWithStudents>): String {
        val root = JSONObject()
        val gArr = JSONArray()
        val sArr = JSONArray()
        val wArr = JSONArray()
        val aArr = JSONArray()

        groups.forEach { gs ->
            val g = gs.group
            gArr.put(JSONObject().apply {
                put("id", g.id); put("name", g.name); put("subject", g.subject)
                put("schoolCycle", g.schoolCycle); put("colorHex", g.colorHex)
                put("scaleMax", g.scaleMax.toDouble()); put("passingGrade", g.passingGrade.toDouble())
                put("minAttendance", g.minAttendance.toDouble())
                put("weightAssignments", g.weightAssignments); put("weightExams", g.weightExams)
                put("weightParticipation", g.weightParticipation); put("weightAttendance", g.weightAttendance)
            })
            gs.students.forEach { st ->
                val s = st.student
                sArr.put(JSONObject().apply {
                    put("id", s.id); put("groupId", s.groupId); put("fullName", s.fullName)
                    put("enrollmentCode", s.enrollmentCode); put("guardianContact", s.guardianContact)
                    put("notes", s.notes); put("useIndividualScale", s.useIndividualScale)
                    put("indScaleMax", s.indScaleMax.toDouble()); put("indPassingGrade", s.indPassingGrade.toDouble())
                    put("indMinAttendance", s.indMinAttendance.toDouble())
                    put("indWeightAssignments", s.indWeightAssignments); put("indWeightExams", s.indWeightExams)
                    put("indWeightParticipation", s.indWeightParticipation); put("indWeightAttendance", s.indWeightAttendance)
                    put("indScaleNote", s.indScaleNote)
                })
                st.assignments.forEach { w ->
                    wArr.put(JSONObject().apply {
                        put("id", w.id); put("studentId", w.studentId); put("title", w.title)
                        put("category", w.category.name); put("date", w.date)
                        put("status", w.status.name); put("grade", w.grade.toDouble()); put("feedback", w.feedback)
                    })
                }
                st.attendanceList.forEach { att ->
                    aArr.put(JSONObject().apply {
                        put("id", att.id); put("studentId", att.studentId)
                        put("date", att.date); put("status", att.status.name); put("note", att.note)
                    })
                }
            }
        }
        root.put("version", 2)
        root.put("groups", gArr); root.put("students", sArr)
        root.put("assignments", wArr); root.put("attendance", aArr)
        return root.toString(2)
    }

    fun parseBackup(jsonString: String): FullBackupPayload {
        val root = JSONObject(jsonString)
        val groups = mutableListOf<GroupEntity>()
        val students = mutableListOf<StudentEntity>()
        val assignments = mutableListOf<AssignmentEntity>()
        val attendances = mutableListOf<AttendanceEntity>()

        val gArr = root.getJSONArray("groups")
        for (i in 0 until gArr.length()) {
            val o = gArr.getJSONObject(i)
            groups.add(
                GroupEntity(
                    id = o.getLong("id"), name = o.getString("name"),
                    subject = o.optString("subject", "General"), schoolCycle = o.optString("schoolCycle", "2026-2027"),
                    colorHex = o.optString("colorHex", "#1E3A8A"),
                    scaleMax = o.optDouble("scaleMax", 10.0).toFloat(),
                    passingGrade = o.optDouble("passingGrade", 6.0).toFloat(),
                    minAttendance = o.optDouble("minAttendance", 80.0).toFloat(),
                    weightAssignments = o.optInt("weightAssignments", 50),
                    weightExams = o.optInt("weightExams", 30),
                    weightParticipation = o.optInt("weightParticipation", 10),
                    weightAttendance = o.optInt("weightAttendance", 10)
                )
            )
        }

        val sArr = root.getJSONArray("students")
        for (i in 0 until sArr.length()) {
            val o = sArr.getJSONObject(i)
            students.add(
                StudentEntity(
                    id = o.getLong("id"), groupId = o.getLong("groupId"),
                    fullName = o.getString("fullName"), enrollmentCode = o.getString("enrollmentCode"),
                    guardianContact = o.optString("guardianContact"), notes = o.optString("notes"),
                    useIndividualScale = o.optBoolean("useIndividualScale", false),
                    indScaleMax = o.optDouble("indScaleMax", 10.0).toFloat(),
                    indPassingGrade = o.optDouble("indPassingGrade", 6.0).toFloat(),
                    indMinAttendance = o.optDouble("indMinAttendance", 80.0).toFloat(),
                    indWeightAssignments = o.optInt("indWeightAssignments", 50),
                    indWeightExams = o.optInt("indWeightExams", 30),
                    indWeightParticipation = o.optInt("indWeightParticipation", 10),
                    indWeightAttendance = o.optInt("indWeightAttendance", 10),
                    indScaleNote = o.optString("indScaleNote")
                )
            )
        }

        val wArr = root.getJSONArray("assignments")
        for (i in 0 until wArr.length()) {
            val o = wArr.getJSONObject(i)
            assignments.add(
                AssignmentEntity(
                    id = o.getLong("id"), studentId = o.getLong("studentId"), title = o.getString("title"),
                    category = EvaluationCategory.valueOf(o.optString("category", "TRABAJO")),
                    date = o.getString("date"), status = AssignmentStatus.valueOf(o.getString("status")),
                    grade = o.getDouble("grade").toFloat(), feedback = o.optString("feedback")
                )
            )
        }

        val aArr = root.getJSONArray("attendance")
        for (i in 0 until aArr.length()) {
            val o = aArr.getJSONObject(i)
            attendances.add(
                AttendanceEntity(
                    id = o.getLong("id"), studentId = o.getLong("studentId"),
                    date = o.getString("date"), status = AttendanceStatus.valueOf(o.getString("status")),
                    note = o.optString("note")
                )
            )
        }

        return FullBackupPayload(groups, students, assignments, attendances)
    }

    fun parseCsv(input: InputStream): List<ImportedStudentRow> {
        val lines = input.bufferedReader().readLines().filter { it.isNotBlank() }
        val result = mutableListOf<ImportedStudentRow>()
        lines.forEachIndexed { idx, raw ->
            val sep = if (raw.contains(";")) ";" else ","
            val cols = raw.split(sep).map { it.trim().trim('"') }
            if (cols.size >= 2) {
                val isHeader = idx == 0 && (cols[0].contains("matr", true) || cols[1].contains("nombre", true))
                if (!isHeader && cols[1].isNotBlank()) {
                    result.add(
                        ImportedStudentRow(
                            enrollmentCode = cols[0].ifBlank { "SIN-ID" },
                            fullName = cols[1],
                            groupName = cols.getOrElse(2) { "" }.ifBlank { "General" },
                            contact = cols.getOrElse(3) { "" },
                            notes = cols.getOrElse(4) { "" }
                        )
                    )
                }
            }
        }
        return result
    }

    fun parseXlsx(input: InputStream): List<ImportedStudentRow> {
        var sharedStringsXml: String? = null
        var sheet1Xml: String? = null
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                when (entry.name) {
                    "xl/sharedStrings.xml" -> sharedStringsXml = zip.bufferedReader().readText()
                    "xl/worksheets/sheet1.xml" -> sheet1Xml = zip.bufferedReader().readText()
                }
                zip.closeEntry(); entry = zip.nextEntry
            }
        }
        val sheetXml = sheet1Xml ?: return emptyList()
        val shared = sharedStringsXml?.let { parseSharedStrings(it) } ?: emptyList()
        val rows = parseSheetRows(sheetXml, shared)
        val result = mutableListOf<ImportedStudentRow>()
        rows.forEachIndexed { idx, cols ->
            if (cols.size >= 2) {
                val isHeader = idx == 0 && (cols[0].contains("matr", true) || cols[1].contains("nombre", true))
                if (!isHeader && cols[1].isNotBlank()) {
                    result.add(
                        ImportedStudentRow(
                            enrollmentCode = cols[0].ifBlank { "SIN-ID" },
                            fullName = cols[1],
                            groupName = cols.getOrElse(2) { "" }.ifBlank { "General" },
                            contact = cols.getOrElse(3) { "" },
                            notes = cols.getOrElse(4) { "" }
                        )
                    )
                }
            }
        }
        return result
    }

    private fun parseSharedStrings(xml: String): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser().apply { setInput(StringReader(xml)) }
        var inSi = false; var cur = StringBuilder(); var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> if (parser.name == "si") { inSi = true; cur = StringBuilder() } else if (inSi && parser.name == "t") cur.append(parser.nextText())
                XmlPullParser.END_TAG -> if (parser.name == "si" && inSi) { list.add(cur.toString()); inSi = false }
            }
            ev = parser.next()
        }
        return list
    }

    private fun parseSheetRows(xml: String, shared: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var curRow = mutableListOf<String>(); var curType: String? = null
        val parser = Xml.newPullParser().apply { setInput(StringReader(xml)) }
        var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> curRow = mutableListOf()
                    "c" -> curType = parser.getAttributeValue(null, "t")
                    "v" -> {
                        val raw = parser.nextText()
                        curRow.add(if (curType == "s") shared.getOrElse(raw.toIntOrNull() ?: -1) { "" } else raw)
                    }
                    "t" -> if (curType == "inlineStr") curRow.add(parser.nextText())
                }
                XmlPullParser.END_TAG -> if (parser.name == "row" && curRow.isNotEmpty()) rows.add(curRow)
            }
            ev = parser.next()
        }
        return rows
    }
}