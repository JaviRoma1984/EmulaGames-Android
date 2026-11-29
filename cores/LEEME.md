# Núcleos de emulación

La app no emula nada por sí sola: carga un **núcleo libretro** (una librería nativa) a
través de [LibretroDroid](https://github.com/Swordfish90/LibretroDroid). Los núcleos van
dentro del APK, en `app/src/main/jniLibs/arm64-v8a/`, y **tienen que llamarse `lib*.so`**
(Android solo extrae las librerías con ese nombre).

## Incluido

| Archivo en `jniLibs/arm64-v8a/` | Para qué | Licencia |
|---|---|---|
| `libmgba_libretro_android.so` | Game Boy, Game Boy Color y Game Boy Advance | MPL-2.0 |
| `libmame2003_plus_libretro_android.so` | MAME (recreativas, juegos `.zip`) | licencia de MAME (no comercial) |
| `libppsspp_libretro_android.so` | PSP (PPSSPP) | GPL-2.0 o posterior |
| `libpcsx_rearmed_libretro_android.so` | PlayStation (PCSX ReARMed) | GPL-2.0 |

- **Origen:** servidor oficial de compilaciones de libretro,
  `https://buildbot.libretro.com/nightly/android/latest/arm64-v8a/mgba_libretro_android.so.zip`
  (descargado el 27-11-2026; el zip pesa 419.371 bytes).
- **Archivo extraído** (`mgba_libretro_android.so`, renombrado con el prefijo `lib`):
  2.472.240 bytes, SHA-256
  `b5a6ed40ede735ea7f1d56916f4ceed8c2aabe4d481fe3383ae2b5e5485b6545`.
- **Código fuente:** <https://github.com/libretro/mgba> (adaptación a libretro) y
  <https://github.com/mgba-emu/mgba> (emulador original, MPL-2.0).

### MAME 2003-Plus

- **Origen:** servidor oficial de compilaciones de libretro,
  `https://buildbot.libretro.com/nightly/android/latest/arm64-v8a/mame2003_plus_libretro_android.so.zip`
  (descargado el 28-11-2026; el zip pesa 9.913.782 bytes, SHA-256
  `cebbaf4a1d2b4f3c69632ceb17f7edfffaef07ed437ad12943b17d5e993b05b0`).
- **Archivo extraído** (`mame2003_plus_libretro_android.so`, renombrado con el prefijo `lib`):
  44.301.760 bytes, SHA-256 `fd3d36aa81ce4912db63e5f319d2156d71f07eddb418472cd6195468fdb18911`.
  Comprobado: librería ELF de 64 bits para aarch64 que exporta la interfaz libretro.
- **Código fuente:** <https://github.com/libretro/mame2003-plus-libretro>.
- **Licencia:** la de MAME, que permite el uso **no comercial**; por eso la app es de uso personal.
- **No trae juegos:** las ROM (los `.zip` de cada recreativa, con sus «padres» y BIOS) las pone el usuario y
  tienen que valer para MAME 0.78 (el que usa este núcleo).
- **Tabla de juegos:** `app/src/main/assets/mame_juegos.txt` (6.088 juegos y BIOS: nombre, padre, banderas y
  descripción) está sacada del propio núcleo con `python tools/sacar_juegos_mame.py <núcleo.so> <salida.txt>`
  (lee las estructuras `GameDriver` del `.so`). La app la usa para saber qué `.zip` necesita cada juego
  (su padre, la BIOS de su placa), esconder las BIOS de la lista y decir qué falta si un juego no arranca.
  **Hay que volver a generarla si se cambia el núcleo.**

### PSP y PlayStation (descargados el 29-11-2026)

Todos del servidor oficial de libretro, `https://buildbot.libretro.com/nightly/android/latest/arm64-v8a/<nombre>_libretro_android.so.zip`
(librerías ELF de 64 bits para aarch64 que exportan la interfaz libretro, comprobado):

| Núcleo | Zip (bytes · SHA-256) | Librería extraída (bytes · SHA-256) |
|---|---|---|
| `ppsspp` | 8.338.026 · `6e86b9eb92ee885824e95467f6d3ff55a1313707f3eebb2d6d192afd70a4f072` | 20.797.864 · `cbdfbc84065ca0736eb43e6aa0e91a9ade2cad4e6c5f3162bf89b39279e2ec98` |
| `pcsx_rearmed` | 534.385 · `3ff0612085c4a42721c46fb58c1330e0f5d2a5148441105b4b7d93360f436531` | 1.589.168 · `363b9976ce3e87fa60db7050fa6ff598e14c92917cc3cfbeb3864f35a0c34eef` |

- **Archivos de sistema de la PSP:** `https://buildbot.libretro.com/assets/system/PPSSPP.zip` (9.981.528 bytes, SHA-256
  `be5acc1b9042ba2c093a8c90b9802f50c3ec3d90f0885258caab4118bc8f6005`), en `app/src/main/assets/psp/PPSSPP.zip`: la app lo
  descomprime en `files/sistema/PPSSPP` la primera vez que se abre un juego de PSP (sin esa carpeta PPSSPP no arranca).
- **Código fuente:** <https://github.com/hrydgard/ppsspp> y <https://github.com/libretro/pcsx_rearmed>.
- **No traen juegos ni BIOS.** La BIOS de PlayStation (512 KB) mejora la compatibilidad. Es el firmware de Sony: tiene que
  salir de la consola del propio usuario; la app la copia sola desde la carpeta de juegos a donde la busca el núcleo.
- **Opciones que fija la app:** PSP `ppsspp_backend=opengl` (LibretroDroid solo pinta con OpenGL ES, no con Vulkan).
- **Retirado — PlayStation 2 (ARMSX2):** se descargó el 29-11-2026 (zip de 11.469.867 bytes; librería de 31.516.872 bytes) y se
  quitó el mismo día, a petición del usuario (no tiene juegos de PS2). Si algún día hace falta, se vuelve a bajar de
  `https://buildbot.libretro.com/nightly/android/latest/arm64-v8a/armsx2_libretro_android.so.zip`; necesita una BIOS de PS2
  (unos 4 MB) de la propia consola, en `sistema/pcsx2/bios`, y la opción `armsx2_renderer=OpenGL`.

## Cómo actualizarlo

1. Descargar el zip de la URL de arriba y extraer `mgba_libretro_android.so`.
2. Copiarlo como `app/src/main/jniLibs/arm64-v8a/libmgba_libretro_android.so`.
3. Anotar aquí el tamaño y el SHA-256 nuevos
   (`Get-FileHash -Algorithm SHA256 <archivo>` en PowerShell).
4. Compilar, instalar y comprobar que los juegos y las partidas guardadas siguen funcionando:
   un núcleo nuevo puede cambiar el formato interno de los estados guardados.
