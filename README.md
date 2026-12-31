<p align="center">
  <img src="design/flow.svg" alt="Mokai" width="120">
</p>

# Mokai

[English](README.en.md) · [GPL-3.0](LICENSE) · [Cambios](CHANGELOG.md)

App Android nativa para llevar finanzas personales de forma local, clara y privada.

## Qué ofrece

- **Cuentas locales** para organizar deudas, inversión y ahorro.
- **Una moneda por cuenta**, sin conversión automática.
- **Movimientos y metas** con historial por cuenta (recientes primero, incluso en el mismo día), filtros y resumen; progreso integrado en la portada.
- **Gestos opcionales** en historial: derecha repite, izquierda solicita borrado.
- **Borradores privados** guardados hasta 24 h y recorte de fotos.
- **Seis iconos** de app y búsqueda desde la barra superior con acciones circulares compactas.
- **Papelera** con purga al abrir después de 30 días.
- **Exportación** a PDF y CSV.
- **Bloqueo optativo** para proteger el acceso.
- **Copias automáticas** semanales/mensuales optativas, sin cifrado, en carpeta elegida (se conservan las 5 últimas). **Copias manuales** `.mokai` con cifrado opcional.
- Sin anuncios, sin cuentas en la nube y sin Google Play.

## Descarga

Versión **1.2.0** (ARM32). Requiere **Android 8+**.

- [Mokai-armeabi-v7a.apk](https://github.com/swbasmx/Mokai/releases/latest/download/Mokai-armeabi-v7a.apk)

Usa este APK en Android de 32 bits (`armeabi-v7a`). Para actualizar, crea una copia en Ajustes e instala el APK sobre la versión anterior, sin desinstalar. La suma SHA-256 está en [GitHub Releases](https://github.com/swbasmx/Mokai/releases/latest).

## Compilación

- Kotlin + Jetpack Compose
- JDK 17 · Android SDK 35 · Gradle 8.9

```bash
gradle testDebugUnitTest assembleDebug -Pabi=armeabi-v7a
```

## Privacidad

Mokai guarda los datos en el dispositivo. La app no cifra la base local por su cuenta, no usa anuncios ni cuentas remotas. Los enlaces externos se abren en el navegador. Más detalles en [PRIVACY.md](PRIVACY.md).

## Idiomas

- Español: [README.md](README.md)
- English: [README.en.md](README.en.md)
