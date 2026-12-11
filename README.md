# Kontavi

Convierte tu historial cripto (wallets de Solana y CSV de Binance/Bitso) en un reporte anual de ganancias en COP, separado en ganancia ocasional y renta líquida.

> Kontavi solo calcula. No presenta declaraciones ante la DIAN ni es asesoría tributaria.

## Estructura

- `kontavi_back/`: API en Kotlin + Spring Boot + PostgreSQL
- `kontavi_front/`: web en Angular

## Requisitos

- Docker
- Java 21
- Node 22 o superior

## Cómo correrlo

```bash
cp .env.example .env
docker compose up -d db
cd kontavi_back && ./gradlew bootRun
cd kontavi_front && npm install && npm start
```

Cada comando de la app va en su propia terminal. Luego abre http://localhost:4200.

Para levantar la base de datos y el backend juntos en Docker:

```bash
docker compose up --build
```

## API keys

Van en el archivo `.env`:

| Variable | Para qué | Dónde se obtiene |
|---|---|---|
| `KONTAVI_HELIUS_API_KEY` | Leer wallets de Solana | https://helius.dev |
| `KONTAVI_COINGECKO_API_KEY` | Precios históricos (opcional) | https://coingecko.com/api |

La TRM viene de datos.gov.co y no necesita key.
