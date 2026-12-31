<p align="center">
  <img src="design/flow.svg" alt="Mokai" width="120">
</p>

<h1 align="center">Mokai</h1>

<p align="center">
  Finanzas personales locales, claras y privadas en Android.
</p>

<p align="center">
  <a href="README.md">Español</a> · <a href="README.en.md">English</a> · <a href="https://github.com/swbasmx/Mokai">GitHub</a> · <a href="LICENSE">GPL-3.0</a> · Android 8+
</p>

---

## Capturas

<p align="center">
  <a href="captures/deuda.jpg"><img src="captures/deuda.jpg" alt="Cuenta de deuda Ferretería del Norte en Mokai" width="30%"></a>
  &nbsp;
  <a href="captures/inversion.jpg"><img src="captures/inversion.jpg" alt="Cuenta de inversión Cafetería en Mokai" width="30%"></a>
  &nbsp;
  <a href="captures/ahorro.jpg"><img src="captures/ahorro.jpg" alt="Cuenta de ahorro Moto en Mokai" width="30%"></a>
</p>
<p align="center"><sub>Ferretería del Norte · Cafetería · Moto</sub></p>

## Qué ofrece

- **Cuentas locales** para deudas, inversión y ahorro, con una moneda por cuenta y sin conversión automática.
- **Movimientos y metas** con historial por cuenta (recientes primero, incluso en el mismo día), filtros y resumen.
- **Gestión rápida** desde Inicio con menú por cuenta para editar o eliminar, y acciones compactas en la barra superior.
- **Gestos opcionales** en historial: derecha repite, izquierda solicita borrado.
- **Borradores privados** guardados hasta 24 h y recorte de fotos.
- **Personalización** con iconos de app expandibles y densidad de interfaz.
- **Papelera** con purga al abrir después de 30 días.
- **Exportación** a PDF y CSV.
- **Bloqueo optativo** para proteger el acceso.
- **Copias de seguridad**: automáticas semanales/mensuales optativas, sin cifrado, en carpeta elegida (se conservan las 5 últimas); manuales `.mokai` con cifrado opcional.
- Sin anuncios, sin cuentas en la nube y sin Google Play.

## Descarga

Versión **1.3.0**. Requiere **Android 8+**.

- [Mokai-arm64-v8a.apk](https://github.com/swbasmx/Mokai/releases/latest/download/Mokai-arm64-v8a.apk) — 64 bits (arm64-v8a)
- [Mokai-armeabi-v7a.apk](https://github.com/swbasmx/Mokai/releases/latest/download/Mokai-armeabi-v7a.apk) — 32 bits (armeabi-v7a)

Antes de actualizar, crea una copia en Ajustes e instala el APK sobre la versión anterior, sin desinstalar. La suma SHA-256 está en [GitHub Releases](https://github.com/swbasmx/Mokai/releases/latest).

## Compilación

- Kotlin + Jetpack Compose
- JDK 17 · Android SDK 35 · Gradle 8.9

```bash
# 64 bits (arm64-v8a)
gradle testDebugUnitTest assembleDebug -Pabi=arm64-v8a

# 32 bits (armeabi-v7a)
gradle testDebugUnitTest assembleDebug -Pabi=armeabi-v7a
```

## Privacidad

Mokai guarda los datos en el dispositivo. La app no cifra la base local por su cuenta, no usa anuncios ni cuentas remotas. Los enlaces externos se abren en el navegador. Más detalles en [PRIVACY.md](PRIVACY.md).

## Idiomas

- Español: [README.md](README.md)
- English: [README.en.md](README.en.md)
