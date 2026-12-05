package com.example.bookingapp.auth

import androidx.lifecycle.*
import com.example.bookingapp.repository.AuthRepository
import kotlinx.coroutines.launch

class AuthViewModel : ViewModel() {

    private val repo = AuthRepository()

    sealed class AuthState {
        object Idle    : AuthState()
        object Loading : AuthState()
        data class Success(val role: String) : AuthState()
        data class Error(val message: String) : AuthState()
    }

    private val _state = MutableLiveData<AuthState>(AuthState.Idle)
    val state: LiveData<AuthState> = _state

    fun login(email: String, password: String) {
        if (!validate(email, password)) return
        _state.value = AuthState.Loading
        viewModelScope.launch {
            val result = repo.login(email, password)
            if (result.isSuccess) {
                val uid  = result.getOrNull()!!.uid
                val role = repo.getUserRole(uid)
                _state.value = AuthState.Success(role)
            } else {
                _state.value = AuthState.Error(
                    parseError(result.exceptionOrNull()?.message)
                )
            }
        }
    }

    fun register(
        name: String,
        email: String,
        password: String,
        role: String,
        phone: String = "",
        bizName: String = ""
    ) {
        if (name.isBlank()) { _state.value = AuthState.Error("Введите имя"); return }
        if (!validate(email, password)) return
        if (role == "admin" && bizName.isBlank()) {
            _state.value = AuthState.Error("Введите название бизнеса"); return
        }
        _state.value = AuthState.Loading
        viewModelScope.launch {
            val result = repo.register(name, email, password, role, phone, bizName)
            if (result.isSuccess) {
                _state.value = AuthState.Success(role)
            } else {
                _state.value = AuthState.Error(
                    parseError(result.exceptionOrNull()?.message)
                )
            }
        }
    }

    private fun validate(email: String, password: String): Boolean {
        return when {
            email.isBlank()      -> { _state.value = AuthState.Error("Введите email");        false }
            !email.contains("@") -> { _state.value = AuthState.Error("Неверный формат email"); false }
            password.length < 6  -> { _state.value = AuthState.Error("Минимум 6 символов");   false }
            else                  -> true
        }
    }

    private fun parseError(msg: String?): String = when {
        msg == null                          -> "Неизвестная ошибка"
        msg.contains("email already in use") -> "Email уже используется"
        msg.contains("wrong password")      -> "Неверный пароль"
        msg.contains("no user record")      -> "Пользователь не найден"
        msg.contains("network error")       -> "Проверьте интернет"
        msg.contains("blocked")             -> "Слишком много попыток. Попробуйте позже"
        else                                  -> "Ошибка: $msg"
    }

    fun resetState() { _state.value = AuthState.Idle }
}