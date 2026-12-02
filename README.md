# EmulaGames Android

La app se llama **EmulaGames**: sirve para jugar a **Game Boy, Game Boy Color, Game Boy Advance, PSP,
PlayStation y recreativas (MAME)**, con un aspecto moderno y un manejo sencillo. (Se llamó EmulaJuegos, luego
EmulaNintendo y, desde el 29-11-2026, EmulaGames.)

- Repositorio: <https://github.com/JaviRoma1984/EmulaGames-Android>
- Carpeta en el PC: `C:\Users\j-f-r\Documents\DEV\Repositorios\EmulaGames Android`

## Cómo se usa

1. **Selecciona tu carpeta de juegos**: en la pantalla principal, pulsa el botón de **tres puntos (⋮)**
   de arriba a la derecha (el menú de configuración) y elige esa opción. Se hace una sola vez, con
   el selector de carpetas del sistema (vale también la tarjeta de memoria). Al elegirla, ese paso
   se ve como hecho (marca verde en el menú, con el nombre de la carpeta y cuántos juegos hay).
   **Hasta que no se elige, las tres consolas salen bloqueadas** (candado) y no se puede entrar; el
   botón ⋮ se pinta de color para recordar dónde ir (y al tocar una consola bloqueada, el aviso
   ofrece abrir el selector).
2. **Elige tu consola**: Game Boy, Game Boy Color o Game Boy Advance. La app recorre la carpeta
   (y sus subcarpetas) y reparte sola los juegos por la extensión del archivo: `.gb` en Game Boy,
   `.gbc` en Game Boy Color y `.gba` en Game Boy Advance. Lo que no es de Game Boy se ignora.
   **MAME (recreativas):** los `.zip` de la carpeta salen en la tarjeta «MAME» (con el título de las más
   conocidas: `pacman.zip` → «Pac-Man»; para el resto, el nombre que lleva el propio núcleo). Las ROM de
   MAME no se incluyen ni se descargan: tienen que ser tuyas y valer para MAME 2003-Plus (la versión 0.78, de
   2004: los `.zip` de un MAME moderno suelen no valer). Si un juego es un clon o necesita BIOS, pon también
   el `.zip` del «padre» o de la BIOS en la misma carpeta. La app sabe de qué `.zip` depende cada juego (tabla
   sacada del núcleo, `app/src/main/assets/mame_juegos.txt`): al jugar copia a su caché solo el `.zip` del
   juego y esos (la primera vez tarda). **Los juegos de Neo Geo (Metal Slug, King of Fighters...) necesitan
   `neogeo.zip`; Bloody Roar 2 necesita `coh1002e.zip`**; las BIOS no salen en la lista, pero se usan solas.
   Si un juego no arranca, el aviso dice exactamente qué `.zip` falta en vez de un simple «error 1» (los de
   Atomiswave y Naomi, como `mslug6.zip`, no existen en este MAME). Se juega con el móvil de lado:
   palanca a la izquierda, **MONEDA** (insertar moneda) y **START**, y seis botones numerados del 1 al 6 a
   la derecha. Las recreativas no guardan la partida: no hay Guardar ni Cargar. Los botones 1 a 6 van en
   **dos columnas de tres, grandes y separados** (el 1 y el 2, los que más se usan, abajo, donde descansa el
   pulgar); casi ninguna recreativa usa los seis, así que en el menú ⋮ puedes pasar a **3 botones enormes**.
   En la lista, los juegos a los que les falta algo salen en ámbar («Falta neogeo.zip», «No existe en este
   MAME») y, al tocarlos, explican qué hay que poner en la carpeta.
   **PSP y PlayStation (Sony):** sus discos son archivos grandes: `.cue` con su `.bin`, `.chd`,
   `.iso`, `.pbp` y `.cso`. Como `.iso`, `.chd`, `.pbp` y `.cso` pueden ser de PSP o de PlayStation, la app mira
   DENTRO de cada archivo para saber de cuál es (la carpeta «PSP_GAME» es de PSP; «SYSTEM.CNF» con «BOOT» es de
   PS1; un `.pbp` con «PSISOIMG» es un juego de PS1 «de la tienda de PSP»). Los juegos de la
   memory stick que son carpetas con un `EBOOT.PBP` salen con el nombre de su carpeta. Al jugar, el disco se
   copia a la caché de la app (solo uno cada vez, para no llenar el móvil; la primera vez tarda).
   La **PlayStation** funciona sin BIOS (con una de emergencia); con la de tu consola (`scph…bin`, 512 KB,
   puesta en la carpeta de juegos) va mejor, y guarda sola el momento exacto como una Game Boy. La **PSP** no
   guarda el momento exacto (los estados pesan decenas de MB): se guarda con el menú del propio juego. Las dos
   se juegan de lado y con **el mismo mando, sin cruceta**: una palanca grande a la izquierda (también «pulsa» la cruceta,
   en 8 direcciones, con zona muerta y un toque suave al engranar), los botones △ ○ ✕ □ grandes a la derecha, Select y
   Start abajo, y arriba L1/L2 y R1/R2 en la PlayStation o solo L y R en la PSP.
   **Mando físico (Bluetooth o USB):** vale en todas las consolas a la vez que el mando de la pantalla. Los cuatro botones
   de la derecha se cruzan por posición, como el RetroPad (el de abajo es B, la ✕ de PlayStation; el de la derecha, A; el de la
   izquierda, Y; el de arriba, X), y se usan la cruceta, L1/R1, L2/R2, Start/Select y las dos palancas (en las consolas sin
   palanca, la izquierda hace de cruceta).
   Los **Joy-Con** de la Switch se usan en horizontal, cada uno con la palanca a la izquierda y SL y SR arriba (en el menú ⋮
   del juego se pueden poner los dos en vertical, como un solo mando). **Para elegir qué hace cada botón del mando:** menú ⋮
   del juego → «Configurar botones del mando», se toca un botón del juego y se pulsa en el mando el que se quiera para él (se
   intercambian, así ninguno se queda sin sitio). Se guarda para todos los juegos de esa consola; la cruceta y las palancas no
   se cambian.
   La **PlayStation 2** se quitó el 29-11-2026 (no tienes juegos suyos): sus discos (`.iso` con «BOOT2», `.chd`
   de DVD...) solo se reconocen para no confundirlos con los de PSP o PS1, y no salen en ninguna lista.
   Si copias juegos nuevos a la carpeta, aparecen solos al volver a la app.
   **Favoritos:** manteniendo pulsado un juego **3 segundos** se marca como favorito (una barra va
   llenando la fila mientras cuenta y vibra al llegar): pasa al principio de la lista, con una
   estrella. Repitiéndolo se quita y vuelve a su sitio por orden alfabético.
3. **Juega**. En Game Boy y Game Boy Color, con la pantalla arriba (el marco ocupa casi todo el ancho
   del teléfono) y los mandos debajo, colocados como en la consola original: cruceta a la izquierda, A y B
   a la derecha, Select y Start abajo. **La Game Boy Advance se juega con el móvil de lado**, como la
   consola: cruceta a la izquierda, pantalla en el medio y A, B, Select y Start a la derecha, con L y R
   arriba. De lado el marco es fino (sin piloto ni rótulo) y la barra de arriba va encima (solo salir y
   menú, en las esquinas), así la pantalla del juego usa todo el alto. Cruceta y botones llevan una línea
   clara alrededor para verlos bien (y se ponen blancos al pulsarlos).
4. **No hay botones de Guardar ni Cargar: la partida se guarda sola.**
   - Al salir (o al irse la app a segundo plano) se guarda **el momento exacto**, y al volver a abrir el
     juego **continúa justo donde lo dejaste**. Para empezar desde la pantalla de inicio, «Reiniciar
     juego» del menú ⋮.
   - Las partidas que el propio juego guarda con su menú (la «pila» del cartucho: Pokémon, Zelda...)
     funcionan como en la consola original y también se conservan solas.
   - Si el cartucho se guardó después del último autoguardado, no se continúa desde ese autoguardado
     (sería volver atrás): el juego empieza normal y eliges «continuar» en su propio menú.
   - Las recreativas (MAME) no guardan la partida.
5. En el menú ⋮: reiniciar, imagen y colores (verde clásico, Pocket, Light o grises; filtro nítido,
   suave o rejilla LCD), silenciar y avance rápido x2.

La opción «Abrir carpeta de juegos» del menú ⋮ de la pantalla principal (y el botón de la carpeta arriba
en cada lista) abre la carpeta de juegos en el explorador de archivos del teléfono. Las versiones «gemelas» usan los mismos juegos que su familia:
**Game Boy Pocket y Light** juegan en «Game Boy» (y se imitan con las paletas), **Advance SP y Micro**
en «Game Boy Advance».

> Usa solo copias de juegos que tengas en propiedad. La app no trae ni descarga ningún juego
> comercial; solo incluye unas demos propias (ver abajo).

## Enviar el juego a la tele (Android TV / Google TV)

Desde un juego: menú ⋮ → **«Enviar a la tele»**. La app busca por wifi los aparatos (tele, tablet) que
tengan abierta la app **EmulaGames TV** (módulo `tv`) y les manda la imagen del juego (~30 fotogramas por
segundo, JPEG por TCP, puerto 38650). Los mandos siguen en el móvil y **el sonido sigue saliendo por el
móvil**. La lista solo enseña aparatos con esa app **abierta**; no detecta teles o Chromecast en general.

La búsqueda usa dos métodos a la vez, porque cada uno falla en algunas redes: los anuncios automáticos
(NSD/mDNS) y recorrer las direcciones de la wifi preguntando si ahí hay una app de la tele (así sale aunque el
router no deje pasar los anuncios, y con el nombre del aparato). El botón «Buscar otra vez» repite la búsqueda.
Si aun así no aparece (red de invitados o router con «aislamiento de clientes»), se escribe su dirección IP, que
enseña la pantalla de espera de la app de la tele.

Instalar la app en una Xiaomi Mi Box / Android TV (una sola vez): en la tele, Ajustes → Preferencias del
dispositivo → Acerca de → pulsar 7 veces «Compilación»; luego Opciones para desarrolladores → Depuración
USB. Desde el PC: `adb connect <IP de la tele>:5555` y
`adb install tv/build/outputs/apk/debug/tv-debug.apk` (la tele pide permitir la conexión). Después se abre
desde la lista de apps de la tele.

**Tablet Android (8.0 o superior):** vale el mismo `tv-debug.apk`; se instala con la tablet por USB
(`adb install`) o copiando el archivo y permitiendo instalar de orígenes desconocidos, y sale con su icono
«EmulaGames TV». Móvil y tablet deben estar en la misma wifi (o la tablet, conectada al punto de acceso
del móvil; entonces puede hacer falta escribir su IP). Un iPad no vale.

El protocolo está en `tvlink/` y hay herramientas de prueba sin tele en
`tools/tele_receptor_prueba.py` (hace de tele en el PC) y `tools/tele_emisor_prueba.py` (hace de móvil).

## Cómo está hecha

| Pieza | Qué es |
|---|---|
| Interfaz | Kotlin + Jetpack Compose (Material 3), tema oscuro, solo vertical |
| Motor | [LibretroDroid](https://github.com/Swordfish90/LibretroDroid) 0.14.0: carga el núcleo, dibuja con OpenGL, reproduce el audio y serializa el estado |
| Núcleo | [mGBA](https://github.com/libretro/mgba) (Game Boy, Color y Advance), `app/src/main/jniLibs/arm64-v8a/libmgba_libretro_android.so` — ver [cores/LEEME.md](cores/LEEME.md) |
| Núcleo MAME | [MAME 2003-Plus](https://github.com/libretro/mame2003-plus-libretro) (recreativas), `app/src/main/jniLibs/arm64-v8a/libmame2003_plus_libretro_android.so` (44 MB) — ver [cores/LEEME.md](cores/LEEME.md) |
| Carpeta de juegos | Selector de carpetas del sistema con permiso persistente (sin permisos especiales de almacenamiento). Para jugar, el juego se copia una vez a la caché de la app, porque el núcleo necesita un archivo de verdad |
| Guardado | Autoguardado (estado completo del emulador, gzip) y pila del cartucho, en el almacenamiento privado de la app (`files/partidas/<juego>/`) |

```
app/src/main/java/com/emulajuegos/app/
  MainActivity.kt          pantalla principal (consolas -> juegos; la carpeta se elige en el menú ⋮)
  data/                    consolas, carpeta enlazada (LinkedFolder), biblioteca (GameLibrary), partidas (GameSaves), ajustes
  ui/                      pantalla principal (ConsoleListScreen), lista de juegos, navegación (HomeHost)
  player/                  GameActivity, EmulatorSession (motor), PlayerScreen (marco y menús), GamePad (mandos táctiles)
tools/                     generadores de las ROM de demostración (Python)
cores/LEEME.md             de dónde viene el núcleo y cómo actualizarlo
```

> El nombre de la app es **EmulaGames**, pero el identificador interno del paquete sigue siendo
> `com.emulajuegos.app` (carpetas `com/emulajuegos/...`): cambiarlo crearía una app nueva en el móvil y
> se perderían la carpeta elegida, las partidas y los favoritos. Por lo mismo siguen con el nombre viejo el
> tipo de servicio que anuncia la app de la tele (`_emulanintendo._tcp`) y la marca `.emulanintendo` de los
> archivos de la PSP: no se ven y cambiarlos solo obligaría a repetir cosas.

### Demos propias

`Demo EmulaGames` son programas escritos para esta app (sin derechos de nadie); se ven en cada
consola y sirven para probar sin ninguna ROM comercial:

- **Game Boy / Game Boy Color** (`python tools/crear_demo_gb.py`): la cruceta mueve una pelota,
  A/B/Select suman 1/10/100 a un contador que se guarda en la «pila» del cartucho y Start lo pone
  a cero; ocho casillas se iluminan al pulsar cada botón.
- **Game Boy Advance** (`python tools/crear_demo_gba.py`): un mando dibujado con las 10 teclas
  (L y R incluidas), cada una se ilumina de un color al pulsarla, y una barra de fotogramas que
  sirve para comprobar que el juego continúa donde se dejó.

## Compilar e instalar

Requisitos: Android SDK (plataforma 35) y JDK 21 o superior (en este PC, `jdk-23`).

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-23'
.\gradlew.bat assembleDebug testDebugUnitTest
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r app\build\outputs\apk\debug\app-debug.apk
```

Para probar en el móvil una copia aparte (con sus propios datos, sin tocar los reales):
`.\gradlew.bat assembleDebug '-PidSuffix=.pruebas'` (paquete `com.emulajuegos.app.pruebas`).

## Licencias de terceros

- **LibretroDroid** — GPL-3.0, por eso este proyecto se distribuye también bajo GPL-3.0 (ver `LICENSE`).
- **mGBA** — MPL-2.0 (código fuente en los enlaces de `cores/LEEME.md`).
- **MAME 2003-Plus** — licencia de MAME (uso **no comercial**; código fuente en los enlaces de `cores/LEEME.md`).

## Norma de trabajo y fases

Después de cada avance se enseña esta tabla completa. **✅ solo cuando lo ha comprobado el
usuario** en su móvil; 🟡 = hecho, pendiente de su visto bueno (la nota de la fila dice qué he
probado yo en el móvil); ⬜ = sin empezar.

| Fase | Qué incluye | Estado |
|---|---|---|
| F1 | Proyecto base: motor LibretroDroid + núcleo mGBA, icono, instalación por USB | ✅ |
| F2 | Pantalla principal: consolas bloqueadas hasta elegir la carpeta de juegos (paso hecho en verde), todo repartido en vertical sin scroll; la carpeta se elige ahora en el menú ⋮ (ver F12) | ✅ |
| F3 | Reparto automático de los juegos de la carpeta por consola (.gb / .gbc / .gba) y lista de juegos de cada una | ✅ |
| F4 | Pantalla de juego vertical: marco de consola a casi todo el ancho + mandos de Game Boy | ✅ |
| F5 | Guardado de partidas: Guardar / Cargar en 3 ranuras + autoguardado + pila del cartucho (los botones los sustituye F17) | ✅ |
| F6 | Abrir la carpeta de juegos en el explorador de archivos | ✅ |
| F7 | Probar con juegos reales de Game Boy | ✅ |
| F8 | Probar con juegos reales de Game Boy Color | ✅ |
| F9 | Probar con juegos reales de Game Boy Advance (mandos L/R) | ✅ |
| F10 | Mandos más grandes (cruceta, A/B, Select/Start) y A/B más a la izquierda, con más hueco respecto a la cruceta | ✅ |
| F11 | Favoritos: mantener 3 s un juego lo sube al principio de la lista; al quitarlo vuelve a su sitio | ✅ |
| F12 | Botón de tres puntos (⋮) en la pantalla principal con el menú de configuración: ahí se elige la carpeta de juegos (marca verde al hecho) y se abre en el explorador; las consolas se reparten en vertical sin la tarjeta de la carpeta | ✅ |
| F13 | Enviar el juego a la tele por wifi: app «EmulaGames TV» (módulo `tv`) y opción «Enviar a la tele» en el menú del juego | 🟡 (probado por mí: envío desde tu móvil real a un receptor en el PC, 28,8 fps, y la app de la tele con búsqueda automática en un emulador; falta probarlo en tu Mi Box y en tu tablet) |
| F14 | Game Boy Advance en horizontal (cruceta · pantalla · botones, L y R arriba) y línea perimetral clara en cruceta, botones y pastillas | ✅ |
| F15 | Consola nueva: MAME (arcade, núcleo MAME 2003-Plus): juegos `.zip`, moneda y 6 botones; sin Guardar/Cargar; pantalla de lado más grande; BIOS fuera de la lista y aviso de qué falta si un juego no arranca | ✅ |
| F16 | Pantalla del juego más grande con el móvil de lado (GBA y MAME): marco fino sin piloto ni rótulo y la barra de arriba encima con solo salir y menú | ✅ |
| F17 | Sin botones de Guardar ni Cargar en ninguna consola: la partida se guarda sola al salir y el juego continúa donde lo dejaste (la pila del cartucho sigue como en el original; «Reiniciar juego» empieza de cero) | ✅ |
| F18 | Consola nueva: PSP (PPSSPP), con su palanca y los botones △ ○ ✕ □; comprueba el archivo antes de abrirlo (un `.iso` que no es de PSP cerraba la app) | 🟡 (el núcleo carga y arranca en tu móvil; sin probar con un juego de PSP de verdad: los de la carpeta «Juegos psp» eran de PS1) |
| F19 | Consola nueva: PlayStation (PCSX ReARMed), con L1/L2/R1/R2 y las dos palancas; reconoce `.cue`+`.bin`, `.chd`, `.iso` y `.pbp` mirando dentro | ✅ |
| F20 | Consola nueva: PlayStation 2 (ARMSX2) | ↩ retirada en F23 (nunca llegó a jugarse: no tenías BIOS de PS2 ni juegos suyos) |
| F21 | MAME: botones 1–6 en dos columnas, más grandes (o 3 enormes desde el menú) y la lista dice qué le falta a cada juego | ✅ |
| F22 | Icono de la PlayStation con la forma de la consola (caja gris baja y ancha con la tapa redonda del disco, los dos puertos de mando y las ranuras de tarjeta) | ✅ |
| F23 | Quitada la consola PlayStation 2 y su núcleo ARMSX2 (la app pesa 12,5 MB menos; sus discos solo se reconocen para no confundirlos con los de PSP o PS1) | ✅ |
| F24 | Cambio de nombre a **EmulaGames**: icono del móvil, pantalla principal, rótulo del marco de la Game Boy, app de la tele («EmulaGames TV»), demos, README, carpeta del PC y repositorio de GitHub | ✅ |
| F25 | Mando de PlayStation sin la palanca derecha y con los botones △ ○ ✕ □ más grandes (ocupan ~84 % del ancho de su mitad, antes ~69 %) y en el medio de la altura | 🟡 (instalado en tu móvil; lo estás probando tú, sin que yo lo haya visto en pantalla) |
| F26 | PlayStation sin cruceta: una sola palanca grande en el medio (a la altura de los botones), que también hace de cruceta (8 direcciones con histéresis) y lleva zona muerta, recorrido corto (máximo con el dedo al 85 % del radio) y un toque suave al engranar | 🟡 (instalado en tu móvil; sin verlo yo en pantalla) |
| F27 | Mando físico Bluetooth/USB en todas las consolas: botones cruzados por posición (abajo = B), cruceta, L1/R1, L2/R2, Start/Select y las dos palancas, sumados a los de la pantalla | 🟡 (hecho; lo has usado con tus Joy-Con en la tablet, ver F38; falta tu visto bueno a esta fila) |
| F28 | Pantalla principal: «Elige tu consola» (antes decía «Elige tu Game Boy») | 🟡 (instalado) |
| F29 | Listas de juegos: «Buscando juegos…» con una ruedita mientras se lee la carpeta (antes decían «Aún no hay juegos» hasta acabar, p. ej. tras volver de una caída) | 🟡 (hecho; sin verlo en pantalla) |
| F30 | Si el emulador se cae al abrir un juego y la app se cierra, al volver sale un aviso con el nombre del juego | 🟡 (hecho; probado solo con pruebas automáticas de lo demás, el aviso sin ver) |
| F31 | Un ISO de PSP al que le falta un trozo (copia o descarga a medias) se rechaza con un aviso («faltan unos N MB») en vez de hacer caer el emulador; se mira dónde acaba el último archivo de la imagen, no el tamaño que dice la cabecera | 🟡 (hecho con pruebas automáticas; en tu carpeta salen incompletos Cars y Castlevania) |
| F32 | Icono del escritorio de Android igual que el de la cabecera de la app: el mando blanco sobre el degradado violeta (también en versión de una sola tinta para los iconos con tema de Android 13 o superior) | ↩ sustituido por F36 (cambio de logo) |
| F33 | PlayStation: L1, L2, R1 y R2 más grandes y cómodos de pulsar (84 % del ancho de su mitad y 11,5 % del alto cada uno, antes 62 % y 7,5 %) y con zonas de toque que ya no se solapan | 🟡 (hecho; sin verlo en pantalla) |
| F34 | PSP con el mismo mando que la PlayStation: sin cruceta, palanca grande que también hace de cruceta y los cuatro botones △ ○ □ ✕ grandes; solo L y R arriba (anchos y altos) | 🟡 (hecho; sin verlo en pantalla) |
| F35 | Modo seguro de la PSP: un juego que tumbó la app se abre después con la CPU interpretada y sin memoria rápida (más lento, pero sin lo que más suele fallar), y el aviso de caída ofrece «Reintentar ahora» | 🟡 (hecho; probando con Atari classics y Sega Rally Revo, que se caen) |
| F36 | Logo nuevo, un invasor de píxeles (Space Invaders) verde sobre fondo casi negro, con la rejilla entre píxeles: arriba a la izquierda de la app y como icono del escritorio (también en versión de una sola tinta para los iconos con tema de Android 13 o superior) | 🟡 (hecho; instalado, sin verlo en tu escritorio) |
| F37 | Marco de la pantalla de juego: las esquinas de la imagen ya no pisan las curvas del marco ni del bisel; las capas son concéntricas (marco 26 dp, bisel y pantalla con el radio de la de fuera menos lo que se meten) y las esquinas de la imagen se redondean; vale para todas las consolas (Game Boy, Color, Advance, PSP, PlayStation y MAME) | 🟡 (hecho; lo vi en tu móvil con Game Boy, Advance y PSP; PlayStation, Color y MAME usan el mismo marco) |
| F38 | Joy-Con de la Switch, cada uno **en horizontal** con la palanca a la izquierda y SL y SR arriba: la palanca hace de cruceta, los cuatro botones valen por el sitio que ocupan, SL y SR son L y R, − o + es Start y la captura o la casita, Select; en el menú ⋮ del juego se puede pasar a los dos en vertical como un solo mando. Un mando que se apaga suelta lo que tenía pulsado | ✅ |
| F39 | «Configurar botones del mando» en el menú ⋮ del juego: se toca un botón del juego y se pulsa en el mando físico el que se quiera para él (se intercambian, así no se pierde ninguno); al pulsar un botón del mando se ilumina lo que hace; se guarda por consola y se puede dejar como venía | ✅ |
