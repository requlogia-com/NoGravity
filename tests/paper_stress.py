"""Compare server tick times for a block/flow burst on disposable local Paper."""

import argparse
import os
from pathlib import Path
import re
from statistics import median
import time

from paper_smoke import Rcon, wait_for


def wave(server):
    server.command("tick freeze")
    for left, right in ((512, 559), (576, 623), (640, 671)):
        server.command(f"fill {left} 67 512 {right} 77 559 air")
        server.command(f"fill {left} 70 512 {right} 70 559 stone")
    server.command("fill 512 75 512 559 75 559 stone")
    server.check("fill 512 76 512 559 76 559 sand", "2304")
    server.check("fill 512 75 512 559 75 559 air", "2304")
    server.check("fill 576 76 512 623 76 559 water", "2304")
    server.check("fill 640 76 512 671 76 543 lava", "1024")
    server.check("tick sprint 100", "sprinting")
    for _ in range(100):
        summary = server.command("tick query")
        result = re.search(r"Average time per tick: ([\d.]+)ms", summary)
        if "sprinting" not in summary and result:
            return float(result[1])
        time.sleep(0.02)
    raise AssertionError(f"Tick sprint did not finish: {summary}")


def run(server, path):
    original = path.read_bytes()
    try:
        server.command("forceload add 496 496 687 575")
        wait_for(server, "execute if loaded 671 76 559")
        for enabled in (True, False):
            value = "true" if enabled else "false"
            path.write_text(
                f"block-gravity:\n  enabled: {value}\nfluid-flow:\n  enabled: {value}\n",
                encoding="utf-8",
            )
            server.check("nogravity reload", "Configuration successfully reloaded")
            readings = [wave(server) for _ in range(4)][1:]
            server.check(
                "execute if block 530 76 530 " + ("sand" if enabled else "air")
            )
            server.check(
                "execute if block 600 75 530 " + ("air" if enabled else "water")
            )
            print(f"Modules enabled={enabled}: {readings} ms, median {median(readings):.2f} ms")
    finally:
        server.command("tick unfreeze")
        path.write_bytes(original)
        server.check("nogravity reload", "Configuration successfully reloaded")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--port", type=int, default=25577)
    parser.add_argument("--config", type=Path, required=True)
    args = parser.parse_args()
    rcon = Rcon(args.port, os.environ["NOGRAVITY_RCON_PASSWORD"])
    try:
        run(rcon, args.config)
    finally:
        rcon.socket.close()
