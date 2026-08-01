package com.example.lunielanime.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lunielanime.data.network.UserResponse
import com.example.lunielanime.ui.theme.*
import com.example.lunielanime.ui.viewmodel.AdminViewModel
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.ui.draw.clip

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    adminViewModel: AdminViewModel,
    onBackClick: () -> Unit
) {
    val stats by adminViewModel.stats.collectAsState()
    val users by adminViewModel.users.collectAsState()
    val isLoading by adminViewModel.isLoading.collectAsState()
    val error by adminViewModel.error.collectAsState()

    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilterIndex by remember { mutableIntStateOf(0) }
    val filters = listOf("Todos", "Banned", "Admins")

    // Dialog flags
    var showCreateDialog by remember { mutableStateOf(false) }
    var selectedUserForEdit by remember { mutableStateOf<UserResponse?>(null) }
    var userToDelete by remember { mutableStateOf<UserResponse?>(null) }

    LaunchedEffect(Unit) {
        adminViewModel.loadStats()
        adminViewModel.loadUsers()
    }

    // Reload users when query or filter changes
    LaunchedEffect(searchQuery, selectedFilterIndex) {
        val filterVal = when (selectedFilterIndex) {
            1 -> "banned"
            2 -> "admin"
            else -> null
        }
        adminViewModel.loadUsers(
            filter = filterVal,
            search = if (searchQuery.isNotBlank()) searchQuery else null
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Panel de Control", fontWeight = FontWeight.Bold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Atrás", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = { showCreateDialog = true }) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Crear Usuario", tint = PrimaryCyan)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundDark)
            )
        },
        containerColor = BackgroundDark
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Stats Row Carousel
            stats?.let { s ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatCard(
                        title = "Usuarios",
                        value = s.total_users.toString(),
                        icon = Icons.Default.People,
                        color = PrimaryCyan,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Activos (Sem.)",
                        value = s.active_last_week.toString(),
                        icon = Icons.Default.TrendingUp,
                        color = Color.Green,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Suspendidos",
                        value = s.total_banned.toString(),
                        icon = Icons.Default.Block,
                        color = AccentRed,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Search Box
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Buscar usuario por nombre o email...", color = TextSecondary, fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AccentPurple,
                    unfocusedBorderColor = BorderColor,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedContainerColor = SurfaceDark,
                    unfocusedContainerColor = SurfaceDark
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )

            // Horizontal Filters
            TabRow(
                selectedTabIndex = selectedFilterIndex,
                containerColor = BackgroundDark,
                contentColor = AccentPurple,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedFilterIndex]),
                        color = AccentPurple
                    )
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            ) {
                filters.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedFilterIndex == index,
                        onClick = { selectedFilterIndex = index },
                        text = {
                            Text(
                                text = title,
                                fontSize = 13.sp,
                                fontWeight = if (selectedFilterIndex == index) FontWeight.Bold else FontWeight.Medium,
                                color = if (selectedFilterIndex == index) Color.White else TextSecondary
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Error display
            error?.let { err ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(AccentRed.copy(alpha = 0.15f))
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = err, color = AccentRed, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }

            // User List
            if (isLoading && users.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PrimaryCyan)
                }
            } else if (users.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("No se encontraron usuarios", color = TextSecondary)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(users) { user ->
                        UserRowItem(
                            user = user,
                            onClick = { selectedUserForEdit = user },
                            onBanToggle = {
                                adminViewModel.toggleBanUser(user) { res ->
                                    res.onSuccess {
                                        Toast.makeText(context, "Estado actualizado", Toast.LENGTH_SHORT).show()
                                    }.onFailure {
                                        Toast.makeText(context, "Error al suspender/reactivar", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            onDelete = { userToDelete = user }
                        )
                    }
                }
            }
        }
    }

    // DIÁLOGO CREAR USUARIO
    if (showCreateDialog) {
        var username by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var role by remember { mutableStateOf("user") }
        var durationDaysStr by remember { mutableStateOf("") }
        var createError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Nuevo Usuario", fontWeight = FontWeight.Bold, color = Color.White) },
            containerColor = SurfaceDark,
            confirmButton = {
                Button(
                    onClick = {
                        if (username.isBlank() || email.isBlank() || password.isBlank()) {
                            createError = "Todos los campos son requeridos"
                            return@Button
                        }
                        createError = null
                        val duration = durationDaysStr.toIntOrNull()
                        adminViewModel.createUser(username, email, password, role, duration) { res ->
                            res.onSuccess {
                                Toast.makeText(context, "Usuario creado", Toast.LENGTH_SHORT).show()
                                showCreateDialog = false
                            }.onFailure {
                                createError = it.message ?: "Error al crear"
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryCyan)
                ) {
                    Text("Guardar", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Cancelar", color = TextSecondary)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        placeholder = { Text("Username", color = TextMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        placeholder = { Text("Email", color = TextMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        placeholder = { Text("Contraseña", color = TextMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )
                    // Role Dropdown / Selector simple
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Rol:", color = Color.White, fontWeight = FontWeight.Medium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = role == "user", onClick = { role = "user" })
                            Text("User", color = TextSecondary)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = role == "admin", onClick = { role = "admin" })
                            Text("Admin", color = TextSecondary)
                        }
                    }
                    if (role == "user") {
                        OutlinedTextField(
                            value = durationDaysStr,
                            onValueChange = { durationDaysStr = it },
                            placeholder = { Text("Días de acceso (vacío = ilimitado)", color = TextMuted) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    createError?.let { err ->
                        Text(err, color = AccentRed, fontSize = 12.sp)
                    }
                }
            }
        )
    }

    // DIÁLOGO EDITAR USUARIO
    selectedUserForEdit?.let { user ->
        var username by remember { mutableStateOf(user.username) }
        var email by remember { mutableStateOf(user.email) }
        var role by remember { mutableStateOf(user.role) }
        var password by remember { mutableStateOf("") }
        var expiresAt by remember { mutableStateOf(user.expires_at ?: "") }
        var editError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { selectedUserForEdit = null },
            title = { Text("Editar Usuario", fontWeight = FontWeight.Bold, color = Color.White) },
            containerColor = SurfaceDark,
            confirmButton = {
                Button(
                    onClick = {
                        editError = null
                        val formattedExpires = if (expiresAt.isBlank()) null else expiresAt
                        adminViewModel.editUser(
                            id = user.id,
                            username = username,
                            email = email,
                            role = role,
                            password = if (password.isNotBlank()) password else null,
                            expiresAt = formattedExpires
                        ) { res ->
                            res.onSuccess {
                                Toast.makeText(context, "Usuario actualizado", Toast.LENGTH_SHORT).show()
                                selectedUserForEdit = null
                            }.onFailure {
                                editError = it.message ?: "Error al actualizar"
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentPurple)
                ) {
                    Text("Actualizar", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedUserForEdit = null }) {
                    Text("Cancelar", color = TextSecondary)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        placeholder = { Text("Username", color = TextMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        placeholder = { Text("Email", color = TextMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        placeholder = { Text("Nueva Contraseña (opcional)", color = TextMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Rol:", color = Color.White, fontWeight = FontWeight.Medium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = role == "user", onClick = { role = "user" })
                            Text("User", color = TextSecondary)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = role == "admin", onClick = { role = "admin" })
                            Text("Admin", color = TextSecondary)
                        }
                    }
                    OutlinedTextField(
                        value = expiresAt,
                        onValueChange = { expiresAt = it },
                        placeholder = { Text("Expiración (YYYY-MM-DD)", color = TextMuted) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White),
                        modifier = Modifier.fillMaxWidth()
                    )
                    editError?.let { err ->
                        Text(err, color = AccentRed, fontSize = 12.sp)
                    }
                }
            }
        )
    }

    // CONFIRMACIÓN ELIMINAR USUARIO
    userToDelete?.let { user ->
        AlertDialog(
            onDismissRequest = { userToDelete = null },
            title = { Text("Eliminar Usuario", fontWeight = FontWeight.Bold, color = Color.White) },
            text = { Text("¿Estás seguro de que deseas eliminar permanentemente a '${user.username}'? Esta acción no se puede deshacer.", color = TextSecondary) },
            containerColor = SurfaceDark,
            confirmButton = {
                Button(
                    onClick = {
                        adminViewModel.deleteUser(user.id) { res ->
                            res.onSuccess {
                                Toast.makeText(context, "Usuario eliminado", Toast.LENGTH_SHORT).show()
                                userToDelete = null
                            }.onFailure {
                                Toast.makeText(context, "Error al eliminar", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentRed)
                ) {
                    Text("Eliminar", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { userToDelete = null }) {
                    Text("Cancelar", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                Text(text = title, fontSize = 9.sp, color = TextMuted, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                color = Color.White
            )
        }
    }
}

@Composable
private fun UserRowItem(
    user: UserResponse,
    onClick: () -> Unit,
    onBanToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val isBanned = user.is_banned == true
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = user.username,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = user.role.uppercase(),
                        color = if (user.role == "admin") AccentPurple else TextSecondary,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .background(
                                if (user.role == "admin") AccentPurple.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.08f),
                                RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = user.email,
                    color = TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isBanned) "SUSPENDIDO" else "Expiración: ${user.expires_at?.take(10) ?: "Ilimitada"}",
                    color = if (isBanned) AccentRed else if (user.expires_at == null) Color.Green else TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(
                    onClick = onBanToggle,
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = if (isBanned) Color.Green else AccentRed
                    )
                ) {
                    Icon(
                        imageVector = if (isBanned) Icons.Default.CheckCircle else Icons.Default.Block,
                        contentDescription = "Baneo/Reactivar",
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    colors = IconButtonDefaults.iconButtonColors(contentColor = TertiaryAccent)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Eliminar",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
