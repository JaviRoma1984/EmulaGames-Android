"""Emisor de PRUEBA en el ordenador: hace de «movil» para comprobar la app de la tele.

Manda a la app «EmulaNintendo TV» los JPEG de una carpeta (por ejemplo los que guardo
tele_receptor_prueba.py), en bucle, al ritmo que se pida. Sirve para ver como los pinta la tele
sin tener ningun juego en marcha.

Uso tipico (la app de la tele abierta en el movil o en la tele):
    adb forward tcp:38650 tcp:38650          # solo si la app esta en el movil conectado por USB
    python tools/tele_emisor_prueba.py --carpeta C:\\ruta\\fotogramas --fps 30 --segundos 10
    (para una tele de verdad:  --host 192.168.1.37)
"""
import argparse
import socket
import struct
import time
from pathlib import Path

MAGIA = b"EMNT"
VERSION = 1
HELLO, FRAME, BYE = 1, 2, 3


def utf(texto):
    datos = texto.encode("utf-8")
    return struct.pack(">H", len(datos)) + datos


def mensaje(tipo, payload=b""):
    return struct.pack(">Bi", tipo, len(payload)) + payload


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--host", default="127.0.0.1")
    ap.add_argument("--puerto", type=int, default=38650)
    ap.add_argument("--carpeta", required=True, help="carpeta con fotogramas .jpg")
    ap.add_argument("--fps", type=float, default=30.0)
    ap.add_argument("--segundos", type=float, default=10.0)
    ap.add_argument("--titulo", default="Prueba desde el PC")
    ap.add_argument("--consola", default="gb")
    ap.add_argument("--ancho", type=int, default=480)
    ap.add_argument("--alto", type=int, default=432)
    args = ap.parse_args()

    fotos = sorted(Path(args.carpeta).glob("*.jpg"))
    if not fotos:
        raise SystemExit(f"No hay .jpg en {args.carpeta}")
    datos = [f.read_bytes() for f in fotos]
    print(f"{len(datos)} fotogramas cargados; conectando con {args.host}:{args.puerto} ...", flush=True)

    s = socket.create_connection((args.host, args.puerto), timeout=5)
    s.setsockopt(socket.IPPROTO_TCP, socket.TCP_NODELAY, 1)
    s.sendall(MAGIA + bytes([VERSION]))
    s.sendall(mensaje(HELLO, utf(args.titulo) + utf(args.consola) + struct.pack(">ii", args.ancho, args.alto)))

    intervalo = 1.0 / args.fps
    inicio = time.monotonic()
    siguiente = inicio
    enviados = 0
    while time.monotonic() - inicio < args.segundos:
        s.sendall(mensaje(FRAME, datos[enviados % len(datos)]))
        enviados += 1
        siguiente += intervalo
        pausa = siguiente - time.monotonic()
        if pausa > 0:
            time.sleep(pausa)
    s.sendall(mensaje(BYE))
    s.close()
    dur = time.monotonic() - inicio
    print(f"Enviados {enviados} fotogramas en {dur:.1f} s ({enviados / dur:.1f} fps)")


if __name__ == "__main__":
    main()
