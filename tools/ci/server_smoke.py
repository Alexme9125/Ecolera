#!/usr/bin/env python3
"""Headless Forge dedicated server smoke test for Ecolera (ecera) + Machinera (mhera)."""

from __future__ import annotations

import argparse
import os
import re
import signal
import subprocess
import sys
import threading
import time
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent.parent

FATAL_PATTERNS = (
    re.compile(r"NoSuchMethodError"),
    re.compile(r"NoClassDefFoundError"),
    re.compile(r"NoSuchFieldError"),
    re.compile(r"AbstractMethodError"),
    re.compile(r"IncompatibleClassChangeError"),
    re.compile(r"Parsing error loading recipe ecera:"),
    re.compile(r"Couldn't parse data file ecera:"),
    re.compile(r"Failed to load .*ecera"),
    re.compile(r"Mod ecera requires"),
    re.compile(r"Errors in currently selected datapacks"),
    re.compile(r"Encountered an exception"),
)


def _terminate_group(proc: subprocess.Popen[str]) -> None:
    if proc.poll() is not None:
        return
    try:
        if os.name != "nt":
            pgid = os.getpgid(proc.pid)
            os.killpg(pgid, signal.SIGTERM)
            for _ in range(10):
                if proc.poll() is not None:
                    return
                time.sleep(0.5)
            os.killpg(pgid, signal.SIGKILL)
        else:
            proc.terminate()
            for _ in range(10):
                if proc.poll() is not None:
                    return
                time.sleep(0.5)
            proc.kill()
    except OSError:
        pass


def main() -> int:
    parser = argparse.ArgumentParser(description="Run Ecolera Forge dedicated server smoke test.")
    parser.add_argument("--version", choices=("1.19.2", "1.20.1"), required=True)
    parser.add_argument("--timeout", type=int, default=180)
    parser.add_argument("--gradle-arg", action="append", default=[])
    args = parser.parse_args()

    mc_ver = args.version
    run_dir = REPO_ROOT / "src" / "forge" / mc_ver / "run"
    run_dir.mkdir(parents=True, exist_ok=True)
    (run_dir / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    props_file = run_dir / "server.properties"
    if not props_file.exists():
        props_file.write_text(
            "online-mode=false\n"
            "enable-jmx-monitoring=false\n"
            "spawn-protection=0\n"
            "max-players=2\n"
            "server-port=0\n",
            encoding="utf-8",
        )

    gradlew = REPO_ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew")
    cmd = [
        str(gradlew),
        "-p",
        str(REPO_ROOT),
        f":forge:{mc_ver}:runServer",
        "--no-daemon",
        "--console=plain",
        *args.gradle_arg,
    ]
    print(f"[smoke:forge-{mc_ver}] Starting: {' '.join(cmd)}", flush=True)

    proc = subprocess.Popen(
        cmd,
        cwd=str(REPO_ROOT),
        stdin=subprocess.PIPE,
        stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT,
        text=True,
        bufsize=1,
        start_new_session=(os.name != "nt"),
    )

    seen_ecera_init = False
    seen_spi = False
    seen_done = False
    seen_first_tick = False
    forced_stop = False
    fatal_hits: list[str] = []
    stop_requested = threading.Event()
    timed_out = threading.Event()

    def watchdog() -> None:
        deadline = time.monotonic() + args.timeout
        while proc.poll() is None:
            if time.monotonic() >= deadline:
                timed_out.set()
                _terminate_group(proc)
                return
            time.sleep(0.5)

    def stop_server() -> None:
        nonlocal forced_stop
        if stop_requested.is_set():
            return
        stop_requested.set()
        print(f"[smoke:forge-{mc_ver}] Server booted cleanly; sending 'stop'", flush=True)
        try:
            if proc.stdin is not None:
                proc.stdin.write("stop\n")
                proc.stdin.flush()
                proc.stdin.close()
        except OSError:
            pass

        def fallback_term() -> None:
            nonlocal forced_stop
            for _ in range(30):
                if proc.poll() is not None:
                    return
                time.sleep(0.5)
            if proc.poll() is None:
                forced_stop = True
                print(
                    f"[smoke:forge-{mc_ver}] Graceful stop timeout; sending SIGTERM to server group",
                    flush=True,
                )
                _terminate_group(proc)

        threading.Thread(target=fallback_term, daemon=True).start()

    threading.Thread(target=watchdog, daemon=True).start()

    try:
        assert proc.stdout is not None
        for line in proc.stdout:
            sys.stdout.write(line)
            sys.stdout.flush()
            if f"Initialized Ecolera (Forge {mc_ver})" in line:
                seen_ecera_init = True
            if "Loaded Machinera extension providers:" in line and "ecera" in line:
                seen_spi = True
            if "Machinera first server tick" in line:
                seen_first_tick = True
                if seen_done:
                    stop_server()
            for rx in FATAL_PATTERNS:
                if rx.search(line):
                    fatal_hits.append(line.strip())
            if "Done (" in line and "For help, type" in line:
                seen_done = True
                if seen_first_tick:
                    stop_server()
                else:
                    threading.Timer(3.0, stop_server).start()
        rc = proc.wait(timeout=30)
    except Exception as exc:
        _terminate_group(proc)
        print(f"ERROR: smoke runner failed: {exc}", file=sys.stderr)
        return 1

    if timed_out.is_set():
        fatal_hits.append(f"Timed out after {args.timeout}s waiting for server boot/shutdown")

    print(
        f"[smoke:forge-{mc_ver}] rc={rc} forced_stop={forced_stop} ecera_init={seen_ecera_init} "
        f"spi_ecera={seen_spi} done={seen_done} first_tick={seen_first_tick} fatal={len(fatal_hits)}",
        flush=True,
    )

    ok = True
    if not seen_ecera_init:
        print(f"ERROR: Missing 'Initialized Ecolera (Forge {mc_ver})' in server log", file=sys.stderr)
        ok = False
    if not seen_spi:
        print("ERROR: Missing Machinera SPI registration for 'ecera' in server log", file=sys.stderr)
        ok = False
    if not seen_done:
        print("ERROR: Dedicated server never reached 'Done (...)'", file=sys.stderr)
        ok = False
    if fatal_hits:
        for hit in fatal_hits:
            print(f"ERROR: Fatal log line: {hit}", file=sys.stderr)
        ok = False
    if rc != 0 and not (forced_stop and seen_done and not fatal_hits):
        print(f"ERROR: Server exited with non-zero code {rc}", file=sys.stderr)
        ok = False

    if ok:
        print(f"[smoke:forge-{mc_ver}] PASSED", flush=True)
        return 0
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
