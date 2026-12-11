# Kontavi Back

API en Kotlin + Spring Boot.

## Correr

```bash
docker compose up -d db
./gradlew bootRun
```

Ejecuta `docker compose up -d db` desde la carpeta raíz del proyecto. La API queda en http://localhost:8080.

## Tests

```bash
./gradlew test
```

## Variables de entorno

| Variable | Por defecto |
|---|---|
| `KONTAVI_DB_URL` | `jdbc:postgresql://localhost:5432/kontavi` |
| `KONTAVI_DB_USUARIO` | `kontavi` |
| `KONTAVI_DB_CLAVE` | `kontavi` |
| `KONTAVI_HELIUS_API_KEY` | vacía (necesaria para wallets) |
| `KONTAVI_COINGECKO_API_KEY` | vacía (opcional) |
| `KONTAVI_CORS_ORIGENES` | `http://localhost:4200` |

## Endpoints

| Método | Ruta | Qué hace |
|---|---|---|
| GET / POST | `/api/wallets` | Lista o registra wallets |
| POST | `/api/wallets/{id}/sincronizar` | Trae las transacciones nuevas |
| DELETE | `/api/wallets/{id}` | Elimina una wallet |
| POST | `/api/importaciones/{binance\|bitso}` | Sube un CSV (campo `archivo`) |
| GET | `/api/transacciones?anio=2025` | Lista las transacciones |
| GET | `/api/reportes/{anio}?metodo=PROMEDIO_PONDERADO` | Reporte del año |
| GET | `/api/reportes/{anio}/exportar?formato=PDF` | Descarga el reporte en PDF o XLSX |

## Cálculo

- El costo se calcula por promedio ponderado. También se puede usar FIFO.
- Si un activo se tuvo 2 años o más, la ganancia es **ganancia ocasional**. Si se tuvo menos tiempo, es **renta líquida**.
- La UVT, las tarifas y los topes de cada año están en `src/main/resources/application.yml`.
