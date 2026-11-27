# Núcleos de emulación

La app no emula nada por sí sola: carga un **núcleo libretro** (una librería nativa) a
través de [LibretroDroid](https://github.com/Swordfish90/LibretroDroid). Los núcleos van
dentro del APK, en `app/src/main/jniLibs/arm64-v8a/`, y **tienen que llamarse `lib*.so`**
(Android solo extrae las librerías con ese nombre).

## Incluido

| Archivo en `jniLibs/arm64-v8a/` | Para qué | Licencia |
|---|---|---|
| `libmgba_libretro_android.so` | Game Boy, Game Boy Color y Game Boy Advance | MPL-2.0 |

- **Origen:** servidor oficial de compilaciones de libretro,
  `https://buildbot.libretro.com/nightly/android/latest/arm64-v8a/mgba_libretro_android.so.zip`
  (descargado el 27-11-2026; el zip pesa 419.371 bytes).
- **Archivo extraído** (`mgba_libretro_android.so`, renombrado con el prefijo `lib`):
  2.472.240 bytes, SHA-256
  `b5a6ed40ede735ea7f1d56916f4ceed8c2aabe4d481fe3383ae2b5e5485b6545`.
- **Código fuente:** <https://github.com/libretro/mgba> (adaptación a libretro) y
  <https://github.com/mgba-emu/mgba> (emulador original, MPL-2.0).

## Cómo actualizarlo

1. Descargar el zip de la URL de arriba y extraer `mgba_libretro_android.so`.
2. Copiarlo como `app/src/main/jniLibs/arm64-v8a/libmgba_libretro_android.so`.
3. Anotar aquí el tamaño y el SHA-256 nuevos
   (`Get-FileHash -Algorithm SHA256 <archivo>` en PowerShell).
4. Compilar, instalar y comprobar que los juegos y las partidas guardadas siguen funcionando:
   un núcleo nuevo puede cambiar el formato interno de los estados guardados.
