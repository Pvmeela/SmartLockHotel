
package com.smartlock.hotel.data.repository

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SecureStorage(context: Context) {

    private val preferences = context.getSharedPreferences(
        "smartlock_secure_storage",
        Context.MODE_PRIVATE
    )

    private val keyAlias = "SmartLockHotelSecureKey"
    private val transformation = "AES/GCM/NoPadding"

    @Synchronized
    private fun obtenerClave(): SecretKey {

        val keyStore = KeyStore.getInstance("AndroidKeyStore")
        keyStore.load(null)

        val claveExistente = keyStore.getKey(
            keyAlias,
            null
        ) as? SecretKey

        if (claveExistente != null) {
            return claveExistente
        }

        val generador = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore"
        )

        val configuracion = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or
                    KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(
                KeyProperties.ENCRYPTION_PADDING_NONE
            )
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()

        generador.init(configuracion)

        return generador.generateKey()
    }

    private fun cifrar(
        nombre: String,
        contenido: String
    ): String {

        val cipher = Cipher.getInstance(transformation)

        cipher.init(
            Cipher.ENCRYPT_MODE,
            obtenerClave()
        )

        cipher.updateAAD(
            nombre.toByteArray(Charsets.UTF_8)
        )

        val datosCifrados = cipher.doFinal(
            contenido.toByteArray(Charsets.UTF_8)
        )

        val iv = Base64.encodeToString(
            cipher.iv,
            Base64.NO_WRAP
        )

        val datos = Base64.encodeToString(
            datosCifrados,
            Base64.NO_WRAP
        )

        return "$iv:$datos"
    }

    private fun descifrar(
        nombre: String,
        contenido: String
    ): String {

        val partes = contenido.split(":", limit = 2)

        require(partes.size == 2) {
            "Formato de almacenamiento inválido"
        }

        val iv = Base64.decode(
            partes[0],
            Base64.NO_WRAP
        )

        val datos = Base64.decode(
            partes[1],
            Base64.NO_WRAP
        )

        val cipher = Cipher.getInstance(transformation)

        cipher.init(
            Cipher.DECRYPT_MODE,
            obtenerClave(),
            GCMParameterSpec(128, iv)
        )

        cipher.updateAAD(
            nombre.toByteArray(Charsets.UTF_8)
        )

        return String(
            cipher.doFinal(datos),
            Charsets.UTF_8
        )
    }

    fun guardar(nombre: String, contenido: String) {

        val contenidoCifrado = cifrar(
            nombre,
            contenido
        )

        val guardado = preferences.edit()
            .putString(nombre, contenidoCifrado)
            .commit()

        check(guardado) {
            "No fue posible guardar la información"
        }
    }

    fun obtener(nombre: String): String? {

        val contenido = preferences.getString(
            nombre,
            null
        ) ?: return null

        return descifrar(nombre, contenido)
    }

    fun existe(nombre: String): Boolean {
        return preferences.contains(nombre)
    }

    fun eliminar(nombre: String) {

        val eliminado = preferences.edit()
            .remove(nombre)
            .commit()

        check(eliminado) {
            "No fue posible eliminar la información"
        }
    }
}
