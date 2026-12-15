# Sonido de bloqueo propio

En **KillAura → Interactions** y **AutoBlock**, cada módulo guarda su propio
interruptor `BlockhitSound` (apagado por defecto). Al activarlo aparecen los
controles nativos del ClickGUI de Augustus:

- `BlockhitSoundType`: Anvil (inicial), Hitmarker, Orb, Pling, Break, IronGolem, Pop o Ghostly.
- `BlockhitSoundVolume`: de 0 a 2, con dos decimales e inicial 0.80. Cero silencia el efecto.

Un detector compartido comprueba el daño del jugador local mientras bloquea
o hasta 6 ticks después. Como en el ZIP, exige que otro jugador a 4 bloques
o menos haya iniciado un ataque en los últimos 14 ticks. No reproduce golpes
recibidos por terceros. Reinicia el seguimiento al cambiar de jugador o mundo
o al desactivar la función.

Si ambos módulos tienen el efecto activo, KillAura tiene prioridad cuando
gestiona el bloqueo (objetivo presente y BlockMode distinto de None); en
otro caso se usa AutoBlock. Un golpe solo debe producir un sonido.

Se reutilizan los seis sonidos de Minecraft y el Hitmarker ya registrado.
Se incorpora y registra `ghostly.ogg` del ZIP. El tono varía entre 0.9 y 1.1
como en el original. Todos los sonidos son locales.

Verificar compilación, empaquetado de los OGG, visibilidad y persistencia de
ajustes, detección con ambos módulos, silencio sin bloqueo o ante daño ajeno,
y reinicio del detector al cambiar de mundo.
