package com.fieldix.app

import android.app.Activity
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

@Composable
fun ProjectsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val projects = ProjectStore.all(context)
    val activeId = ProjectStore.activeId(context)
    var creating by rememberSaveable { mutableStateOf(false) }
    var newName by rememberSaveable { mutableStateOf(projects.lastOrNull { it.id != ProjectStore.DEFAULT_ID }?.name ?: "") }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack) { Text(tr("بازگشت", "Back")) }
        Text(tr("پروژه‌ها", "Projects"), color = MineralGreen, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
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
                colors = CardDefaults.cardColors(containerColor = MenuCardSurface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = LightText, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (isActive) Text(tr("فعال", "Active"), color = MineralGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold)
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
                            (context as? Activity)?.recreate()
                        }
                    },
                    enabled = newName.isNotBlank()
                ) { Text(tr("ساخت و انتخاب", "Create and select")) }
                TextButton(onClick = { creating = false; newName = "" }) { Text(tr("انصراف", "Cancel")) }
            }
        }
    }
}
