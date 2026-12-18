package com.tuapp.registroescolar

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tuapp.registroescolar.ui.*
import com.tuapp.registroescolar.viewmodel.SchoolViewModel
import kotlin.system.exitProcess

sealed interface Screen {
    data object Groups : Screen
    data class GroupDetail(val groupId: Long) : Screen
    data class StudentDetail(val studentId: Long, val groupId: Long) : Screen
    data class GroupAttendance(val groupId: Long) : Screen
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("crash_prefs", MODE_PRIVATE)
        val crashLog = intent.getStringExtra("crash_log") ?: prefs.getString("last_crash", null)
        if (crashLog != null) {
            prefs.edit().remove("last_crash").apply()
            showCrashScreen(crashLog)
            return
        }

        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            val text = Log.getStackTraceString(throwable)
            prefs.edit().putString("last_crash", text).commit()
            val i = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                putExtra("crash_log", text)
            }
            startActivity(i)
            android.os.Process.killProcess(android.os.Process.myPid())
            exitProcess(1)
        }

        setContent {
            MaterialTheme {
                val context = LocalContext.current
                val viewModel: SchoolViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer {
                            SchoolViewModel(application)
                        }
                    }
                )
                var currentScreen by remember { mutableStateOf<Screen>(Screen.Groups) }

                LaunchedEffect(Unit) {
                    viewModel.toastMessage.collect { msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    }
                }

                when (val s = currentScreen) {
                    is Screen.Groups -> GroupsScreen(
                        viewModel = viewModel,
                        onSelectGroup = { gId -> currentScreen = Screen.GroupDetail(gId) },
                        onOpenRollCall = { gId -> currentScreen = Screen.GroupAttendance(gId) }
                    )
                    is Screen.GroupDetail -> GroupDetailScreen(
                        groupId = s.groupId,
                        viewModel = viewModel,
                        onBack = { currentScreen = Screen.Groups },
                        onSelectStudent = { stId -> currentScreen = Screen.StudentDetail(stId, s.groupId) },
                        onOpenRollCall = { currentScreen = Screen.GroupAttendance(s.groupId) }
                    )
                    is Screen.StudentDetail -> StudentDetailScreen(
                        studentId = s.studentId,
                        groupId = s.groupId,
                        viewModel = viewModel,
                        onBack = { currentScreen = Screen.GroupDetail(s.groupId) }
                    )
                    is Screen.GroupAttendance -> GroupAttendanceScreen(
                        groupId = s.groupId,
                        viewModel = viewModel,
                        onBack = { currentScreen = Screen.GroupDetail(s.groupId) }
                    )
                }
            }
        }
    }

    private fun showCrashScreen(logText: String) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 60, 40, 40)
            setBackgroundColor(Color.WHITE)
        }
        val title = TextView(this).apply {
            text = "Se detecto un error interno:"
            textSize = 18f
            setTextColor(Color.RED)
        }
        val copyBtn = Button(this).apply {
            text = "Copiar detalle del error"
            setOnClickListener {
                val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Error", logText))
                Toast.makeText(this@MainActivity, "Error copiado", Toast.LENGTH_SHORT).show()
            }
        }
        val retryBtn = Button(this).apply {
            text = "Reintentar abrir"
            setOnClickListener {
                startActivity(Intent(this@MainActivity, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                })
            }
        }
        val scroll = ScrollView(this)
        val body = TextView(this).apply {
            text = logText
            textSize = 12f
            setTextColor(Color.DKGRAY)
        }
        scroll.addView(body)
        layout.addView(title)
        layout.addView(copyBtn)
        layout.addView(retryBtn)
        layout.addView(scroll)
        setContentView(layout)
    }
}