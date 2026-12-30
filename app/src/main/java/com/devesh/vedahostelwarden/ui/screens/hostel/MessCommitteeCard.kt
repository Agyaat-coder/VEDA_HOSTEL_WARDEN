package com.devesh.vedahostelwarden.ui.screens.hostel

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.devesh.vedahostelwarden.data.model.Student
import com.devesh.vedahostelwarden.data.model.ActivationStatus
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.CancellationException

@Composable
internal fun MessCommitteeCard(hostelId: String, students: List<Student>) {
    if (hostelId.isBlank()) return
    val ref = remember(hostelId) { FirebaseFirestore.getInstance().collection("hostels")
        .document(hostelId).collection("messCommittee").document("editor") }
    val scope = rememberCoroutineScope()
    var assignedId by remember(ref) { mutableStateOf("") }
    var ready by remember(ref) { mutableStateOf(false) }
    var error by remember(ref) { mutableStateOf("") }
    var busy by remember(ref) { mutableStateOf(false) }
    var picking by remember(ref) { mutableStateOf(false) }
    var search by remember(ref) { mutableStateOf("") }
    DisposableEffect(ref) {
        val listener = ref.addSnapshotListener(com.google.firebase.firestore.MetadataChanges.INCLUDE) { snapshot, failure ->
            if (failure != null) {
                ready = false
                error = "Unable to load the assignment."
            } else if (snapshot != null && !snapshot.metadata.isFromCache && !snapshot.metadata.hasPendingWrites()) {
                assignedId = snapshot.getString("studentId").orEmpty()
                ready = true
            }
        }
        onDispose { listener.remove() }
    }
    val eligible = students.filter {
        it.hostelId == hostelId && it.activated && it.activationStatus == ActivationStatus.ACTIVE &&
            !it.studentUid.isNullOrBlank()
    }.sortedBy { it.fullName.lowercase() }
    fun change(student: Student?) {
        busy = true
        error = ""
        scope.launch {
            try {
                FirebaseFirestore.getInstance().runTransaction { tx ->
                    if (student == null) tx.delete(ref)
                    else tx.set(ref, mapOf("studentId" to student.studentId, "studentUid" to student.studentUid.orEmpty()))
                }.await()
                picking = false
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = "Could not update the assignment. Check your connection and try again." }
            finally { busy = false }
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Mess committee", style = MaterialTheme.typography.titleMedium)
            Text(if (!ready) "Checking assignment…" else if (assignedId.isBlank()) "No student editor assigned"
                else eligible.find { it.studentId == assignedId }?.fullName ?: "Assigned student (check roster)")
            Text("One student can manage the weekly menu. You retain full control.",
                style = MaterialTheme.typography.bodySmall)
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = ready && !busy, onClick = { search = ""; picking = true }) {
                    Text(if (assignedId.isBlank()) "Assign student" else "Replace")
                }
                if (assignedId.isNotBlank()) OutlinedButton(enabled = ready && !busy, onClick = { change(null) }) { Text("Revoke") }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
    if (picking) AlertDialog(
        onDismissRequest = { if (!busy) picking = false },
        title = { Text("Select mess committee member") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(search, { search = it }, label = { Text("Search name or room") }, singleLine = true)
                val matches = eligible.filter { it.fullName.contains(search, true) || it.roomNumber.contains(search, true) }
                if (matches.isEmpty()) Text("No matching active students.")
                LazyColumn(Modifier.heightIn(max = 300.dp)) {
                    items(matches, key = { it.studentId }) { student ->
                        TextButton(enabled = !busy, onClick = { change(student) }, modifier = Modifier.fillMaxWidth()) {
                            Text("${student.fullName} · Room ${student.roomNumber}")
                        }
                    }
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(enabled = !busy, onClick = { picking = false }) { Text("Cancel") } }
    )
}
