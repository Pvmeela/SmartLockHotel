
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
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smartlock.hotel.data.model.Usuario
import com.smartlock.hotel.data.repository.AuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val Navy = Color(0xFF173B66)
private val Background = Color(0xFFF1F5F9)
private val Green = Color(0xFF15803D)
private val Red = Color(0xFFDC2626)
private val Muted = Color(0xFF64748B)

@Composable
fun CambiarPasswordScreen(
    auth: AuthRepository,
    usuario: Usuario,
    onPasswordChanged: (Usuario) -> Unit,
    onLogout: () -> Unit
) {

    val scope = rememberCoroutineScope()

    var passwordActual by remember {
        mutableStateOf("")
    }

    var nuevaPassword by remember {
        mutableStateOf("")
    }

    var confirmarPassword by remember {
        mutableStateOf("")
    }

    var mostrarActual by remember {
        mutableStateOf(false)
    }

    var mostrarNueva by remember {
        mutableStateOf(false)
    }

    var mostrarConfirmacion by remember {
        mutableStateOf(false)
    }

    var error by remember {
        mutableStateOf("")
    }

    var cargando by remember {
        mutableStateOf(false)
    }

    val requisitos = listOf(
        "Entre 12 y 128 caracteres" to
                (nuevaPassword.length in 12..128),

        "Una letra mayúscula" to
                nuevaPassword.any { it.isUpperCase() },

        "Una letra minúscula" to
                nuevaPassword.any { it.isLowerCase() },

        "Un número" to
                nuevaPassword.any { it.isDigit() },

        "Un carácter especial" to
                nuevaPassword.any {
                    !it.isLetterOrDigit() &&
                            !it.isWhitespace()
                },

        "Sin espacios" to
                (nuevaPassword.isNotEmpty() &&
                        nuevaPassword.none {
                            it.isWhitespace()
                        })
    )

    val requisitosCumplidos = requisitos.count {
        it.second
    }

    val passwordValida =
        requisitos.all { it.second }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {

        Spacer(Modifier.height(16.dp))

        Icon(
            Icons.Default.LockReset,
            contentDescription = null,
            tint = Navy,
            modifier = Modifier.size(76.dp)
        )

        Text(
            "Cambiar contraseña",
            color = Navy,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Text(
            usuario.correo,
            color = Muted,
            fontSize = 14.sp
        )

        Card(
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFFE0E7FF)
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {

            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.Top
            ) {

                Icon(
                    Icons.Default.Security,
                    contentDescription = null,
                    tint = Navy
                )

                Spacer(Modifier.width(12.dp))

                Text(
                    if (usuario.debeCambiarPassword)
                        "Por seguridad, debes establecer una nueva " +
                                "contraseña antes de continuar."
                    else
                        "Establece una contraseña segura para " +
                                "proteger tu cuenta.",
                    color = Navy,
                    fontSize = 13.sp
                )
            }
        }

        // CONTRASEÑA ACTUAL

        CampoPasswordSeguro(
            valor = passwordActual,
            onValueChange = {

                passwordActual = it
                error = ""
            },
            etiqueta = "Contraseña actual o temporal",
            visible = mostrarActual,
            onCambiarVisibilidad = {
                mostrarActual = !mostrarActual
            },
            habilitado = !cargando
        )

        // NUEVA CONTRASEÑA

        CampoPasswordSeguro(
            valor = nuevaPassword,
            onValueChange = {

                nuevaPassword = it
                error = ""
            },
            etiqueta = "Nueva contraseña",
            visible = mostrarNueva,
            onCambiarVisibilidad = {
                mostrarNueva = !mostrarNueva
            },
            habilitado = !cargando
        )

        // INDICADOR DE REQUISITOS

        Card(
            colors = CardDefaults.cardColors(
                containerColor = Color.White
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {

            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement =
                    Arrangement.spacedBy(8.dp)
            ) {

                Text(
                    "Requisitos de seguridad",
                    color = Navy,
                    fontWeight = FontWeight.Bold
                )

                LinearProgressIndicator(
                    progress = {
                        requisitosCumplidos /
                                requisitos.size.toFloat()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    color = if (passwordValida)
                        Green
                    else
                        Navy
                )

                Text(
                    "$requisitosCumplidos de " +
                            "${requisitos.size} requisitos cumplidos",
                    color = Muted,
                    fontSize = 12.sp
                )

                requisitos.forEach { requisito ->

                    Row(
                        verticalAlignment =
                            Alignment.CenterVertically
                    ) {

                        Icon(
                            if (requisito.second)
                                Icons.Default.CheckCircle
                            else
                                Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (requisito.second)
                                Green
                            else
                                Muted,
                            modifier = Modifier.size(18.dp)
                        )

                        Spacer(Modifier.width(10.dp))

                        Text(
                            requisito.first,
                            color = if (requisito.second)
                                Green
                            else
                                Muted,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // CONFIRMACIÓN

        CampoPasswordSeguro(
            valor = confirmarPassword,
            onValueChange = {

                confirmarPassword = it
                error = ""
            },
            etiqueta = "Confirmar nueva contraseña",
            visible = mostrarConfirmacion,
            onCambiarVisibilidad = {
                mostrarConfirmacion =
                    !mostrarConfirmacion
            },
            habilitado = !cargando
        )

        if (confirmarPassword.isNotEmpty()) {

            Text(
                if (nuevaPassword == confirmarPassword)
                    "Las contraseñas coinciden."
                else
                    "Las contraseñas no coinciden.",
                color = if (
                    nuevaPassword == confirmarPassword
                )
                    Green
                else
                    Red,
                fontSize = 13.sp
            )
        }

        if (error.isNotBlank()) {

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFFEE2E2)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {

                Text(
                    error,
                    color = Red,
                    modifier = Modifier.padding(16.dp),
                    fontSize = 13.sp
                )
            }
        }

        // GUARDAR CONTRASEÑA

        Button(
            onClick = {

                when {

                    passwordActual.isBlank() ||
                            nuevaPassword.isBlank() ||
                            confirmarPassword.isBlank() -> {

                        error =
                            "Debes completar todos los campos."
                    }

                    !passwordValida -> {

                        error =
                            "La contraseña no cumple los " +
                                    "requisitos de seguridad."
                    }

                    nuevaPassword != confirmarPassword -> {

                        error =
                            "Las contraseñas no coinciden."
                    }

                    passwordActual == nuevaPassword -> {

                        error =
                            "La nueva contraseña debe ser " +
                                    "diferente de la actual."
                    }

                    else -> {

                        cargando = true
                        error = ""

                        scope.launch {

                            val usuarioActualizado = try {

                                withContext(Dispatchers.IO) {

                                    val cambiado =
                                        auth.cambiarPassword(
                                            passwordActual,
                                            nuevaPassword
                                        )

                                    if (cambiado)
                                        auth.usuarioActual()
                                    else
                                        null
                                }

                            } catch (e: Exception) {
                                null
                            }

                            cargando = false

                            if (usuarioActualizado != null) {

                                passwordActual = ""
                                nuevaPassword = ""
                                confirmarPassword = ""

                                onPasswordChanged(
                                    usuarioActualizado
                                )

                            } else {

                                error =
                                    "No fue posible cambiar la " +
                                            "contraseña. Verifica " +
                                            "tu contraseña actual."
                            }
                        }
                    }
                }
            },
            enabled = !cargando,
            colors = ButtonDefaults.buttonColors(
                containerColor = Navy
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {

            if (cargando) {

                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = Color.White,
                    strokeWidth = 2.dp
                )

                Spacer(Modifier.width(10.dp))

            } else {

                Icon(
                    Icons.Default.Save,
                    contentDescription = null
                )

                Spacer(Modifier.width(10.dp))
            }

            Text(
                if (cargando)
                    "Guardando..."
                else
                    "Guardar nueva contraseña"
            )
        }

        OutlinedButton(
            onClick = {

                passwordActual = ""
                nuevaPassword = ""
                confirmarPassword = ""

                auth.cerrarSesion()
                onLogout()
            },
            enabled = !cargando,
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
            "SmartLock Hotel · Seguridad de acceso",
            color = Muted,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun CampoPasswordSeguro(
    valor: String,
    onValueChange: (String) -> Unit,
    etiqueta: String,
    visible: Boolean,
    onCambiarVisibilidad: () -> Unit,
    habilitado: Boolean
) {

    OutlinedTextField(
        value = valor,
        onValueChange = onValueChange,
        label = {
            Text(etiqueta)
        },
        leadingIcon = {

            Icon(
                Icons.Default.Lock,
                contentDescription = null
            )
        },
        trailingIcon = {

            IconButton(
                onClick = onCambiarVisibilidad
            ) {

                Icon(
                    if (visible)
                        Icons.Default.VisibilityOff
                    else
                        Icons.Default.Visibility,
                    contentDescription = if (visible)
                        "Ocultar contraseña"
                    else
                        "Mostrar contraseña"
                )
            }
        },
        visualTransformation = if (visible)
            VisualTransformation.None
        else
            PasswordVisualTransformation(),
        singleLine = true,
        enabled = habilitado,
        modifier = Modifier.fillMaxWidth()
    )
}
