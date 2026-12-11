export interface Wallet {
  id: string;
  red: 'SOLANA';
  direccion: string;
  alias: string | null;
  creadaEn: string;
  ultimaSincronizacion: string | null;
}

export interface RegistrarWallet {
  direccion: string;
  alias?: string | null;
}

export interface Movimiento {
  activo: string;
  cantidad: number;
}

export type TipoTransaccion = 'COMPRA' | 'VENTA' | 'PERMUTA' | 'DEPOSITO' | 'RETIRO' | 'RECOMPENSA';
export type OrigenTransaccion = 'WALLET_SOLANA' | 'BINANCE' | 'BITSO';

export interface Transaccion {
  id: string;
  origen: OrigenTransaccion;
  fecha: string;
  tipo: TipoTransaccion;
  entrada: Movimiento | null;
  salida: Movimiento | null;
  comision: Movimiento | null;
  descripcion: string | null;
}

export type Exchange = 'binance' | 'bitso';

export interface ResumenAnual {
  anio: number;
  gananciaNetaCop: number;
  ingresosBrutosCop: number;
  confianza: number;
}

export interface ResultadoImportacion {
  leidas: number;
  nuevas: number;
  duplicadas: number;
  descartadas: number;
  advertencias: string[];
  resumenAnioActual: ResumenAnual | null;
  errorRecalculo: string | null;
}

export type MetodoCosteo = 'PROMEDIO_PONDERADO' | 'FIFO';
export type CategoriaFiscal = 'GANANCIA_OCASIONAL' | 'RENTA_LIQUIDA_CEDULA_GENERAL';
export type FormatoExportacion = 'PDF' | 'XLSX';

export interface ResumenCategoria {
  categoria: CategoriaFiscal;
  operaciones: number;
  ingresosCop: number;
  costosCop: number;
  gananciaNetaCop: number;
}

export interface Umbral {
  nombre: string;
  descripcion: string;
  topeUvt: number;
  topeCop: number;
  valorCop: number;
  supera: boolean;
}

export interface Operacion {
  transaccionId: string;
  tipo: TipoTransaccion;
  fecha: string;
  activo: string;
  cantidad: number;
  ingresoCop: number;
  costoCop: number;
  gananciaCop: number;
  fechaAdquisicion: string;
  diasTenencia: number;
  categoria: CategoriaFiscal;
  costoConocido: boolean;
}

export interface Posicion {
  activo: string;
  cantidad: number;
  costoCop: number;
}

export interface Reporte {
  anio: number;
  metodo: MetodoCosteo;
  parametros: { uvt: number; aniosTenenciaGananciaOcasional: number; tarifaGananciaOcasional: number };
  totalMovidoCop: number;
  ingresosBrutosCop: number;
  costosCop: number;
  gananciaNetaCop: number;
  recompensasCop: number;
  categorias: ResumenCategoria[];
  impuestoGananciaOcasionalEstimadoCop: number;
  umbrales: Umbral[];
  posicionesAlCierre: Posicion[];
  patrimonioCriptoCostoFiscalCop: number;
  operaciones: Operacion[];

  gananciaMensual: number[];
  confianza: number;
  advertencias: string[];
  generadoEn: string;
}

export const ETIQUETA_CATEGORIA: Record<CategoriaFiscal, string> = {
  GANANCIA_OCASIONAL: 'Ganancia ocasional',
  RENTA_LIQUIDA_CEDULA_GENERAL: 'Renta líquida · cédula general',
};

export const ETIQUETA_METODO: Record<MetodoCosteo, string> = {
  PROMEDIO_PONDERADO: 'Costo promedio ponderado',
  FIFO: 'FIFO',
};

export interface ErrorApi {
  estado: number;
  titulo: string;
  detalle: string;
}
