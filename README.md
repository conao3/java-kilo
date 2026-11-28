<p align="center"><img src="docs/assets/banner.png" alt="java-kilo: A small text editor in Java for learning terminal input and output" width="880"></p>
<p align="center"><strong>A small text editor in Java for learning terminal input and output</strong></p>
<p align="center"><a href="LICENSE"><img src="https://img.shields.io/github/license/conao3/java-kilo" alt="License"></a> <a href="https://github.com/conao3/java-kilo/stargazers"><img src="https://img.shields.io/github/stars/conao3/java-kilo?style=flat" alt="GitHub stars"></a></p>
<p align="center"><a href="#requirements">Requirements</a> | <a href="#build-and-run">Build and Run</a> | <a href="#controls">Controls</a> | <a href="#license">License</a></p>
<h1>java-kilo</h1>

A Java implementation of the kilo text editor, following the [Build Your Own Text Editor](https://viewsourcecode.org/snaptoken/kilo/) tutorial.

## Overview

Kilo is a minimal terminal-based text editor written in fewer than 1,000 lines of code. This project reimplements the original C tutorial in Java, providing a hands-on way to learn about terminal I/O, raw mode input handling, and text editor internals.

## Requirements

- Java 11 or later
- A Unix-like terminal (Linux, macOS, or WSL on Windows)

## Build and Run

```bash
javac Kilo.java
java Kilo
```

<img src="images/welcome.png" alt="Kilo showing the welcome message, with the cursor moved by the arrow keys" width="836">

The startup screen after moving the cursor with the arrow keys, captured in the foot terminal with its default colors.

## Controls

- Arrow keys: Move cursor
- Ctrl+Q: Quit

## Current Status

Following the tutorial at the "Arrow keys" section (Chapter 3: Raw Input and Output).

## Reference

- [Build Your Own Text Editor](https://viewsourcecode.org/snaptoken/kilo/) - The original kilo tutorial by Paige Ruten

## License

This project is for educational purposes.
