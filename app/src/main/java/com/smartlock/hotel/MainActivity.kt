
package com.smartlock.hotel

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.core.content.ContextCompat
import com.smartlock.hotel.bluetooth.BluetoothManager
import com.smartlock.hotel.data.repository.AuthRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Navy = Color(0xFF173B66)
private val Background = Color(0xFFF1F5F9)
private val Green = Color(0xFF15803D)
private val Red = Color(0xFFDC2626)
private val Muted = Color(0xFF64748B)

private const val CMD_OPEN = "OPEN:HOTEL101"
private const val CMD_CLOSE = "CLOSE:HOTEL101"
private const val CMD_STATUS = "GET_STATUS"
private const val CMD_PING = "PING"

class MainActivity : ComponentActivity() {

    private lateinit var bluetooth: BluetoothManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        bluetooth = BluetoothManager(applicationContext)

        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Navy,
                    background = Background,
                    surface = Color.White
                )
            ) {
                SmartLockApp(bluetooth)
            }
        }
    }

    override fun onDestroy() {
        bluetooth.liberarRecursos()
        super.onDestroy()
    }
}

@SuppressLint("MissingPermission")
@Composable
fun SmartLockApp(bluetooth: BluetoothManager) {

    val context = LocalContext.current

    val preferences = remember {
        context.getSharedPreferences("smartlock_history", 0)
    }

    var loggedIn by remember { mutableStateOf(false) }
    var screen by remember { mutableStateOf("Inicio") }
    var unlocked by remember { mutableStateOf(false) }
    var remaining by remember { mutableIntStateOf(0) }
    var estadoPuerta by remember { mutableStateOf("Desconocido") }
    var aviso by remember { mutableStateOf("") }
    var mostrarDispositivos by remember { mutableStateOf(false) }
    var ultimoMensaje by remember { mutableStateOf("") }

    var estadoComunicacion by remember {
        mutableStateOf("Sin verificar")
    }

    var esperandoPong by remember { mutableStateOf(false) }
    var numeroPing by remember { mutableIntStateOf(0) }
    var cicloApertura by remember { mutableIntStateOf(0) }

    val estado by bluetooth.estado.collectAsState()
    val connected = estado == "Conectado"

    var dispositivos by remember {
        mutableStateOf<List<BluetoothDevice>>(emptyList())
    }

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

        history = (listOf("$time | $message") + history).take(500)

        preferences.edit()
            .putString("events", history.joinToString("\n"))
            .apply()
    }

    fun enviarComando(comando: String) {

        if (bluetooth.estado.value != "Conectado") {
            aviso = "Debes conectar el módulo Bluetooth HC-05"
            return
        }

        bluetooth.enviar(comando)
    }

    fun verificarComunicacion() {

        if (bluetooth.estado.value != "Conectado") {
            aviso = "Bluetooth desconectado"
            return
        }

        esperandoPong = true
        numeroPing++
        estadoComunicacion = "Verificando..."
        enviarComando(CMD_PING)
    }

    fun tienePermiso(): Boolean {

        return Build.VERSION.SDK_INT < 31 ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.BLUETOOTH_CONNECT
                ) == PackageManager.PERMISSION_GRANTED
    }

    fun cargarDispositivos() {

        dispositivos = bluetooth.dispositivosVinculados()
        mostrarDispositivos = true
    }

    val activarBluetooth = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {

        if (tienePermiso() && bluetooth.bluetoothActivado()) {
            cargarDispositivos()
        } else {
            aviso = "Bluetooth desactivado"
        }
    }

    fun prepararConexion() {

        when {

            !bluetooth.bluetoothDisponible() -> {
                aviso = "Bluetooth no disponible"
            }

            !bluetooth.bluetoothActivado() -> {
                activarBluetooth.launch(
                    Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                )
            }

            else -> cargarDispositivos()
        }
    }

    val solicitarPermiso = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { permitido ->

        if (permitido) {
            prepararConexion()
        } else {
            aviso = "Permiso Bluetooth denegado"
        }
    }

    fun conectar() {

        if (
            connected ||
            estado == "Conectando..." ||
            estado == "Reconectando..."
        ) {

            bluetooth.desconectar()
            addEvent("Desconexión Bluetooth")

        } else if (tienePermiso()) {

            prepararConexion()

        } else if (Build.VERSION.SDK_INT >= 31) {

            solicitarPermiso.launch(
                Manifest.permission.BLUETOOTH_CONNECT
            )
        }
    }

    // Recepción permanente de mensajes enviados por Arduino.
    LaunchedEffect(Unit) {

        bluetooth.mensaje.collect { mensaje ->

            if (mensaje.isNotBlank() && loggedIn) {

                ultimoMensaje = mensaje.trim()

                if (mensaje.startsWith("Error", true)) {

                    aviso = mensaje
                    addEvent(mensaje)

                } else if (
                    bluetooth.estado.value == "Conectado"
                ) {

                    when (mensaje.trim().uppercase(Locale.ROOT)) {

                        "UNLOCKED", "STATUS:UNLOCKED" -> {

                            if (estadoPuerta != "Desbloqueada") {

                                remaining = 10
                                cicloApertura++

                                addEvent(
                                    "Acceso autorizado - Hab. 101"
                                )
                            }

                            unlocked = true
                            estadoPuerta = "Desbloqueada"
                            aviso = ""
                        }

                        "STATUS:OPEN" -> {

                            unlocked = true
                            remaining = 0
                            estadoPuerta = "Abierta"

                            addEvent(
                                "Puerta abierta - Hab. 101"
                            )
                        }

                        "LOCKED", "STATUS:LOCKED" -> {

                            unlocked = false
                            remaining = 0

                            if (estadoPuerta != "Bloqueada") {

                                addEvent(
                                    "Cerradura bloqueada - Hab. 101"
                                )
                            }

                            estadoPuerta = "Bloqueada"
                        }

                        "DENIED", "ACCESO DENEGADO" -> {

                            aviso = "Acceso no autorizado"

                            addEvent("Acceso denegado")
                        }

                        "PONG" -> {

                            esperandoPong = false

                            estadoComunicacion =
                                "Comunicación correcta"

                            addEvent(
                                "Comunicación Bluetooth verificada"
                            )
                        }

                        else -> {

                            addEvent("Arduino: $mensaje")
                        }
                    }
                }
            }
        }
    }

    // Consultar estado al establecer una conexión.
    LaunchedEffect(estado, loggedIn) {

        if (connected && loggedIn) {

            addEvent("Conexión Bluetooth establecida")

            estadoComunicacion = "Sin verificar"

            enviarComando(CMD_STATUS)

        } else {

            unlocked = false
            remaining = 0
            estadoPuerta = "Desconocido"
            ultimoMensaje = ""
            esperandoPong = false
            estadoComunicacion = "Sin verificar"
        }
    }

    // Tiempo máximo de espera de la respuesta PONG.
    LaunchedEffect(numeroPing, connected) {

        if (connected && esperandoPong) {

            delay(3000)

            if (esperandoPong) {

                esperandoPong = false

                estadoComunicacion =
                    "Arduino no responde"

                aviso =
                    "No se recibió respuesta PONG"
            }
        }
    }

    // Temporizador visual de apertura.
    LaunchedEffect(estadoPuerta, cicloApertura, connected) {

        if (
            connected &&
            estadoPuerta == "Desbloqueada"
        ) {

            while (remaining > 0) {

                delay(1000)

                remaining--
            }

            // Arduino es responsable del cierre automático.
            // La aplicación consulta el estado real informado.
            if (bluetooth.estado.value == "Conectado") {

                enviarComando(CMD_STATUS)

                delay(1500)

                if (estadoPuerta == "Desbloqueada") {

                    enviarComando(CMD_STATUS)
                }
            }
        }
    }

    if (!loggedIn) {

        LoginScreen(

            onLogin = {

                loggedIn = true
                screen = "Inicio"

                addEvent("Inicio de sesión")
            },

            onDenied = {

                addEvent("Inicio de sesión denegado")
            }
        )

        return
    }

    if (mostrarDispositivos) {

        AlertDialog(

            onDismissRequest = {
                mostrarDispositivos = false
            },

            title = {
                Text("Dispositivos Bluetooth")
            },

            text = {

                Column(
                    modifier = Modifier
                        .heightIn(max = 350.dp)
                        .verticalScroll(rememberScrollState())
                ) {

                    if (dispositivos.isEmpty()) {

                        Text(
                            "Vincula el HC-05 desde los ajustes Bluetooth del celular."
                        )
                    }

                    dispositivos.forEach { dispositivo ->

                        OutlinedButton(

                            onClick = {

                                mostrarDispositivos = false
                                aviso = ""

                                bluetooth.conectar(dispositivo)
                            },

                            modifier = Modifier.fillMaxWidth()

                        ) {

                            Text(
                                dispositivo.name
                                    ?: dispositivo.address
                            )
                        }
                    }
                }
            },

            confirmButton = {

                TextButton(
                    onClick = {
                        mostrarDispositivos = false
                    }
                ) {
                    Text("Cerrar")
                }
            }
        )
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

                        onClick = {
                            screen = item
                        },

                        icon = {

                            Icon(

                                imageVector = when (item) {

                                    "Inicio" ->
                                        Icons.Default.Home

                                    "Llave" ->
                                        Icons.Default.Key

                                    "Historial" ->
                                        Icons.Default.History

                                    else ->
                                        Icons.Default.Person
                                },

                                contentDescription = item
                            )
                        },

                        label = {
                            Text(item)
                        }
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
                "Sistema de acceso IoT",
                color = Muted,
                fontSize = 12.sp
            )

            if (aviso.isNotBlank()) {

                Text(
                    aviso,
                    color = Red
                )

                TextButton(
                    onClick = {
                        aviso = ""
                    }
                ) {
                    Text("Cerrar aviso")
                }
            }

            when (screen) {

                "Inicio" -> HomeScreen(

                    unlocked = unlocked,

                    connected = connected,

                    estadoPuerta = estadoPuerta,

                    onKey = {
                        screen = "Llave"
                    }
                )

                "Llave" -> DigitalKeyScreen(

                    unlocked = unlocked,

                    remaining = remaining,

                    connected = connected,

                    estado = estado,

                    estadoPuerta = estadoPuerta,

                    ultimoMensaje = ultimoMensaje,

                    estadoComunicacion =
                        estadoComunicacion,

                    esperandoPong = esperandoPong,

                    onConnect = {
                        conectar()
                    },

                    onUnlock = {

                        enviarComando(CMD_OPEN)

                        addEvent(
                            "Solicitud de apertura Bluetooth"
                        )
                    },

                    onStatus = {

                        enviarComando(CMD_STATUS)
                    },

                    onLock = {

                        enviarComando(CMD_CLOSE)

                        addEvent(
                            "Solicitud de cierre Bluetooth"
                        )
                    },

                    onPing = {

                        verificarComunicacion()
                    }
                )

                "Historial" -> HistoryScreen(history)

                "Perfil" -> ProfileScreen(

                    onLogout = {

                        bluetooth.desconectar()

                        unlocked = false
                        remaining = 0
                        loggedIn = false
                        aviso = ""
                        ultimoMensaje = ""
                        estadoPuerta = "Desconocido"
                        estadoComunicacion = "Sin verificar"
                        esperandoPong = false

                        addEvent("Cierre de sesión")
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

    val auth = remember { AuthRepository() }

    val scope = rememberCoroutineScope()

    var email by remember { mutableStateOf("") }

    var password by remember { mutableStateOf("") }

    var error by remember { mutableStateOf(false) }

    var cargando by remember { mutableStateOf(false) }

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
            "Tu habitación, tu llave digital.",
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

            label = {
                Text("Correo electrónico")
            },

            leadingIcon = {
                Icon(Icons.Default.Email, null)
            },

            singleLine = true,

            enabled = !cargando,

            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(

            value = password,

            onValueChange = {

                password = it
                error = false
            },

            label = {
                Text("Contraseña")
            },

            leadingIcon = {
                Icon(Icons.Default.Lock, null)
            },

            visualTransformation =
                PasswordVisualTransformation(),

            singleLine = true,

            enabled = !cargando,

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

                cargando = true

                val correo = email
                val clave = password

                scope.launch {

                    val valido = withContext(
                        Dispatchers.Default
                    ) {

                        auth.login(correo, clave)
                    }

                    cargando = false

                    if (valido) {

                        password = ""

                        onLogin()

                    } else {

                        error = true

                        onDenied()
                    }
                }
            },

            enabled = !cargando,

            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)

        ) {

            Text(
                if (cargando)
                    "Verificando..."
                else
                    "Iniciar sesión"
            )
        }

        Spacer(Modifier.height(24.dp))

        Text(
            "Prototipo académico - Versión 1.0",
            color = Muted,
            fontSize = 12.sp
        )
    }
}

@Composable
fun HomeScreen(
    unlocked: Boolean,
    connected: Boolean,
    estadoPuerta: String,
    onKey: () -> Unit
) {

    Text(
        "Bienvenido, huésped",
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold,
        color = Navy
    )

    Text(
        "Gestiona el acceso a tu habitación.",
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
                "TU HABITACIÓN",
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

                    when {

                        estadoPuerta == "Desconocido" ->
                            Icons.Default.Info

                        unlocked ->
                            Icons.Default.LockOpen

                        else ->
                            Icons.Default.Lock
                    },

                    contentDescription = null,

                    tint = if (unlocked) Green else Navy
                )

                Spacer(Modifier.width(12.dp))

                Text(estadoPuerta)
            }

            Text(

                if (connected)
                    "Bluetooth: conectado"
                else
                    "Bluetooth: desconectado",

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
    estado: String,
    estadoPuerta: String,
    ultimoMensaje: String,
    estadoComunicacion: String,
    esperandoPong: Boolean,
    onConnect: () -> Unit,
    onUnlock: () -> Unit,
    onStatus: () -> Unit,
    onLock: () -> Unit,
    onPing: () -> Unit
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
                "Habitación 101",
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

        modifier = Modifier.fillMaxWidth()

    ) {

        Icon(Icons.Default.Bluetooth, null)

        Spacer(Modifier.width(8.dp))

        Text(

            if (
                connected ||
                estado == "Conectando..." ||
                estado == "Reconectando..."
            )
                "Desconectar Bluetooth"
            else
                "Conectar Bluetooth"
        )
    }

    Text(

        if (connected)
            "Bluetooth conectado"
        else
            estado,

        color = if (connected) Green else Muted
    )

    if (
        estado == "Conectando..." ||
        estado == "Reconectando..."
    ) {

        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth()
        )
    }

    Card(

        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),

        modifier = Modifier.fillMaxWidth()

    ) {

        Column(

            modifier = Modifier.padding(20.dp),

            verticalArrangement = Arrangement.spacedBy(8.dp)

        ) {

            Text(
                "Estado de la cerradura",
                fontWeight = FontWeight.Bold,
                color = Navy
            )

            Text(

                estadoPuerta,

                fontSize = 22.sp,

                color = when (estadoPuerta) {

                    "Desbloqueada", "Abierta" -> Green

                    "Bloqueada" -> Navy

                    else -> Muted
                },

                fontWeight = FontWeight.Bold
            )

            if (unlocked && remaining > 0) {

                Text(
                    "00:" + remaining
                        .toString()
                        .padStart(2, '0'),

                    fontSize = 42.sp,

                    color = Navy,

                    fontWeight = FontWeight.Bold
                )

                Text(
                    "Tiempo de acceso estimado",
                    color = Muted
                )

                LinearProgressIndicator(

                    progress = {
                        (remaining / 10f)
                            .coerceIn(0f, 1f)
                    },

                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (unlocked && remaining == 0) {

                Text(
                    "Esperando confirmación de cierre de Arduino",
                    color = Muted,
                    fontSize = 12.sp
                )
            }
        }
    }

    // BOTÓN ABRIR CERRADURA
    Button(

        onClick = onUnlock,

        enabled = connected,

        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)

    ) {

        Icon(Icons.Default.LockOpen, null)

        Spacer(Modifier.width(10.dp))

        Text("Abrir cerradura")
    }

    // BOTÓN CERRAR CERRADURA
    OutlinedButton(

        onClick = onLock,

        enabled = connected,

        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)

    ) {

        Icon(Icons.Default.Lock, null)

        Spacer(Modifier.width(10.dp))

        Text("Cerrar cerradura")
    }

    // BOTÓN CONSULTAR ESTADO
    OutlinedButton(

        onClick = onStatus,

        enabled = connected,

        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)

    ) {

        Icon(Icons.Default.Refresh, null)

        Spacer(Modifier.width(10.dp))

        Text("Consultar estado")
    }

    // BOTÓN VERIFICAR COMUNICACIÓN
    OutlinedButton(

        onClick = onPing,

        enabled = connected && !esperandoPong,

        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)

    ) {

        Icon(Icons.Default.Bluetooth, null)

        Spacer(Modifier.width(10.dp))

        Text(

            if (esperandoPong)
                "Verificando..."
            else
                "Verificar comunicación"
        )
    }

    Text(

        "Comunicación: $estadoComunicacion",

        color = when (estadoComunicacion) {

            "Comunicación correcta" -> Green

            "Arduino no responde" -> Red

            else -> Muted
        },

        fontSize = 13.sp
    )

    if (ultimoMensaje.isNotBlank()) {

        Text(
            "Último mensaje: $ultimoMensaje",
            color = Muted,
            fontSize = 13.sp
        )
    }

    Text(
        "Utiliza la llave digital o aproxima una tarjeta " +
                "autorizada al lector RFID. Arduino controla " +
                "la cerradura y confirma el estado.",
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

        Text("Todavía no existen registros.")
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

                    if (message.contains("denegado", true))
                        Icons.Default.Cancel
                    else
                        Icons.Default.CheckCircle,

                    contentDescription = null,

                    tint = if (
                        message.contains("denegado", true)
                    )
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
                "Huésped",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = Navy
            )

            Text(
                "huesped@smartlock.cl",
                color = Muted
            )

            Spacer(Modifier.height(20.dp))

            HorizontalDivider()

            Spacer(Modifier.height(20.dp))

            Text("Habitación asignada: 101")

            Text("Rol: Huésped")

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

        Text("Cerrar sesión")
    }

    Text(
        "SmartLock Hotel v1.0",
        color = Muted,
        fontSize = 12.sp
    )
}
