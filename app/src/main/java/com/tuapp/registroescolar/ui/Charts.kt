package com.tuapp.registroescolar.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tuapp.registroescolar.data.*

@Composable
fun GroupScaleDistributionChart(
    groupWithStudents: GroupWithStudents,
    modifier: Modifier = Modifier
) {
    val total = groupWithStudents.students.size
    if (total == 0) {
        Box(modifier.fillMaxWidth().height(90.dp), contentAlignment = Alignment.Center) {
            Text("Agrega alumnos para ver la distribuciÃ³n por escala")
        }
        return
    }
    val counts = groupWithStudents.levelCounts()

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("DistribuciÃ³n por Escala de ValoraciÃ³n ($total alumnos)", fontWeight = FontWeight.Bold)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .clip(RoundedCornerShape(11.dp))
        ) {
            ValuationLevel.entries.forEach { lvl ->
                val count = counts[lvl] ?: 0
                if (count > 0) {
                    Box(
                        Modifier
                            .weight(count.toFloat() / total)
                            .fillMaxHeight()
                            .background(StatusColors.forValuationLevel(lvl).borderColor)
                    )
                }
            }
        }

        ValuationLevel.entries.forEach { lvl ->
            val count = counts[lvl] ?: 0
            val pct = (count * 100f) / total
            val style = StatusColors.forValuationLevel(lvl)
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(lvl.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = style.contentColor)
                    Text("$count (${"%.0f".format(pct)}%)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(3.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.LightGray.copy(alpha = 0.3f))
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth((count.toFloat() / total).coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .background(style.borderColor)
                    )
                }
            }
        }
    }
}

@Composable
fun GradesBarChart(
    assignments: List<AssignmentEntity>,
    scale: ValuationScale,
    modifier: Modifier = Modifier
) {
    if (assignments.isEmpty()) {
        Box(modifier = modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
            Text("Sin actividades registradas para graficar", style = MaterialTheme.typography.bodyMedium)
        }
        return
    }

    val recent = assignments.takeLast(8)
    val trendColor = Color(0xFF1E3A8A)

    Column(modifier = modifier) {
        Text("Calificaciones Recientes (Escala 0 - ${scale.scaleMax.toInt()})", fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .padding(top = 8.dp, bottom = 4.dp)
        ) {
            val maxGrade = scale.scaleMax.coerceAtLeast(1f)
            val chartHeight = size.height - 20f
            val slotWidth = size.width / recent.size
            val barWidth = (slotWidth * 0.52f).coerceAtMost(52f)

            val passRatio = (scale.passingGrade / maxGrade).coerceIn(0f, 1f)
            val passY = chartHeight * (1f - passRatio)
            drawLine(
                color = StatusColors.RedMain.copy(alpha = 0.55f),
                start = Offset(0f, passY),
                end = Offset(size.width, passY),
                strokeWidth = 3f
            )

            val linePath = Path()
            recent.forEachIndexed { index, item ->
                val normalized = (item.grade.coerceIn(0f, maxGrade)) / maxGrade
                val barHeight = (chartHeight * normalized).coerceAtLeast(8f)
                val left = index * slotWidth + (slotWidth - barWidth) / 2f
                val top = chartHeight - barHeight

                drawRoundRect(
                    color = StatusColors.forScore(item.grade, scale),
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(10f, 10f)
                )

                val centerX = left + barWidth / 2f
                if (index == 0) linePath.moveTo(centerX, top) else linePath.lineTo(centerX, top)
                drawCircle(color = trendColor, radius = 6f, center = Offset(centerX, top))
            }

            if (recent.size > 1) {
                drawPath(path = linePath, color = trendColor, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            recent.forEach {
                Text(
                    text = it.grade.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusColors.forScore(it.grade, scale),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun AttendanceDonutChart(
    attendanceList: List<AttendanceEntity>,
    modifier: Modifier = Modifier
) {
    if (attendanceList.isEmpty()) {
        Box(modifier = modifier.fillMaxWidth().height(110.dp), contentAlignment = Alignment.Center) {
            Text("Sin registros de asistencia", style = MaterialTheme.typography.bodyMedium)
        }
        return
    }

    val counts = AttendanceStatus.entries.associateWith { st -> attendanceList.count { it.status == st } }
    val total = attendanceList.size.toFloat()

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        Canvas(modifier = Modifier.size(120.dp)) {
            var startAngle = -90f
            counts.forEach { (status, count) ->
                if (count > 0) {
                    val sweep = (count / total) * 360f
                    drawArc(
                        color = StatusColors.forAttendance(status).borderColor,
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        style = Stroke(width = 25f, cap = StrokeCap.Butt)
                    )
                    startAngle += sweep
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            counts.forEach { (status, count) ->
                val st = StatusColors.forAttendance(status)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(st.borderColor, CircleShape))
                    Spacer(Modifier.width(6.dp))
                    Text("${status.label}: $count", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}