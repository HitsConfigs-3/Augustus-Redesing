# Performance Manager

En `Options → Video Settings → Performance`, los controles del gestor aparecerán
antes de las opciones de OptiFine. Seguirán las filas, tipografía y controles de
Augustus Options. El gestor usa los ajustes actuales hasta que se elige un perfil.

| Perfil | Distancia | Gráficos | Partículas | Sombras de entidades | Oclusión ambiental |
| --- | ---: | --- | --- | --- | --- |
| Low End | 4 | Fast | Minimal | No | Off |
| Balanced | 8 | Fast | Decreased | Sí | Minimum |
| High Quality | 12 | Fancy | All | Sí | Maximum |

Antes de cambiar de perfil, guardar los valores personalizados en la carpeta de
juego. Custom permite recuperarlos incluso tras reiniciar. Cambiar un ajuste
gestionado a mano se refleja en la selección. Si la copia falla, se conserva la
configuración activa y se informa al jugador. No se aplican perfiles por defecto.

La prueba se inicia en un mundo, con un breve calentamiento y 30 segundos de juego
activo. Se suspende al abrir menús o perder el foco, se cancela al salir del mundo o
cambiar de perfil y también se puede cancelar a mano. Mostrar progreso y resultado
en el juego, sin un monitor permanente. La pestaña muestra la última medición y
la anterior de la sesión: FPS medios, 1% low (inverso del tiempo medio del 1% de
fotogramas más lentos) y milisegundos medios por fotograma. Sin mediciones, indicar
cómo iniciar la primera. Comparar jugando en la misma escena con los mismos límites
de FPS. No inferir mejoras a partir del nombre del perfil.

Verificar persistencia, restauración, series conocidas de tiempos, pausas y
cancelación. Compilar y volver a empaquetar la beta local en `dist/beta`.
