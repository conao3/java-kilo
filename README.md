<p align="center"><img src="docs/assets/banner.png" alt="java-kilo: A small text editor in Java for learning terminal input and output" width="880"></p>
<p align="center"><strong>A small text editor in Java for learning terminal input and output</strong></p>
<p align="center"><a href="LICENSE"><img src="https://img.shields.io/github/license/conao3/java-kilo" alt="License"></a> <a href="https://github.com/conao3/java-kilo/stargazers"><img src="https://img.shields.io/github/stars/conao3/java-kilo?style=flat" alt="GitHub stars"></a></p>
<p align="center"><a href="#requirements">Requirements</a> | <a href="#build-and-run">Build and Run</a> | <a href="#controls">Controls</a> | <a href="#tests">Tests</a> | <a href="#license">License</a></p>
<h1>java-kilo</h1>

A Java implementation of the kilo text editor, following the [Build Your Own Text Editor](https://viewsourcecode.org/snaptoken/kilo/) tutorial.

## Overview

This early-stage Java port of the C tutorial demonstrates terminal I/O, raw input, and cursor movement. It shows a welcome screen; it does not open, edit, or save files yet.

## Requirements

- Java 11 or later
- An ANSI-compatible Unix terminal with `stty` (Linux, macOS, or WSL on Windows)

## Build and Run

```bash
javac Kilo.java
java Kilo
```

<img src="images/welcome.png" alt="Kilo showing the welcome message, with the cursor moved by the arrow keys" width="836">

The startup screen after moving the cursor with the arrow keys, captured in the foot terminal with its default colors. Kilo reads the terminal dimensions at startup; restart it after resizing the terminal.

Use `java Kilo --help` for usage and controls, or `java Kilo --version` for the version. Neither command requires a terminal.

## Controls

- Arrow keys or lowercase `w` / `a` / `s` / `d`: Move the cursor within the screen.
- Home / End: Jump to the first or last column of the current row.
- Ctrl+Q: Quit and restore the terminal settings.

## Tests

The tests are offline and do not require external libraries. The integration test also needs Python 3 and Unix pseudoterminal support.

```bash
javac --release 11 -Xlint:all -Werror Kilo.java KiloTest.java
java KiloTest
python3 tests/pty_test.py
```

## Reference

- [Build Your Own Text Editor](https://viewsourcecode.org/snaptoken/kilo/) - The original kilo tutorial by Paige Ruten

## License

This project is for educational purposes.
