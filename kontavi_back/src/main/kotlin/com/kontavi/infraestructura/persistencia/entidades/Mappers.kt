package com.kontavi.infraestructura.persistencia.entidades

import com.kontavi.dominio.modelo.Movimiento
import com.kontavi.dominio.modelo.OrigenTransaccion
import com.kontavi.dominio.modelo.PrecioHistorico
import com.kontavi.dominio.modelo.Red
import com.kontavi.dominio.modelo.TipoTransaccion
import com.kontavi.dominio.modelo.Transaccion
import com.kontavi.dominio.modelo.Trm
import com.kontavi.dominio.modelo.Wallet

fun Wallet.aEntidad() = WalletEntidad(id, usuarioId, red.name, direccion, alias, creadaEn, ultimaSincronizacion, ultimaFirma)

fun WalletEntidad.aDominio() = Wallet(id, usuarioId, Red.valueOf(red), direccion, alias, creadaEn, ultimaSincronizacion, ultimaFirma)

fun Transaccion.aEntidad() = TransaccionEntidad(
    id = id,
    usuarioId = usuarioId,
    origen = origen.name,
    idExterno = idExterno,
    fecha = fecha,
    tipo = tipo.name,
    activoEntrada = entrada?.activo,
    cantidadEntrada = entrada?.cantidad,
    activoSalida = salida?.activo,
    cantidadSalida = salida?.cantidad,
    activoComision = comision?.activo,
    cantidadComision = comision?.cantidad,
    walletId = walletId,
    descripcion = descripcion?.take(255),
)

fun TransaccionEntidad.aDominio() = Transaccion(
    id = id,
    usuarioId = usuarioId,
    origen = OrigenTransaccion.valueOf(origen),
    idExterno = idExterno,
    fecha = fecha,
    tipo = TipoTransaccion.valueOf(tipo),
    entrada = movimiento(activoEntrada, cantidadEntrada),
    salida = movimiento(activoSalida, cantidadSalida),
    comision = movimiento(activoComision, cantidadComision),
    walletId = walletId,
    descripcion = descripcion,
)

private fun movimiento(activo: String?, cantidad: java.math.BigDecimal?) =
    if (activo != null && cantidad != null) Movimiento(activo, cantidad.stripTrailingZeros()) else null

fun PrecioHistorico.aEntidad() = PrecioHistoricoEntidad(PrecioHistoricoId(activo, instante), precioUsd, fuente)

fun PrecioHistoricoEntidad.aDominio() = PrecioHistorico(id.activo, id.instante, precioUsd, fuente)

fun Trm.aEntidad() = TrmEntidad(fecha, copPorUsd)

fun TrmEntidad.aDominio() = Trm(fecha, copPorUsd)
