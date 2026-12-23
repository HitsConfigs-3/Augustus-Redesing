# Verificación de IP del proxy en el navegador

## Problema

Algunos servidores (por ejemplo Universo) piden abrir un enlace de verificación
desde la misma IP con la que entra el juego. El Proxy Manager de Augustus conecta
directamente por SOCKS4/SOCKS5 con usuario y contraseña, pero las extensiones de
Chrome/Edge no pueden enviar credenciales SOCKS5, así que la extensión falla.

## Solución

Botón **Verify IP in browser** en la tarjeta CONNECTION del Proxy Manager. Usa,
por este orden: la dirección escrita en el formulario, el proxy seleccionado en
la lista o el proxy conectado. Desactiva el botón si no hay ninguno.

Al pulsarlo:

1. Un puente HTTP local (`ProxyBrowserBridge`) escucha solo en `127.0.0.1`
   (puerto fijo 47821, o uno libre si está ocupado). El navegador se conecta sin
   credenciales y el puente abre el túnel SOCKS4/SOCKS5 con las credenciales
   guardadas. HTTPS va por `CONNECT`; HTTP plano se reenvía reescribiendo la URI
   absoluta. Los nombres de host se envían al proxy (DNS remoto, tipo SOCKS5h).
2. Se comprueba la IP de salida a través del puente (`api.ipify.org`,
   `checkip.amazonaws.com`). Si falla, no se abre el navegador y el estado de la
   cabecera muestra el motivo (por ejemplo, autenticación SOCKS5 rechazada).
3. Si el portapapeles contiene un enlace http/https se abre ese enlace; si no,
   `https://api.ipify.org` para ver la IP.
4. Se lanza Chrome, Edge, Brave o Chromium con un perfil propio
   (`augustus/browser/verify-profile`), `--proxy-server=http://127.0.0.1:<puerto>`,
   sin QUIC y con WebRTC restringido a UDP proxeado.
5. El estado muestra `Chrome/Edge open - proxy IP x.x.x.x`.

El puente es único por partida. Si se verifica otro proxy, se reutiliza el mismo
puerto, se cambia el upstream y se cierran los túneles keep-alive abiertos para
que una recarga en la ventana ya abierta salga por la nueva IP. Los hilos son
daemon y el socket escucha solo en loopback.

Si el proxy rota IP por conexión, la verificación solo coincidirá cuando el
usuario use una sesión sticky en ambos lados.

## Verificación

`work/optionstest/ProxyBridgeProbe.java` (sin juego ni navegador) cubre: SOCKS5
con autenticación (HTTP plano y túnel CONNECT bidireccional), errores legibles del
upstream, credenciales incorrectas o ausentes, SOCKS5 sin autenticación, SOCKS4a
con hostname remoto y cierre de túneles al cambiar de upstream.
