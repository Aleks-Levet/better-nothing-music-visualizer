#!/usr/bin/env python3
"""BNMV Linux launcher.

The app code lives in the ``bnmv_gui`` package in this folder.
Run:  python3 gui.py
"""

import sys

from bnmv_gui.app import main

if __name__ == "__main__":
    sys.exit(main())
