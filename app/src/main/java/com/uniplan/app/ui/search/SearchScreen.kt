package com.uniplan.app.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.uniplan.app.domain.usecase.SearchResult

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onBack: () -> Unit,
    onNavigateToTask: (Long) -> Unit,
    onNavigateToNote: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    OutlinedTextField(
                        value = state.query,
                        onValueChange = { viewModel.updateQuery(it) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Tìm nhiệm vụ, ghi chú, môn học...") },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Quay lại")
                    }
                }
            )
        }
    ) { padding ->
        if (state.isSearching) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (state.results.isEmpty() && state.query.isNotBlank()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Không tìm thấy kết quả", style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val tasks = state.results.filterIsInstance<SearchResult.TaskResult>()
                val notes = state.results.filterIsInstance<SearchResult.NoteResult>()
                val subjects = state.results.filterIsInstance<SearchResult.SubjectResult>()

                if (tasks.isNotEmpty()) {
                    item { Text("Nhiệm vụ", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp)) }
                    items(tasks) { result ->
                        ListItem(
                            headlineContent = { Text(result.task.title) },
                            supportingContent = { Text(result.task.taskType.name) },
                            leadingContent = { Icon(Icons.Default.Task, contentDescription = null) },
                            modifier = Modifier.clickable { onNavigateToTask(result.task.id) }
                        )
                    }
                }

                if (notes.isNotEmpty()) {
                    item { Text("Ghi chú", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp)) }
                    items(notes) { result ->
                        ListItem(
                            headlineContent = { Text(result.note.title) },
                            supportingContent = { Text(result.note.content.take(60)) },
                            leadingContent = { Icon(Icons.Default.Note, contentDescription = null) },
                            modifier = Modifier.clickable { onNavigateToNote(result.note.id) }
                        )
                    }
                }

                if (subjects.isNotEmpty()) {
                    item { Text("Môn học", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp)) }
                    items(subjects) { result ->
                        ListItem(
                            headlineContent = { Text(result.subject.name) },
                            supportingContent = { result.subject.code?.let { Text(it) } },
                            leadingContent = { Icon(Icons.Default.Book, contentDescription = null) }
                        )
                    }
                }
            }
        }
    }
}
