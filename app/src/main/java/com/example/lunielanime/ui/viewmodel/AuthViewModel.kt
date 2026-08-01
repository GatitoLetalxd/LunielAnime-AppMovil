package com.example.lunielanime.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lunielanime.data.network.LoginRequest
import com.example.lunielanime.data.network.NetworkEventBus
import com.example.lunielanime.data.network.RetrofitClient
import com.example.lunielanime.data.network.UserResponse
import com.example.lunielanime.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class AuthViewModel(application: Application) : AndroidViewModel(application) {
    private val authRepository = AuthRepository.getInstance(application)
    private val apiService = RetrofitClient.getApiService()

    private val _user = MutableStateFlow<UserResponse?>(authRepository.getUser())
    val user: StateFlow<UserResponse?> = _user.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _isAuthenticated = MutableStateFlow(authRepository.hasSession())
    val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()

    private val _isExpired = MutableStateFlow(false)
    val isExpired: StateFlow<Boolean> = _isExpired.asStateFlow()

    init {
        viewModelScope.launch {
            NetworkEventBus.events.collect { event ->
                when (event) {
                    NetworkEventBus.Event.AccountExpired -> {
                        _isExpired.value = true
                    }
                    NetworkEventBus.Event.Unauthorized -> {
                        logoutLocal()
                    }
                }
            }
        }
        checkLocalExpiration()
    }

    private fun checkLocalExpiration() {
        val currentUser = _user.value
        if (currentUser != null && currentUser.role != "admin" && currentUser.expires_at != null) {
            try {
                val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val cleanDateStr = currentUser.expires_at.substring(0, 19)
                val date = format.parse(cleanDateStr)
                if (date != null && date.before(Date())) {
                    _isExpired.value = true
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            try {
                val response = apiService.login(LoginRequest(email.trim(), password))
                if (response.isSuccessful && response.body() != null) {
                    val authData = response.body()!!
                    if (authData.success && authData.accessToken != null && authData.user != null) {
                        authRepository.saveAccessToken(authData.accessToken)
                        authRepository.saveUser(authData.user)
                        _user.value = authData.user
                        _isAuthenticated.value = true
                        _isExpired.value = false
                        checkLocalExpiration()
                    } else {
                        _error.value = authData.message ?: "Credenciales inválidas"
                    }
                } else {
                    val errorBody = response.errorBody()?.string()
                    val message = try {
                        val json = org.json.JSONObject(errorBody ?: "")
                        json.optString("message", "Error al iniciar sesión")
                    } catch (e: Exception) {
                        "Error en el servidor: ${response.code()}"
                    }
                    _error.value = message
                    if (response.code() == 403) {
                        _isExpired.value = true
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("AuthViewModel", "Error al iniciar sesión", e)
                _error.value = "Error de conexión. Verifica tu internet: ${e.localizedMessage ?: e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            try {
                apiService.logout()
            } catch (e: Exception) {
                // Silently ignore network errors on logout
            } finally {
                logoutLocal()
            }
        }
    }

    fun logoutLocal() {
        authRepository.clearSession()
        _user.value = null
        _isAuthenticated.value = false
        _isExpired.value = false
        _error.value = null
    }

    fun getRemainingDaysText(): String {
        val currentUser = _user.value ?: return ""
        if (currentUser.role == "admin") return "Acceso Ilimitado (Admin)"
        val expiresAt = currentUser.expires_at ?: return "Acceso Ilimitado"
        return try {
            val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val date = format.parse(expiresAt.substring(0, 19)) ?: return "Expirado"
            val diffMs = date.time - System.currentTimeMillis()
            if (diffMs <= 0) return "Tu acceso ha expirado"
            val days = (diffMs / (1000 * 60 * 60 * 24)).toInt()
            if (days == 0) {
                val hours = (diffMs / (1000 * 60 * 60)).toInt()
                if (hours == 0) "Menos de 1 hora restante" else "$hours horas restantes"
            } else {
                "$days días restantes"
            }
        } catch (e: Exception) {
            "Acceso temporal"
        }
    }

    fun updateProfile(avatar: String, onResult: (Result<UserResponse>) -> Unit) {
        viewModelScope.launch {
            try {
                val response = apiService.updateProfile(com.example.lunielanime.data.network.ProfileUpdateRequest(avatar))
                if (response.isSuccessful && response.body() != null) {
                    val updatedUser = response.body()!!.user
                    authRepository.saveUser(updatedUser)
                    _user.value = updatedUser
                    onResult(Result.success(updatedUser))
                } else {
                    onResult(Result.failure(Exception("Error al actualizar perfil: ${response.code()}")))
                }
            } catch (e: Exception) {
                onResult(Result.failure(e))
            }
        }
    }

    fun changePassword(current: String, new: String, confirm: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            try {
                val response = apiService.changePassword(
                    com.example.lunielanime.data.network.PasswordRequest(current, new, confirm)
                )
                if (response.isSuccessful) {
                    onResult(Result.success(Unit))
                } else {
                    val errorBody = response.errorBody()?.string()
                    val message = try {
                        org.json.JSONObject(errorBody ?: "").optString("message", "Error al cambiar contraseña")
                    } catch (e: Exception) {
                        "Error: ${response.code()}"
                    }
                    onResult(Result.failure(Exception(message)))
                }
            } catch (e: Exception) {
                onResult(Result.failure(e))
            }
        }
    }
}
