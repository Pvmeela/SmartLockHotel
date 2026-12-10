package com.smartlock.hotel.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.Context
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.UUID

@SuppressLint("MissingPermission")
class BluetoothManager(context: Context) {

    private val adapter = context.getSystemService(
        android.bluetooth.BluetoothManager::class.java
    )?.adapter

    private val uuid = UUID.fromString(
        "00001101-0000-1000-8000-00805F9B34FB"
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var socket: BluetoothSocket? = null
    private var connectionJob: Job? = null

    private val _estado = MutableStateFlow("Desconectado")
    val estado = _estado.asStateFlow()

    private val _mensaje = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val mensaje = _mensaje.asSharedFlow()

    fun bluetoothDisponible(): Boolean {
        return adapter != null
    }

    fun bluetoothActivado(): Boolean {
        return adapter?.isEnabled == true
    }

    fun dispositivosVinculados(): List<BluetoothDevice> {
        return try {
            adapter?.bondedDevices?.toList() ?: emptyList()
        } catch (e: SecurityException) {
            emptyList()
        }
    }

    fun conectar(dispositivo: BluetoothDevice) {
        desconectar()

        connectionJob = scope.launch {
            while (isActive) {
                var conexion: BluetoothSocket? = null

                try {
                    _estado.value = "Conectando..."
                    conexion = dispositivo.createRfcommSocketToServiceRecord(uuid)
                    socket = conexion
                    conexion.connect()
                    ensureActive()

                    _estado.value = "Conectado"
                    val lector = conexion.inputStream.bufferedReader(Charsets.UTF_8)

                    while (isActive) {
                        val linea = lector.readLine() ?: break
                        _mensaje.emit(linea)
                    }

                } catch (e: CancellationException) {
                    throw e
                } catch (e: SecurityException) {
                    if (isActive) {
                        _estado.value = "Permiso Bluetooth denegado"
                    }
                    break
                } catch (e: Exception) {
                    if (isActive) {
                        _estado.value = "Conexion interrumpida"
                    }
                } finally {
                    runCatching { conexion?.close() }

                    if (socket === conexion) {
                        socket = null
                    }
                }

                if (isActive) {
                    _estado.value = "Reconectando..."
                    delay(5000)
                }
            }
        }
    }

    fun enviar(instruccion: String) {
        scope.launch {
            try {
                val conexion = socket

                if (conexion == null || !conexion.isConnected) {
                    _mensaje.emit("Error: sin conexion")
                    return@launch
                }

                val datos = "$instruccion\n".toByteArray(Charsets.UTF_8)

                synchronized(conexion) {
                    conexion.outputStream.write(datos)
                    conexion.outputStream.flush()
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _mensaje.emit("Error al enviar")
            }
        }
    }

    fun desconectar() {
        connectionJob?.cancel()
        connectionJob = null
        runCatching { socket?.close() }
        socket = null
        _estado.value = "Desconectado"
    }

    fun liberarRecursos() {
        desconectar()
        scope.cancel()
    }
}
