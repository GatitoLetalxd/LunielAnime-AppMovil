package com.example.lunielanime.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lunielanime.data.network.CreateUserRequest
import com.example.lunielanime.data.network.EditUserRequest
import com.example.lunielanime.data.network.RetrofitClient
import com.example.lunielanime.data.network.UserResponse
import com.example.lunielanime.data.network.AdminStats
import com.example.lunielanime.data.repository.AdminRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AdminViewModel(application: Application) : AndroidViewModel(application) {
    private val adminRepository = AdminRepository(RetrofitClient.getApiService())

    private val _stats = MutableStateFlow<AdminStats?>(null)
    val stats: StateFlow<AdminStats?> = _stats.asStateFlow()

    private val _users = MutableStateFlow<List<UserResponse>>(emptyList())
    val users: StateFlow<List<UserResponse>> = _users.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    fun loadStats() {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            adminRepository.getStats()
                .onSuccess {
                    _stats.value = it
                }
                .onFailure {
                    _error.value = it.message ?: "Error al cargar estadísticas"
                }
            _isLoading.value = false
        }
    }

    fun loadUsers(page: Int = 1, limit: Int = 50, filter: String? = null, search: String? = null) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            adminRepository.getUsers(page, limit, filter, search)
                .onSuccess {
                    _users.value = it.users
                }
                .onFailure {
                    _error.value = it.message ?: "Error al listar usuarios"
                }
            _isLoading.value = false
        }
    }

    fun createUser(username: String, email: String, password: String, role: String, durationDays: Int?, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            val req = CreateUserRequest(username, email, password, role, durationDays)
            adminRepository.createUser(req)
                .onSuccess {
                    loadUsers() // Refrescar lista de usuarios
                    loadStats() // Refrescar estadísticas
                    onResult(Result.success(Unit))
                }
                .onFailure {
                    _error.value = it.message
                    onResult(Result.failure(it))
                }
            _isLoading.value = false
        }
    }

    fun editUser(id: String, username: String?, email: String?, role: String?, password: String?, expiresAt: String?, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            val req = EditUserRequest(username, email, role, password, expiresAt)
            adminRepository.editUser(id, req)
                .onSuccess {
                    loadUsers()
                    onResult(Result.success(Unit))
                }
                .onFailure {
                    _error.value = it.message
                    onResult(Result.failure(it))
                }
            _isLoading.value = false
        }
    }

    fun toggleBanUser(user: UserResponse, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            val result = if (user.is_banned == true) {
                adminRepository.unbanUser(user.id)
            } else {
                adminRepository.banUser(user.id)
            }
            result
                .onSuccess {
                    loadUsers()
                    onResult(Result.success(Unit))
                }
                .onFailure {
                    _error.value = it.message
                    onResult(Result.failure(it))
                }
            _isLoading.value = false
        }
    }

    fun deleteUser(id: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            adminRepository.deleteUser(id)
                .onSuccess {
                    loadUsers()
                    loadStats()
                    onResult(Result.success(Unit))
                }
                .onFailure {
                    _error.value = it.message
                    onResult(Result.failure(it))
                }
            _isLoading.value = false
        }
    }
}
