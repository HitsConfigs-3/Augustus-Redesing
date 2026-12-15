# Augustus 3.0 Beta: primer arranque e integridad

Objetivo: entregar una beta local para Windows x64 con el instalador, el
launcher y el cliente de la misma compilación.

1. **Protocolo.** El selector actual enviará a ViaVersion el protocolo de
   servidor elegido para la sesión. El juego base es 1.8.9. Sin launcher se
   respeta la preferencia del cliente. Se podrá cambiar dentro de Multijugador.
2. **Java.** Si falta Java 8 x64, ofrecer desde la pantalla de inicio descargar
   Temurin JRE 8 x64 de Adoptium. Solo tras la aceptación, comprobar tamaño y
   SHA-256, extraer en una carpeta privada del usuario y continuar el arranque.
   Mostrar estado y permitir reintentar ante fallos. No modificar el Java global.
3. **Archivos.** Comprobar contenido y reparar automáticamente JAR y bibliotecas
   nativas a partir del paquete local antes de jugar. Usar el JAR que identifica
   el paquete, sin elegir otro por orden alfabético. Preservar datos de usuario.
4. **Actualizaciones.** Exigir el SHA-256 del archivo que publica la API de GitHub.
   Si falta o falla, conservar el ejecutable instalado y mostrar el motivo.
   La comprobación de integridad no sustituye la firma del editor.
5. **Entrega.** Compilar cliente y ejecutables, crear una carpeta separada de
   beta local y verificar la cadena instalador → launcher → JAR. Probar protocolos,
   Java en carpeta aislada, archivos de igual tamaño con contenido distinto y
   descargas incorrectas. Documentar cómo repetir el empaquetado.

Se conserva el estilo y el idioma de los controles del launcher actual. La
publicación pública, la firma comercial y la redistribución del juego quedan
fuera de esta prueba local.
