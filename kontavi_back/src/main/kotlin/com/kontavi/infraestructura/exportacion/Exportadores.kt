package com.kontavi.infraestructura.exportacion

import com.kontavi.dominio.modelo.CategoriaFiscal
import com.kontavi.dominio.modelo.DocumentoExportado
import com.kontavi.dominio.modelo.FormatoExportacion
import com.kontavi.dominio.modelo.MetodoCosteo
import com.kontavi.dominio.modelo.ReporteFiscal
import com.kontavi.dominio.puertos.salida.ExportadorReporte
import com.lowagie.text.Document
import com.lowagie.text.Element
import com.lowagie.text.Font
import com.lowagie.text.PageSize
import com.lowagie.text.Paragraph
import com.lowagie.text.Phrase
import com.lowagie.text.pdf.PdfPCell
import com.lowagie.text.pdf.PdfPTable
import com.lowagie.text.pdf.PdfWriter
import org.apache.poi.ss.usermodel.Workbook
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import java.awt.Color
import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ZONA = ZoneId.of("America/Bogota")
private val FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd")
private fun pesos(valor: BigDecimal): String = NumberFormat.getCurrencyInstance(Locale.of("es", "CO")).format(valor)

internal val CategoriaFiscal.etiqueta
    get() = when (this) {
        CategoriaFiscal.GANANCIA_OCASIONAL -> "Ganancia ocasional"
        CategoriaFiscal.RENTA_LIQUIDA_CEDULA_GENERAL -> "Renta líquida (cédula general)"
    }

internal val MetodoCosteo.etiqueta
    get() = when (this) {
        MetodoCosteo.PROMEDIO_PONDERADO -> "Costo promedio ponderado"
        MetodoCosteo.FIFO -> "FIFO (primeras en entrar, primeras en salir)"
    }

const val AVISO_LEGAL =
    "Kontavi es una herramienta de organización y cálculo. No presenta declaraciones ante la DIAN ni constituye asesoría tributaria; " +
        "verifique estos valores con un contador público antes de declarar."

class ExportadorPdf : ExportadorReporte {
    override val formato = FormatoExportacion.PDF

    override fun exportar(reporte: ReporteFiscal): DocumentoExportado {
        val salida = ByteArrayOutputStream()
        Document(PageSize.A4, 36f, 36f, 42f, 42f).use { doc ->
            PdfWriter.getInstance(doc, salida)
            doc.open()
            val titulo = Font(Font.HELVETICA, 18f, Font.BOLD, Color(20, 30, 60))
            val subtitulo = Font(Font.HELVETICA, 12f, Font.BOLD)
            val normal = Font(Font.HELVETICA, 9f)
            val pequeno = Font(Font.HELVETICA, 7.5f, Font.ITALIC, Color.GRAY)

            doc.add(Paragraph("Kontavi · Reporte cripto ${reporte.anio}", titulo))
            doc.add(Paragraph("Método de costeo: ${reporte.metodo.etiqueta} · Confianza del cálculo: ${reporte.confianza.puntaje}/100", normal))
            doc.add(Paragraph(AVISO_LEGAL, pequeno))

            doc.add(Paragraph("\nResumen", subtitulo))
            doc.add(
                tabla(
                    listOf("Concepto", "Valor"),
                    listOf(
                        listOf("Total movido", pesos(reporte.totalMovidoCop)),
                        listOf("Ingresos brutos (ventas + recompensas)", pesos(reporte.ingresosBrutosCop)),
                        listOf("Costos de lo enajenado", pesos(reporte.costosCop)),
                        listOf("Ganancia / pérdida neta realizada", pesos(reporte.gananciaNetaCop)),
                        listOf("Recompensas (staking, airdrops)", pesos(reporte.recompensasCop)),
                        listOf("Patrimonio cripto a 31-dic (costo fiscal)", pesos(reporte.patrimonioCriptoCostoFiscalCop)),
                        listOf("Impuesto estimado ganancia ocasional", pesos(reporte.impuestoGananciaOcasionalEstimadoCop)),
                    ),
                    normal, floatArrayOf(3f, 2f),
                ),
            )

            doc.add(Paragraph("\nPor categoría fiscal", subtitulo))
            doc.add(
                tabla(
                    listOf("Categoría", "Operaciones", "Ingresos", "Costos", "Neto"),
                    reporte.categorias.map {
                        listOf(it.categoria.etiqueta, it.operaciones.toString(), pesos(it.ingresosCop), pesos(it.costosCop), pesos(it.gananciaNetaCop))
                    },
                    normal, floatArrayOf(3f, 1.2f, 2f, 2f, 2f),
                ),
            )

            doc.add(Paragraph("\nTopes de declaración (UVT ${pesos(reporte.parametros.uvt)})", subtitulo))
            doc.add(
                tabla(
                    listOf("Tope", "UVT", "Tope en COP", "Valor cripto", "¿Supera?"),
                    reporte.umbrales.map {
                        listOf(it.nombre, it.topeUvt.toPlainString(), pesos(it.topeCop), pesos(it.valorCop), if (it.supera) "Sí" else "No")
                    },
                    normal, floatArrayOf(2f, 1f, 2f, 2f, 1f),
                ),
            )

            doc.add(Paragraph("\nOperaciones del año", subtitulo))
            doc.add(
                tabla(
                    listOf("Fecha", "Activo", "Cantidad", "Ingreso", "Costo", "Ganancia", "Días", "Categoría"),
                    reporte.operaciones.map { op ->
                        val g = op.ganancia
                        listOf(
                            g.fecha.atZone(ZONA).format(FECHA), g.activo, g.cantidad.stripTrailingZeros().toPlainString(),
                            pesos(g.ingresoCop), pesos(g.costoCop), pesos(g.gananciaCop), op.diasTenencia.toString(),
                            op.categoria.etiqueta + if (g.costoConocido) "" else " *",
                        )
                    },
                    Font(Font.HELVETICA, 7f), floatArrayOf(1.4f, 1f, 1.4f, 1.6f, 1.6f, 1.6f, 0.7f, 2f),
                ),
            )
            if (reporte.operaciones.any { !it.ganancia.costoConocido }) {
                doc.add(Paragraph("* Unidades sin compra registrada: costo tomado como 0.", pequeno))
            }
            if (reporte.confianza.advertencias.isNotEmpty()) {
                doc.add(Paragraph("\nAdvertencias", subtitulo))
                reporte.confianza.advertencias.forEach { doc.add(Paragraph("• $it", pequeno)) }
            }
        }
        return DocumentoExportado("kontavi-reporte-${reporte.anio}.pdf", formato, salida.toByteArray())
    }

    private fun tabla(encabezados: List<String>, filas: List<List<String>>, fuente: Font, anchos: FloatArray): PdfPTable {
        val tabla = PdfPTable(anchos).apply { widthPercentage = 100f; setSpacingBefore(4f) }
        val fuenteEncabezado = Font(fuente.family, fuente.size, Font.BOLD, Color.WHITE)
        encabezados.forEach {
            tabla.addCell(PdfPCell(Phrase(it, fuenteEncabezado)).apply { backgroundColor = Color(40, 52, 96); setPadding(4f) })
        }
        filas.forEach { fila ->
            fila.forEachIndexed { i, valor ->
                tabla.addCell(
                    PdfPCell(Phrase(valor, fuente)).apply {
                        setPadding(3f)
                        horizontalAlignment = if (i == 0) Element.ALIGN_LEFT else Element.ALIGN_RIGHT
                    },
                )
            }
        }
        return tabla
    }
}

class ExportadorExcel : ExportadorReporte {
    override val formato = FormatoExportacion.XLSX

    override fun exportar(reporte: ReporteFiscal): DocumentoExportado {
        val salida = ByteArrayOutputStream()
        XSSFWorkbook().use { libro ->
            val formatoPesos = libro.createDataFormat().getFormat("\"$\"#,##0.00")
            val estiloPesos = libro.createCellStyle().apply { dataFormat = formatoPesos }
            val estiloEncabezado = libro.createCellStyle().apply { setFont(libro.createFont().apply { bold = true }) }

            hoja(libro, "Resumen", listOf("Concepto", "Valor"), estiloEncabezado) {
                listOf(
                    listOf("Año", reporte.anio.toString()),
                    listOf("Método de costeo", reporte.metodo.etiqueta),
                    listOf("Confianza", "${reporte.confianza.puntaje}/100"),
                    listOf("Total movido", reporte.totalMovidoCop),
                    listOf("Ingresos brutos", reporte.ingresosBrutosCop),
                    listOf("Costos", reporte.costosCop),
                    listOf("Ganancia neta", reporte.gananciaNetaCop),
                    listOf("Recompensas", reporte.recompensasCop),
                    listOf("Patrimonio cripto (costo fiscal)", reporte.patrimonioCriptoCostoFiscalCop),
                    listOf("Impuesto estimado ganancia ocasional", reporte.impuestoGananciaOcasionalEstimadoCop),
                    listOf("Aviso", AVISO_LEGAL),
                ) + reporte.categorias.map { listOf("Neto ${it.categoria.etiqueta}", it.gananciaNetaCop) } +
                    reporte.umbrales.map { listOf("Tope ${it.nombre} (${pesos(it.topeCop)})", if (it.supera) "Supera" else "No supera") }
            }.aplicarPesos(estiloPesos)

            hoja(
                libro, "Operaciones",
                listOf("Fecha", "Tipo", "Activo", "Cantidad", "Ingreso COP", "Costo COP", "Ganancia COP", "Fecha adquisición", "Días tenencia", "Categoría", "Costo conocido"),
                estiloEncabezado,
            ) {
                reporte.operaciones.map { op ->
                    val g = op.ganancia
                    listOf(
                        g.fecha.atZone(ZONA).format(FECHA), g.tipo.name, g.activo, g.cantidad, g.ingresoCop, g.costoCop, g.gananciaCop,
                        g.fechaAdquisicion.atZone(ZONA).format(FECHA), op.diasTenencia, op.categoria.etiqueta, if (g.costoConocido) "Sí" else "No",
                    )
                }
            }.aplicarPesos(estiloPesos, columnas = setOf(4, 5, 6))

            hoja(libro, "Posiciones 31-dic", listOf("Activo", "Cantidad", "Costo fiscal COP"), estiloEncabezado) {
                reporte.posicionesAlCierre.map { listOf(it.activo, it.cantidad, it.costoCop) }
            }.aplicarPesos(estiloPesos, columnas = setOf(2))

            hoja(libro, "Advertencias", listOf("Advertencia"), estiloEncabezado) { reporte.confianza.advertencias.map { listOf(it) } }
            libro.write(salida)
        }
        return DocumentoExportado("kontavi-reporte-${reporte.anio}.xlsx", formato, salida.toByteArray())
    }

    private fun hoja(
        libro: Workbook,
        nombre: String,
        encabezados: List<String>,
        estiloEncabezado: org.apache.poi.ss.usermodel.CellStyle,
        filas: () -> List<List<Any>>,
    ): org.apache.poi.ss.usermodel.Sheet {
        val hoja = libro.createSheet(nombre)
        hoja.createRow(0).let { fila -> encabezados.forEachIndexed { i, e -> fila.createCell(i).apply { setCellValue(e); cellStyle = estiloEncabezado } } }
        filas().forEachIndexed { r, valores ->
            val fila = hoja.createRow(r + 1)
            valores.forEachIndexed { c, v ->
                val celda = fila.createCell(c)
                when (v) {
                    is BigDecimal -> celda.setCellValue(v.toDouble())
                    is Number -> celda.setCellValue(v.toDouble())
                    else -> celda.setCellValue(v.toString())
                }
            }
        }
        encabezados.indices.forEach { hoja.setColumnWidth(it, 22 * 256) }
        return hoja
    }

    private fun org.apache.poi.ss.usermodel.Sheet.aplicarPesos(
        estilo: org.apache.poi.ss.usermodel.CellStyle,
        columnas: Set<Int> = setOf(1),
    ) = apply {
        for (fila in this) {
            if (fila.rowNum == 0) continue
            columnas.forEach { c ->
                fila.getCell(c)?.takeIf { it.cellType == org.apache.poi.ss.usermodel.CellType.NUMERIC }?.cellStyle = estilo
            }
        }
    }
}
