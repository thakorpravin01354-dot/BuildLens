"""Create two reproducible local logs without overwriting an existing directory."""
from pathlib import Path
import sys

if len(sys.argv) != 2:
    raise SystemExit("Usage: python3 tests/make_limits.py NEW_DIRECTORY")
out = Path(sys.argv[1])
out.mkdir()
line = b"Build progress ".ljust(127, b".") + b"\n"
data = line * 16383 + b"No space left on device".rjust(128)
assert len(data) == 2 * 1024 * 1024
for name, content in (("1-at-limit.txt", data), ("2-over-limit.txt", data + b"\n")):
    with (out / name).open("xb") as stream:
        stream.write(content)
    print(name, len(content))
