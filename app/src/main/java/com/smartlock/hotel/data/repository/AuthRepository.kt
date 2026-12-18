
package com.smartlock.hotel.data.repository

import android.content.Context
import android.util.Base64
import com.smartlock.hotel.data.model.*
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class AuthRepository(context: Context) {

    private val storage = SecureStorage(
        context.applicationContext
    )

    private val claveUsuarios = "usuarios"
    private val maxIntentos = 3
    private val random = SecureRandom()

    private var sesionId: String? = null

    init {
        synchronized(candado) {
            inicializarUsuarios()
        }
    }

    companion object {
        private val candado = Any()
    }

    // ==========================================
    // SEGURIDAD DE CONTRASEÑAS
    // ==========================================

    private fun generarSalt(): String {

        val bytes = ByteArray(32)
        random.nextBytes(bytes)

        return Base64.encodeToString(
            bytes,
            Base64.NO_WRAP
        )
    }

    private fun generarHash(
        password: String,
        salt: String
    ): String {

        val spec = PBEKeySpec(
            password.toCharArray(),
            salt.toByteArray(Charsets.UTF_8),
            600000,
            256
        )

        return try {

            val factory = SecretKeyFactory.getInstance(
                "PBKDF2WithHmacSHA256"
            )

            factory.generateSecret(spec)
                .encoded
                .joinToString("") {
                    "%02x".format(it)
                }

        } finally {
            spec.clearPassword()
        }
    }

    private fun verificarPassword(
        password: String,
        usuario: Usuario
    ): Boolean {

        val hashIngresado = generarHash(
            password,
            usuario.salt
        )

        return MessageDigest.isEqual(
            hashIngresado.toByteArray(Charsets.UTF_8),
            usuario.passwordHash.toByteArray(Charsets.UTF_8)
        )
    }

    fun validarPassword(password: String): List<String> {

        val errores = mutableListOf<String>()

        if (password.length < 12) {
            errores.add("Mínimo 12 caracteres")
        }

        if (password.length > 128) {
            errores.add("Máximo 128 caracteres")
        }

        if (password.none { it.isUpperCase() }) {
            errores.add("Una letra mayúscula")
        }

        if (password.none { it.isLowerCase() }) {
            errores.add("Una letra minúscula")
        }

        if (password.none { it.isDigit() }) {
            errores.add("Un número")
        }

        if (password.none {
                !it.isLetterOrDigit() && !it.isWhitespace()
            }) {
            errores.add("Un carácter especial")
        }

        if (password.any { it.isWhitespace() }) {
            errores.add("No debe contener espacios")
        }

        return errores
    }

    // ==========================================
    // USUARIOS INICIALES
    // ==========================================

    private fun crearUsuario(
        id: String,
        nombre: String,
        correo: String,
        password: String,
        rol: RolUsuario,
        habitacion: String = ""
    ): Usuario {

        val salt = generarSalt()

        return Usuario(
            id = id,
            nombre = nombre,
            correo = correo,
            rol = rol,
            salt = salt,
            passwordHash = generarHash(password, salt),
            habitacion = habitacion,
            debeCambiarPassword = true
        )
    }

    private fun inicializarUsuarios() {

        if (storage.existe(claveUsuarios)) {
            return
        }

        val administrador = crearUsuario(
            id = "ADM001",
            nombre = "Administrador",
            correo = "admin@smartlock.cl",
            password = "Admin@Hotel2026!",
            rol = RolUsuario.ADMINISTRADOR
        )

        val huesped = crearUsuario(
            id = "HUE001",
            nombre = "Huésped",
            correo = "huesped@smartlock.cl",
            password = "Huesped@Hotel101!",
            rol = RolUsuario.HUESPED,
            habitacion = "101"
        )

        guardarUsuarios(
            listOf(administrador, huesped)
        )
    }

    // ==========================================
    // ALMACENAMIENTO CIFRADO
    // ==========================================

    private fun cargarUsuarios(): List<Usuario> {

        val contenido = storage.obtener(claveUsuarios)
            ?: error("Almacenamiento no disponible")

        val array = JSONArray(contenido)
        val usuarios = mutableListOf<Usuario>()

        for (i in 0 until array.length()) {

            val item = array.getJSONObject(i)

            usuarios.add(
                Usuario(
                    id = item.getString("id"),
                    nombre = item.getString("nombre"),
                    correo = item.getString("correo"),
                    rol = RolUsuario.valueOf(
                        item.getString("rol")
                    ),
                    salt = item.getString("salt"),
                    passwordHash = item.getString(
                        "passwordHash"
                    ),
                    habitacion = item.optString(
                        "habitacion"
                    ),
                    intentosFallidos = item.optInt(
                        "intentosFallidos", 0
                    ),
                    bloqueado = item.optBoolean(
                        "bloqueado", false
                    ),
                    solicitudRecuperacion =
                        item.optBoolean(
                            "solicitudRecuperacion", false
                        ),
                    debeCambiarPassword =
                        item.optBoolean(
                            "debeCambiarPassword", false
                        )
                )
            )
        }

        return usuarios
    }

    private fun guardarUsuarios(
        usuarios: List<Usuario>
    ) {

        val array = JSONArray()

        usuarios.forEach { usuario ->

            val item = JSONObject()

            item.put("id", usuario.id)
            item.put("nombre", usuario.nombre)
            item.put("correo", usuario.correo)
            item.put("rol", usuario.rol.name)
            item.put("salt", usuario.salt)
            item.put("passwordHash", usuario.passwordHash)
            item.put("habitacion", usuario.habitacion)
            item.put(
                "intentosFallidos",
                usuario.intentosFallidos
            )
            item.put("bloqueado", usuario.bloqueado)
            item.put(
                "solicitudRecuperacion",
                usuario.solicitudRecuperacion
            )
            item.put(
                "debeCambiarPassword",
                usuario.debeCambiarPassword
            )

            array.put(item)
        }

        storage.guardar(
            claveUsuarios,
            array.toString()
        )
    }

    private fun actualizarUsuario(
        usuarioActualizado: Usuario
    ) {

        val usuarios = cargarUsuarios().map {

            if (it.id == usuarioActualizado.id) {
                usuarioActualizado
            } else {
                it
            }
        }

        guardarUsuarios(usuarios)
    }

    private fun datosPublicos(usuario: Usuario): Usuario {
        return usuario.copy(
            salt = "",
            passwordHash = ""
        )
    }

    // ==========================================
    // INICIO DE SESIÓN
    // ==========================================

    fun login(
        email: String,
        password: String
    ): ResultadoLogin = synchronized(candado) {

        sesionId = null

        if (email.isBlank() || password.isBlank()) {

            return@synchronized ResultadoLogin(
                EstadoLogin.CAMPOS_VACIOS
            )
        }

        try {

            val usuario = cargarUsuarios().find {
                it.correo.equals(email.trim(), true)
            }

            if (usuario == null) {

                return@synchronized ResultadoLogin(
                    EstadoLogin.CREDENCIALES_INCORRECTAS
                )
            }

            if (usuario.bloqueado) {

                return@synchronized ResultadoLogin(
                    EstadoLogin.CUENTA_BLOQUEADA,
                    intentosRestantes = 0
                )
            }

            if (verificarPassword(password, usuario)) {

                val actualizado = usuario.copy(
                    intentosFallidos = 0
                )

                actualizarUsuario(actualizado)

                sesionId = actualizado.id

                return@synchronized ResultadoLogin(
                    estado = EstadoLogin.EXITOSO,
                    usuario = datosPublicos(actualizado),
                    intentosRestantes = maxIntentos
                )
            }

            val intentos = usuario.intentosFallidos + 1
            val bloqueado = intentos >= maxIntentos

            actualizarUsuario(
                usuario.copy(
                    intentosFallidos = intentos,
                    bloqueado = bloqueado
                )
            )

            ResultadoLogin(
                estado = if (bloqueado) {
                    EstadoLogin.CUENTA_BLOQUEADA
                } else {
                    EstadoLogin.CREDENCIALES_INCORRECTAS
                },
                intentosRestantes =
                    (maxIntentos - intentos)
                        .coerceAtLeast(0)
            )

        } catch (e: Exception) {

            ResultadoLogin(
                EstadoLogin.ERROR_INTERNO
            )
        }
    }

    fun cerrarSesion() = synchronized(candado) {
        sesionId = null
    }

    private fun obtenerSesion(): Usuario? {

        return cargarUsuarios().find {
            it.id == sesionId && !it.bloqueado
        }
    }

    fun usuarioActual(): Usuario? =
        synchronized(candado) {

            obtenerSesion()?.let {
                datosPublicos(it)
            }
        }

    // ==========================================
    // CONTROL DE ROLES
    // ==========================================

    private fun esAdministrador(): Boolean {

        val usuario = obtenerSesion()

        return usuario != null &&
                usuario.rol == RolUsuario.ADMINISTRADOR &&
                !usuario.debeCambiarPassword
    }

    fun crearAdministradorRespaldo(
        nombre: String,
        correo: String,
        password: String
    ): Boolean = synchronized(candado) {

        if (!esAdministrador()) {
            return@synchronized false
        }

        if (nombre.isBlank() ||
            !android.util.Patterns.EMAIL_ADDRESS
                .matcher(correo.trim()).matches() ||
            validarPassword(password).isNotEmpty()
        ) {
            return@synchronized false
        }

        val usuarios = cargarUsuarios()

        if (usuarios.any {
            it.correo.equals(correo.trim(), true)
        }) {
            return@synchronized false
        }

        if (usuarios.count {
            it.rol == RolUsuario.ADMINISTRADOR
        } >= 2) {
            return@synchronized false
        }

        val nuevoAdmin = crearUsuario(
            id = java.util.UUID.randomUUID().toString(),
            nombre = nombre.trim(),
            correo = correo.trim(),
            password = password,
            rol = RolUsuario.ADMINISTRADOR
        )

        guardarUsuarios(usuarios + nuevoAdmin)

        true
    }

    fun obtenerUsuarios(): List<Usuario> =
        synchronized(candado) {

            if (!esAdministrador()) {

                return@synchronized emptyList()
            }

            cargarUsuarios().map {
                datosPublicos(it)
            }
        }

    // ==========================================
    // DESBLOQUEO DE CUENTAS
    // ==========================================

    fun desbloquearUsuario(
        usuarioId: String
    ): Boolean = synchronized(candado) {

        if (!esAdministrador()) {
            return@synchronized false
        }

        val usuario = cargarUsuarios().find {
            it.id == usuarioId
        } ?: return@synchronized false

        actualizarUsuario(
            usuario.copy(
                bloqueado = false,
                intentosFallidos = 0
            )
        )

        true
    }

    // ==========================================
    // RECUPERACIÓN DE CONTRASEÑA
    // ==========================================

    fun solicitarRecuperacion(
        correo: String
    ): Boolean = synchronized(candado) {

        val usuario = cargarUsuarios().find {
            it.correo.equals(correo.trim(), true)
        }

        if (usuario != null) {

            actualizarUsuario(
                usuario.copy(
                    solicitudRecuperacion = true
                )
            )
        }

        // Respuesta genérica para no revelar
        // si una cuenta está registrada.
        true
    }

    // ==========================================
    // RESTABLECIMIENTO POR ADMINISTRADOR
    // ==========================================

    fun restablecerPassword(
        usuarioId: String,
        nuevaPassword: String
    ): Boolean = synchronized(candado) {

        if (!esAdministrador()) {
            return@synchronized false
        }

        if (validarPassword(nuevaPassword).isNotEmpty()) {
            return@synchronized false
        }

        val usuario = cargarUsuarios().find {
            it.id == usuarioId
        } ?: return@synchronized false

        val salt = generarSalt()

        actualizarUsuario(
            usuario.copy(
                salt = salt,
                passwordHash = generarHash(
                    nuevaPassword,
                    salt
                ),
                solicitudRecuperacion = false,
                debeCambiarPassword = true
            )
        )

        true
    }

    // ==========================================
    // CAMBIO DE CONTRASEÑA DEL USUARIO
    // ==========================================

    fun cambiarPassword(
        passwordActual: String,
        nuevaPassword: String
    ): Boolean = synchronized(candado) {

        val usuario = obtenerSesion()
            ?: return@synchronized false

        if (!verificarPassword(passwordActual, usuario)) {
            return@synchronized false
        }

        if (validarPassword(nuevaPassword).isNotEmpty()) {
            return@synchronized false
        }

        if (verificarPassword(nuevaPassword, usuario)) {
            return@synchronized false
        }

        val salt = generarSalt()

        actualizarUsuario(
            usuario.copy(
                salt = salt,
                passwordHash = generarHash(
                    nuevaPassword,
                    salt
                ),
                debeCambiarPassword = false,
                solicitudRecuperacion = false
            )
        )

        true
    }
}
