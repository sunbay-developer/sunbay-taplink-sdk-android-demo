"""Offline checks for result correlation, payment guards and metric parsing."""

import importlib.util
from pathlib import Path
import sys
import tempfile
import threading
from types import SimpleNamespace
import unittest
from unittest.mock import Mock

SPEC = importlib.util.spec_from_file_location("a2a_loop", Path(__file__).parents[1] / "a2a_transaction_loop.py")
loop = importlib.util.module_from_spec(SPEC)
sys.modules[SPEC.name] = loop
SPEC.loader.exec_module(loop)


class FreshDeviceTests(unittest.TestCase):
    def test_missing_transaction_preferences_is_empty_history(self):
        adb = loop.Adb("adb", "test-device")
        adb.shell = Mock(side_effect=loop.StopRun(
            "cat: shared_prefs/transaction_repository.xml: No such file or directory"))
        self.assertEqual(adb.transactions(), [])

    def test_permission_or_connection_failure_still_stops(self):
        adb = loop.Adb("adb", "test-device")
        for message in ("run-as: package not debuggable", "device offline", "Permission denied"):
            with self.subTest(message=message):
                adb.shell = Mock(side_effect=loop.StopRun(message))
                with self.assertRaises(loop.StopRun):
                    adb.transactions()


class LogDetectionTests(unittest.TestCase):
    def read_log(self, text, expected_close=True):
        logs = loop.Logs.__new__(loop.Logs)
        logs.lock = threading.Lock()
        logs.outcomes = {}
        logs.fatal = None
        logs.expected_close = expected_close
        with tempfile.TemporaryDirectory() as directory:
            logs._read("tapro", SimpleNamespace(stdout=text.splitlines(True)), Path(directory))
            self.assertEqual((Path(directory) / "logcat-tapro.txt").read_text(), text)
        return logs

    def test_caught_coil_quota_failure_is_recorded_without_stopping(self):
        logs = self.read_log(
            "E NetworkCallbackTrace: seq=230 REGISTER_FAIL origin=coil.network.RealNetworkObserver.<init> "
            "error=android.net.ConnectivityManager$TooManyRequestsException observedOutstanding=99\n")
        self.assertIsNone(logs.fatal)

    def test_uncaught_quota_failure_still_stops(self):
        logs = self.read_log("E AndroidRuntime: FATAL EXCEPTION: WM.task-2\n"
                             "E AndroidRuntime: android.net.ConnectivityManager$TooManyRequestsException\n")
        self.assertIn("FATAL EXCEPTION", logs.fatal)

    def test_native_crash_still_stops(self):
        self.assertIn("Fatal signal", self.read_log("F libc: Fatal signal 11 (SIGSEGV)\n").fatal)

    def test_unexpected_log_stream_end_still_stops(self):
        self.assertIn("logcat stream ended", self.read_log("", expected_close=False).fatal)


class OutcomeTests(unittest.TestCase):
    def test_approved_callback(self):
        result = loop.parse_outcome("D TransactionProgressVM: Payment callback result: REQ_42, status=SUCCESS, code=100")
        self.assertEqual((result.request_id, result.kind), ("REQ_42", "success"))

    def test_processing_callback_does_not_start_next_payment(self):
        self.assertIsNone(loop.parse_outcome("Payment callback result: REQ_42, status=PROCESSING, code=100"))

    def test_confirmed_failed_business_result_can_finish(self):
        for code in ("100", "307"):
            self.assertEqual(loop.parse_outcome(f"Payment callback result: REQ_42, status=FAILED, code={code}").kind,
                             "failed")

    def test_timeout_code_still_stops_even_with_failed_status(self):
        self.assertEqual(loop.parse_outcome("Payment callback result: REQ_42, status=FAILED, code=306").kind,
                         "unknown_outcome_stop")

    def test_communication_307_is_not_a_terminal_business_failure(self):
        self.assertEqual(loop.parse_outcome("Communication error: REQ_42 - 307: Operation failed").kind,
                         "unknown_outcome_stop")

    def test_communication_timeout_remains_unknown(self):
        result = loop.parse_outcome("Communication error: REQ_42 - 306: Response timeout")
        self.assertEqual((result.request_id, result.kind, result.code), ("REQ_42", "unknown_outcome_stop", "306"))

    def test_status_success_with_unexpected_code_stops(self):
        self.assertNotEqual(loop.parse_outcome("Payment callback result: REQ_42, status=SUCCESS, code=306").kind, "success")

    def test_plain_ui_success_is_not_callback_evidence(self):
        self.assertIsNone(loop.parse_outcome("Text Payment succeeded"))


class DraftTests(unittest.TestCase):
    def draft(self, **changes):
        return {"transactionRequestId": "new-id", "type": "SALE", "status": "PENDING",
                "amount": 3.5, "totalAmount": 3.5, **changes}

    def test_fresh_sale_amount_uses_exact_cents(self):
        self.assertEqual(loop.new_sale({"old-id"}, [self.draft()], 350)["transactionRequestId"], "new-id")

    def test_reused_request_id_stops(self):
        with self.assertRaises(loop.StopRun):
            loop.new_sale({"new-id"}, [self.draft()], 350)

    def test_added_tax_stops_before_dispatch(self):
        with self.assertRaises(loop.StopRun):
            loop.new_sale(set(), [self.draft(totalAmount=3.79)], 350)

    def test_wrong_type_or_already_started_stops(self):
        for changes in ({"type": "AUTH"}, {"status": "PROCESSING"}, {"amount": None}):
            with self.subTest(changes=changes), self.assertRaises(loop.StopRun):
                loop.new_sale(set(), [self.draft(**changes)], 350)

    def test_two_concurrent_drafts_stops(self):
        with self.assertRaises(loop.StopRun):
            loop.new_sale(set(), [self.draft(), self.draft(transactionRequestId="second")], 350)


class UiTests(unittest.TestCase):
    def ui(self, extra="", enabled="true"):
        return loop.parse_ui('<hierarchy><node package="com.sunmi.taplink.demo" clickable="true" '
                             f'enabled="{enabled}" bounds="[10,20][110,60]">'
                             '<node package="com.sunmi.taplink.demo" text="Payment" bounds="[0,0][0,0]" />'
                             f'</node>{extra}</hierarchy>UI hierchary dumped to: /dev/tty')

    def test_clipped_label_uses_observed_clickable_ancestor(self):
        self.assertEqual(loop.find_button(self.ui(), "Payment"), (60, 40))

    def test_disabled_payment_not_clicked(self):
        self.assertIsNone(loop.find_button(self.ui(enabled="false"), "Payment"))

    def test_different_package_never_clicked(self):
        root = loop.parse_ui('<hierarchy><node package="com.sunmi.tapro" text="Payment" clickable="true" enabled="true" bounds="[0,0][100,100]" /></hierarchy>')
        self.assertIsNone(loop.find_button(root, "Payment"))

    def test_ambiguous_control_stops(self):
        extra = '<node package="com.sunmi.taplink.demo" text="Payment" clickable="true" enabled="true" bounds="[200,20][300,60]" />'
        with self.assertRaises(loop.StopRun):
            loop.find_button(self.ui(extra), "Payment")

    def test_editable_and_password_fields_are_redacted_without_mutating_ui(self):
        root = loop.parse_ui('<hierarchy><node class="android.widget.EditText" text="secret" />'
                             '<node password="true" content-desc="secret" /></hierarchy>')
        self.assertNotIn("secret", loop.ET.tostring(loop.evidence_ui(root), encoding="unicode"))
        self.assertIn("secret", loop.ET.tostring(root, encoding="unicode"))


class MetricsTests(unittest.TestCase):
    def test_counts_active_request_ids_once_not_history(self):
        raw = '''Network Requests:
  uid/pid:10139/123 callbackRequest: 41 [RequestorUid: 10139]
  uid/pid:10139/123 callbackRequest: 41 [RequestorUid: 10139]
  uid/pid:10139/456 callbackRequest: 42 [RequestorUid: 10139]
  uid/pid:101390/456 callbackRequest: 44 [RequestorUid: 101390]
Network request history:
  uid/pid:10139/123 callbackRequest: 40 [RequestorUid: 10139]
'''
        self.assertEqual(loop.network_request_count(raw, 10139), 2)

    def test_permission_denial_and_unknown_format_are_missing(self):
        for raw in ("Permission Denial", "Network Requests:\n  OEM unknown format\n"):
            self.assertIsNone(loop.network_request_count(raw, 10139))

    def test_recognized_format_can_report_zero(self):
        self.assertEqual(loop.network_request_count("Network Requests:\n  uid/pid:1000/2 callbackRequest: 1\nNext:\n", 10139), 0)

    def test_history_cannot_make_unknown_current_format_look_recognized(self):
        raw = "Network Requests:\n  OEM format\nHistory:\n  uid/pid:10139/2 callbackRequest: 1\n"
        self.assertIsNone(loop.network_request_count(raw, 10139))


class ResultWaitTests(unittest.TestCase):
    def runner(self, outcomes):
        runner = object.__new__(loop.Runner)
        runner.args = SimpleNamespace(transaction_timeout=0.01)
        runner.logs = SimpleNamespace(lock=threading.Lock(), outcomes=outcomes)
        runner.next_sample = float("inf")
        runner.check_health = Mock()
        runner.event = Mock()
        runner.adb = Mock()
        return runner

    def test_timeout_callback_stops_without_sending_another_command(self):
        runner = self.runner({"current": loop.Outcome("current", "unknown_outcome_stop", "COMMUNICATION_ERROR", "306")})
        with self.assertRaisesRegex(loop.StopRun, "requestId=current"):
            runner.wait_result("current")
        self.assertEqual(runner.adb.mock_calls, [])

    def test_confirmed_card_read_failure_returns_terminal_result(self):
        result = loop.Outcome("current", "failed", "FAILED", "307")
        runner = self.runner({"current": result})
        self.assertEqual(runner.wait_result("current"), result)
        self.assertEqual(runner.adb.mock_calls, [])

    def test_other_request_success_does_not_complete_current_sale(self):
        runner = self.runner({"previous": loop.Outcome("previous", "success", "SUCCESS", "100")})
        with self.assertRaisesRegex(loop.StopRun, "Query this original request"):
            runner.wait_result("current")
        self.assertIn("previous", runner.logs.outcomes)
        self.assertEqual(runner.adb.mock_calls, [])


class FinishSaleTests(unittest.TestCase):
    def runner(self, screens):
        runner = object.__new__(loop.Runner)
        runner.args = SimpleNamespace(ui_timeout=0.01)
        runner.request_id = "current"
        runner.check_health = Mock()
        runner.event = Mock()
        runner.adb = Mock()
        runner.adb.ui.side_effect = screens
        return runner

    def home(self):
        return loop.parse_ui('<hierarchy><node package="com.sunmi.taplink.demo" text="TapLink POS" />'
                             '<node package="com.sunmi.taplink.demo" content-desc="Settings" clickable="true" '
                             'enabled="true" bounds="[10,20][110,60]" /></hierarchy>')

    def test_operator_already_pressed_done_does_not_block_or_tap_home(self):
        runner = self.runner([self.home()])
        runner.finish_sale(loop.Outcome("current", "success", "SUCCESS", "100"))
        runner.adb.shell.assert_not_called()

    def test_confirmed_failure_can_return_home(self):
        runner = self.runner([self.home()])
        runner.finish_sale(loop.Outcome("current", "failed", "FAILED", "307"))
        runner.adb.shell.assert_not_called()

    def test_home_without_current_approved_result_does_not_advance(self):
        for outcome in (loop.Outcome("previous", "success", "SUCCESS", "100"),
                        loop.Outcome("current", "unknown_outcome_stop", "COMMUNICATION_ERROR", "306")):
            with self.subTest(outcome=outcome):
                runner = self.runner([self.home()])
                with self.assertRaises(loop.StopRun):
                    runner.finish_sale(outcome)
                runner.adb.shell.assert_not_called()

    def test_done_is_clicked_once_then_home_is_accepted(self):
        done = loop.parse_ui('<hierarchy><node package="com.sunmi.taplink.demo" text="Done" clickable="true" '
                             'enabled="true" bounds="[10,20][110,60]" /></hierarchy>')
        runner = self.runner([done, self.home()])
        runner.args.ui_timeout = 2
        runner.finish_sale(loop.Outcome("current", "success", "SUCCESS", "100"))
        runner.adb.shell.assert_called_once_with("input", "tap", "60", "40")


class LoopRecoveryTests(unittest.TestCase):
    def test_failed_sale_advances_to_new_sale_and_counts_results_separately(self):
        with tempfile.TemporaryDirectory() as directory:
            args = SimpleNamespace(adb="adb", serial="test-device", output=str(Path(directory)/"run"),
                                   inspect=False, dry_run=False, count=2, interval=0)
            runner = loop.Runner(args)
            runner.preflight = Mock()
            runner.check_health = Mock()
            runner.prepare_sale = Mock(side_effect=[("first", (1, 2)), ("second", (3, 4))])
            runner.tap_coords = Mock()
            runner.wait_result = Mock(side_effect=[loop.Outcome("first", "failed", "FAILED", "307"),
                                                  loop.Outcome("second", "success", "SUCCESS", "100")])
            runner.finish_sale = Mock()
            runner.snapshot = Mock()
            runner.event = Mock()
            self.assertEqual(runner.run(), 0)
            self.assertEqual(runner.wait_result.call_args_list, [unittest.mock.call("first"), unittest.mock.call("second")])
            self.assertEqual(runner.tap_coords.call_count, 2)
            summary = loop.json.loads((runner.directory/"summary.json").read_text())
            self.assertEqual((summary["completed_sales"], summary["failed_sales"], summary["finished_sales"]), (1, 1, 2))


if __name__ == "__main__":
    unittest.main()
