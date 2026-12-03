package com.smartlock.hotel

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Navy = Color(0xFF173B66)
private val Background = Color(0xFFF1F5F9)
private val Green = Color(0xFF15803D)
private val Red = Color(0xFFDC2626)
private val Muted = Color(0xFF64748B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Navy,
                    background = Background,
                    surface = Color.White
                )
            ) {
                SmartLockApp()
            }
        }
    }
}

@Composable
fun SmartLockApp() {

    val context = LocalContext.current

    val preferences = remember {
        context.getSharedPreferences(
            "smartlock_history", 0
        )
    }

    var loggedIn by remember { mutableStateOf(false) }
    var screen by remember { mutableStateOf("Inicio") }
    var unlocked by remember { mutableStateOf(false) }
    var remaining by remember { mutableIntStateOf(0) }
    var connected by remember { mutableStateOf(false) }

    var history by remember {
        mutableStateOf(
            preferences.getString("events", "")
                .orEmpty()
                .split("\n")
                .filter { it.isNotBlank() }
        )
    }

    fun addEvent(message: String) {
        val time = SimpleDateFormat(
            "dd/MM/yyyy HH:mm:ss",
            Locale.getDefault()
        ).format(Date())

        history = listOf("$time | $message") + history

        preferences.edit()
            .putString("events", history.joinToString("\n"))
            .apply()
    }

    LaunchedEffect(unlocked) {
        if (unlocked) {
            remaining = 10

            while (remaining > 0) {
                delay(1000)
                remaining--
            }

            unlocked = false
            addEvent("Bloqueo automatico")
        }
    }

    if (!loggedIn) {
        LoginScreen(
            onLogin = {
                loggedIn = true
                screen = "Inicio"
                addEvent("Inicio de sesion")
            },
            onDenied = {
                addEvent("Inicio de sesion denegado")
            }
        )
        return
    }

    Scaffold(
        containerColor = Background,
        modifier = Modifier.safeDrawingPadding(),
        bottomBar = {
            NavigationBar(
                containerColor = Color.White
            ) {
                listOf(
                    "Inicio",
                    "Llave",
                    "Historial",
                    "Perfil"
                ).forEach { item ->

                    NavigationBarItem(
                        selected = screen == item,
                        onClick = { screen = item },
                        icon = {
                            Icon(
                                imageVector = when (item) {
                                    "Inicio" -> Icons.Default.Home
                                    "Llave" -> Icons.Default.Key
                                    "Historial" -> Icons.Default.History
                                    else -> Icons.Default.Person
                                },
                                contentDescription = item
                            )
                        },
                        label = { Text(item) }
                    )
                }
            }
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {

            Text(
                "SMARTLOCK HOTEL",
                color = Navy,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                letterSpacing = 2.sp
            )

            Text(
                "Modo demostracion",
                color = Muted,
                fontSize = 12.sp
            )

            when (screen) {

                "Inicio" -> HomeScreen(
                    unlocked = unlocked,
                    connected = connected,
                    onKey = { screen = "Llave" }
                )

                "Llave" -> DigitalKeyScreen(
                    unlocked = unlocked,
                    remaining = remaining,
                    connected = connected,
                    onConnect = {
                        connected = !connected
                        addEvent(
                            if (connected)
                                "Conexion Bluetooth simulada"
                            else
                                "Desconexion simulada"
                        )
                    },
                    onUnlock = {
                        if (connected && !unlocked) {
                            unlocked = true
                            addEvent("Acceso autorizado - Hab. 101")
                        }
                    },
                    onLock = {
                        unlocked = false
                        remaining = 0
                        addEvent("Bloqueo manual")
                    }
                )

                "Historial" -> HistoryScreen(history)

                "Perfil" -> ProfileScreen(
                    onLogout = {
                        unlocked = false
                        connected = false
                        loggedIn = false
                        addEvent("Cierre de sesion")
                    }
                )
            }
        }
    }
}

@Composable
fun LoginScreen(
    onLogin: () -> Unit,
    onDenied: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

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
            Icons.Default.Lock,
            contentDescription = null,
            tint = Navy,
            modifier = Modifier.size(80.dp)
        )

        Spacer(Modifier.height(20.dp))

        Text(
            "SmartLock Hotel",
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = Navy
        )

        Text(
            "Tu habitacion, tu llave digital.",
            color = Muted,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(32.dp))

        OutlinedTextField(
            value = email,
            onValueChange = {
                email = it
                error = false
            },
            label = { Text("Correo electronico") },
            leadingIcon = {
                Icon(Icons.Default.Email, null)
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = {
                password = it
                error = false
            },
            label = { Text("Contrasena") },
            leadingIcon = {
                Icon(Icons.Default.Lock, null)
            },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (error) {
            Text(
                "Credenciales incorrectas",
                color = Red,
                modifier = Modifier.padding(top = 12.dp)
            )
        }

        Spacer(Modifier.height(24.dp))

        Button(
            onClick = {
                if (
                    email.trim().equals(
                        "huesped@smartlock.cl",
                        ignoreCase = true
                    ) &&
                    password == "Hotel101"
                ) {
                    onLogin()
                } else {
                    error = true
                    onDenied()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Text("Iniciar sesion")
        }

        Spacer(Modifier.height(24.dp))

        Text(
            "Prototipo academico - Version 1.0",
            color = Muted,
            fontSize = 12.sp
        )
    }
}

@Composable
fun HomeScreen(
    unlocked: Boolean,
    connected: Boolean,
    onKey: () -> Unit
) {

    Text(
        "Bienvenido, huesped",
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold,
        color = Navy
    )

    Text(
        "Gestiona el acceso a tu habitacion.",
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
            modifier = Modifier.padding(28.dp)
        ) {

            Icon(
                Icons.Default.Hotel,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(38.dp)
            )

            Spacer(Modifier.height(18.dp))

            Text(
                "TU HABITACION",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 12.sp
            )

            Text(
                "101",
                color = Color.White,
                fontSize = 54.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                "Reserva activa",
                color = Color(0xFFBBF7D0)
            )
        }
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

            Text(
                "Estado de la cerradura",
                fontWeight = FontWeight.Bold
            )

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (unlocked)
                        Icons.Default.LockOpen
                    else
                        Icons.Default.Lock,
                    contentDescription = null,
                    tint = if (unlocked) Green else Navy
                )

                Spacer(Modifier.width(12.dp))

                Text(
                    if (unlocked)
                        "Desbloqueada"
                    else
                        "Bloqueada"
                )
            }

            Text(
                if (connected)
                    "Bluetooth simulado: conectado"
                else
                    "Bluetooth simulado: desconectado",
                color = if (connected) Green else Muted,
                fontSize = 13.sp
            )
        }
    }

    Button(
        onClick = onKey,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
    ) {
        Icon(Icons.Default.Key, null)
        Spacer(Modifier.width(10.dp))
        Text("Utilizar llave digital")
    }
}

@Composable
fun DigitalKeyScreen(
    unlocked: Boolean,
    remaining: Int,
    connected: Boolean,
    onConnect: () -> Unit,
    onUnlock: () -> Unit,
    onLock: () -> Unit
) {

    Text(
        "Mi llave digital",
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold,
        color = Navy
    )

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (unlocked) Green else Navy
        ),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Icon(
                if (unlocked)
                    Icons.Default.LockOpen
                else
                    Icons.Default.Key,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(80.dp)
            )

            Spacer(Modifier.height(20.dp))

            Text(
                "Habitacion 101",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                if (unlocked)
                    "Acceso autorizado"
                else
                    "Credencial activa",
                color = Color.White
            )
        }
    }

    OutlinedButton(
        onClick = onConnect,
        enabled = !unlocked,
        modifier = Modifier.fillMaxWidth()
    ) {

        Icon(Icons.Default.Bluetooth, null)

        Spacer(Modifier.width(8.dp))

        Text(
            if (connected)
                "Desconectar simulacion"
            else
                "Simular conexion Bluetooth"
        )
    }

    Text(
        if (connected)
            "Cerradura virtual conectada"
        else
            "Cerradura virtual desconectada",
        color = if (connected) Green else Muted
    )

    if (unlocked) {

        Text(
            "Puerta desbloqueada",
            fontSize = 24.sp,
            color = Green,
            fontWeight = FontWeight.Bold
        )

        Text(
            "00:" + remaining.toString().padStart(2, '0'),
            fontSize = 48.sp,
            color = Navy,
            fontWeight = FontWeight.Bold
        )

        Text("Bloqueo automatico")

        LinearProgressIndicator(
            progress = { remaining / 10f },
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedButton(
            onClick = onLock,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Bloquear ahora")
        }

    } else {

        Button(
            onClick = onUnlock,
            enabled = connected,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Icon(Icons.Default.LockOpen, null)
            Spacer(Modifier.width(10.dp))
            Text("Desbloquear puerta")
        }
    }

    Text(
        "La apertura y la conexion son simuladas. " +
        "La integracion con Arduino se realizara " +
        "en la evaluacion final.",
        fontSize = 12.sp,
        color = Muted
    )
}

@Composable
fun HistoryScreen(history: List<String>) {

    Text(
        "Historial de accesos",
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold,
        color = Navy
    )

    Text(
        "Registro local de actividad",
        color = Muted
    )

    if (history.isEmpty()) {
        Text("Todavia no existen registros.")
    }

    history.forEach { event ->

        val parts = event.split(" | ", limit = 2)
        val date = parts.first()
        val message = parts.getOrElse(1) { event }

        Card(
            colors = CardDefaults.cardColors(
                containerColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth()
        ) {

            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {

                Icon(
                    if (message.contains("denegado"))
                        Icons.Default.Cancel
                    else
                        Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = if (message.contains("denegado"))
                        Red
                    else
                        Green
                )

                Spacer(Modifier.width(14.dp))

                Column {
                    Text(
                        message,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        date,
                        color = Muted,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(onLogout: () -> Unit) {

    Text(
        "Mi perfil",
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold,
        color = Navy
    )

    Card(
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        modifier = Modifier.fillMaxWidth()
    ) {

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Icon(
                Icons.Default.AccountCircle,
                contentDescription = null,
                tint = Navy,
                modifier = Modifier.size(80.dp)
            )

            Text(
                "Huesped",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                "huesped@smartlock.cl",
                color = Muted
            )

            Spacer(Modifier.height(20.dp))

            HorizontalDivider()

            Spacer(Modifier.height(20.dp))

            Text("Habitacion asignada: 101")
            Text("Rol: Huesped")
            Text("Reserva: Activa")
        }
    }

    OutlinedButton(
        onClick = onLogout,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
    ) {
        Icon(Icons.Default.ExitToApp, null)
        Spacer(Modifier.width(10.dp))
        Text("Cerrar sesion")
    }

    Text(
        "SmartLock Hotel v1.0",
        color = Muted,
        fontSize = 12.sp
    )
}
