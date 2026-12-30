# PRUEBAS

Checklist manual breve (sin marcar) para Mokai en Android 8+ (ARMv7, 32 bits). No se afirma que esté probado; sirve como guía de verificación manual.

## Inicio y navegación
- [ ] La app abre sin cierre inesperado en dispositivo ARMv7 con Android 8+.
- [ ] La vista de inicio permite alternar entre lista y cuadrícula.
- [ ] El resumen se puede ocultar desde Ajustes y volver a mostrar.
- [ ] En pantalla móvil estrecha, los controles principales son visibles, tocables y no se enciman.

## Deudas (saldos verificables)
- [ ] Una deuda de $1,000 con interés fijo de $50 muestra $1,050 pendientes.
- [ ] Un abono de $250 deja $800 pendientes; no se permite abonar $801.
- [ ] Después de reabrir la pantalla de la deuda, el saldo y el historial del abono se conservan.

## Proyecto cerdos (secciones por fecha)
- [ ] Crear Cerdos con $8,000 en Compra inicial y añadir Alimento y Medicina con el botón +.
- [ ] Registrar $900 y $850 en Alimento en fechas distintas y $350 en Medicina.
- [ ] El carrusel muestra $1,750 al elegir Alimento y $10,100 al elegir Todas.

## Ahorros (metas y retiros independientes)
- [ ] Depositar $1,000 para una meta de $5,000: avance del 20 %. Retirar $250: quedan $750.
- [ ] Se puede registrar un retiro en una meta sin afectar el saldo de otras metas.
- [ ] El saldo restante de cada meta refleja solo sus propios movimientos (aportes/retiros).

## Fotos y colores
- [ ] Se puede agregar una foto y queda asociada al registro correcto.
- [ ] La foto se visualiza correctamente al volver a abrir el registro.
- [ ] Los colores seleccionados se aplican y se mantienen al navegar y regresar.

## Persistencia
- [ ] Cerrar la aplicación y volver a abrirla. Comprobar saldos, fechas, portadas y preferencias.

## Accesibilidad y uso en móvil estrecho
- [ ] Texto y botones mantienen tamaño y contraste legibles en pantalla estrecha.
- [ ] Los campos y acciones se pueden usar sin desplazamientos problemáticos.
- [ ] No hay bloqueo de uso por teclado/pantalla al capturar datos en formularios.
