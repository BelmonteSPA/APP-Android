package com.example.belmonteapp.viewModel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.belmonteapp.modelo.Cuenta
import com.example.belmonteapp.modelo.Usuario
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.belmonteapp.data.DataP
import com.example.belmonteapp.data.LocationDataRepository
import com.example.belmonteapp.data.SesionManager
import com.example.belmonteapp.modelo.Tipo
import com.example.belmonteapp.remote.RegistroRequest
import com.example.belmonteapp.remote.RetrofitClient
import kotlinx.coroutines.launch

class RegistroViewModel: ViewModel() {
    var nombres by mutableStateOf("")
    var apellidos by mutableStateOf("")
    var rut by mutableStateOf("")
    var mail by mutableStateOf("")
    var pass by mutableStateOf("")
    var confirmarPass by mutableStateOf("")
    var textoVisible by mutableStateOf(false)
    var telefono by mutableStateOf("")


    var direccion by mutableStateOf("")
    var codigo by mutableStateOf("")
    var region by mutableStateOf("")
    var comuna by mutableStateOf("")
    var comunas by mutableStateOf(listOf<String>())
    var perfilCorrecto by mutableStateOf(false)
    var cuentaActual by mutableStateOf<Cuenta?>(null)
    val regiones = LocationDataRepository.regiones.map { it.nombre }

    var errorPerfil by mutableStateOf("")
    var errorCodigo by mutableStateOf(false)
    var errorRegistro by mutableStateOf("")


    fun cargarDesdeSesion() {
        val c = SesionManager.cuentaActual ?: return
        nombres = c.nombres
        apellidos = c.apellidos
        rut = c.rut
        mail = c.usuario.mail
        pass = c.usuario.pass
        direccion = c.direccion
        region = c.region
        comunas = LocationDataRepository.getComunas(c.region)
        comuna = c.comuna
        telefono = c.telefono
        errorPerfil = ""
    }

    fun cancelarEdicion() = cargarDesdeSesion()

    fun guardarCambios(): Boolean {
        val actual = SesionManager.cuentaActual ?: return false
        errorPerfil = when {
            nombres.isBlank() || apellidos.isBlank() || rut.isBlank() -> "Completa nombres, apellidos y RUT"
            !mail.contains("@") -> "Correo inválido"
            pass.isBlank() -> "La contraseña no puede estar vacía"
            telefono.isBlank() -> "El teléfono no puede estar vacío"
            direccion.isBlank() -> "La dirección no puede estar vacía"
            region.isEmpty() || comuna.isEmpty() -> "Selecciona región y comuna"
            else -> ""
        }
        if (errorPerfil.isNotEmpty()) return false

        SesionManager.actualizarCuenta(
            actual.copy(
                nombres = nombres.trim(),
                apellidos = apellidos.trim(),
                rut = rut.trim(),
                usuario = actual.usuario.copy(mail = mail.trim(), pass = pass),
                region = region,
                comuna = comuna,
                direccion = direccion.trim(),
                telefono = telefono.trim()
            )
        )
        return true
    }


    fun agregarNombre(nuevoNombre: String) {
        nombres = nuevoNombre
    }

    fun agregarApellido(nuevoApellido: String) {
        apellidos = nuevoApellido
    }

    fun agregarRut(nuevoRut: String) {
        rut = nuevoRut
    }

    fun agregarMail(nuevoMail: String) {
        mail = nuevoMail
    }

    fun agregarTelefono(nuevoTelefono: String) {
        telefono = nuevoTelefono
    }
    fun agregarDireccion(nuevaDireccion: String) {
        direccion = nuevaDireccion
    }

    fun agregarPass(nuevaPass: String) {
        pass = nuevaPass
    }

    fun agregarConfirmarPass(nuevaPass: String) {
        confirmarPass = nuevaPass
    }

    // La "tercera variable": se calcula sola, no se guarda
    val passCoinciden: Boolean
        get() = pass.isNotEmpty() && pass == confirmarPass

    fun agregarCodigo(nuevoCodigo: String) {
        codigo = nuevoCodigo
    }

    fun cambiarRegion(nuevaRegion: String) {
        region = nuevaRegion
        comuna = "" // limpia la comuna
        comunas = LocationDataRepository.getComunas(nuevaRegion)
    }

    fun cambiarComuna(nuevaComuna: String) {
        comuna = nuevaComuna
    }

    fun cambiarNombres(nuevo: String) {
        nombres = nuevo
    }

    fun cambiarApellidos(nuevo: String) {
        apellidos = nuevo
    }

    fun cambiarRut(nuevo: String) {
        rut = nuevo
    }

    fun cambiarCorreo(nuevo: String) {
        mail = nuevo
    }

    fun cambiarPass(nuevo: String) {
        pass = nuevo
    }

    fun cambiarDireccion(nuevo: String) {
        direccion = nuevo
    }
    fun cambiarTelefono(nuevo: String) {
        telefono = nuevo
    }
    var cargandoRegistro by mutableStateOf(false)

    fun crearCuenta(onExito: () -> Unit) {
        errorRegistro = ""

        if (nombres.isBlank() || apellidos.isBlank() || mail.isBlank() || pass.isBlank()) {
            errorRegistro = "Completa todos los campos obligatorios"
            return
        }
        if (pass.length < 8) {
            errorRegistro = "La contraseña debe tener al menos 8 caracteres"
            return
        }
        if (!passCoinciden) {
            errorRegistro = "Las contraseñas no coinciden"
            return
        }

        val tipoNuevo = when {
            codigo.isBlank() -> Tipo.PASAJERO
            DataP.CodigosTrabajador.esValido(codigo) -> Tipo.CONDUCTOR
            else -> {
                errorCodigo = true
                return
            }
        }
        errorCodigo = false
        cargandoRegistro = true

        viewModelScope.launch {
            try {
                val nombreCompleto = "${nombres.trim()} ${apellidos.trim()}".trim()
                val telefonoLimpio = telefono.trim().replace(" ", "")

                val respuesta = RetrofitClient.api.registrar(
                    RegistroRequest(
                        nombre = nombreCompleto,
                        email = mail.trim(),
                        password = pass,
                        telefono = telefonoLimpio,
                        empresa = ""
                    )
                )


                SesionManager.registrar(
                    Cuenta(
                        nombres = nombres.trim(),
                        apellidos = apellidos.trim(),
                        rut = rut.trim(),
                        telefono = telefonoLimpio,
                        usuario = Usuario(mail = mail.trim(), pass = pass),
                        tipo = tipoNuevo,
                        region = region,
                        comuna = comuna,
                        direccion = direccion.trim()
                    )
                )

                cargandoRegistro = false
                onExito()
            } catch (e: retrofit2.HttpException) {
                cargandoRegistro = false
                errorRegistro = when (e.code()) {
                    409 -> "Ese correo ya está registrado en la base de datos"
                    400 -> "Revisa que la contraseña tenga 8+ caracteres y el teléfono sea válido"
                    else -> "Error del servidor (${e.code()})"
                }
            } catch (e: Exception) {
                cargandoRegistro = false
                errorRegistro = "Error de conexión: ${e.localizedMessage}"
            }
        }
    }



}