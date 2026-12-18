
package com.smartlock.hotel.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartlock.hotel.data.model.Usuario
import com.smartlock.hotel.data.model.RolUsuario
import com.smartlock.hotel.data.repository.AuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Navy = Color(0xFF173B66)
private val Background = Color(0xFFF1F5F9)
private val Green = Color(0xFF15803D)
private val Red = Color(0xFFDC2626)
private val Orange = Color(0xFFD97706)
private val Muted = Color(0xFF64748B)

@Composable
fun AdminScreen(
    auth: AuthRepository,
    administrador: Usuario,
    onLogout: () -> Unit
) {

    val scope = rememberCoroutineScope()

    var usuarios by remember {
        mutableStateOf<List<Usuario>>(emptyList())
    }

    var aviso by remember {
        mutableStateOf("")
    }

    var error by remember {
        mutableStateOf(false)
    }

    var ocupado by remember {
        mutableStateOf(false)
    }

    var usuarioSeleccionado by remember {
        mutableStateOf<Usuario?>(null)
    }

    var usuarioDesbloqueo by remember {
        mutableStateOf<Usuario?>(null)
    }

    var nuevaPassword by remember {
        mutableStateOf("")
    }

    var confirmarPassword by remember {
        mutableStateOf("")
    }

    var errorPassword by remember {
        mutableStateOf("")
    }

    fun actualizarUsuarios() {
        scope.launch {
            try {
                usuarios = withContext(Dispatchers.IO) {
                    auth.obtenerUsuarios()
                }
            } catch (e: Exception) {
                aviso = "No fue posible cargar los usuarios."
                error = true
            }
        }
    }

    LaunchedEffect(Unit) {
        actualizarUsuarios()
    }

    val bloqueados = usuarios.count {
        it.bloqueado
    }

    val solicitudes = usuarios.count {
        it.solicitudRecuperacion
    }

    val activos = usuarios.count {
        !it.bloqueado
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {

        Text(
            "SMARTLOCK HOTEL",
            color = Navy,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )

        Text(
            "Panel de administración",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = Navy
        )

        Text(
            "Gestión de usuarios y seguridad",
            color = Muted
        )

        Card(
            colors = CardDefaults.cardColors(
                containerColor = Navy
            ),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {

            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {

                Icon(
                    Icons.Default.AdminPanelSettings,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(48.dp)
                )

                Text(
                    administrador.nombre,
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    administrador.correo,
                    color = Color.White.copy(alpha = 0.8f)
                )

                Text(
                    "Rol: Administrador",
                    color = Color(0xFFBBF7D0)
                )
            }
        }

        // INDICADORES

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            IndicadorAdmin(
                titulo = "Usuarios",
                cantidad = usuarios.size,
                color = Navy,
                fondo = Color(0xFFE0E7FF),
                modifier = Modifier.weight(1f)
            )

            IndicadorAdmin(
                titulo = "Activos",
                cantidad = activos,
                color = Green,
                fondo = Color(0xFFDCFCE7),
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            IndicadorAdmin(
                titulo = "Bloqueados",
                cantidad = bloqueados,
                color = Red,
                fondo = Color(0xFFFEE2E2),
                modifier = Modifier.weight(1f)
            )

            IndicadorAdmin(
                titulo = "Solicitudes",
                cantidad = solicitudes,
                color = Orange,
                fondo = Color(0xFFFFEDD5),
                modifier = Modifier.weight(1f)
            )
        }

        if (aviso.isNotBlank()) {

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (error)
                        Color(0xFFFEE2E2)
                    else
                        Color(0xFFDCFCE7)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {

                Text(
                    aviso,
                    color = if (error) Red else Green,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Text(
                "Usuarios registrados",
                color = Navy,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )

            IconButton(
                onClick = { actualizarUsuarios() },
                enabled = !ocupado
            ) {

                Icon(
                    Icons.Default.Refresh,
                    contentDescription = "Actualizar",
                    tint = Navy
                )
            }
        }

        if (
            usuarios.any { it.id == administrador.id } &&
            usuarios.count {
                it.rol == RolUsuario.ADMINISTRADOR
            } < 2
        ) {
            CrearAdministradorRespaldo(
                auth = auth,
                onCreated = {
                    aviso = "Administrador de respaldo creado correctamente."
                    error = false
                    actualizarUsuarios()
                }
            )
        }

        usuarios.forEach { usuario ->

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp)
            ) {

                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        Icon(
                            if (
                                usuario.rol ==
                                RolUsuario.ADMINISTRADOR
                            )
                                Icons.Default.AdminPanelSettings
                            else
                                Icons.Default.Person,
                            contentDescription = null,
                            tint = Navy,
                            modifier = Modifier.size(36.dp)
                        )

                        Spacer(Modifier.width(12.dp))

                        Column {

                            Text(
                                usuario.nombre,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = Navy
                            )

                            Text(
                                usuario.correo,
                                color = Muted,
                                fontSize = 13.sp
                            )
                        }
                    }

                    HorizontalDivider()

                    Text(
                        "Rol: " + if (
                            usuario.rol ==
                            RolUsuario.ADMINISTRADOR
                        )
                            "Administrador"
                        else
                            "Huésped"
                    )

                    if (usuario.habitacion.isNotBlank()) {

                        Text(
                            "Habitación: ${usuario.habitacion}"
                        )
                    }

                    Text(
                        if (usuario.bloqueado)
                            "Estado: Cuenta bloqueada"
                        else
                            "Estado: Cuenta habilitada",
                        color = if (usuario.bloqueado)
                            Red
                        else
                            Green,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "Intentos fallidos: " +
                                "${usuario.intentosFallidos}/3",
                        color = Muted
                    )

                    if (usuario.solicitudRecuperacion) {

                        Text(
                            "Solicitud de recuperación pendiente",
                            color = Orange,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (usuario.debeCambiarPassword) {

                        Text(
                            "Cambio de contraseña pendiente",
                            color = Orange,
                            fontSize = 13.sp
                        )
                    }

                    if (usuario.id != administrador.id) {

                        if (usuario.bloqueado) {

                            Button(
                                onClick = {
                                    usuarioDesbloqueo = usuario
                                },
                                enabled = !ocupado,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Green
                                )
                            ) {

                                Icon(
                                    Icons.Default.LockOpen,
                                    contentDescription = null
                                )

                                Spacer(Modifier.width(8.dp))

                                Text("Desbloquear cuenta")
                            }
                        }

                        OutlinedButton(
                            onClick = {

                                usuarioSeleccionado = usuario
                                nuevaPassword = ""
                                confirmarPassword = ""
                                errorPassword = ""
                            },
                            enabled = !ocupado,
                            modifier = Modifier.fillMaxWidth()
                        ) {

                            Icon(
                                Icons.Default.Key,
                                contentDescription = null
                            )

                            Spacer(Modifier.width(8.dp))

                            Text("Restablecer contraseña")
                        }
                    }
                }
            }
        }

        OutlinedButton(
            onClick = {

                auth.cerrarSesion()
                onLogout()
            },
            enabled = !ocupado,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {

            Icon(
                Icons.Default.ExitToApp,
                contentDescription = null
            )

            Spacer(Modifier.width(10.dp))

            Text("Cerrar sesión")
        }

        Text(
            "SmartLock Hotel v1.0",
            color = Muted,
            fontSize = 12.sp
        )
    }

    // CONFIRMACIÓN DE DESBLOQUEO

    usuarioDesbloqueo?.let { usuario ->

        AlertDialog(
            onDismissRequest = {
                if (!ocupado) {
                    usuarioDesbloqueo = null
                }
            },
            title = {
                Text("Desbloquear cuenta")
            },
            text = {

                Text(
                    "¿Deseas habilitar nuevamente la cuenta " +
                            "de ${usuario.nombre}?"
                )
            },
            confirmButton = {

                Button(
                    enabled = !ocupado,
                    onClick = {

                        ocupado = true

                        scope.launch {

                            val resultado = try {

                                withContext(Dispatchers.IO) {
                                    auth.desbloquearUsuario(
                                        usuario.id
                                    )
                                }

                            } catch (e: Exception) {
                                false
                            }

                            ocupado = false
                            error = !resultado

                            aviso = if (resultado)
                                "Cuenta desbloqueada correctamente."
                            else
                                "No fue posible desbloquear la cuenta."

                            usuarioDesbloqueo = null
                            actualizarUsuarios()
                        }
                    }
                ) {

                    Text(
                        if (ocupado)
                            "Procesando..."
                        else
                            "Confirmar"
                    )
                }
            },
            dismissButton = {

                TextButton(
                    enabled = !ocupado,
                    onClick = {
                        usuarioDesbloqueo = null
                    }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    // RESTABLECIMIENTO DE CONTRASEÑA

    usuarioSeleccionado?.let { usuario ->

        AlertDialog(
            onDismissRequest = {

                if (!ocupado) {
                    usuarioSeleccionado = null
                }
            },
            title = {
                Text("Restablecer contraseña")
            },
            text = {

                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    Text(usuario.correo)

                    Text(
                        "El usuario deberá cambiar la contraseña " +
                                "en su próximo inicio de sesión.",
                        color = Muted,
                        fontSize = 13.sp
                    )

                    OutlinedTextField(
                        value = nuevaPassword,
                        onValueChange = {

                            nuevaPassword = it
                            errorPassword = ""
                        },
                        label = {
                            Text("Contraseña temporal")
                        },
                        visualTransformation =
                            PasswordVisualTransformation(),
                        singleLine = true,
                        enabled = !ocupado,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = confirmarPassword,
                        onValueChange = {

                            confirmarPassword = it
                            errorPassword = ""
                        },
                        label = {
                            Text("Confirmar contraseña")
                        },
                        visualTransformation =
                            PasswordVisualTransformation(),
                        singleLine = true,
                        enabled = !ocupado,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        "Mínimo 12 caracteres, mayúscula, " +
                                "minúscula, número y símbolo.",
                        color = Muted,
                        fontSize = 12.sp
                    )

                    if (errorPassword.isNotBlank()) {

                        Text(
                            errorPassword,
                            color = Red,
                            fontSize = 13.sp
                        )
                    }
                }
            },
            confirmButton = {

                Button(
                    enabled = !ocupado,
                    onClick = {

                        val errores =
                            auth.validarPassword(nuevaPassword)

                        when {

                            errores.isNotEmpty() -> {

                                errorPassword =
                                    errores.joinToString("\n")
                            }

                            nuevaPassword != confirmarPassword -> {

                                errorPassword =
                                    "Las contraseñas no coinciden."
                            }

                            else -> {

                                ocupado = true

                                scope.launch {

                                    val resultado = try {

                                        withContext(Dispatchers.IO) {

                                            auth.restablecerPassword(
                                                usuario.id,
                                                nuevaPassword
                                            )
                                        }

                                    } catch (e: Exception) {
                                        false
                                    }

                                    ocupado = false

                                    if (resultado) {

                                        aviso =
                                            "Contraseña restablecida correctamente."

                                        error = false
                                        nuevaPassword = ""
                                        confirmarPassword = ""
                                        usuarioSeleccionado = null

                                        actualizarUsuarios()

                                    } else {

                                        errorPassword =
                                            "No fue posible restablecer la contraseña."
                                    }
                                }
                            }
                        }
                    }
                ) {

                    Text(
                        if (ocupado)
                            "Procesando..."
                        else
                            "Guardar"
                    )
                }
            },
            dismissButton = {

                TextButton(
                    enabled = !ocupado,
                    onClick = {

                        nuevaPassword = ""
                        confirmarPassword = ""
                        usuarioSeleccionado = null
                    }
                ) {

                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun IndicadorAdmin(
    titulo: String,
    cantidad: Int,
    color: Color,
    fondo: Color,
    modifier: Modifier = Modifier
) {

    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(
            containerColor = fondo
        ),
        shape = RoundedCornerShape(16.dp)
    ) {

        Column(
            modifier = Modifier.padding(16.dp)
        ) {

            Text(
                titulo,
                color = color,
                fontSize = 13.sp
            )

            Text(
                cantidad.toString(),
                color = color,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun CrearAdministradorRespaldo(
    auth: AuthRepository,
    onCreated: () -> Unit
) {
    val scope = rememberCoroutineScope()

    var mostrar by remember { mutableStateOf(false) }
    var nombre by remember {
        mutableStateOf("Administrador de respaldo")
    }
    var correo by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmar by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var cargando by remember { mutableStateOf(false) }

    Button(
        onClick = {
            mostrar = true
            error = ""
        },
        modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(
            containerColor = Navy
        )
    ) {
        Icon(
            Icons.Default.PersonAdd,
            contentDescription = null
        )

        Spacer(Modifier.width(8.dp))

        Text("Crear administrador de respaldo")
    }

    if (mostrar) {
        AlertDialog(
            onDismissRequest = {
                if (!cargando) {
                    mostrar = false
                    password = ""
                    confirmar = ""
                }
            },
            title = {
                Text("Administrador de respaldo")
            },
            text = {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement =
                        Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "Esta cuenta podrá desbloquear usuarios y " +
                        "restablecer contraseñas.",
                        color = Muted
                    )

                    OutlinedTextField(
                        value = nombre,
                        onValueChange = { nombre = it },
                        label = { Text("Nombre") },
                        singleLine = true,
                        enabled = !cargando
                    )

                    OutlinedTextField(
                        value = correo,
                        onValueChange = { correo = it },
                        label = { Text("Correo electrónico") },
                        singleLine = true,
                        enabled = !cargando
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Contraseña temporal") },
                        visualTransformation =
                            PasswordVisualTransformation(),
                        singleLine = true,
                        enabled = !cargando
                    )

                    OutlinedTextField(
                        value = confirmar,
                        onValueChange = { confirmar = it },
                        label = { Text("Confirmar contraseña") },
                        visualTransformation =
                            PasswordVisualTransformation(),
                        singleLine = true,
                        enabled = !cargando
                    )

                    Text(
                        "Mínimo 12 caracteres, mayúscula, " +
                        "minúscula, número y símbolo.",
                        color = Muted,
                        fontSize = 12.sp
                    )

                    if (error.isNotBlank()) {
                        Text(error, color = Red)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !cargando,
                    onClick = {

                        val errores =
                            auth.validarPassword(password)

                        when {
                            nombre.isBlank() ||
                            correo.isBlank() -> {
                                error = "Completa todos los campos."
                            }

                            errores.isNotEmpty() -> {
                                error = errores.joinToString("\n")
                            }

                            password != confirmar -> {
                                error = "Las contraseñas no coinciden."
                            }

                            else -> {
                                cargando = true

                                scope.launch {
                                    val creado = try {
                                        withContext(Dispatchers.IO) {
                                            auth.crearAdministradorRespaldo(
                                                nombre,
                                                correo,
                                                password
                                            )
                                        }
                                    } catch (e: Exception) {
                                        false
                                    }

                                    cargando = false

                                    if (creado) {
                                        mostrar = false
                                        password = ""
                                        confirmar = ""
                                        correo = ""
                                        onCreated()
                                    } else {
                                        error =
                                            "No fue posible crear la cuenta. " +
                                            "Verifica el correo y los datos."
                                    }
                                }
                            }
                        }
                    }
                ) {
                    Text(
                        if (cargando)
                            "Guardando..."
                        else
                            "Crear cuenta"
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !cargando,
                    onClick = {
                        mostrar = false
                        password = ""
                        confirmar = ""
                    }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
}
