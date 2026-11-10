#!/usr/bin/env python3
"""Drive the landscape Compose Demo through real A2A sales using adb.

The operator presents the test card and handles PIN/signature/receipt prompts.
Only a correlated terminal SDK result permits another sale. No APK changes,
force-stop, data clearing, automatic payment retry, or card emulation are used.
"""

from __future__ import annotations

import argparse
import copy
import csv
from dataclasses import asdict, dataclass
from datetime import datetime
from decimal import Decimal
import json
from pathlib import Path
import re
import shlex
import subprocess
import sys
import threading
import time
import xml.etree.ElementTree as ET


DEMO = "com.sunmi.taplink.demo"
TAPRO = "com.sunmi.tapro"
ACTIVITY = DEMO + "/com.sunmi.tapro.taplink.demo.ui.ComposeMainActivity"


class StopRun(RuntimeError):
    """A condition requiring operator attention; never automatically retry."""


def timestamp() -> str:
    return datetime.now().astimezone().isoformat(timespec="seconds")


def parse_ui(raw: str) -> ET.Element:
    start, end = raw.find("<hierarchy"), raw.rfind("</hierarchy>")
    if start < 0 or end < 0:
        raise StopRun("UI hierarchy unavailable; check that the screen is unlocked.")
    return ET.fromstring(raw[start:end + len("</hierarchy>")])


def labels(root: ET.Element) -> list[str]:
    return [value for node in root.iter("node")
            for value in (node.get("text", ""), node.get("content-desc", "")) if value]


def evidence_ui(root: ET.Element) -> ET.Element:
    """Keep editable credentials out of UI evidence and inspect output."""
    redacted = copy.deepcopy(root)
    for node in redacted.iter("node"):
        if node.get("password") == "true" or node.get("class", "").endswith("EditText"):
            for key in ("text", "content-desc"):
                if node.get(key):
                    node.set(key, "[redacted]")
    return redacted


def find_button(root: ET.Element, pattern: str, package: str = DEMO):
    """Resolve a label to its enabled clickable ancestor, never guessed pixels."""
    parents = {child: parent for parent in root.iter() for child in parent}
    matches = set()
    for node in root.iter("node"):
        if node.get("package") != package or not any(
            re.fullmatch(pattern, node.get(key, "")) for key in ("text", "content-desc")
        ):
            continue
        target = node
        while target is not None and target.get("clickable") != "true":
            target = parents.get(target)
        if target is None or target.get("enabled") != "true":
            continue
        coords = re.findall(r"-?\d+", target.get("bounds", ""))
        if len(coords) != 4:
            continue
        x1, y1, x2, y2 = map(int, coords)
        if x2 > x1 >= 0 and y2 > y1 >= 0:
            matches.add(((x1 + x2) // 2, (y1 + y2) // 2))
    if len(matches) > 1:
        raise StopRun(f"Ambiguous UI selector: {pattern}")
    return next(iter(matches), None)


def parse_preferences(raw: str) -> dict[str, str]:
    return {node.get("name", ""): node.text or node.get("value", "")
            for node in ET.fromstring(raw)}


def new_sale(before: set[str], transactions: list[dict], expected_cents: int) -> dict:
    fresh = [t for t in transactions if t.get("transactionRequestId") not in before]
    if len(fresh) != 1:
        raise StopRun(f"Expected one fresh draft; found {len(fresh)}.")
    txn = fresh[0]
    if not txn.get("transactionRequestId") or txn.get("type") != "SALE" or txn.get("status") != "PENDING":
        raise StopRun("The fresh transaction is not a pending SALE draft.")
    # Demo repository amounts are display dollars; SDK conversion stays in Demo.
    for field in ("amount", "totalAmount"):
        value = txn.get(field)
        if value is not None and Decimal(str(value)) * 100 != expected_cents:
            raise StopRun(f"Draft {field} differs from expected {expected_cents} cents.")
    if txn.get("amount") is None:
        raise StopRun("Draft amount is missing.")
    return txn


@dataclass
class Outcome:
    request_id: str
    kind: str
    status: str
    code: str

    def is_terminal(self) -> bool:
        return ((self.kind == "success" and self.status == "SUCCESS" and self.code == "100")
                or (self.kind == "failed" and self.status == "FAILED" and self.code != "306"))


def parse_outcome(line: str) -> Outcome | None:
    result = re.search(r"Payment callback result:\s*([^,\s]+),\s*status=([^,\s]+),\s*code=(\S+)", line)
    if result:
        request_id, status, code = result.groups()
        if code == "306":
            return Outcome(request_id, "unknown_outcome_stop", status, code)
        if status == "SUCCESS" and code == "100":
            return Outcome(request_id, "success", status, code)
        if status == "FAILED":
            return Outcome(request_id, "failed", status, code)
        if status in ("PROCESSING", "PENDING"):
            return None
        return Outcome(request_id, "business_result_stop", status, code)
    failure = re.search(r"Communication error:\s*(\S+)\s+-\s+([^: ]+):", line)
    if failure:
        return Outcome(failure[1], "unknown_outcome_stop", "COMMUNICATION_ERROR", failure[2])
    return None


def network_request_count(raw: str, uid: int) -> int | None:
    """Count unique current callback requests, excluding connectivity history."""
    if "Network Requests:" not in raw:
        return None
    section = raw.split("Network Requests:", 1)[1]
    ids = set()
    recognized = False
    for line in section.splitlines():
        if line and not line[0].isspace():
            break
        if "uid/pid:" in line and "callbackRequest:" in line:
            recognized = True
        if re.search(rf"uid/pid:{uid}/\d+\b", line):
            request = re.search(r"callbackRequest:\s*(\d+)", line)
            if request:
                ids.add(request[1])
    # Unknown OEM formats must not be reported as zero.
    if not recognized:
        return None
    return len(ids)


class Adb:
    def __init__(self, executable: str, serial: str):
        self.executable, self.serial = executable, serial
        self.base = [executable, "-s", serial]

    def call(self, *args: str, timeout=20, check=True) -> str:
        try:
            result = subprocess.run(self.base + list(args), capture_output=True,
                                    text=True, timeout=timeout)
        except (OSError, subprocess.TimeoutExpired) as error:
            raise StopRun(f"ADB command failed: {args[:2]}: {error}") from error
        if check and result.returncode:
            raise StopRun(f"ADB command failed: {args[:2]}: {result.stderr.strip()[:250]}")
        return result.stdout if result.returncode == 0 else ""

    def shell(self, *args: str, **kwargs) -> str:
        return self.call("shell", shlex.join(args), **kwargs)

    def connect(self):
        if ":" in self.serial:
            result = subprocess.run([self.executable, "connect", self.serial],
                                    capture_output=True, text=True, timeout=15)
            if result.returncode:
                raise StopRun(result.stderr.strip())
        if self.call("get-state").strip() != "device":
            raise StopRun("Device is not online/authorized.")

    def ui(self):
        return parse_ui(self.call("exec-out", "uiautomator", "dump", "/dev/tty"))

    def pid(self, package: str) -> str:
        return self.shell("pidof", "-s", package, check=False).strip()

    def transactions(self) -> list[dict]:
        try:
            raw = self.shell("run-as", DEMO, "cat", "shared_prefs/transaction_repository.xml")
        except StopRun as error:
            # A fresh Demo install creates this preference file with its first draft.
            # Keep permission, connection and all other read failures as stop conditions.
            if "cat: shared_prefs/transaction_repository.xml: No such file or directory" in str(error):
                return []
            raise
        return json.loads(parse_preferences(raw).get("transactions", "[]"))

    def package_info(self, package: str) -> dict:
        raw = self.shell("dumpsys", "package", package)
        info = {"package": package}
        for key, pattern in (("version_name", r"versionName=(\S+)"),
                             ("version_code", r"versionCode=(\d+)"),
                             ("uid", r"userId=(\d+)")):
            match = re.search(pattern, raw)
            info[key] = match[1] if match else None
        if info["uid"] is None:
            raise StopRun(f"Package not installed: {package}")
        return info


class Logs:
    def __init__(self, adb: Adb, pids: dict[str, str], directory: Path):
        self.processes = []
        self.threads = []
        self.lock = threading.Lock()
        self.outcomes: dict[str, Outcome] = {}
        self.fatal = None
        self.expected_close = False
        for name, pid in pids.items():
            process = subprocess.Popen(adb.base + ["logcat", "-b", "main", "-b", "system", "-b", "crash",
                                       "-v", "threadtime", "-T", "1", "--pid=" + pid],
                                       stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                       text=True, bufsize=1)
            self.processes.append(process)
            thread = threading.Thread(target=self._read, args=(name, process, directory), daemon=True)
            self.threads.append(thread)
            thread.start()

    def _read(self, name, process, directory):
        with (directory / f"logcat-{name}.txt").open("w", buffering=1) as output:
            for line in process.stdout:
                output.write(line)
                with self.lock:
                    # Coil catches quota exceptions; preserve them in the log and
                    # wait for the correlated result. Uncaught crashes still stop.
                    if any(marker in line for marker in ("FATAL EXCEPTION", "Fatal signal")):
                        self.fatal = f"{name}: {line.strip()[:220]}"
                    outcome = parse_outcome(line) if name == "demo" else None
                    if outcome:
                        self.outcomes[outcome.request_id] = outcome
            with self.lock:
                if not self.expected_close:
                    self.fatal = self.fatal or f"{name} logcat stream ended"

    def close(self):
        self.expected_close = True
        for process in self.processes:
            process.terminate()
        for process in self.processes:
            try:
                process.wait(timeout=3)
            except subprocess.TimeoutExpired:
                process.kill()
                process.wait(timeout=3)
        for thread in self.threads:
            thread.join(timeout=3)


class Runner:
    def __init__(self, args):
        self.args = args
        self.adb = Adb(args.adb, args.serial)
        self.directory = Path(args.output).expanduser() if args.output else Path.home() / "Desktop" / "tapro-a2a-loop" / datetime.now().strftime("%Y%m%d-%H%M%S")
        self.directory.mkdir(parents=True, exist_ok=False)
        self.logs = None
        self.pids = {}
        self.round = 0
        self.request_id = None
        self.next_health = 0.0
        self.next_sample = 0.0
        self.events = (self.directory / "events.jsonl").open("w", buffering=1)

    def event(self, name: str, **fields):
        entry = {"time": timestamp(), "event": name, "round": self.round, **fields}
        self.events.write(json.dumps(entry, ensure_ascii=False) + "\n")
        print(json.dumps(entry, ensure_ascii=False), flush=True)

    def check_health(self):
        if self.logs and self.logs.fatal:
            raise StopRun(self.logs.fatal)
        if time.monotonic() < self.next_health:
            return
        self.next_health = time.monotonic() + 2
        for name, package in (("demo", DEMO), ("tapro", TAPRO)):
            expected = self.pids.get(name)
            if expected and self.adb.pid(package) != expected:
                raise StopRun(f"{name} process exited/restarted; preserving the accumulated-resource run.")

    def wait_ui(self, pattern: str, timeout=None):
        deadline = time.monotonic() + (timeout or self.args.ui_timeout)
        while time.monotonic() < deadline:
            self.check_health()
            root = self.adb.ui()
            coords = find_button(root, pattern)
            if coords:
                return root, coords
            time.sleep(0.5)
        raise StopRun(f"UI target not found: {pattern}. Finish any Tapro receipt/signature prompts manually.")

    def tap(self, pattern: str):
        _, coords = self.wait_ui(pattern)
        self.tap_coords(coords)

    def tap_coords(self, coords):
        self.check_health()
        self.adb.shell("input", "tap", *map(str, coords))

    def wait_home(self):
        root, _ = self.wait_ui("Settings")
        if "TapLink POS" not in labels(root):
            raise StopRun("Start from the Demo product/order home screen.")
        return root

    def preflight(self):
        self.adb.connect()
        metadata = {"time": timestamp(), "serial": self.args.serial,
                    "model": self.adb.shell("getprop", "ro.product.model").strip(),
                    "demo": self.adb.package_info(DEMO), "tapro": self.adb.package_info(TAPRO)}
        self.uid = int(metadata["tapro"]["uid"])
        (self.directory / "device.json").write_text(json.dumps(metadata, indent=2))
        self.event("device", **metadata)
        self.pids = {"demo": self.adb.pid(DEMO), "tapro": self.adb.pid(TAPRO)}
        if self.args.inspect:
            self.snapshot("inspect")
            root = self.adb.ui()
            # Inspect is read-only. Show only the current UI; do not launch a sale.
            self.event("ui", labels=[v for v in labels(evidence_ui(root)) if len(v) < 100])
            return
        if not all(self.pids.values()):
            raise StopRun("Open Tapro and connect Demo in On-Device/A2A CUSTOM mode before running.")
        self.adb.shell("am", "start", "-n", ACTIVITY)
        self.wait_home()
        self.tap("Settings")
        deadline = time.monotonic() + self.args.ui_timeout
        while time.monotonic() < deadline:
            root = self.adb.ui()
            values = labels(root)
            if any("CUSTOM" in v for v in values):
                break
            time.sleep(0.5)
        else:
            raise StopRun("Select Connection / CUSTOM foreground mode in Demo settings.")
        if not any(v in ("On-Device", "App-to-App", "APP_TO_APP") for v in values):
            raise StopRun("Demo is not configured for On-Device / APP_TO_APP.")
        self.adb.shell("input", "keyevent", "4")
        self.wait_home()
        self.adb.transactions()  # Debug run-as access is required for draft correlation.
        self.logs = Logs(self.adb, self.pids, self.directory)
        self.snapshot("baseline")

    def snapshot(self, reason: str):
        index = len(list(self.directory.glob("sample-*.json")))
        stem = f"sample-{index:04d}"
        connectivity = self.adb.shell("dumpsys", "connectivity", check=False)
        meminfo = self.adb.shell("dumpsys", "meminfo", TAPRO, check=False)
        pid = self.adb.pid(TAPRO)
        status = self.adb.shell("cat", f"/proc/{pid}/status", check=False) if pid else ""
        fd_output = self.adb.shell("ls", f"/proc/{pid}/fd", check=False) if pid else ""
        threads = re.search(r"^Threads:\s*(\d+)", status, re.M)
        pss = re.search(r"TOTAL PSS:\s*(\d+)", meminfo)
        metric = {"time": timestamp(), "round": self.round, "reason": reason, "pid": pid,
                  "uid": self.uid, "network_requests": network_request_count(connectivity, self.uid),
                  "threads": int(threads[1]) if threads else None,
                  "fd_count": len(fd_output.split()) if fd_output.strip() and all(v.isdigit() for v in fd_output.split()) else None,
                  "total_pss_kb": int(pss[1]) if pss else None}
        (self.directory / f"{stem}.json").write_text(json.dumps(metric, indent=2))
        (self.directory / f"{stem}-connectivity.txt").write_text(connectivity)
        (self.directory / f"{stem}-meminfo.txt").write_text(meminfo)
        csv_path = self.directory / "metrics.csv"
        exists = csv_path.exists()
        with csv_path.open("a", newline="") as handle:
            writer = csv.DictWriter(handle, fieldnames=list(metric))
            if not exists:
                writer.writeheader()
            writer.writerow(metric)
        self.event("sample", **metric)
        self.next_sample = time.monotonic() + self.args.sample_interval

    def prepare_sale(self) -> tuple[str, tuple[int, int]]:
        root = self.wait_home()
        # Each iteration creates a new order rather than pressing Retry.
        for _ in range(100):
            removal = next((v for v in labels(root) if v.startswith("Remove ")), None)
            if not removal:
                break
            coords = find_button(root, re.escape(removal))
            if not coords:
                raise StopRun("Cart item cannot be removed; clear the cart manually.")
            self.tap_coords(coords)
            root = self.adb.ui()
        else:
            raise StopRun("Too many existing order items; clear the cart manually.")
        coords = find_button(root, re.escape(self.args.product))
        if not coords:
            raise StopRun(f"Product not visible on the home screen: {self.args.product}")
        before = {t["transactionRequestId"] for t in self.adb.transactions()}
        self.tap_coords(coords)
        # These two labels are landscape checkout actions. Portrait immediate-sale
        # controls are deliberately excluded: validate the draft before dispatch.
        self.tap(r"Continue to payment|Pay \$[\d,.]+")
        draft_ui, payment_coords = self.wait_ui(r"Payment|Pay")
        if "Card - Sale" not in labels(draft_ui):
            raise StopRun("Select Card - Sale in the checkout draft; other transaction types are excluded.")
        deadline = time.monotonic() + 10
        while time.monotonic() < deadline:
            transactions = self.adb.transactions()
            if any(t.get("transactionRequestId") not in before for t in transactions):
                txn = new_sale(before, transactions, self.args.amount_cents)
                self.request_id = txn["transactionRequestId"]
                self.event("draft", request_id=self.request_id, amount_cents=self.args.amount_cents)
                return self.request_id, payment_coords
            time.sleep(0.25)
        raise StopRun("Fresh draft was not persisted; no payment was dispatched.")

    def wait_result(self, request_id: str) -> Outcome:
        deadline = time.monotonic() + self.args.transaction_timeout
        while time.monotonic() < deadline:
            self.check_health()
            with self.logs.lock:
                result = self.logs.outcomes.pop(request_id, None)
            if result:
                self.event("payment_result", **asdict(result))
                if not result.is_terminal():
                    raise StopRun(f"Transaction stopped: {result.kind}, code={result.code}, requestId={request_id}. Confirm the original outcome before another sale.")
                return result
            if time.monotonic() >= self.next_sample:
                self.snapshot("waiting_for_card_or_result")
            time.sleep(0.5)
        raise StopRun(f"Result deadline expired for {request_id}. Query this original request before another sale.")

    def finish_sale(self, result: Outcome):
        """Accept Done/home only after this sale has a confirmed final result."""
        if result.request_id != self.request_id or not result.is_terminal():
            raise StopRun("A matching terminal result is required before returning home.")
        deadline = time.monotonic() + self.args.ui_timeout
        clicked = False
        while time.monotonic() < deadline:
            self.check_health()
            root = self.adb.ui()
            if "TapLink POS" in labels(root) and find_button(root, "Settings"):
                return
            coords = find_button(root, "Done")
            if coords and not clicked:
                self.tap_coords(coords)
                clicked = True
            else:
                time.sleep(0.2)
        raise StopRun("Sale has a final result, but Demo has not returned home. Finish any remaining prompts manually.")

    def run(self):
        completed, failed = 0, 0
        exit_code, reason = 0, "completed"
        try:
            self.preflight()
            if self.args.inspect:
                reason = "inspect_only"
                return 0
            for self.round in range(1, self.args.count + 1):
                self.check_health()
                request_id, payment_coords = self.prepare_sale()
                if self.args.dry_run:
                    reason = "dry_run_draft_ready_no_payment_dispatched"
                    self.event("dry_run_ready", request_id=request_id)
                    break
                # Use the checkout node just observed and validated in prepare_sale.
                self.tap_coords(payment_coords)
                self.event("sale_dispatched", request_id=request_id, instruction="Present the test card; complete PIN/signature/receipt prompts on Tapro.")
                result = self.wait_result(request_id)
                if result.kind == "success":
                    completed += 1
                else:
                    failed += 1
                    self.event("failed_sale_will_advance", request_id=request_id, code=result.code)
                self.finish_sale(result)
                self.snapshot("sale_completed" if result.kind == "success" else "sale_failed")
                deadline = time.monotonic() + self.args.interval
                while time.monotonic() < deadline:
                    self.check_health()
                    time.sleep(0.25)
        except KeyboardInterrupt:
            exit_code, reason = 130, "Operator interrupted. Any in-flight transaction remains on the device."
        except (StopRun, ET.ParseError, ValueError, KeyError, OSError, subprocess.TimeoutExpired) as error:
            exit_code, reason = 2, str(error)
        finally:
            try:
                if hasattr(self, "uid") and not self.args.inspect:
                    self.snapshot("end")
                    (self.directory / "crash-buffer.txt").write_text(self.adb.call("logcat", "-b", "crash", "-d", check=False))
                    (self.directory / "exit-info.txt").write_text(self.adb.shell("dumpsys", "activity", "exit-info", TAPRO, check=False))
                    (self.directory / "last-ui.xml").write_text(ET.tostring(evidence_ui(self.adb.ui()), encoding="unicode"))
            except Exception as error:
                self.event("capture_error", message=str(error))
            if self.logs:
                self.logs.close()
            summary = {"time": timestamp(), "completed_sales": completed, "failed_sales": failed,
                       "finished_sales": completed + failed, "last_request_id": self.request_id,
                       "exit_code": exit_code, "reason": reason, "output": str(self.directory)}
            (self.directory / "summary.json").write_text(json.dumps(summary, indent=2, ensure_ascii=False))
            self.event("finished", **summary)
            self.events.close()
        return exit_code


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", default="10.23.76.197:5555")
    parser.add_argument("--adb", default="adb")
    parser.add_argument("--inspect", action="store_true", help="Read device/UI/resource information only; do not tap or start transactions.")
    parser.add_argument("--dry-run", action="store_true", help="Check A2A mode and prepare one validated checkout draft; stop before Payment.")
    parser.add_argument("--count", type=int, default=150, help="Number of rounds, including confirmed failed sales.")
    parser.add_argument("--product", default="Espresso")
    parser.add_argument("--amount-cents", type=int, default=350, help="Expected total for one selected product, in cents; mismatch stops before payment.")
    parser.add_argument("--transaction-timeout", type=float, default=180)
    parser.add_argument("--ui-timeout", type=float, default=60)
    parser.add_argument("--interval", type=float, default=0.5)
    parser.add_argument("--sample-interval", type=float, default=30)
    parser.add_argument("--output", help="New directory for this run; default ~/Desktop/tapro-a2a-loop/TIMESTAMP.")
    args = parser.parse_args(argv)
    if args.inspect and args.dry_run:
        parser.error("Choose either --inspect or --dry-run.")
    if min(args.count, args.amount_cents, args.transaction_timeout, args.ui_timeout, args.sample_interval) <= 0 or args.interval < 0:
        parser.error("Counts, amounts and timeouts must be positive; interval must be non-negative.")
    try:
        return Runner(args).run()
    except (OSError, subprocess.TimeoutExpired) as error:
        print(f"Setup failed: {error}", file=sys.stderr)
        return 2


if __name__ == "__main__":
    sys.exit(main())
