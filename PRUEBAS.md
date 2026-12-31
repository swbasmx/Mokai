# PRUEBAS

## Rediseño 1.1.0

- [ ] Actualizar desde 1.0.0 sin desinstalar. Conservar cuentas, movimientos, fotos, monedas y ajustes.
- [ ] En deuda, ahorro con meta y proyecto, comprobar que ya no hay recuadro «Debo» ni barra horizontal.
- [ ] Deuda con $3,500 abonados de $7,000: la portada muestra un anillo al 50 % y la cabecera «Pendiente de pago».
- [ ] Ahorro de $9,000 con meta de $20,000: anillo al 45 %; ahorro libre sin anillo. Proyecto sin anillo.
- [ ] Circular, redondeada y rectangular: el anillo respeta la forma, no recorta la foto y se ve legible en tema claro y oscuro.
- [ ] Acciones circulares: Abonar/Cargo/Liquidar, Depositar/Retirar, Gasto/Estadísticas. Registrar cada operación y comprobar que Liquidar pide confirmación.
- [ ] Al desplazar el historial, el encabezado muestra miniatura, nombre y saldo; aparece el botón flotante con la acción principal y desaparece al volver arriba.
- [ ] El icono de lupa abre búsqueda en la barra superior; probar texto, limpiar, cerrar, filtros Hoy/Semana/Mes y regresar con el botón del sistema.
- [ ] En proyecto, abrir administrar secciones desde el menú ⋮; el carrusel solo muestra secciones y +. Probar pulsación larga, reordenar, renombrar y eliminar.
- [ ] Elegir densidad Compacta, Normal y Amplia en Ajustes → Apariencia y reabrir la app: la preferencia permanece.
- [ ] Comprobar en inglés todos los textos nuevos y la precisión monetaria de una cuenta USD o JPY.

## Actualización a Flow 1.0.0

- [ ] Con datos ficticios en 0.2.0, exportar una copia y actualizar sin desinstalar. Confirmar MXN, metas, fotos y fechas.
- [ ] Elegir inglés y volver a español. Verificar que los conceptos escritos por el usuario no cambien.
- [ ] Crear un ahorro de 200 JPY y otro de 2.50 USD. Confirmar que Inicio separa los importes y nunca los suma.
- [ ] Crear una sección con +, mantener pulsado para administrar y arrastrar. Renombrarla y revisar sus movimientos.
- [ ] Eliminar un gasto desde ⋮, restaurarlo desde Ajustes → Papelera y comprobar que aparece una sola vez.
- [ ] Duplicar una inversión sin movimientos. Comprobar que conserva secciones y arranca en cero.
- [ ] Exportar un historial largo con acentos y comas en los conceptos; revisar las páginas PDF y columnas CSV.
- [ ] Crear una copia con contraseña. Comprobar que una contraseña incorrecta no reemplaza cuentas y que la correcta recupera las fotos.
- [ ] Activar bloqueo, salir y volver. Cancelar autenticación y comprobar que siguen ocultos los saldos. Desbloquear usando las credenciales del dispositivo.
- [ ] Confirmar en un teléfono ARM de 32 bits los recorridos anteriores con datos ficticios.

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
