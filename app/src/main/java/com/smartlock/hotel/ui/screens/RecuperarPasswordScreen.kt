
package com.smartlock.hotel.ui.screens

import android.util.Patterns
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
fun RecuperarPasswordScreen(
    auth: AuthRepository,
    onVolver: () -> Unit
) {

    val scope = rememberCoroutineScope()

    var correo by remember {
        mutableStateOf("")
    }

    var error by remember {
        mutableStateOf("")
    }

    var cargando by remember {
        mutableStateOf(false)
    }

    var solicitudEnviada by remember {
        mutableStateOf(false)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Icon(
            imageVector = if (solicitudEnviada)
                Icons.Default.CheckCircle
            else
                Icons.Default.LockReset,
            contentDescription = null,
            tint = if (solicitudEnviada)
                Green
            else
                Navy,
            modifier = Modifier.size(80.dp)
        )

        Spacer(Modifier.height(24.dp))

        Text(
            text = if (solicitudEnviada)
                "Solicitud registrada"
            else
                "Recuperar contraseña",
            color = Navy,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = if (solicitudEnviada)
                "Si el correo corresponde a una cuenta registrada, " +
                        "el administrador podrá gestionar tu solicitud."
            else
                "Ingresa tu correo electrónico para solicitar " +
                        "el restablecimiento de tu contraseña.",
            color = Muted,
            textAlign = TextAlign.Center,
            fontSize = 14.sp
        )

        Spacer(Modifier.height(28.dp))

        if (!solicitudEnviada) {

            OutlinedTextField(
                value = correo,
                onValueChange = {

                    correo = it
                    error = ""
                },
                label = {
                    Text("Correo electrónico")
                },
                leadingIcon = {

                    Icon(
                        Icons.Default.Email,
                        contentDescription = null
                    )
                },
                singleLine = true,
                enabled = !cargando,
                isError = error.isNotBlank(),
                supportingText = {

                    if (error.isNotBlank()) {

                        Text(
                            error,
                            color = Red
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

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
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = Navy
                    )

                    Spacer(Modifier.width(12.dp))

                    Text(
                        "Por seguridad, solamente el administrador " +
                                "puede restablecer contraseñas y " +
                                "desbloquear cuentas.",
                        color = Navy,
                        fontSize = 13.sp
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = {

                    val correoIngresado = correo.trim()

                    when {

                        correoIngresado.isBlank() -> {

                            error =
                                "Ingresa tu correo electrónico."
                        }

                        !Patterns.EMAIL_ADDRESS
                            .matcher(correoIngresado)
                            .matches() -> {

                            error =
                                "Ingresa un correo electrónico válido."
                        }

                        else -> {

                            cargando = true
                            error = ""

                            scope.launch {

                                val resultado = try {

                                    withContext(Dispatchers.IO) {

                                        auth.solicitarRecuperacion(
                                            correoIngresado
                                        )
                                    }

                                } catch (e: Exception) {
                                    false
                                }

                                cargando = false

                                if (resultado) {

                                    solicitudEnviada = true
                                    correo = ""

                                } else {

                                    error =
                                        "No fue posible registrar la solicitud. " +
                                                "Intenta nuevamente."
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
                    .height(54.dp)
            ) {

                if (cargando) {

                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )

                    Spacer(Modifier.width(10.dp))
                }

                Text(
                    if (cargando)
                        "Procesando..."
                    else
                        "Solicitar recuperación"
                )
            }

        } else {

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFDCFCE7)
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {

                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement =
                        Arrangement.spacedBy(10.dp)
                ) {

                    Text(
                        "Solicitud procesada",
                        color = Green,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "Contacta al administrador del hotel " +
                                "para continuar con la recuperación.",
                        color = Green,
                        fontSize = 14.sp
                    )

                    Text(
                        "Si tu cuenta está bloqueada, deberá " +
                                "ser habilitada por el administrador.",
                        color = Green,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        OutlinedButton(
            onClick = onVolver,
            enabled = !cargando,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {

            Icon(
                Icons.Default.ArrowBack,
                contentDescription = null
            )

            Spacer(Modifier.width(8.dp))

            Text("Volver al inicio de sesión")
        }

        Spacer(Modifier.height(24.dp))

        Text(
            "SmartLock Hotel · Seguridad de acceso",
            color = Muted,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}
