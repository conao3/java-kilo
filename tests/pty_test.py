"""Exercise Kilo against isolated Unix pseudoterminals, not the invoking terminal."""

import fcntl
import os
from pathlib import Path
import pty
import select
import shlex
import shutil
import struct
import subprocess
import sys
import tempfile
import termios
import time


JAVA = ["java", "-cp", sys.argv[1] if len(sys.argv) > 1 else ".", "Kilo"]
VISIBLE_CURSOR = b"\x1b[?25h"


def require(condition, detail):
    if not condition:
        raise AssertionError(detail)


def read_until(fd, marker):
    output = bytearray()
    deadline = time.monotonic() + 5
    while marker not in output:
        remaining = deadline - time.monotonic()
        if remaining <= 0 or not select.select([fd], [], [], remaining)[0]:
            raise AssertionError(f"Did not receive {marker!r}; got {bytes(output)!r}")
        output.extend(os.read(fd, 4096))
    return bytes(output)


def frame(row, column):
    return f"\x1b[{row};{column}H".encode("ascii") + VISIBLE_CURSOR


def run_tty(rows, columns, exercise, env=None):
    master, slave = pty.openpty()
    try:
        fcntl.ioctl(slave, termios.TIOCSWINSZ, struct.pack("HHHH", rows, columns, 0, 0))
        original = termios.tcgetattr(slave)
        with subprocess.Popen(JAVA, stdin=slave, stdout=slave, stderr=subprocess.PIPE,
                              env=env) as process:
            try:
                exercise(master, slave, process)
                require(termios.tcgetattr(slave) == original, "Terminal settings not restored")
            finally:
                if process.poll() is None:
                    process.kill()
                    process.wait(timeout=5)
    finally:
        os.close(slave)
        os.close(master)


def exercise_editor(master, slave, process):
    startup = read_until(master, frame(1, 1))
    require(b"Kilo\r\n" in startup, startup)
    require(b"editor -- version" not in startup, startup)
    mode = termios.tcgetattr(slave)[3]
    require(not mode & (termios.ICANON | termios.ECHO), "Raw mode was not enabled")

    os.write(master, b"\x1b[A\x1b[D\x1b[C")
    read_until(master, frame(1, 2))
    os.write(master, b"\x1bOBs")
    read_until(master, frame(3, 2))
    os.write(master, b"\x1b[Fd")
    read_until(master, frame(3, 4))
    os.write(master, b"\x1b[1~")
    read_until(master, frame(3, 1))
    os.write(master, b"\x1b[15~da")
    read_until(master, frame(3, 1))

    # Ctrl+Q immediately after an incomplete escape sequence must still quit.
    os.write(master, b"\x1b[\x11")
    _, error = process.communicate(timeout=5)
    require(process.returncode == 0 and not error, (process.returncode, error))
    read_until(master, VISIBLE_CURSOR + b"\x1b[2J\x1b[H")


def exercise_unset_size(master, _slave, process):
    startup = read_until(master, frame(1, 1))
    require(b"Kilo editor -- version" in startup, startup)
    require(startup.count(b"\r\n") == 23, startup)
    os.write(master, b"\x11")
    _, error = process.communicate(timeout=5)
    require(process.returncode == 0 and not error, (process.returncode, error))


def exercise_failed_size(_master, _slave, process):
    _, error = process.communicate(timeout=5)
    require(process.returncode == 1 and b"Invalid terminal size" in error,
            (process.returncode, error))


def test_cli():
    def run(*args):
        return subprocess.run(JAVA + list(args), stdin=subprocess.DEVNULL,
                              capture_output=True, timeout=5, check=False)

    result = run("--help")
    require(result.returncode == 0 and b"Usage: java Kilo" in result.stdout
            and not result.stderr, result)
    result = run("--version")
    require(result.returncode == 0 and result.stdout.startswith(b"Kilo ")
            and not result.stderr, result)
    result = run("--bogus")
    require(result.returncode == 2 and not result.stdout and b"Usage:" in result.stderr, result)
    result = run()
    require(result.returncode == 1 and not result.stdout and b"Kilo: stty" in result.stderr, result)


def test_failed_size():
    original_stty = shutil.which("stty")
    require(original_stty is not None, "stty not found")
    with tempfile.TemporaryDirectory() as folder:
        stub = Path(folder) / "stty"
        stub.write_text("#!/bin/sh\n"
                        "if [ \"$1\" = size ]; then echo invalid-size; exit 0; fi\n"
                        f"exec {shlex.quote(original_stty)} \"$@\"\n", encoding="utf-8")
        stub.chmod(0o700)
        env = dict(os.environ, PATH=folder + os.pathsep + os.environ["PATH"])
        run_tty(3, 4, exercise_failed_size, env)


if __name__ == "__main__":
    test_cli()
    run_tty(3, 4, exercise_editor)
    run_tty(0, 0, exercise_unset_size)
    test_failed_size()
    print("Kilo CLI and PTY tests passed.")
