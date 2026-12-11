"""Compatibility entrypoint: the v0.6 UI tests now cover the authenticated library."""
from pathlib import Path
import runpy
runpy.run_path(str(Path(__file__).with_name('layout_test.py')), run_name='__main__')
