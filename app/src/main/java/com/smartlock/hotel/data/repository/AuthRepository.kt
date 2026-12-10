package com.smartlock.hotel.data.repository

import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class AuthRepository {

    private val correo = "huesped@smartlock.cl"
    private val salt = "SmartLockHotel101"
    private val hash = "c91f94740c28fb657880e3b3b649f1ff196391b95c6463f8a4fa167ec2817eb8"

    fun login(email: String, password: String): Boolean {
        if (!email.trim().equals(correo, true)) return false

        val spec = PBEKeySpec(password.toCharArray(), salt.toByteArray(), 600000, 256)

        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val resultado = factory.generateSecret(spec).encoded
            resultado.joinToString("") { "%02x".format(it) } == hash
        } catch (e: Exception) {
            false
        } finally {
            spec.clearPassword()
        }
    }
}
