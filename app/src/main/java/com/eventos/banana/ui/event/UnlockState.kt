package com.eventos.banana.ui.event

sealed class UnlockState {
    object Idle : UnlockState()
    object LoadingAd : UnlockState()
    data class Progress(val watched: Int, val required: Int = 2) : UnlockState()
    object Unlocked : UnlockState()
    object AlreadyMaxed : UnlockState()
    data class Error(val message: String) : UnlockState()
}
