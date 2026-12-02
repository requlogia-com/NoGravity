"""Run against a disposable local Paper server with RCON and a flat world."""

import argparse
import os
from pathlib import Path
import re
import socket
import struct
import time


class Rcon:
    def __init__(self, port, password):
        self.socket = socket.create_connection(("127.0.0.1", port), timeout=15)
        self.send(3, password)
        request, _, _ = self.receive()
        if request == -1:
            raise RuntimeError("RCON authentication failed")

    def send(self, packet_type, value):
        body = struct.pack("<ii", 1, packet_type) + value.encode() + b"\0\0"
        self.socket.sendall(struct.pack("<i", len(body)) + body)

    def read_exactly(self, length):
        data = bytearray()
        while len(data) < length:
            chunk = self.socket.recv(length - len(data))
            if not chunk:
                raise EOFError("RCON disconnected")
            data.extend(chunk)
        return data

    def receive(self):
        length, = struct.unpack("<i", self.read_exactly(4))
        body = self.read_exactly(length)
        return *struct.unpack_from("<ii", body), body[8:-2].decode()

    def command(self, value):
        self.send(2, value)
        return self.receive()[2]

    def check(self, command, expected="Test passed"):
        response = re.sub(r"\u00a7[0-9a-fk-or]", "", self.command(command), flags=re.IGNORECASE)
        if expected not in response:
            raise AssertionError(f"{command!r}: expected {expected!r}, received {response!r}")
        print(f"PASS {command}")


def default_gameplay(server):
    server.command("forceload add 192 192 239 223")
    time.sleep(2)
    server.command("fill 192 63 192 239 72 223 air")
    server.command("setblock 193 67 193 sand")
    for x, material in enumerate(
        ("gravel", "red_sand", "white_concrete_powder", "damaged_anvil",
         "dragon_egg", "suspicious_sand", "suspicious_gravel"), start=194
    ):
        server.command(f"setblock {x} 66 193 stone")
        server.command(f"setblock {x} 67 193 {material}")
        server.command(f"setblock {x} 66 193 air")
    server.command("setblock 194 68 193 gravel")
    server.command("setblock 194 69 193 gravel")
    server.command("setblock 202 69 193 piston[facing=up]")
    server.command("setblock 202 70 193 sand")
    server.command("setblock 203 69 193 redstone_block")
    server.command("setblock 205 67 193 water")
    server.command("setblock 211 67 193 lava")
    server.command("setblock 217 67 193 oak_fence[waterlogged=true]")
    time.sleep(3)
    for x, material in enumerate(
        ("sand", "gravel", "red_sand", "white_concrete_powder", "damaged_anvil",
         "dragon_egg", "suspicious_sand", "suspicious_gravel"), start=193
    ):
        server.check(f"execute if block {x} 67 193 {material}")
    server.check("execute if block 194 68 193 gravel")
    server.check("execute if block 194 69 193 gravel")
    server.check("execute if block 202 70 193 piston_head")
    server.check("execute if block 202 71 193 sand")
    server.command("setblock 203 69 193 air")
    time.sleep(0.5)
    server.check("execute if block 202 70 193 air")
    server.check("execute if block 202 71 193 sand")
    for x, material in ((205, "water[level=0]"), (211, "lava[level=0]"),
                        (217, "oak_fence[waterlogged=true]")):
        server.check(f"execute if block {x} 67 193 {material}")
        server.check(f"execute if block {x} 66 193 air")
        server.check(f"execute if block {x + 1} 67 193 air")
    server.check(
        "execute unless entity @e[type=minecraft:falling_block,x=192,y=63,z=192,dx=47,dy=9,dz=31]"
    )
    server.check(
        "execute unless entity @e[type=minecraft:item,x=192,y=63,z=192,dx=47,dy=9,dz=31]"
    )
    server.command("setblock 220 65 193 stone")
    server.command("setblock 220 66 193 sand")
    server.command("summon tnt 220.5 63 193.5 {fuse:0s}")
    time.sleep(1)
    server.check("execute if block 220 65 193 air")
    server.check("execute if block 220 66 193 sand")
    server.check("nogravity version", "NoGravity")
    server.check("nogravity status world", "Gravity: ON")
    server.check("nogravity reload", "Configuration successfully reloaded")


def fluid_interactions(server):
    for x, fluid in ((198, "water"), (210, "lava")):
        server.command(
            f'setblock {x} 69 199 dispenser[facing=east]'
            f'{{Items:[{{Slot:0b,id:"minecraft:{fluid}_bucket",count:1}}]}}'
        )
        server.command(f"setblock {x - 1} 69 199 redstone_block")
        time.sleep(2)
        server.check(f"execute if block {x + 1} 69 199 {fluid}[level=0]")
        server.check(f"execute if block {x + 1} 68 199 air")
        server.check(f"execute if block {x + 2} 69 199 air")
        server.command(f"setblock {x - 1} 69 199 air")
        time.sleep(0.25)
        server.command(f"setblock {x - 1} 69 199 redstone_block")
        time.sleep(0.5)
        server.check(f"execute if block {x + 1} 69 199 air")
        server.check(f"data get block {x} 69 199 Items", f"minecraft:{fluid}_bucket")

    server.command("setblock 222 68 199 water")
    server.command("setblock 223 68 199 lava")
    server.check("execute if block 223 68 199 obsidian")

    server.command("fill 225 67 199 227 67 199 stone")
    server.command("setblock 225 68 199 water")
    server.command("setblock 227 68 199 water")
    server.command("setblock 226 68 199 water[level=7]")
    time.sleep(0.5)
    server.check("execute if block 226 68 199 water[level=0]")


def config_and_directions(server, config_file):
    original = config_file.read_bytes()

    def reload_with(config, success=True):
        config_file.write_text(config, encoding="utf-8")
        expected = "Configuration successfully reloaded" if success else "Configuration was rejected"
        server.check("nogravity reload", expected)

    try:
        # Source water can only descend here, while source lava has a solid floor.
        reload_with("""
block-gravity:
  worlds:
    mode: WHITELIST
    enabled-worlds: [WORLD_NETHER]
fluid-flow:
  worlds:
    mode: WHITELIST
    enabled-worlds: [world_nether]
  water:
    horizontal: true
    vertical: false
    worlds:
      mode: BLACKLIST
      disabled-worlds: [WORLD_NETHER]
  lava:
    horizontal: false
    vertical: true
    worlds:
      mode: ALL
""")
        server.check("nogravity status world",
                     "Gravity: OFF | Water: ON (horizontal: ON, vertical: OFF) | Lava: ON (horizontal: OFF, vertical: ON)")
        server.check("nogravity status world_nether",
                     "Gravity: ON | Water: OFF (horizontal: OFF, vertical: OFF) | Lava: ON")
        server.command("fill 193 64 203 227 75 214 air")
        server.command("fill 199 68 208 201 68 210 stone")
        server.command("setblock 200 69 209 water")
        server.command("setblock 207 73 209 water")
        server.command("setblock 214 73 209 lava")
        server.command("fill 220 68 208 222 68 210 stone")
        server.command("setblock 221 69 209 lava")
        server.command("setblock 225 71 209 sand")
        time.sleep(3)
        server.check("execute if block 201 69 209 air")
        server.check("execute if block 207 72 209 water")
        server.check("execute if block 214 72 209 air")
        server.check("execute if block 215 73 209 air")
        server.check("execute if block 222 69 209 lava")
        server.check("execute if block 225 71 209 air")

        reload_with("block-gravity: [", success=False)
        reload_with("fluid-flow:\n  water:\n    vertical: 'true'\n", success=False)
        reload_with("block-gravity:\n  materials:\n    whitelist: [NOT_A_BLOCK]\n", success=False)
        server.check("nogravity status world", "Gravity: OFF | Water: ON (horizontal: ON, vertical: OFF)")

        reload_with("""
block-gravity:
  materials:
    mode: WHITELIST
    whitelist: [minecraft:sand]
fluid-flow:
  enabled: false
""")
        server.check("nogravity status world", "Gravity: ON | Water: OFF")
        server.command("setblock 195 74 214 sand")
        server.command("setblock 196 74 214 gravel")
        server.command("setblock 205 74 214 water")
        time.sleep(1.5)
        server.check("execute if block 195 74 214 sand")
        server.check("execute if block 196 74 214 air")
        server.check("execute if block 205 73 214 water")

        reload_with("""
block-gravity:
  materials:
    mode: BLACKLIST
    blacklist: [sand]
fluid-flow:
  water:
    materials:
      mode: WHITELIST
      whitelist: [WATER]
  lava:
    enabled: false
""")
        server.command("setblock 198 74 214 sand")
        server.command("setblock 199 74 214 gravel")
        server.command("setblock 213 74 214 water")
        server.command("setblock 233 74 214 oak_fence[waterlogged=true]")
        time.sleep(1.5)
        server.check("execute if block 198 74 214 air")
        server.check("execute if block 199 74 214 gravel")
        server.check("execute if block 213 73 214 air")
        server.check("execute if block 233 73 214 water")
    finally:
        config_file.write_bytes(original)
        server.check("nogravity reload", "Configuration successfully reloaded")
    server.command("setblock 205 74 214 air")
    wait_for(server, "execute if block 205 73 214 air")


def wait_for(server, command, seconds=20):
    deadline = time.monotonic() + seconds
    while time.monotonic() < deadline:
        if "Test passed" in server.command(command):
            print(f"PASS {command}")
            return
        time.sleep(0.5)
    raise AssertionError(f"Timed out waiting for {command!r}")


def chunk_cycle(server):
    command = "execute if loaded 320 68 320"
    server.command("forceload add 320 320")
    time.sleep(2)
    server.check(command)
    server.command("setblock 320 68 320 stone")
    server.command("setblock 320 69 320 sand")
    server.command("setblock 322 69 320 water")
    server.command("setblock 320 68 320 air")
    time.sleep(1)
    server.check("execute if block 320 69 320 sand")
    server.command("forceload remove 320 320")
    wait_for(server, "execute unless loaded 320 68 320")
    server.command("forceload add 320 320")
    time.sleep(2)
    server.check(command)
    server.check("execute if block 320 69 320 sand")
    server.check("execute if block 322 69 320 water[level=0]")
    server.check("execute if block 322 68 320 air")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--port", type=int, default=25577)
    parser.add_argument("--config", type=Path, help="Disposable server's plugins/NoGravity/config.yml")
    parser.add_argument("--chunk-cycle", action="store_true")
    args = parser.parse_args()
    connection = Rcon(args.port, os.environ["NOGRAVITY_RCON_PASSWORD"])
    try:
        default_gameplay(connection)
        fluid_interactions(connection)
        if args.config:
            config_and_directions(connection, args.config)
        if args.chunk_cycle:
            chunk_cycle(connection)
    finally:
        connection.socket.close()
