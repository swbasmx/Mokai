# Mokai

Aplicación Android nativa, offline y enfocada en el control de finanzas personales en México.

## Descripción

Mokai permite gestionar información financiera de forma local en el dispositivo, con una interfaz moderna basada en Kotlin, Jetpack Compose y Material 3.

## Funcionalidades

- **Inicio:** visualización en lista o cuadrícula.
- **Ajustes:** configuración general de la app.
- **Deudas:** registro de montos que debo y que me deben, con opción de interés fijo.
- **Inversión:** organización por secciones y control de gastos por fecha (por ejemplo, cerdos).
- **Ahorro:** metas de ahorro con fotografía.
- **Cuentas independientes:** manejo separado de cuentas dentro de la misma app.

## Requisitos

- Android 8+ (ARM 32-bit)
- Moneda de trabajo: MXN
- Gradle 8.9
- JDK 17
- Android SDK 35

## Compilación y pruebas

```bash
gradle testDebugUnitTest assembleDebug
```

## Distribución

GitHub Actions publica **Mokai.apk** firmado y su suma SHA-256 en [Releases](https://github.com/swbasmx/Mokai/releases/latest) después de verificar cada compilación de `main`.

## Nota importante

Instala la actualización sobre la versión anterior. En **Ajustes → Copias de seguridad** puedes guardar un archivo `.mokai` con movimientos, ajustes y portadas. Contiene datos sin cifrar: guárdalo en una ubicación privada fuera de la app. Al restaurar, comprueba el resumen antes de confirmar. La copia preventiva local permite volver al estado anterior y se reemplaza con cada restauración.

## Novedades en 0.2.0

- Temas, color personalizado, modo AMOLED y portadas ajustables.
- Inicio compacto con filtros a todo el ancho, búsqueda desplegable y orden persistente.
- Registro rápido, formulario completo, repetición de movimientos y opción de deshacer.
- Gastos con el nombre de la sección, metas con fecha y resumen mensual, y liquidación de deudas.
