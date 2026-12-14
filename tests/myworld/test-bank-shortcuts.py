#!/usr/bin/env python3
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BANK = ROOT / "Client_Base" / "src" / "com" / "openrsc" / "interfaces" / "misc" / "CustomBankInterface.java"


def fail(message: str) -> None:
    raise SystemExit(f"FAIL: {message}")


def require(text: str, needle: str, description: str) -> None:
    if needle not in text:
        fail(f"missing {description}: {needle}")


def main() -> None:
    text = BANK.read_text(encoding="utf-8")

    shortcut = "else if (mc.controlPressed && item.getAmount() > 0)"
    transfer = "workspaceTransfer(source, Integer.MAX_VALUE, false);"
    require(text, shortcut, "Ctrl-click nonempty stack guard")
    require(text, transfer, "full stack transfer")
    require(text, "if (source.bank) sendWithdraw(amount);", "bank direction")
    require(text, "else sendDeposit(amount, uncert);", "inventory direction")
    require(text, "|| mc.controlPressed || mc.shiftPressed) return false;", "desktop capture bypass")
    start = text.index(shortcut)
    if not start < text.index(transfer, start) < text.index("pressedItem = source;", start):
        fail("Ctrl-click must take priority over dragging")

    print("PASS: custom bank Ctrl-click shortcuts transfer full item quantities")


if __name__ == "__main__":
    main()
