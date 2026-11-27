"""Receptor de PRUEBA en el ordenador: hace de «tele» para comprobar lo que manda el movil.

Escucha en un puerto, lee el protocolo de la app (ver tvlink/.../TvProtocol.kt), cuenta los
fotogramas por segundo y guarda los JPEG que llegan en una carpeta (para mirarlos o para
reenviarlos despues con tele_emisor_prueba.py).

Uso tipico (movil conectado por USB, sin tocar el cortafuegos de Windows):
    adb reverse tcp:38650 tcp:38650
    python tools/tele_receptor_prueba.py --guardar C:\\ruta\\fotogramas --segundos 12
y en el movil, «Enviar a la tele» -> escribir 127.0.0.1 -> Conectar.
"""
import argparse
import socket
import struct
import sys
import time
from pathlib import Path

MAGIA = b"EMNT"
VERSION = 1
HELLO, FRAME, BYE = 1, 2, 3


def leer_exacto(conn, n):
    datos = bytearray()
    while len(datos) < n:
        trozo = conn.recv(n - len(datos))
        if not trozo:
            raise EOFError("conexion cerrada")
        datos += trozo
    return bytes(datos)


def leer_hello(payload):
    def utf(buf, pos):
        (n,) = struct.unpack_from(">H", buf, pos)
        return buf[pos + 2:pos + 2 + n].decode("utf-8"), pos + 2 + n

    titulo, pos = utf(payload, 0)
    consola, pos = utf(payload, pos)
    ancho, alto = struct.unpack_from(">ii", payload, pos)
    return titulo, consola, ancho, alto


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--puerto", type=int, default=38650)
    ap.add_argument("--guardar", help="carpeta donde guardar los fotogramas (JPEG)")
    ap.add_argument("--segundos", type=float, default=10.0, help="cuanto escuchar tras empezar a recibir")
    ap.add_argument("--max-guardados", type=int, default=400)
    args = ap.parse_args()

    carpeta = Path(args.guardar) if args.guardar else None
    if carpeta:
        carpeta.mkdir(parents=True, exist_ok=True)

    srv = socket.socket()
    srv.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    srv.bind(("127.0.0.1", args.puerto))
    srv.listen(1)
    srv.settimeout(120)
    print(f"Esperando al movil en 127.0.0.1:{args.puerto} ...", flush=True)
    conn, addr = srv.accept()
    conn.setsockopt(socket.IPPROTO_TCP, socket.TCP_NODELAY, 1)
    print("Conectado:", addr, flush=True)

    cab = leer_exacto(conn, 5)
    if cab[:4] != MAGIA or cab[4] != VERSION:
        print("Cabecera rara:", cab)
        sys.exit(1)

    inicio = None
    fotogramas = 0
    bytes_total = 0
    guardados = 0
    intervalos = []
    anterior = None
    try:
        while True:
            tipo = leer_exacto(conn, 1)[0]
            (n,) = struct.unpack(">i", leer_exacto(conn, 4))
            payload = leer_exacto(conn, n) if n else b""
            ahora = time.monotonic()
            if tipo == HELLO:
                print("HELLO:", leer_hello(payload), flush=True)
            elif tipo == FRAME:
                if inicio is None:
                    inicio = ahora
                fotogramas += 1
                bytes_total += n
                if anterior is not None:
                    intervalos.append((ahora - anterior) * 1000)
                anterior = ahora
                if carpeta and guardados < args.max_guardados:
                    (carpeta / f"{guardados:04d}.jpg").write_bytes(payload)
                    guardados += 1
                if ahora - inicio >= args.segundos:
                    break
            elif tipo == BYE:
                print("BYE", flush=True)
                break
    except EOFError:
        print("El movil cerro la conexion", flush=True)

    if inicio is not None and fotogramas > 1:
        dur = max(time.monotonic() - inicio, 1e-6)
        intervalos.sort()
        med = intervalos[len(intervalos) // 2] if intervalos else 0
        p95 = intervalos[int(len(intervalos) * 0.95)] if intervalos else 0
        print(f"Fotogramas: {fotogramas} en {dur:.1f} s = {fotogramas / dur:.1f} fps")
        print(f"Tamano medio: {bytes_total / fotogramas / 1024:.1f} KB  ->  {bytes_total * 8 / dur / 1e6:.2f} Mbit/s")
        print(f"Intervalo entre fotogramas: mediana {med:.0f} ms, percentil 95 {p95:.0f} ms")
        if carpeta:
            print(f"Guardados {guardados} fotogramas en {carpeta}")
    else:
        print("No llegaron fotogramas")


if __name__ == "__main__":
    main()
