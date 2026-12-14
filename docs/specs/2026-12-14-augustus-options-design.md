# Augustus Options

Referencia visual: `GuiOptions` del cliente. Mantener las siete pestañas superiores inclinadas,
la selección blanca, el fondo difuminado, los tamaños Inter, el espaciado y las indicaciones de
teclado. Ajustar las dos columnas al ancho disponible y permitir desplazamiento cuando falte altura.
El marco común controla la navegación y las vistas conservan sus funciones.

- Cuentas: lista a la izquierda; perfil seleccionado y acciones a la derecha. Separar añadir
  cuenta de gestionar la selección. Diferenciar selección y sesión activa, incluso con nombres iguales.
  Ofrecer añadir si la lista está vacía. Mostrar progreso y errores sin descartar la sesión anterior.
- Proxies: lista y controles de conexión separados de la edición, con estado visible.
- IRC: agrupar cuenta, red y chat con información de conexión y vínculo.
- Migración: separar origen y acciones del resultado o error.
- Fondos: filtros, selección y vista previa del fondo, con indicación del activo.
- Cambios y créditos: secciones legibles con navegación y desplazamiento para contenido largo.

Cambiar de perfil es una decisión explícita que prevalece sobre la restauración automática de IRC.
Confirmar la retirada local por nombre. Quitar el perfil activo deja una sesión local temporal;
quitar uno inactivo conserva la sesión actual. Borrar el vínculo y caché de IRC que correspondan
al perfil retirado y guardar la decisión. Una respuesta atrasada no debe reactivar el perfil.
No eliminar la cuenta de Microsoft ni modificar los demás ajustes de Minecraft.

Verificar compilación, distribución a varias escalas, interacción y casos de sesión con datos
de prueba: cambio, fallo, cancelación, retirada, reconexión y persistencia.
