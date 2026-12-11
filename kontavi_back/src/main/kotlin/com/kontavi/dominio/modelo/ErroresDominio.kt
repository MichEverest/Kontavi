package com.kontavi.dominio.modelo

sealed class ErrorDominio(mensaje: String, causa: Throwable? = null) : RuntimeException(mensaje, causa)

class RecursoNoEncontrado(mensaje: String) : ErrorDominio(mensaje)

class DatosInvalidos(mensaje: String) : ErrorDominio(mensaje)

class Conflicto(mensaje: String) : ErrorDominio(mensaje)

class ServicioExternoNoDisponible(servicio: String, causa: Throwable? = null) :
    ErrorDominio("El servicio externo '$servicio' no respondió correctamente", causa)
