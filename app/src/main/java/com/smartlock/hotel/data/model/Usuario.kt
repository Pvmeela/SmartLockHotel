
package com.smartlock.hotel.data.model

enum class RolUsuario {
    ADMINISTRADOR,
    HUESPED
}

data class Usuario(
    val id: String,
    val nombre: String,
    val correo: String,
    val rol: RolUsuario,
    val salt: String,
    val passwordHash: String,
    val habitacion: String = "",
    val intentosFallidos: Int = 0,
    val bloqueado: Boolean = false,
    val solicitudRecuperacion: Boolean = false,
    val debeCambiarPassword: Boolean = false
)

enum class EstadoLogin {
    EXITOSO,
    CREDENCIALES_INCORRECTAS,
    CUENTA_BLOQUEADA,
    CAMPOS_VACIOS,
    ERROR_INTERNO
}

data class ResultadoLogin(
    val estado: EstadoLogin,
    val usuario: Usuario? = null,
    val intentosRestantes: Int = 3
)
