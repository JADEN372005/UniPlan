package com.uniplan.app.ui.notes

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteFormScreen(
    viewModel: NoteFormViewModel,
    noteId: Long,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(noteId) { viewModel.loadNote(noteId) }
    LaunchedEffect(state.saved) { if (state.saved) onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.isEditing) "Sửa ghi chú" else "Thêm ghi chú") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.save() }) {
                        Icon(Icons.Default.Save, contentDescription = "Lưu")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = state.title,
                onValueChange = { viewModel.updateTitle(it) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Tiêu đề") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )

            if (state.subjects.isNotEmpty()) {
                var expanded by remember { mutableStateOf(false) }
                val selectedSubject = state.subjects.find { it.id == state.subjectId }

                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = selectedSubject?.name ?: "Không gắn môn",
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier.fillMaxWidth().menuAnchor(),
                        label = { Text("Môn học") },
                        shape = RoundedCornerShape(16.dp)
                    )
                    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(text = { Text("Không gắn môn") }, onClick = {
                            viewModel.updateSubjectId(null); expanded = false
                        })
                        state.subjects.forEach { subject ->
                            DropdownMenuItem(text = { Text(subject.name) }, onClick = {
                                viewModel.updateSubjectId(subject.id); expanded = false
                            })
                        }
                    }
                }
            }

            // Simple markdown toolbar
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = { viewModel.updateContent(state.content + "\n# ") },
                    label = { Text("# Tiêu đề") }
                )
                AssistChip(
                    onClick = { viewModel.updateContent(state.content + "\n- [ ] ") },
                    label = { Text("Checklist") }
                )
                AssistChip(
                    onClick = { viewModel.updateContent(state.content + "**chữ đậm**") },
                    label = { Text("B Đậm") }
                )
            }

            OutlinedTextField(
                value = state.content,
                onValueChange = { viewModel.updateContent(it) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 300.dp),
                label = { Text("Nội dung (hỗ trợ Markdown: # Tiêu đề, - [ ] Checklist, **đậm**)") },
                shape = RoundedCornerShape(16.dp)
            )
        }
    }
}
