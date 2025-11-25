package com.example.composegrades.ui.screens

import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Date

data class Event(
    val id: String = "",
    val organizerId: String = "",
    val title: String = "",
    val description: String = "",
    val location: String = "",
    val dateTime: String = "",
    val dateMillis: Long = System.currentTimeMillis()
)

data class LoginState(
    val email: String = "",
    val password: String = "",
    val error: String? = null,
    val loading: Boolean = false
)

data class EventsState(
    val items: List<Event> = emptyList(),
    val current: Event = Event(),
    val error: String? = null
)

data class Rsvp(
    val id: String = "",
    val userId: String = "",
    val status: String = "going"
)

data class Comment(
    val id: String = "",
    val userId: String = "",
    val text: String = "",
    val rating: Int = 5,
    val createdAt: Long = System.currentTimeMillis()
)

data class EventDetailState(
    val event: Event? = null,
    val isGoing: Boolean = false,
    val attendeesCount: Int = 0,
    val comments: List<Comment> = emptyList(),
    val avgRating: Double = 0.0,
    val newComment: String = "",
    val newRating: Int = 5,
    val error: String? = null
)

suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnCompleteListener { task ->
        if (task.isSuccessful) cont.resume(task.result) {}
        else cont.resumeWithException(task.exception ?: RuntimeException("Task failed"))
    }
}

class AuthRepository {
    private val auth = Firebase.auth

    fun currentUid(): String? = auth.currentUser?.uid

    fun currentEmail(): String? = auth.currentUser?.email

    suspend fun signInEmail(email: String, pass: String) {
        auth.signInWithEmailAndPassword(email, pass).await()
    }

    suspend fun registerEmail(email: String, pass: String) {
        auth.createUserWithEmailAndPassword(email, pass).await()
    }

    fun signOut() {
        auth.signOut()
    }

    fun buildGoogleIntent(activity: ComponentActivity): android.content.Intent {
        val clientId = activity.getString(com.example.composegrades.R.string.default_web_client_id)
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(clientId)
            .requestEmail()
            .build()
        val client = GoogleSignIn.getClient(activity, gso)
        return client.signInIntent
    }

    suspend fun signInWithGoogle(idToken: String) {
        val cred = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(cred).await()
    }
}

class EventRepository {
    private val db = Firebase.firestore
    private val col = db.collection("events")

    fun observeEvents() = callbackFlow<List<Event>> {
        val reg = col
            .orderBy("dateMillis")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().map { it.toEvent() }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeEvent(eventId: String) = callbackFlow<Event?> {
        val reg = col.document(eventId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(null)
                    return@addSnapshotListener
                }
                if (snap != null && snap.exists()) {
                    trySend(snap.toEvent())
                } else {
                    trySend(null)
                }
            }
        awaitClose { reg.remove() }
    }

    suspend fun upsert(e: Event, organizerId: String) {
        if (e.id.isBlank()) {
            col.add(e.copy(organizerId = organizerId)).await()
        } else {
            col.document(e.id).set(e.copy(organizerId = organizerId)).await()
        }
    }

    suspend fun delete(id: String) {
        col.document(id).delete().await()
    }
}

class ParticipationRepository {
    private val db = Firebase.firestore

    private fun rsvpCol(eventId: String) =
        db.collection("events").document(eventId).collection("rsvps")

    private fun commentsCol(eventId: String) =
        db.collection("events").document(eventId).collection("comments")

    fun observeRsvps(eventId: String) = callbackFlow<List<Rsvp>> {
        val reg = rsvpCol(eventId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().map { it.toRsvp() }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeComments(eventId: String) = callbackFlow<List<Comment>> {
        val reg = commentsCol(eventId)
            .orderBy("createdAt")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().map { it.toComment() }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun toggleRsvp(eventId: String, userId: String) {
        val col = rsvpCol(eventId)
        val existing = col.whereEqualTo("userId", userId).get().await()
        if (!existing.isEmpty) {
            for (doc in existing.documents) {
                col.document(doc.id).delete().await()
            }
        } else {
            col.add(Rsvp(userId = userId, status = "going")).await()
        }
    }

    suspend fun addComment(
        eventId: String,
        userId: String,
        text: String,
        rating: Int
    ) {
        val comment = Comment(
            userId = userId,
            text = text,
            rating = rating.coerceIn(1, 5),
            createdAt = System.currentTimeMillis()
        )
        commentsCol(eventId).add(comment).await()
    }
}

private fun DocumentSnapshot.toEvent(): Event =
    Event(
        id = id,
        organizerId = getString("organizerId") ?: "",
        title = getString("title") ?: "",
        description = getString("description") ?: "",
        location = getString("location") ?: "",
        dateTime = getString("dateTime") ?: "",
        dateMillis = getLong("dateMillis") ?: 0L
    )

private fun DocumentSnapshot.toRsvp(): Rsvp =
    Rsvp(
        id = id,
        userId = getString("userId") ?: "",
        status = getString("status") ?: "going"
    )

private fun DocumentSnapshot.toComment(): Comment =
    Comment(
        id = id,
        userId = getString("userId") ?: "",
        text = getString("text") ?: "",
        rating = (getLong("rating") ?: 5L).toInt(),
        createdAt = getLong("createdAt") ?: 0L
    )

class LoginVM : ViewModel() {
    private val repo = AuthRepository()
    var state by mutableStateOf(LoginState())
        private set

    fun onEmailChange(v: String) {
        state = state.copy(email = v, error = null)
    }

    fun onPasswordChange(v: String) {
        state = state.copy(password = v, error = null)
    }

    fun registerWithEmail(onSuccess: () -> Unit, onError: (Throwable) -> Unit) =
        viewModelScope.launch {
            try {
                state = state.copy(loading = true)
                repo.registerEmail(state.email, state.password)
                onSuccess()
            } catch (t: Throwable) {
                state = state.copy(error = t.message)
                onError(t)
            } finally {
                state = state.copy(loading = false)
            }
        }

    fun loginWithEmail(onSuccess: () -> Unit, onError: (Throwable) -> Unit) =
        viewModelScope.launch {
            try {
                state = state.copy(loading = true)
                repo.signInEmail(state.email, state.password)
                onSuccess()
            } catch (t: Throwable) {
                state = state.copy(error = t.message)
                onError(t)
            } finally {
                state = state.copy(loading = false)
            }
        }

    fun loginWithGoogle(callback: (Boolean) -> Unit) {
        pendingGoogleCallback = callback
        pendingGoogleLaunch?.invoke()
    }

    private var pendingGoogleCallback: ((Boolean) -> Unit)? = null
    var pendingGoogleLaunch: (() -> Unit)? = null

    fun handleGoogleResult(resultCode: Int, data: android.content.Intent?) {
        if (resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            try {
                val account: GoogleSignInAccount = task.getResult(ApiException::class.java)
                val token = account.idToken ?: ""
                viewModelScope.launch {
                    try {
                        repo.signInWithGoogle(token)
                        pendingGoogleCallback?.invoke(true)
                    } catch (_: Throwable) {
                        pendingGoogleCallback?.invoke(false)
                    }
                }
            } catch (_: Exception) {
                pendingGoogleCallback?.invoke(false)
            }
        } else {
            pendingGoogleCallback?.invoke(false)
        }
    }
}

class EventsVM : ViewModel() {
    private val auth = AuthRepository()
    private val repo = EventRepository()

    val userEmail: String? = auth.currentEmail()

    var state by mutableStateOf(EventsState())
        private set

    init {
        observeEvents()
    }

    private fun observeEvents() {
        viewModelScope.launch {
            repo.observeEvents().collectLatest { list ->
                state = state.copy(items = list, error = null)
            }
        }
    }

    fun onCurrentChange(
        title: String? = null,
        description: String? = null,
        location: String? = null,
        dateTime: String? = null
    ) {
        val cur = state.current
        state = state.copy(
            current = cur.copy(
                title = title ?: cur.title,
                description = description ?: cur.description,
                location = location ?: cur.location,
                dateTime = dateTime ?: cur.dateTime
            )
        )
    }

    private fun parseDateTime(text: String): Long {
        return try {
            val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            val date: Date? = fmt.parse(text)
            date?.time ?: System.currentTimeMillis()
        } catch (_: Exception) {
            System.currentTimeMillis()
        }
    }

    fun startAdd() {
        state = state.copy(current = Event())
    }

    fun startEdit(e: Event) {
        state = state.copy(current = e)
    }

    fun saveCurrent() {
        val organizerId = auth.currentUid() ?: run {
            state = state.copy(error = "Debes iniciar sesión para crear eventos.")
            return
        }
        val e = state.current
        if (e.title.isBlank() || e.location.isBlank() || e.dateTime.isBlank()) {
            state = state.copy(error = "Completa título, lugar y fecha/hora.")
            return
        }
        val millis = parseDateTime(e.dateTime)
        val withDate = e.copy(dateMillis = millis)

        viewModelScope.launch {
            try {
                repo.upsert(withDate, organizerId)
                state = state.copy(current = Event(), error = null)
            } catch (t: Throwable) {
                state = state.copy(error = t.message)
            }
        }
    }

    fun deleteEvent(e: Event) {
        viewModelScope.launch {
            try {
                repo.delete(e.id)
            } catch (t: Throwable) {
                state = state.copy(error = t.message)
            }
        }
    }

    fun logout() {
        auth.signOut()
    }
}

class EventDetailVM(
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val auth = AuthRepository()
    private val eventRepo = EventRepository()
    private val participationRepo = ParticipationRepository()

    private val eventId: String = savedStateHandle["eventId"] ?: ""

    var state by mutableStateOf(EventDetailState())
        private set

    init {
        if (eventId.isNotBlank()) {
            observeEvent()
            observeRsvps()
            observeComments()
        }
    }

    private fun observeEvent() {
        viewModelScope.launch {
            eventRepo.observeEvent(eventId).collectLatest { ev ->
                state = state.copy(event = ev)
            }
        }
    }

    private fun observeRsvps() {
        viewModelScope.launch {
            val uid = auth.currentUid()
            participationRepo.observeRsvps(eventId).collectLatest { list ->
                val going = list.filter { it.status == "going" }
                val isGoing = uid != null && going.any { it.userId == uid }
                state = state.copy(
                    attendeesCount = going.size,
                    isGoing = isGoing
                )
            }
        }
    }

    private fun observeComments() {
        viewModelScope.launch {
            participationRepo.observeComments(eventId).collectLatest { list ->
                val avg = if (list.isNotEmpty()) {
                    list.map { it.rating }.average()
                } else {
                    0.0
                }
                state = state.copy(
                    comments = list,
                    avgRating = avg
                )
            }
        }
    }

    fun toggleRsvp() {
        val uid = auth.currentUid() ?: run {
            state = state.copy(error = "Debes iniciar sesión para confirmar asistencia.")
            return
        }
        viewModelScope.launch {
            try {
                participationRepo.toggleRsvp(eventId, uid)
                state = state.copy(error = null)
            } catch (t: Throwable) {
                state = state.copy(error = t.message)
            }
        }
    }

    fun onCommentChange(text: String) {
        state = state.copy(newComment = text, error = null)
    }

    fun onRatingChange(value: Int) {
        state = state.copy(newRating = value.coerceIn(1, 5))
    }

    fun sendComment() {
        val uid = auth.currentUid() ?: run {
            state = state.copy(error = "Debes iniciar sesión para comentar.")
            return
        }
        if (state.newComment.isBlank()) {
            state = state.copy(error = "Escribe un comentario.")
            return
        }
        viewModelScope.launch {
            try {
                participationRepo.addComment(
                    eventId = eventId,
                    userId = uid,
                    text = state.newComment,
                    rating = state.newRating
                )
                state = state.copy(
                    newComment = "",
                    newRating = 5,
                    error = null
                )
            } catch (t: Throwable) {
                state = state.copy(error = t.message)
            }
        }
    }
}
