<p align="center">
  <img src="design/flow.svg" alt="Mokai" width="120">
</p>

<h1 align="center">Mokai</h1>

<p align="center">
  Lleva la cuenta de lo que debes, lo que inviertes y lo que ahorras.
</p>

<p align="center">
  <a href="#descarga">Descargar</a> · <a href="README.en.md">English</a> · <a href="PRIVACY.md">Privacidad</a> · <a href="CHANGELOG.md">Novedades</a>
</p>

---

## ¿Qué es Mokai?

Mokai es una aplicación gratuita y de código abierto para Android que funciona como una libreta de finanzas personales. Tú anotas cada compra, abono o depósito y Mokai calcula cuánto debes, cuánto te ha costado un proyecto o cuánto te falta para alcanzar una meta.

Funciona **sin conexión, sin registro y sin anuncios**. Tus movimientos se guardan en tu dispositivo y no necesitas vincular tu banco.

## Un vistazo a Mokai

<p align="center">
  <a href="captures/inicio.jpg"><img src="captures/inicio.jpg" alt="Inicio: las tres cuentas y sus saldos" width="23%"></a>
  <a href="captures/deuda.jpg"><img src="captures/deuda.jpg" alt="Deuda: saldo pendiente en Ferretería del Norte" width="23%"></a>
  <a href="captures/inversion.jpg"><img src="captures/inversion.jpg" alt="Inversión: gastos de la cafetería por sección" width="23%"></a>
  <a href="captures/ahorro.jpg"><img src="captures/ahorro.jpg" alt="Ahorro: depósitos y avance para comprar una moto" width="23%"></a>
</p>
<p align="center"><sub>Inicio · Deudas · Inversiones · Ahorros — Toca una captura para ampliarla.</sub></p>

En **Inicio** ves todas tus cuentas. En Mokai, una cuenta es un registro independiente para una deuda, un proyecto o un ahorro. Puedes buscarla por nombre, filtrar por tipo o tocar el ojo para ocultar los importes.

### ¿Qué tipo de cuenta elijo?

| Tipo | Para qué sirve | Ejemplo de las capturas |
|---|---|---|
| **Deuda** | Registra lo que debes o lo que te deben y descuenta cada abono o cobro. | Debes $100 en la ferretería. Si abonas $40, quedan $60 pendientes. |
| **Inversión** | Organiza los gastos de un proyecto en secciones que tú nombras. | En la cafetería gastaste $1,500 en empleados, $2,500 en material y $2,000 en renta. Total invertido: **$6,000**. |
| **Ahorro** | Registra depósitos y retiros, con o sin una meta. | Llevas $1,989 para una moto de $250,000. Te faltan $248,011. |

## Descarga

Necesitas **Android 8 o posterior**. Elige el archivo APK (el instalador de Android) que corresponda a tu teléfono. Cuando termine la descarga, abre el archivo y toca **Instalar**.

- **[Descargar para Android de 64 bits](https://github.com/swbasmx/Mokai/releases/latest/download/Mokai-arm64-v8a.apk)** · ARM64, habitual en teléfonos recientes.
- **[Descargar para Android de 32 bits](https://github.com/swbasmx/Mokai/releases/latest/download/Mokai-armeabi-v7a.apk)** · ARMv7.

Antes de actualizar, crea una copia en Ajustes e instala el APK sobre la versión anterior, sin desinstalar. La suma SHA-256 está en [GitHub Releases](https://github.com/swbasmx/Mokai/releases/latest).

## Tu primer movimiento

1. En **Inicio**, toca **+ Añadir** y elige el tipo de cuenta.
2. Escribe un nombre, elige la moneda y completa los datos iniciales. Puedes usar una foto o un icono como portada.
3. Guarda la cuenta y ábrela. Por ejemplo, en la inversión **Cafetería**, toca **+** junto a las secciones, crea **Renta** y selecciónala.
4. Toca **Gasto**, escribe el importe, revisa la fecha y guarda. Verás el movimiento en **Renta** y en **Todas**, pero se suma una sola vez.

Cada cuenta tiene su propia moneda. Mokai muestra los totales por separado y no convierte divisas. Registrar un gasto en una inversión tampoco descuenta dinero de tus ahorros.

## Preguntas frecuentes

**¿Cómo corrijo un error?** Toca el movimiento para editarlo. Para editar o eliminar una cuenta completa, abre **⋮** junto a su nombre en Inicio. Puedes recuperar lo eliminado durante 30 días en **Ajustes → Papelera**.

**¿Cómo encuentro un pago?** Abre la cuenta y toca la lupa para buscar por concepto o fecha. El historial muestra primero lo más reciente. Toca el icono de orden junto a **Movimientos** para cambiarlo solo en esa cuenta.

**¿Puedo compartir un informe?** Abre **⋮** dentro de la cuenta. Elige **PDF** para compartir el informe o **CSV** para trabajar con los datos en una hoja de cálculo.

**¿Cómo paso mis datos a otro teléfono?** En **Ajustes → Copias de seguridad**, crea una copia manual `.mokai`. Puedes protegerla con contraseña. Pasa el archivo al otro teléfono, abre **Copias de seguridad → Abrir archivo**, revisa el resumen y confirma. Restaurar reemplaza los datos de destino.

También puedes programar copias semanales o mensuales. Se conservan las cinco últimas **sin cifrar**, así que elige una carpeta privada. El bloqueo de la app protege el acceso, pero no cifra los archivos locales. [Leer la política de privacidad](PRIVACY.md).

## Ayuda y código fuente

[Reportar un problema o sugerir una mejora](https://github.com/swbasmx/Mokai/issues/new/choose) · [Licencia GPL-3.0](LICENSE)

<details>
<summary>Compilar Mokai desde el código fuente</summary>

- Kotlin + Jetpack Compose
- JDK 17 · Android SDK 35 · Gradle 8.9

```bash
# 64 bits (arm64-v8a)
gradle testDebugUnitTest assembleDebug -Pabi=arm64-v8a

# 32 bits (armeabi-v7a)
gradle testDebugUnitTest assembleDebug -Pabi=armeabi-v7a
```

</details>
