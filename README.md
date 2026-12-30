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

Los datos se almacenan localmente en el dispositivo y no cuentan con respaldo. No desinstales la app si necesitas conservar la información.
