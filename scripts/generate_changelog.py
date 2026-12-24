import subprocess
import sys


def main() -> int:
    if len(sys.argv) < 3:
        print("usage: generate_changelog.py <version> <git-range>", file=sys.stderr)
        return 1
    version = sys.argv[1]
    rev_range = sys.argv[2]
    raw = subprocess.check_output(
        [
            "git",
            "log",
            "--no-merges",
            "--reverse",
            "--format=%s%x1f%b%x1e",
            rev_range,
        ],
        text=True,
        encoding="utf-8",
    )
    lines = [f"# CHANGELOG v{version}", ""]
    for record in raw.split("\x1e"):
        record = record.strip("\n")
        if not record.strip():
            continue
        subject, _, body = record.partition("\x1f")
        subject = subject.strip()
        if not subject:
            continue
        lines.append(f"- {subject}")
        body_lines = [line.rstrip() for line in body.strip().splitlines()]
        while body_lines and not body_lines[0]:
            body_lines.pop(0)
        while body_lines and not body_lines[-1]:
            body_lines.pop()
        for body_line in body_lines:
            lines.append(f"  {body_line}".rstrip() if body_line else "")
        lines.append("")
    print("\n".join(lines).rstrip())
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
