package com.tuapp.registroescolar.ui

import androidx.compose.ui.graphics.Color
import com.tuapp.registroescolar.data.*

data class SemanticStyle(
    val containerColor: Color,
    val contentColor: Color,
    val borderColor: Color,
    val label: String
)

object StatusColors {
    val GreenBg = Color(0xFFDCFCE7)
    val GreenText = Color(0xFF166534)
    val GreenMain = Color(0xFF16A34A)

    val AmberBg = Color(0xFFFEF3C7)
    val AmberText = Color(0xFF92400E)
    val AmberMain = Color(0xFFD97706)

    val RedBg = Color(0xFFFEE2E2)
    val RedText = Color(0xFF991B1B)
    val RedMain = Color(0xFFDC2626)

    val BlueBg = Color(0xFFDBEAFE)
    val BlueText = Color(0xFF1E40AF)
    val BlueMain = Color(0xFF2563EB)

    val PurpleBg = Color(0xFFEDE9FE)
    val PurpleText = Color(0xFF5B21B6)
    val PurpleMain = Color(0xFF7C3AED)

    val GroupPalette = listOf("#1E3A8A", "#0F766E", "#7C3AED", "#B45309", "#BE123C", "#0369A1")

    fun parseHex(hex: String): Color = runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(BlueMain)

    fun forValuationLevel(level: ValuationLevel): SemanticStyle = when (level) {
        ValuationLevel.NIVEL_IV -> SemanticStyle(PurpleBg, PurpleText, PurpleMain, level.label)
        ValuationLevel.NIVEL_III -> SemanticStyle(GreenBg, GreenText, GreenMain, level.label)
        ValuationLevel.NIVEL_II -> SemanticStyle(AmberBg, AmberText, AmberMain, level.label)
        ValuationLevel.NIVEL_I -> SemanticStyle(RedBg, RedText, RedMain, level.label)
    }

    fun forAssignment(status: AssignmentStatus): SemanticStyle = when (status) {
        AssignmentStatus.ENTREGADO -> SemanticStyle(GreenBg, GreenText, GreenMain, status.label)
        AssignmentStatus.TARDE -> SemanticStyle(AmberBg, AmberText, AmberMain, status.label)
        AssignmentStatus.PENDIENTE -> SemanticStyle(RedBg, RedText, RedMain, status.label)
    }

    fun forAttendance(status: AttendanceStatus): SemanticStyle = when (status) {
        AttendanceStatus.PRESENTE -> SemanticStyle(GreenBg, GreenText, GreenMain, status.label)
        AttendanceStatus.RETARDO -> SemanticStyle(AmberBg, AmberText, AmberMain, status.label)
        AttendanceStatus.FALTA -> SemanticStyle(RedBg, RedText, RedMain, status.label)
        AttendanceStatus.JUSTIFICADO -> SemanticStyle(BlueBg, BlueText, BlueMain, status.label)
    }

    fun forScore(score: Float, scale: ValuationScale): Color {
        val ratio = if (scale.scaleMax > 0f) score / scale.scaleMax else 0f
        return when {
            score < scale.passingGrade -> RedMain
            ratio >= 0.92f -> PurpleMain
            ratio >= 0.78f -> GreenMain
            else -> AmberMain
        }
    }
}