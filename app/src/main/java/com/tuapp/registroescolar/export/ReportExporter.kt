package com.tuapp.registroescolar.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.tuapp.registroescolar.data.*
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ReportExporter {

    private fun getReportFile(context: Context, fileName: String): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        return File(dir, fileName)
    }

    fun shareFile(context: Context, file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Compartir o guardar archivo"))
    }

    fun printPdfFile(context: Context, pdfFile: File, jobTitle: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(jobTitle)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobTitle, adapter, PrintAttributes.Builder().build())
    }

    private fun levelColors(level: ValuationLevel): Pair<Int, Int> = when (level) {
        ValuationLevel.NIVEL_IV -> Color.rgb(237, 233, 254) to Color.rgb(91, 33, 182)
        ValuationLevel.NIVEL_III -> Color.rgb(220, 252, 231) to Color.rgb(22, 101, 52)
        ValuationLevel.NIVEL_II -> Color.rgb(254, 243, 199) to Color.rgb(146, 64, 14)
        ValuationLevel.NIVEL_I -> Color.rgb(254, 226, 226) to Color.rgb(153, 27, 27)
    }

    private fun levelMainColor(level: ValuationLevel): Int = when (level) {
        ValuationLevel.NIVEL_IV -> Color.rgb(124, 58, 237)
        ValuationLevel.NIVEL_III -> Color.rgb(22, 163, 74)
        ValuationLevel.NIVEL_II -> Color.rgb(217, 119, 6)
        ValuationLevel.NIVEL_I -> Color.rgb(220, 38, 38)
    }

    fun exportGroupStatsPdf(context: Context, groupData: GroupWithStudents, fileName: String): File {
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 38f
        val g = groupData.group

        val titlePaint = Paint().apply { color = Color.rgb(30, 58, 138); textSize = 17f; isFakeBoldText = true }
        val subtitlePaint = Paint().apply { color = Color.DKGRAY; textSize = 11.5f; isFakeBoldText = true }
        val textPaint = Paint().apply { color = Color.BLACK; textSize = 9.5f }
        val headerBgPaint = Paint().apply { color = Color.rgb(30, 58, 138) }
        val headerTextPaint = Paint().apply { color = Color.WHITE; textSize = 9.5f; isFakeBoldText = true }
        val boxPaint = Paint()
        val dynPaint = Paint().apply { textSize = 9.5f; isFakeBoldText = true }

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin + 8f

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - margin) {
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = margin + 8f
            }
        }

        canvas.drawText("ESTADÃSTICAS DETALLADAS DEL GRUPO: ${g.name}", margin, y, titlePaint)
        y += 18f
        canvas.drawText("Materia: ${g.subject}  |  Ciclo: ${g.schoolCycle}  |  Total alumnos: ${groupData.students.size}", margin, y, subtitlePaint)
        y += 16f
        canvas.drawText(
            "Escala base: 0-${g.scaleMax.toInt()} (MÃ­n. aprobatoria: ${g.passingGrade}, Asist. mÃ­n: ${g.minAttendance.toInt()}%) | " +
                "Pesos: Trabajos ${g.weightAssignments}%, ExÃ¡menes ${g.weightExams}%, Part. ${g.weightParticipation}%, Asist. ${g.weightAttendance}%",
            margin, y, textPaint
        )
        y += 22f

        canvas.drawText("Indicadores Generales del Grupo", margin, y, subtitlePaint)
        y += 14f
        canvas.drawText(
            "Promedio Grupal: ${"%.2f".format(Locale.US, groupData.averageGroupScore)}   |   " +
                "Mediana: ${"%.2f".format(Locale.US, groupData.medianGroupScore)}   |   " +
                "MÃ¡xima: ${"%.2f".format(Locale.US, groupData.highestScore)}   |   " +
                "MÃ­nima: ${"%.2f".format(Locale.US, groupData.lowestScore)}",
            margin, y, textPaint
        )
        y += 14f
        canvas.drawText(
            "AprobaciÃ³n: ${"%.1f".format(Locale.US, groupData.approvalRate)}%   |   " +
                "Asistencia promedio: ${"%.1f".format(Locale.US, groupData.averageAttendanceRate)}%   |   " +
                "Entregas promedio: ${"%.1f".format(Locale.US, groupData.averageDeliveryRate)}%",
            margin, y, textPaint
        )
        y += 22f

        canvas.drawText("DistribuciÃ³n por Nivel en Escala de ValoraciÃ³n", margin, y, subtitlePaint)
        y += 14f
        val total = groupData.students.size.coerceAtLeast(1)
        val counts = groupData.levelCounts()
        val maxBarW = 280f

        ValuationLevel.entries.forEach { lvl ->
            val cnt = counts[lvl] ?: 0
            val pct = (cnt * 100f) / total
            val barW = ((cnt.toFloat() / total) * maxBarW).coerceAtLeast(3f)
            dynPaint.color = levelMainColor(lvl)
            canvas.drawText(lvl.label, margin, y, dynPaint)
            boxPaint.color = levelMainColor(lvl)
            canvas.drawRect(margin + 175f, y - 9f, margin + 175f + barW, y + 2f, boxPaint)
            canvas.drawText("$cnt (${"%.0f".format(pct)}%)", margin + 465f, y, textPaint)
            y += 16f
        }
        y += 16f

        ensureSpace(60f)
        canvas.drawText("Resultados Individuales Respecto a la Escala Aplicada", margin, y, subtitlePaint)
        y += 8f
        canvas.drawRect(margin, y, pageWidth - margin, y + 18f, headerBgPaint)
        canvas.drawText("Alumno", margin + 4f, y + 12f, headerTextPaint)
        canvas.drawText("Escala", margin + 170f, y + 12f, headerTextPaint)
        canvas.drawText("Trab.", margin + 235f, y + 12f, headerTextPaint)
        canvas.drawText("Exam.", margin + 275f, y + 12f, headerTextPaint)
        canvas.drawText("Asist.", margin + 315f, y + 12f, headerTextPaint)
        canvas.drawText("Final", margin + 360f, y + 12f, headerTextPaint)
        canvas.drawText("Nivel de ValoraciÃ³n", margin + 405f, y + 12f, headerTextPaint)
        y += 24f

        groupData.students.forEach { st ->
            ensureSpace(20f)
            val scale = st.effectiveScale(g)
            val finalScore = st.weightedScore(g)
            val lvl = st.valuationLevel(g)
            val (_, fg) = levelColors(lvl)

            canvas.drawText(st.student.fullName.take(28), margin + 4f, y, textPaint)
            canvas.drawText(if (scale.isIndividual) "Individual" else "Grupal", margin + 170f, y, textPaint)
            canvas.drawText(st.assignmentsAvg?.let { "%.1f".format(Locale.US, it) } ?: "-", margin + 238f, y, textPaint)
            canvas.drawText(st.examsAvg?.let { "%.1f".format(Locale.US, it) } ?: "-", margin + 278f, y, textPaint)
            canvas.drawText("${"%.0f".format(Locale.US, st.attendanceRate)}%", margin + 318f, y, textPaint)
            dynPaint.color = fg
            canvas.drawText("%.2f".format(Locale.US, finalScore), margin + 360f, y, dynPaint)
            canvas.drawText(lvl.shortLabel, margin + 405f, y, dynPaint)
            y += 16f
        }

        val needSupport = groupData.students.filter {
            val l = it.valuationLevel(g)
            l == ValuationLevel.NIVEL_I || l == ValuationLevel.NIVEL_II
        }
        if (needSupport.isNotEmpty()) {
            y += 14f
            ensureSpace(45f)
            canvas.drawText("Alumnos Prioritarios para Seguimiento (${needSupport.size})", margin, y, subtitlePaint)
            y += 14f
            needSupport.forEach { st ->
                ensureSpace(16f)
                val (_, fg) = levelColors(st.valuationLevel(g))
                dynPaint.color = fg
                canvas.drawText("â€¢ ${st.student.fullName}: ${st.diagnosticAlert(g)}", margin + 4f, y, dynPaint)
                y += 14f
            }
        }

        pdf.finishPage(page)
        val file = getReportFile(context, fileName)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    fun exportStudentPdf(
        context: Context,
        record: StudentWithRecords,
        groupData: GroupWithStudents,
        fileName: String
    ): File {
        val pdf = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 38f
        val g = groupData.group
        val scale = record.effectiveScale(g)
        val finalScore = record.weightedScore(g)
        val level = record.valuationLevel(g)
        val groupAvg = groupData.averageGroupScore
        val diff = finalScore - groupAvg

        val titlePaint = Paint().apply { color = Color.rgb(30, 58, 138); textSize = 17f; isFakeBoldText = true }
        val subtitlePaint = Paint().apply { color = Color.DKGRAY; textSize = 11.5f; isFakeBoldText = true }
        val textPaint = Paint().apply { color = Color.BLACK; textSize = 9.5f }
        val headerBgPaint = Paint().apply { color = Color.rgb(30, 58, 138) }
        val headerTextPaint = Paint().apply { color = Color.WHITE; textSize = 9.5f; isFakeBoldText = true }
        val dynPaint = Paint().apply { textSize = 10f; isFakeBoldText = true }
        val bgPaint = Paint()

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin + 8f

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - margin) {
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = margin + 8f
            }
        }

        canvas.drawText("BOLETA Y ESTADÃSTICAS INDIVIDUALES", margin, y, titlePaint)
        val (bgCol, fgCol) = levelColors(level)
        bgPaint.color = bgCol
        dynPaint.color = fgCol
        canvas.drawRoundRect(pageWidth - margin - 140f, y - 14f, pageWidth - margin, y + 6f, 8f, 8f, bgPaint)
        canvas.drawText(level.shortLabel.uppercase(), pageWidth - margin - 130f, y, dynPaint)

        y += 22f
        canvas.drawText("Alumno: ${record.student.fullName} (${record.student.enrollmentCode})", margin, y, subtitlePaint)
        y += 15f
        canvas.drawText("Grupo: ${g.name} (${g.subject})  |  Ciclo: ${g.schoolCycle}", margin, y, textPaint)
        y += 14f
        canvas.drawText("Escala aplicada: ${if (scale.isIndividual) "INDIVIDUAL (${scale.note})" else "GRUPAL"} | MÃ¡x: ${scale.scaleMax.toInt()} | MÃ­n. aprobatoria: ${scale.passingGrade}", margin, y, textPaint)
        y += 14f
        val diffText = if (diff >= 0) "+${"%.2f".format(Locale.US, diff)} pts arriba del promedio grupal" else "${"%.2f".format(Locale.US, diff)} pts debajo del promedio grupal"
        canvas.drawText("CalificaciÃ³n Final Ponderada: ${"%.2f".format(Locale.US, finalScore)}  |  Grupo: ${"%.2f".format(Locale.US, groupAvg)} ($diffText)", margin, y, dynPaint)
        y += 14f
        canvas.drawText(record.diagnosticAlert(g), margin, y, dynPaint)
        y += 20f

        canvas.drawText("Desglose segÃºn Escala de ValoraciÃ³n", margin, y, subtitlePaint)
        y += 8f
        canvas.drawRect(margin, y, pageWidth - margin, y + 18f, headerBgPaint)
        canvas.drawText("Rubro de EvaluaciÃ³n", margin + 5f, y + 12f, headerTextPaint)
        canvas.drawText("Peso %", margin + 210f, y + 12f, headerTextPaint)
        canvas.drawText("Promedio Obtenido", margin + 300f, y + 12f, headerTextPaint)
        canvas.drawText("Aporte Ponderado", margin + 430f, y + 12f, headerTextPaint)
        y += 24f

        val attScore = (record.attendanceRate / 100f) * scale.scaleMax
        val rubros = listOf(
            Triple("Trabajos y Proyectos", scale.weightAssignments, record.assignmentsAvg),
            Triple("ExÃ¡menes", scale.weightExams, record.examsAvg),
            Triple("ParticipaciÃ³n", scale.weightParticipation, record.participationAvg),
            Triple("Asistencia (${"%.0f".format(Locale.US, record.attendanceRate)}%)", scale.weightAttendance, if (record.attendanceList.isNotEmpty()) attScore else null)
        )
        rubros.forEach { (name, w, avg) ->
            canvas.drawText(name, margin + 5f, y, textPaint)
            canvas.drawText("$w%", margin + 215f, y, textPaint)
            canvas.drawText(avg?.let { "%.2f".format(Locale.US, it) } ?: "Sin registros", margin + 310f, y, textPaint)
            canvas.drawText(avg?.let { "%.2f pts".format(Locale.US, (it * w) / 100f) } ?: "-", margin + 435f, y, textPaint)
            y += 16f
        }
        y += 14f

        if (record.assignments.isNotEmpty()) {
            ensureSpace(100f)
            canvas.drawText("GrÃ¡fica de DesempeÃ±o en Actividades", margin, y, subtitlePaint)
            y += 10f
            val chartH = 65f
            val recent = record.assignments.takeLast(10)
            val slotW = (pageWidth - 2 * margin) / recent.size
            val barW = (slotW * 0.52f).coerceAtMost(30f)
            recent.forEachIndexed { i, item ->
                val h = ((item.grade / scale.scaleMax.coerceAtLeast(1f)) * chartH).coerceAtLeast(4f)
                val left = margin + i * slotW + (slotW - barW) / 2f
                val top = y + chartH - h
                bgPaint.color = if (item.grade >= scale.passingGrade) Color.rgb(22, 163, 74) else Color.rgb(220, 38, 38)
                canvas.drawRect(left, top, left + barW, y + chartH, bgPaint)
                canvas.drawText(item.grade.toString(), left, top - 3f, textPaint)
            }
            y += chartH + 22f
        }

        ensureSpace(50f)
        canvas.drawText("Detalle de Actividades (${record.assignments.size})", margin, y, subtitlePaint)
        y += 8f
        canvas.drawRect(margin, y, pageWidth - margin, y + 18f, headerBgPaint)
        canvas.drawText("Fecha", margin + 4f, y + 12f, headerTextPaint)
        canvas.drawText("Actividad", margin + 80f, y + 12f, headerTextPaint)
        canvas.drawText("Rubro", margin + 250f, y + 12f, headerTextPaint)
        canvas.drawText("Estado", margin + 360f, y + 12f, headerTextPaint)
        canvas.drawText("Calif.", margin + 455f, y + 12f, headerTextPaint)
        y += 24f

        record.assignments.forEach { a ->
            ensureSpace(18f)
            canvas.drawText(a.date, margin + 4f, y, textPaint)
            canvas.drawText(a.title.take(26), margin + 80f, y, textPaint)
            canvas.drawText(a.category.label.take(15), margin + 250f, y, textPaint)
            canvas.drawText(a.status.label, margin + 360f, y, textPaint)
            canvas.drawText(a.grade.toString(), margin + 460f, y, textPaint)
            y += 16f
        }

        pdf.finishPage(page)
        val file = getReportFile(context, fileName)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return file
    }

    fun exportGroupToWord(context: Context, groupData: GroupWithStudents, fileName: String): File {
        val file = getReportFile(context, fileName)
        val g = groupData.group
        val bodyXml = buildString {
            append(wordParagraph("ESTADÃSTICAS DETALLADAS â€” GRUPO ${g.name} (${g.subject})", bold = true, sizePt = 15, hexColor = "1E3A8A"))
            append(wordParagraph(
                "Promedio: ${"%.2f".format(Locale.US, groupData.averageGroupScore)} | Mediana: ${"%.2f".format(Locale.US, groupData.medianGroupScore)} | " +
                    "AprobaciÃ³n: ${"%.1f".format(Locale.US, groupData.approvalRate)}% | Asistencia: ${"%.1f".format(Locale.US, groupData.averageAttendanceRate)}%"
            ))
            val summaryTable = listOf(
                listOf("Alumno" to "1E3A8A", "Escala" to "1E3A8A", "Final" to "1E3A8A", "Asist." to "1E3A8A", "Nivel de ValoraciÃ³n" to "1E3A8A")
            ) + groupData.students.map { st ->
                val sc = st.effectiveScale(g)
                val lvl = st.valuationLevel(g)
                val bg = when (lvl) {
                    ValuationLevel.NIVEL_IV -> "EDE9FE"
                    ValuationLevel.NIVEL_III -> "DCFCE7"
                    ValuationLevel.NIVEL_II -> "FEF3C7"
                    ValuationLevel.NIVEL_I -> "FEE2E2"
                }
                listOf(
                    st.student.fullName to null,
                    (if (sc.isIndividual) "Individual" else "Grupal") to null,
                    "%.2f".format(Locale.US, st.weightedScore(g)) to bg,
                    "${"%.0f".format(Locale.US, st.attendanceRate)}%" to null,
                    lvl.label to bg
                )
            }
            append(wordColoredTable(summaryTable))
        }

        val docXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>$bodyXml<w:sectPr/></w:body></w:document>"""
        val ct = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/></Types>"""
        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>"""

        ZipOutputStream(FileOutputStream(file)).use { zip ->
            zip.addTextEntry("[Content_Types].xml", ct)
            zip.addTextEntry("_rels/.rels", rels)
            zip.addTextEntry("word/document.xml", docXml)
        }
        return file
    }

    private data class ExcelCell(val value: Any, val styleIdx: Int = 2)

    fun exportGroupToExcel(context: Context, groupData: GroupWithStudents, fileName: String): File {
        val file = getReportFile(context, fileName)
        val g = groupData.group

        fun lvlStyle(lvl: ValuationLevel) = when (lvl) {
            ValuationLevel.NIVEL_IV -> 6
            ValuationLevel.NIVEL_III -> 3
            ValuationLevel.NIVEL_II -> 4
            ValuationLevel.NIVEL_I -> 5
        }

        val groupSummarySheet = listOf(
            listOf("Grupo", "Materia", "Alumnos", "Promedio Grupal", "Mediana", "% AprobaciÃ³n", "% Asistencia").map { ExcelCell(it, 1) },
            listOf(
                ExcelCell(g.name), ExcelCell(g.subject), ExcelCell(groupData.students.size),
                ExcelCell(groupData.averageGroupScore), ExcelCell(groupData.medianGroupScore),
                ExcelCell(groupData.approvalRate), ExcelCell(groupData.averageAttendanceRate)
            )
        )

        val studentsSheet = listOf(
            listOf("MatrÃ­cula", "Alumno", "Escala", "Trabajos", "ExÃ¡menes", "ParticipaciÃ³n", "% Asist.", "Calif. Ponderada", "Nivel de ValoraciÃ³n")
                .map { ExcelCell(it, 1) }
        ) + groupData.students.map { st ->
            val sc = st.effectiveScale(g)
            val lvl = st.valuationLevel(g)
            val style = lvlStyle(lvl)
            listOf(
                ExcelCell(st.student.enrollmentCode),
                ExcelCell(st.student.fullName),
                ExcelCell(if (sc.isIndividual) "Individual" else "Grupal"),
                ExcelCell(st.assignmentsAvg ?: "-"),
                ExcelCell(st.examsAvg ?: "-"),
                ExcelCell(st.participationAvg ?: "-"),
                ExcelCell(st.attendanceRate),
                ExcelCell(st.weightedScore(g), style),
                ExcelCell(lvl.label, style)
            )
        }

        val activitiesSheet = listOf(
            listOf("Alumno", "Fecha", "Actividad", "Rubro", "Estado", "CalificaciÃ³n", "Notas").map { ExcelCell(it, 1) }
        ) + groupData.students.flatMap { st ->
            st.assignments.map { a ->
                listOf(
                    ExcelCell(st.student.fullName), ExcelCell(a.date), ExcelCell(a.title),
                    ExcelCell(a.category.label), ExcelCell(a.status.label), ExcelCell(a.grade), ExcelCell(a.feedback)
                )
            }
        }

        writeWorkbook(
            file = file,
            sheets = listOf(
                "EstadÃ­sticas Grupo" to groupSummarySheet,
                "Alumnos y Escalas" to studentsSheet,
                "Actividades" to activitiesSheet
            )
        )
        return file
    }

    fun exportStudentTemplateExcel(context: Context): File {
        val file = getReportFile(context, "Plantilla_Importar_Alumnos.xlsx")
        val rows = listOf(
            listOf("MatrÃ­cula", "Nombre Completo", "Grupo", "Contacto Tutor", "Notas").map { ExcelCell(it, 1) },
            listOf("2026-001", "SofÃ­a RamÃ­rez LÃ³pez", "3Â°A", "5512345678", "Ejemplo").map { ExcelCell(it, 2) },
            listOf("2026-002", "Diego Mendoza Cruz", "3Â°A", "5598765432", "").map { ExcelCell(it, 2) }
        )
        writeWorkbook(file, listOf("Alumnos" to rows))
        return file
    }

    private fun writeWorkbook(file: File, sheets: List<Pair<String, List<List<ExcelCell>>>>) {
        val overrides = sheets.indices.joinToString("") { idx ->
            """<Override PartName="/xl/worksheets/sheet${idx + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
        }
        val sheetTags = sheets.mapIndexed { idx, (name, _) ->
            """<sheet name="${name.xmlEscape()}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>"""
        }.joinToString("")
        val sheetRels = sheets.indices.joinToString("") { idx ->
            """<Relationship Id="rId${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${idx + 1}.xml"/>"""
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>$overrides</Types>"""
        val rootRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>"""
        val workbook = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>$sheetTags</sheets></workbook>"""
        val workbookRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$sheetRels<Relationship Id="rId99" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>"""
        val styles = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><fonts count="6"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font><font><b/><sz val="11"/><color rgb="FF166534"/><name val="Calibri"/></font><font><b/><sz val="11"/><color rgb="FF92400E"/><name val="Calibri"/></font><font><b/><sz val="11"/><color rgb="FF991B1B"/><name val="Calibri"/></font><font><b/><sz val="11"/><color rgb="FF5B21B6"/><name val="Calibri"/></font></fonts><fills count="7"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FF1E3A8A"/></patternFill></fill><fill><patternFill patternType="solid"><fgColor rgb="FFDCFCE7"/></patternFill></fill><fill><patternFill patternType="solid"><fgColor rgb="FFFEF3C7"/></patternFill></fill><fill><patternFill patternType="solid"><fgColor rgb="FFFEE2E2"/></patternFill></fill><fill><patternFill patternType="solid"><fgColor rgb="FFEDE9FE"/></patternFill></fill></fills><borders count="2"><border><left/><right/><top/><bottom/><diagonal/></border><border><left style="thin"><color rgb="FFD1D5DB"/></left><right style="thin"><color rgb="FFD1D5DB"/></right><top style="thin"><color rgb="FFD1D5DB"/></top><bottom style="thin"><color rgb="FFD1D5DB"/></bottom><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="7"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/><xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1"/><xf numFmtId="0" fontId="2" fillId="3" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/><xf numFmtId="0" fontId="3" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/><xf numFmtId="0" fontId="4" fillId="5" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/><xf numFmtId="0" fontId="5" fillId="6" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1"/></cellXfs></styleSheet>"""

        ZipOutputStream(FileOutputStream(file)).use { zip ->
            zip.addTextEntry("[Content_Types].xml", contentTypes)
            zip.addTextEntry("_rels/.rels", rootRels)
            zip.addTextEntry("xl/workbook.xml", workbook)
            zip.addTextEntry("xl/_rels/workbook.xml.rels", workbookRels)
            zip.addTextEntry("xl/styles.xml", styles)
            sheets.forEachIndexed { idx, (_, rows) ->
                zip.addTextEntry("xl/worksheets/sheet${idx + 1}.xml", buildExcelSheet(rows))
            }
        }
    }

    private fun ZipOutputStream.addTextEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun String.xmlEscape(): String = this
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;").replace("'", "&apos;")

    private fun wordParagraph(text: String, bold: Boolean = false, sizePt: Int = 11, hexColor: String = "111827"): String {
        val sz = sizePt * 2
        val bTag = if (bold) "<w:b/>" else ""
        return """<w:p><w:r><w:rPr>$bTag<w:color w:val="$hexColor"/><w:sz w:val="$sz"/></w:rPr><w:t xml:space="preserve">${text.xmlEscape()}</w:t></w:r></w:p>"""
    }

    private fun wordColoredTable(rows: List<List<Pair<String, String?>>>): String {
        val rowsXml = rows.mapIndexed { rIdx, cols ->
            val cellsXml = cols.joinToString("") { (text, bgHex) ->
                val shading = if (bgHex != null) """<w:shd w:val="clear" w:color="auto" w:fill="$bgHex"/>""" else ""
                val textColor = if (rIdx == 0) """<w:color w:val="FFFFFF"/><w:b/>""" else ""
                """<w:tc><w:tcPr>$shading</w:tcPr><w:p><w:r><w:rPr>$textColor<w:sz w:val="20"/></w:rPr><w:t xml:space="preserve">${text.xmlEscape()}</w:t></w:r></w:p></w:tc>"""
            }
            "<w:tr>$cellsXml</w:tr>"
        }.joinToString("")
        return """<w:tbl><w:tblPr><w:tblBorders><w:top w:val="single" w:sz="4" w:space="0" w:color="D1D5DB"/><w:left w:val="single" w:sz="4" w:space="0" w:color="D1D5DB"/><w:bottom w:val="single" w:sz="4" w:space="0" w:color="D1D5DB"/><w:right w:val="single" w:sz="4" w:space="0" w:color="D1D5DB"/><w:insideH w:val="single" w:sz="4" w:space="0" w:color="D1D5DB"/><w:insideV w:val="single" w:sz="4" w:space="0" w:color="D1D5DB"/></w:tblBorders></w:tblPr>$rowsXml</w:tbl>"""
    }

    private fun colName(indexZeroBased: Int): String {
        var i = indexZeroBased
        val sb = StringBuilder()
        while (i >= 0) { sb.append(('A' + (i % 26))); i = (i / 26) - 1 }
        return sb.reverse().toString()
    }

    private fun buildExcelSheet(rows: List<List<ExcelCell>>): String {
        val sheetData = rows.mapIndexed { rIdx, cols ->
            val rowNum = rIdx + 1
            val cells = cols.mapIndexed { cIdx, cell ->
                val ref = "${colName(cIdx)}$rowNum"
                when (val v = cell.value) {
                    is Number -> """<c r="$ref" t="n" s="${cell.styleIdx}"><v>${"%.2f".format(Locale.US, v.toDouble())}</v></c>"""
                    else -> """<c r="$ref" t="inlineStr" s="${cell.styleIdx}"><is><t>${v.toString().xmlEscape()}</t></is></c>"""
                }
            }.joinToString("")
            """<row r="$rowNum">$cells</row>"""
        }.joinToString("")
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>$sheetData</sheetData></worksheet>"""
    }
}