#!/usr/bin/env python3
"""Exercise Tapro's own Sale keypad; dry-run unless --execute is supplied.

The operator presents a test card; the harness handles the observed UI flow.
Reuses the A2A harness's adb, log lifecycle and resource sampling utilities.
No Demo launch, SDK payment call, app restart or automatic Retry is used.
"""
from __future__ import annotations

import argparse
from dataclasses import dataclass
from datetime import datetime, timedelta
from decimal import Decimal, ROUND_HALF_UP
import json
from pathlib import Path
import re
import sys
import time
import xml.etree.ElementTree as ET

import a2a_transaction_loop as shared

TAPRO = shared.TAPRO
StopRun = shared.StopRun
MONEY = re.compile(r"\$([\d,]+\.\d{2})")


def bounds(node):
    values = re.findall(r"-?\d+", node.get("bounds", ""))
    return tuple(map(int, values)) if len(values) == 4 else None


def center(node):
    rect = bounds(node)
    if not rect or rect[0] < 0 or rect[1] < 0 or rect[2] <= rect[0] or rect[3] <= rect[1]:
        raise StopRun("Invalid UI target bounds.")
    return ((rect[0] + rect[2]) // 2, (rect[1] + rect[3]) // 2)


def button(root, pattern):
    return shared.find_button(root, pattern, TAPRO)


def keypad_ready(root):
    return all(button(root, str(n)) for n in range(10)) and bool(button(root, "Sale"))


def displayed_amount(root):
    """Read the sole amount above the numeric keypad, excluding tender buttons."""
    one = button(root, "1")
    if not one:
        raise StopRun("Tapro amount keypad is unavailable.")
    amounts = []
    for node in root.iter("node"):
        match = MONEY.fullmatch(node.get("text", ""))
        rect = bounds(node)
        if node.get("package") == TAPRO and match and rect and rect[3] < one[1]:
            amounts.append(int(Decimal(match[1].replace(",", "")) * 100))
    if len(amounts) != 1:
        raise StopRun("Expected one unambiguous USD amount above the keypad.")
    return amounts[0]


def credit_button(root, expected_cents):
    """Resolve Credit from accessibility; support the observed missing-label layout.

    PF0425CL20104's Credit label is visible but absent from uiautomator. In that
    layout require the unique amount-only tender immediately left of the EBT
    and Debit row. All coordinates still come from the current UI hierarchy.
    """
    if displayed_amount(root) != expected_cents:
        raise StopRun("Keypad amount differs from the expected cents.")
    labelled = button(root, "Credit")
    ebt, debit = button(root, "EBT"), button(root, "Debit")
    candidates = []
    for node in root.iter("node"):
        if node.get("package") != TAPRO or node.get("clickable") != "true" or node.get("enabled") != "true":
            continue
        labels = shared.labels(node)
        money = [MONEY.fullmatch(v) for v in labels if MONEY.fullmatch(v)]
        xy = center(node)
        is_credit = (labelled == xy if labelled else
                     bool(ebt and debit and xy[0] < ebt[0] < debit[0]
                          and abs(xy[1] - ebt[1]) <= 5 and abs(xy[1] - debit[1]) <= 5
                          and len(labels) == 1 and len(money) == 1))
        if is_credit and len(money) == 1:
            if int(Decimal(money[0][1].replace(",", "")) * 100) != expected_cents:
                raise StopRun("Credit total differs from the expected cents (tax/tip/fee).")
            candidates.append(xy)
    if len(set(candidates)) != 1:
        raise StopRun("Credit tender is missing or ambiguous; no payment was started.")
    return candidates[0]


@dataclass(frozen=True)
class DirectResult:
    request_id: str
    status: str
    code: str
    transaction_type: str
    source: str
    order_amount: int
    amount: int
    tip_amount: int = 0
    surcharge_amount: int = 0
    tax_amount: int = 0
    service_fee: int = 0
    cashback_amount: int = 0
    cash_discount_amount: int = 0
    final_receipt: bool = False

    def outcome(self):
        if self.transaction_type != "SALE" or self.source != "null":
            raise StopRun("Result is not a direct Tapro SALE.")
        if self.status == "S" and self.code == "000":
            return shared.Outcome(self.request_id, "success", "SUCCESS", "100")
        if self.status == "F" and self.code not in ("null", "306", ""):
            return shared.Outcome(self.request_id, "failed", "FAILED", self.code)
        raise StopRun(f"Unconfirmed result for {self.request_id}: {self.status}/{self.code}; confirm the original transaction.")


def expected_tip(cents, percent):
    return int((Decimal(cents) * Decimal(percent) / 100).quantize(Decimal("1"), rounding=ROUND_HALF_UP))


def validate_amounts(result, order_cents, tip_cents, surcharge_cents):
    expected = (order_cents, tip_cents, surcharge_cents, 0, 0, 0, 0)
    observed = (result.order_amount, result.tip_amount, result.surcharge_amount,
                result.tax_amount, result.service_fee, result.cashback_amount, result.cash_discount_amount)
    if observed != expected or result.amount != order_cents + tip_cents + surcharge_cents:
        raise StopRun(f"Transaction amount components changed for {result.request_id}: "
                      f"order/tip/surcharge/tax/service/cashback/discount={observed}, total={result.amount}; confirm the original transaction.")


def tip_summary_total(root, order_cents, tip_cents):
    """Verify the displayed tip summary before Charge, using its UI anchors."""
    nodes = [n for n in root.iter("node") if n.get("package") == TAPRO]
    def unique_label(text):
        found = [n for n in nodes if n.get("text") == text]
        if len(found) != 1 or not bounds(found[0]):
            raise StopRun(f"Tip summary label unavailable or ambiguous: {text}")
        return found[0]
    header, subtotal, tip = (unique_label(name) for name in ("Credit Sale", "Subtotal", "Tip"))
    monies = [n for n in nodes if MONEY.fullmatch(n.get("text", "")) and bounds(n)]
    def money(node):
        return int(Decimal(MONEY.fullmatch(node.get("text"))[1].replace(",", "")) * 100)
    def right_value(label):
        rect = bounds(label)
        found = [n for n in monies if bounds(n)[0] > rect[2]
                 and abs((bounds(n)[1] + bounds(n)[3]) - (rect[1] + rect[3])) <= 10]
        if len(found) != 1:
            raise StopRun("Tip summary amount is ambiguous.")
        return money(found[0])
    total = [n for n in monies if bounds(n)[1] >= bounds(header)[3] and bounds(n)[3] <= bounds(subtotal)[1]]
    if len(total) != 1 or right_value(subtotal) != order_cents or right_value(tip) != tip_cents or money(total[0]) != order_cents + tip_cents:
        raise StopRun("Tip summary differs from the requested order and tip; Charge was not pressed.")
    return money(total[0])


class DirectParser:
    """Correlate local request creation and split TransactionData log records.

    Online data alone never permits advancement: Runner also requires the
    matching success/failure result page. Only the small allowlisted fields
    below enter events.jsonl; raw test logs remain in the evidence directory.
    """
    prefix = re.compile(r"^\d\d-\d\d\s+\S+\s+\d+\s+(\d+)\s+[VDIWEF]\s+\[B\]\s+([^:]+):\s?(.*)$")

    def __init__(self):
        self.requests = []
        self.results = {}
        self.buffers = {}
        self.entry_block = None

    def feed(self, line):
        match = self.prefix.match(line)
        if not match:
            return
        tid, tag, body = match.groups()
        if tag == "TransactionHandler":
            if "ValidationResult:" in body:
                self.entry_block = ("Tapro requires Staff in its current settings; no transaction was created."
                                    if "isValid=false" in body and "shouldShowClerkDialog=true" in body else None)
            request = re.search(r"createTransactionData: txnReqId:\s*(\S+)", body)
            if request and request[1] not in self.requests:
                self.requests.append(request[1])
        if tag not in ("CardTransProcessModel", "ParseBankCardData"):
            return
        key = (tid, tag)
        if "TransactionData(" in body and (tag == "ParseBankCardData" or "transResultProcessing transResult:" in body or "confirmProcessing:" in body):
            self.buffers[key] = body[body.index("TransactionData("):]
        elif key in self.buffers and not body.startswith("("):
            self.buffers[key] += body
        else:
            self.buffers.pop(key, None)
            return
        text = self.buffers[key]
        if len(text) > 65536:
            self.buffers.pop(key, None)
            return
        fee_names = ("tipAmount", "surchargeAmount", "taxAmount", "serviceFee", "cashbackAmount", "cashDiscountAmount")
        names = ("txnReqId", "txnStatus", "txnResultCode", "txnType", "dataSource", "orderAmount", "txnAmount") + fee_names
        fields = {name: re.search(r"(?<![A-Za-z])" + name + r"=([^,()\s]+)(?=[,)])", text) for name in names}
        if all(fields.values()):
            values = {name: value[1] for name, value in fields.items()}
            try:
                result = DirectResult(values["txnReqId"], values["txnStatus"], values["txnResultCode"],
                                      values["txnType"], values["dataSource"],
                                      int(values["orderAmount"]), int(values["txnAmount"]),
                                      *(0 if values[name] == "null" else int(values[name]) for name in fee_names),
                                      final_receipt=tag == "ParseBankCardData")
            except ValueError:
                return
            previous = self.results.get(result.request_id)
            # Replayed logcat fragments must not downgrade a final receipt.
            if not previous or not previous.final_receipt or result.final_receipt:
                self.results[result.request_id] = result
            self.buffers.pop(key, None)


class DirectLogs(shared.Logs):
    def __init__(self, adb, pids, directory):
        self.parser = DirectParser()
        self.stream_ended = False
        self.cursor = None
        super().__init__(adb, pids, directory)

    def _read(self, name, process, directory):
        with (directory / "logcat-tapro.txt").open("a", buffering=1) as output:
            for line in process.stdout:
                output.write(line)
                with self.lock:
                    stamp = re.match(r"^(\d\d-\d\d \d\d:\d\d:\d\d\.\d+)", line)
                    if stamp:
                        self.cursor = stamp[1]
                    if "FATAL EXCEPTION" in line or "Fatal signal" in line:
                        self.fatal = self.fatal or line.strip()[:250]
                    self.parser.feed(line)
            with self.lock:
                if not self.expected_close:
                    self.stream_ended = True

    def reconnect(self, adb, expected_pid, directory):
        """Resume read-only logs for the same process, retaining request identity."""
        if adb.pid(TAPRO) != expected_pid:
            raise StopRun("Tapro process changed during log reconnect; preserving the scene.")
        with self.lock:
            if self.fatal:
                raise StopRun(self.fatal)
            cursor = ((datetime.strptime(self.cursor, "%m-%d %H:%M:%S.%f") - timedelta(seconds=2))
                      .strftime("%m-%d %H:%M:%S.%f")[:-3] if self.cursor else "1")
            self.parser.buffers.clear()
            self.stream_ended = False
        process = shared.subprocess.Popen(
            adb.base + ["logcat", "-b", "main", "-b", "system", "-b", "crash",
                        "-v", "threadtime", "-T", cursor, "--pid=" + expected_pid],
            stdout=shared.subprocess.PIPE, stderr=shared.subprocess.STDOUT,
            text=True, bufsize=1)
        self.processes.append(process)
        thread = shared.threading.Thread(target=self._read, args=("tapro", process, directory), daemon=True)
        self.threads.append(thread)
        thread.start()
        return cursor


class DirectAdb(shared.Adb):
    """Retry transient read-only snapshots; payment taps are never retried."""
    def call(self, *args, timeout=20, check=True):
        command = shared.shlex.split(args[1]) if len(args) > 1 and args[0] == "shell" else []
        readonly = (args[:2] == ("exec-out", "uiautomator") or args == ("get-state",)
                    or (command and command[0] in {"pidof", "dumpsys", "cat", "ls", "getprop"})
                    or (args and args[0] == "logcat" and "-d" in args))
        if not readonly:
            return super().call(*args, timeout=timeout, check=check)
        deadline = time.monotonic() + 45
        for attempt in range(15):
            try:
                return super().call(*args, timeout=min(timeout, max(1, deadline - time.monotonic())), check=True)
            except StopRun as error:
                transient = re.search(r"not found|offline|closed|no devices|transport|protocol fault|connection reset|timed out", str(error), re.I)
                if not transient or attempt == 14 or time.monotonic() >= deadline:
                    if check:
                        raise
                    return ""
                time.sleep(min(2, 0.3 * (attempt + 1)))

    def ui(self):
        for attempt in range(3):
            try:
                return super().ui()
            except StopRun as error:
                if "UI hierarchy unavailable" not in str(error) or attempt == 2:
                    raise
                time.sleep(0.3)

    def pid(self, package):
        for attempt in range(3):
            value = super().pid(package)
            if value or attempt == 2:
                return value
            time.sleep(0.3)


def result_page_matches(root, outcome):
    values = set(shared.labels(root))
    if not button(root, r"Done(?:.*)"):
        return False
    accepted = {"Success", "SUCCESS", "Approved", "Payment Successful", "Successful"}
    declined = {"Failed", "FAILED", "Declined", "Payment Failed", "Transaction Failed", "Cancelled", "Canceled"}
    return bool(values & (accepted if outcome.kind == "success" else declined))


def receipt_skip_button(root):
    values = set(shared.labels(root))
    if "Print Receipt" in values and any(re.fullmatch(r"Do you want to print (?:Merchant|Customer|Bank|Declined) Copy\?", v) for v in values):
        return button(root, "Skip")
    return None


class DirectRunner(shared.Runner):
    def __init__(self, args):
        super().__init__(args)
        self.adb = DirectAdb(args.adb, args.serial)

    def check_health(self):
        super().check_health()
        if self.logs and self.logs.stream_ended:
            cursor = self.logs.reconnect(self.adb, self.pids["tapro"], self.directory)
            self.event("logcat_reconnected", pid=self.pids["tapro"], since=cursor,
                       request_id=self.request_id)

    def wait_keypad(self):
        deadline = time.monotonic() + self.args.ui_timeout
        opened = False
        while time.monotonic() < deadline:
            self.check_health()
            root = self.adb.ui()
            if keypad_ready(root):
                return root
            xy = button(root, "Start Payment")
            if xy and not opened:
                self.tap_coords(xy)
                opened = True
            else:
                time.sleep(0.3)
        raise StopRun("Open Tapro's own Sale amount page; no payment was started.")

    def preflight(self):
        self.adb.connect()
        metadata = {"time": shared.timestamp(), "serial": self.args.serial,
                    "mode": "TAPRO_DIRECT", "tapro": self.adb.package_info(TAPRO)}
        self.uid = int(metadata["tapro"]["uid"])
        self.pids = {"tapro": self.adb.pid(TAPRO)}
        if not self.pids["tapro"]:
            raise StopRun("Open Tapro before running; the script will preserve its process.")
        (self.directory / "device.json").write_text(json.dumps(metadata, indent=2))
        self.event("device", **metadata)
        self.logs = DirectLogs(self.adb, self.pids, self.directory)
        self.snapshot("baseline")
        if not self.args.inspect:
            self.wait_keypad()

    def prepare_direct_sale(self):
        root = self.wait_keypad()
        self.tap_coords(button(root, "Sale"))
        root = self.adb.ui()
        for _ in range(15):
            if displayed_amount(root) == 0:
                break
            xy = button(root, "删除按钮|Delete|Backspace")
            if not xy:
                raise StopRun("Cannot clear the existing amount safely.")
            self.tap_coords(xy)
            root = self.adb.ui()
        else:
            raise StopRun("Existing amount did not clear.")
        for digit in str(self.args.amount_cents):
            xy = button(root, digit)
            if not xy:
                raise StopRun(f"Keypad digit {digit} is unavailable.")
            self.tap_coords(xy)
        root = self.adb.ui()
        xy = credit_button(root, self.args.amount_cents)
        (self.directory / f"round-{self.round:04d}-before-payment.xml").write_text(
            ET.tostring(shared.evidence_ui(root), encoding="unicode"))
        self.event("amount_verified", amount_cents=self.args.amount_cents, payment_method="CREDIT", transaction_type="SALE")
        return xy

    def wait_direct_result(self, request_index):
        deadline = time.monotonic() + self.args.transaction_timeout
        tip_confirmed = False
        while time.monotonic() < deadline:
            self.check_health()
            with self.logs.lock:
                fresh = self.logs.parser.requests[request_index:]
                if not fresh and self.logs.parser.entry_block:
                    raise StopRun(self.logs.parser.entry_block)
                if len(fresh) > 1:
                    raise StopRun("Multiple local transactions started during one round; preserving the scene.")
                if fresh and self.request_id is None:
                    self.request_id = fresh[0]
                    self.event("transaction_created", request_id=self.request_id)
                    self.event("sale_dispatched", request_id=self.request_id,
                               instruction="Present the test card when the card-reader screen appears.")
                result = self.logs.parser.results.get(self.request_id)
            if self.request_id and not tip_confirmed:
                root = self.adb.ui()
                if "Add a Tip" in shared.labels(root):
                    xy = button(root, re.escape(str(self.args.tip_percent) + "%"))
                    if not xy:
                        raise StopRun("Requested tip percentage is unavailable; choose no alternative automatically.")
                    self.tap_coords(xy)
                    root = self.adb.ui()
                    tip_cents = expected_tip(self.args.amount_cents, self.args.tip_percent)
                    tip_summary_total(root, self.args.amount_cents, tip_cents)
                    charge = button(root, "Charge")
                    if not charge:
                        raise StopRun("Charge button unavailable after tip validation.")
                    self.tap_coords(charge)
                    tip_confirmed = True
                    self.event("tip_confirmed", request_id=self.request_id, tip_percent=self.args.tip_percent,
                               tip_cents=tip_cents, displayed_total_cents=self.args.amount_cents + tip_cents,
                               expected_surcharge_cents=self.args.expected_surcharge_cents)
            if result and result.status not in ("P", "null"):
                validate_amounts(result, self.args.amount_cents,
                                 expected_tip(self.args.amount_cents, self.args.tip_percent), self.args.expected_surcharge_cents)
                outcome = result.outcome()
                root = self.adb.ui()
                skip = receipt_skip_button(root)
                if tip_confirmed and skip:
                    self.tap_coords(skip)
                    self.event("receipt_prompt_skipped", request_id=self.request_id)
                    continue
                already_returned = result.final_receipt and (keypad_ready(root) or bool(button(root, "Start Payment")))
                if tip_confirmed and (result_page_matches(root, outcome) or already_returned):
                    self.event("payment_result", request_id=self.request_id, kind=outcome.kind,
                               status=outcome.status, code=outcome.code, tapro_status=result.status,
                               tapro_code=result.code, data_source=result.source, order_cents=result.order_amount,
                               tip_cents=result.tip_amount, surcharge_cents=result.surcharge_amount,
                               total_cents=result.amount, final_receipt=result.final_receipt)
                    return outcome
            if time.monotonic() >= self.next_sample:
                self.snapshot("waiting_for_card_or_result")
            time.sleep(0.4)
        raise StopRun(f"Result deadline expired for {self.request_id or 'unidentified request'}; confirm the original transaction before another sale.")

    def finish_direct_sale(self, outcome):
        if outcome.request_id != self.request_id or not outcome.is_terminal():
            raise StopRun("A correlated final result is required before Done.")
        deadline = time.monotonic() + self.args.ui_timeout
        clicked = False
        while time.monotonic() < deadline:
            self.check_health()
            root = self.adb.ui()
            if keypad_ready(root) or button(root, "Start Payment"):
                return
            xy = button(root, r"Done(?:.*)")
            if xy and not clicked:
                self.tap_coords(xy)
                clicked = True
            else:
                time.sleep(0.3)
        raise StopRun("Transaction has a final result; finish the remaining card/receipt prompts manually.")

    def run(self):
        completed = failed = 0
        exit_code, reason = 0, "completed"
        try:
            self.preflight()
            if self.args.inspect:
                reason = "inspect_only"
            else:
                for self.round in range(1, self.args.count + 1):
                    self.request_id = None
                    xy = self.prepare_direct_sale()
                    if self.args.dry_run:
                        reason = "dry_run_amount_ready_no_payment_dispatched"
                        self.event("dry_run_ready", amount_cents=self.args.amount_cents)
                        break
                    with self.logs.lock:
                        index = len(self.logs.parser.requests)
                        self.logs.parser.entry_block = None
                    self.tap_coords(xy)
                    self.event("payment_button_clicked", amount_cents=self.args.amount_cents)
                    outcome = self.wait_direct_result(index)
                    if outcome.kind == "success":
                        completed += 1
                    else:
                        failed += 1
                    self.finish_direct_sale(outcome)
                    self.snapshot("sale_completed" if outcome.kind == "success" else "sale_failed")
                    time.sleep(self.args.interval)
        except KeyboardInterrupt:
            exit_code, reason = 130, "Operator interrupted; any in-flight transaction remains on the device."
        except (StopRun, ET.ParseError, ValueError, OSError) as error:
            exit_code, reason = 2, str(error)
        finally:
            try:
                if hasattr(self, "uid"):
                    self.snapshot("end")
                    (self.directory / "crash-buffer.txt").write_text(self.adb.call("logcat", "-b", "crash", "-d", check=False))
                    (self.directory / "last-ui.xml").write_text(ET.tostring(shared.evidence_ui(self.adb.ui()), encoding="unicode"))
            except Exception as error:
                self.event("capture_error", message=str(error))
            if self.logs:
                self.logs.close()
            summary = {"time": shared.timestamp(), "mode": "TAPRO_DIRECT", "completed_sales": completed,
                       "failed_sales": failed, "finished_sales": completed + failed,
                       "last_request_id": self.request_id, "exit_code": exit_code, "reason": reason,
                       "output": str(self.directory)}
            (self.directory / "summary.json").write_text(json.dumps(summary, ensure_ascii=False, indent=2))
            self.event("finished", **summary)
            self.events.close()
        return exit_code


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", default="PF0425CL20104")
    parser.add_argument("--adb", default="adb")
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--execute", action="store_true", help="Start real test-card sales after amount validation.")
    mode.add_argument("--inspect", action="store_true", help="Capture baseline only; no UI actions.")
    mode.add_argument("--dry-run", action="store_true", help="Prepare the amount only (default).")
    parser.add_argument("--count", type=int, default=1)
    parser.add_argument("--amount-cents", type=int, default=350)
    parser.add_argument("--tip-percent", type=int, default=20, help="Select this visible tip percentage; never select No Tip.")
    parser.add_argument("--expected-surcharge-cents", type=int, default=0, help="Expected configured credit surcharge after card detection.")
    parser.add_argument("--transaction-timeout", type=float, default=180)
    parser.add_argument("--ui-timeout", type=float, default=60)
    parser.add_argument("--interval", type=float, default=0.5)
    parser.add_argument("--sample-interval", type=float, default=30)
    parser.add_argument("--output")
    args = parser.parse_args(argv)
    args.dry_run = not args.execute
    if min(args.count, args.amount_cents, args.tip_percent, args.transaction_timeout, args.ui_timeout, args.sample_interval) <= 0 or args.interval < 0 or args.expected_surcharge_cents < 0:
        parser.error("Counts, amounts and timeouts must be positive; interval must be non-negative.")
    if not args.output:
        args.output = str(Path.home() / "Desktop" / "tapro-direct-loop" / shared.datetime.now().strftime("%Y%m%d-%H%M%S"))
    return DirectRunner(args).run()


if __name__ == "__main__":
    sys.exit(main())
