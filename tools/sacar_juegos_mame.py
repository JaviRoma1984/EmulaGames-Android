"""Saca del núcleo MAME 2003-Plus la lista de juegos que conoce y de qué .zip depende cada uno.

El emulador solo dice «error 1» cuando un juego de MAME no arranca. Casi siempre es que falta un .zip
(la BIOS de la placa o el «padre» del juego) y el núcleo lleva esa información dentro: cada juego es una
estructura GameDriver con su nombre, su padre (o la BIOS de su placa), su descripción y unas banderas.
Este script lee esas estructuras del .so (ELF de 64 bits para aarch64) y escribe una tabla de texto que la app
lleva en `app/src/main/assets/mame_juegos.txt`:

    nombre <TAB> padre <TAB> banderas (hex) <TAB> descripción

  - padre vacío: el juego no depende de otro .zip.
  - banderas 4000: no es un juego sino una BIOS o placa común (neogeo, pgm, coh1002e...); no se enseña en la
    lista, pero hace falta junto a los juegos que dependen de ella.

Uso (desde la raíz del repositorio; hay que repetirlo si se cambia el núcleo):

    python tools/sacar_juegos_mame.py app/src/main/jniLibs/arm64-v8a/libmame2003_plus_libretro_android.so ^
        app/src/main/assets/mame_juegos.txt
"""
import struct
import sys

R_AARCH64_RELATIVE = 1027
NOT_A_DRIVER = 0x4000  # bandera de MAME: «contenedor» (BIOS / placa común), no un juego


def leer_nucleo(ruta):
    data = open(ruta, "rb").read()
    if data[:4] != b"\x7fELF" or data[4] != 2:
        raise SystemExit("no es un ELF de 64 bits: " + ruta)
    e_phoff, = struct.unpack_from("<Q", data, 0x20)
    e_phentsize, e_phnum = struct.unpack_from("<HH", data, 0x36)
    cargas, dinamica = [], None
    for i in range(e_phnum):
        p_type, _, p_offset, p_vaddr, _, p_filesz, _, _ = struct.unpack_from("<IIQQQQQQ", data, e_phoff + i * e_phentsize)
        if p_type == 1:      # PT_LOAD
            cargas.append((p_vaddr, p_offset, p_filesz))
        elif p_type == 2:    # PT_DYNAMIC
            dinamica = (p_offset, p_filesz)

    def a_offset(v):
        for va, off, tam in cargas:
            if va <= v < va + tam:
                return off + (v - va)
        return None

    etiquetas = {}
    off, tam = dinamica
    for k in range(tam // 16):
        tag, val = struct.unpack_from("<qQ", data, off + k * 16)
        if tag == 0:
            break
        etiquetas.setdefault(tag, []).append(val)

    # Los punteros de las tablas (cadenas y estructuras) los rellena el cargador con relocaciones RELATIVE.
    reubicaciones = {}
    if 7 in etiquetas and 8 in etiquetas:                     # DT_RELA / DT_RELASZ
        ro, rsz = a_offset(etiquetas[7][0]), etiquetas[8][0]
        for k in range(rsz // 24):
            r_off, r_info, r_add = struct.unpack_from("<QQq", data, ro + k * 24)
            if r_info & 0xFFFFFFFF == R_AARCH64_RELATIVE:
                reubicaciones[r_off] = r_add
    if not reubicaciones:
        raise SystemExit("el núcleo no trae relocaciones RELA normales (¿formato empaquetado?): hay que ampliar el script")
    return data, reubicaciones, a_offset


def juegos(ruta):
    data, rel, a_offset = leer_nucleo(ruta)

    def cadena(v):
        o = a_offset(v)
        if o is None:
            return None
        try:
            return data[o:data.index(b"\x00", o)].decode("ascii")
        except (ValueError, UnicodeDecodeError):
            return None

    # GameDriver de 2003-Plus, campos de 8 bytes:
    #   0 __FILE__ · 8 puntero al GameDriver del padre · 16 nombre · 24 bios · 32 descripción · 40 año ·
    #   48 fabricante · 56 drv · 64 ipt · 72 init · 80 rom · 88 banderas
    salida = {}
    for slot, destino in rel.items():
        origen = cadena(destino)
        if not origen or not origen.endswith(".c"):
            continue
        if not all((slot + k) in rel for k in (8, 16, 32, 40, 48)):
            continue
        nombre, desc, anio = cadena(rel[slot + 16]), cadena(rel[slot + 32]), cadena(rel[slot + 40])
        if not nombre or desc is None or anio is None:
            continue
        slot_nombre_padre = rel.get(rel[slot + 8] + 16)
        padre = cadena(slot_nombre_padre) if slot_nombre_padre is not None else ""
        if padre == "0":
            padre = ""
        o = a_offset(slot + 88)
        banderas = struct.unpack_from("<I", data, o)[0] if o is not None else 0
        salida[nombre] = (padre or "", banderas, desc.replace("\t", " ").replace("\n", " "))
    return salida


def main():
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    tabla = juegos(sys.argv[1])
    if len(tabla) < 1000:
        raise SystemExit(f"solo se han encontrado {len(tabla)} juegos: el formato del núcleo no es el esperado")
    with open(sys.argv[2], "w", encoding="utf-8", newline="\n") as f:
        f.write("# Juegos que conoce el núcleo MAME 2003-Plus de la app: nombre, padre (.zip del que depende), banderas (4000 = BIOS), descripción.\n")
        f.write("# Generado por tools/sacar_juegos_mame.py; si se cambia el núcleo hay que volver a generarlo.\n")
        for nombre in sorted(tabla):
            padre, banderas, desc = tabla[nombre]
            f.write(f"{nombre}\t{padre}\t{banderas:x}\t{desc}\n")
    bios = sorted(n for n, (p, b, d) in tabla.items() if b & NOT_A_DRIVER)
    print(f"{len(tabla)} juegos y BIOS; {len(bios)} son BIOS o placas comunes: {', '.join(bios)}")


if __name__ == "__main__":
    main()
