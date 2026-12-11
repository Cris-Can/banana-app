package com.eventos.banana.ui.event

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eventos.banana.data.repository.EventRepository
import com.eventos.banana.data.repository.UserRepository
import com.eventos.banana.domain.model.Event
import com.eventos.banana.domain.model.EventType
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel

data class EditEventFormState(
    val title: String = "",
    val description: String = "",
    val eventType: EventType = EventType.OTRO,
    val maxParticipants: String = "",
    val startAt: Long? = null,
    val endAt: Long? = null,
    val isPublic: Boolean = false,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val error: String? = null
) {
    val isValid: Boolean
        get() = title.isNotBlank()
}

sealed class EditEventAction {
    data object Saved : EditEventAction()
    data class Error(val message: String) : EditEventAction()
}

@HiltViewModel(assistedFactory = EditEventViewModel.Factory::class)
class EditEventViewModel @AssistedInject constructor(
    @Assisted private val eventId: String,
    private val repository: EventRepository
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(eventId: String): EditEventViewModel
    }

    private val _formState = MutableStateFlow(EditEventFormState())
    val formState: StateFlow<EditEventFormState> = _formState

    private val _action = MutableSharedFlow<EditEventAction>()
    val action: SharedFlow<EditEventAction> = _action.asSharedFlow()

    init {
        loadEvent()
    }

    private fun loadEvent() {
        viewModelScope.launch {
            val result = repository.getEventById(eventId)
            result.fold(
                onSuccess = { event ->
                    _formState.value = EditEventFormState(
                        title = event.title,
                        description = event.description,
                        eventType = event.eventType,
                        maxParticipants = event.maxParticipants.toString(),
                        startAt = event.startAt,
                        endAt = event.endAt,
                        isPublic = event.isPublic,
                        isLoading = false
                    )
                },
                onFailure = { e ->
                    _formState.value = _formState.value.copy(
                        isLoading = false,
                        error = e.message ?: "Error al cargar evento"
                    )
                }
            )
        }
    }

    fun updateTitle(value: String) {
        _formState.value = _formState.value.copy(title = value)
    }

    fun updateDescription(value: String) {
        _formState.value = _formState.value.copy(description = value)
    }

    fun updateEventType(value: EventType) {
        _formState.value = _formState.value.copy(eventType = value)
    }

    fun updateMaxParticipants(value: String) {
        _formState.value = _formState.value.copy(maxParticipants = value)
    }

    fun updateStartAt(value: Long?) {
        _formState.value = _formState.value.copy(startAt = value)
    }

    fun updateEndAt(value: Long?) {
        _formState.value = _formState.value.copy(endAt = value)
    }

    fun updateIsPublic(value: Boolean) {
        _formState.value = _formState.value.copy(isPublic = value)
    }

    fun save() {
        val state = _formState.value
        if (!state.isValid) {
            _formState.value = state.copy(error = "El t\u00edtulo no puede estar vac\u00edo")
            return
        }
        _formState.value = state.copy(isSaving = true, error = null)

        viewModelScope.launch {
            val updates = mutableMapOf<String, Any>()
            updates["title"] = state.title
            updates["description"] = state.description
            updates["eventType"] = state.eventType.name
            updates["maxParticipants"] = state.maxParticipants.toIntOrNull() ?: 0
            if (state.startAt != null) updates["startAt"] = state.startAt
            if (state.endAt != null) updates["endAt"] = state.endAt
            updates["isPublic"] = state.isPublic

            val result = repository.updateEvent(eventId, updates)
            result.fold(
                onSuccess = {
                    _formState.value = _formState.value.copy(isSaving = false)
                    _action.emit(EditEventAction.Saved)
                },
                onFailure = { e ->
                    _formState.value = _formState.value.copy(
                        isSaving = false,
                        error = e.message ?: "Error al guardar cambios"
                    )
                    _action.emit(EditEventAction.Error(e.message ?: "Error al guardar cambios"))
                }
            )
        }
    }
}
