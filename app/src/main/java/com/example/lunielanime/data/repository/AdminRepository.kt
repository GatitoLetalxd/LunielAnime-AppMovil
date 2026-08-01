package com.example.lunielanime.data.repository

import com.example.lunielanime.data.network.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AdminRepository(private val apiService: ApiService) {

    suspend fun getStats(): Result<AdminStats> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getAdminStats()
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!.data)
            } else {
                Result.failure(Exception("Error al cargar estadísticas: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getUsers(
        page: Int,
        limit: Int,
        filter: String?,
        search: String?
    ): Result<UserListWrapper> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getAdminUsers(page, limit, filter, search)
            if (response.isSuccessful && response.body() != null) {
                Result.success(response.body()!!.data)
            } else {
                Result.failure(Exception("Error al listar usuarios: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createUser(request: CreateUserRequest): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.createAdminUser(request)
            if (response.isSuccessful) {
                Result.success(Unit)
            } else {
                Result.failure(Exception("Error al crear usuario: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun editUser(id: String, request: EditUserRequest): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.editAdminUser(id, request)
            if (response.isSuccessful) {
                Result.success(Unit)
            } else {
                Result.failure(Exception("Error al editar usuario: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun banUser(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.banAdminUser(id)
            if (response.isSuccessful) {
                Result.success(Unit)
            } else {
                Result.failure(Exception("Error al suspender usuario: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun unbanUser(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.unbanAdminUser(id)
            if (response.isSuccessful) {
                Result.success(Unit)
            } else {
                Result.failure(Exception("Error al reactivar usuario: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteUser(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.deleteAdminUser(id)
            if (response.isSuccessful) {
                Result.success(Unit)
            } else {
                Result.failure(Exception("Error al eliminar usuario: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
