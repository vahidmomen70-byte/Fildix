package com.fieldix.app

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fieldix.app.data.ProjectStore
import com.fieldix.app.data.FieldixDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ProjectsScreen(onBack: () -> Unit, startCreating: Boolean = false) {
    val context = LocalContext.current
    var projects by remember { mutableStateOf(ProjectStore.all(context)) }
    val activeId = ProjectStore.activeId(context)
    val scope = rememberCoroutineScope()
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val deleteProject = projects.firstOrNull { it.id == deleteId && it.id != ProjectStore.DEFAULT_ID }
    var creating by rememberSaveable { mutableStateOf(startCreating) }
    var newName by rememberSaveable { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FieldworkReliefIcon(ReliefMark.MAP, Modifier.size(30.dp), surface = pal().navy)
            Text(tr("پروژه‌ها", "Projects"), color = LightText, fontSize = 24.sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = onBack, shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, pal().secondary.copy(alpha = 0.28f))) {
                Text(tr("بازگشت", "Back"), color = LightText)
            }
        }
        Text(
            tr("هر پروژه اطلاعات جدا دارد و شماره‌ی نقاط آن از ۱ شروع می‌شود. با انتخاب یک پروژه، برنامه روی اطلاعات همان پروژه باز می‌شود.",
               "Each project has its own data, and its point numbers start from 1. Selecting a project opens the app with that project's data."),
            color = SubtleText, fontSize = 13.sp
        )
        projects.forEach { project ->
            val isActive = project.id == activeId
            val label = if (project.id == ProjectStore.DEFAULT_ID) tr("پروژه‌ی اصلی", "Main project") else project.name
            Card(
                onClick = {
                    if (!isActive) {
                        ProjectStore.setActive(context, project.id)
                        (context as? Activity)?.recreate()
                    }
                },
                colors = CardDefaults.cardColors(containerColor = if (isActive) MenuCardSurface else pal().card),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, if (isActive) MineralGreen.copy(alpha = 0.35f) else pal().secondary.copy(alpha = 0.16f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(label, color = LightText, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (isActive) {
                        Surface(color = MineralGreen.copy(alpha = 0.12f), shape = RoundedCornerShape(9.dp)) {
                            Text(tr("فعال", "Active"), color = MineralGreen, fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                        }
                    }
                    if (project.id != ProjectStore.DEFAULT_ID) {
                        TextButton(
                            onClick = { deleteId = project.id },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) { Text(tr("حذف", "Delete")) }
                    }
                }
            }
        }
        if (!creating) {
            Button(onClick = { creating = true }, modifier = Modifier.fillMaxWidth()) {
                Text(tr("پروژه‌ی جدید", "New project"))
            }
        } else {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text(tr("نام پروژه", "Project name")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (newName.isNotBlank()) {
                            ProjectStore.create(context, newName)
                            creating = false
                            newName = ""
                            (context as? Activity)?.recreate()
                        }
                    },
                    enabled = newName.isNotBlank()
                ) { Text(tr("ساخت و انتخاب", "Create and select")) }
                TextButton(onClick = { creating = false; newName = "" }) { Text(tr("انصراف", "Cancel")) }
            }
        }
    }

    if (deleteProject != null) {
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text(tr("حذف پروژه", "Delete project")) },
            text = {
                Text(
                    tr(
                        "پروژه «${deleteProject.name}» و تمام نقاط و اطلاعات برداشت آن برای همیشه حذف می‌شوند. فایل‌های Excel ذخیره‌شده حذف نمی‌شوند.",
                        "Project \"${deleteProject.name}\" and all of its recorded points and field data will be permanently deleted. Exported Excel files will be kept."
                    ) + if (deleteProject.id == activeId) {
                        "\n\n" + tr("پروژه‌ی اصلی فعال خواهد شد.", "The main project will become active.")
                    } else ""
                )
            },
            confirmButton = {
                TextButton(
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        val wasActive = deleteProject.id == activeId
                        if (ProjectStore.delete(context, deleteProject.id)) {
                            deleteId = null
                            projects = ProjectStore.all(context)
                            if (wasActive) {
                                // Recreate first so the old database's observers are disposed.
                                (context as? Activity)?.recreate()
                            } else {
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        FieldixDatabase.cleanupDeletedProjects(context)
                                    }
                                }
                            }
                        } else {
                            deleteId = null
                        }
                    }
                ) { Text(tr("حذف پروژه", "Delete project")) }
            },
            dismissButton = {
                TextButton(onClick = { deleteId = null }) { Text(tr("انصراف", "Cancel")) }
            }
        )
    }
}
