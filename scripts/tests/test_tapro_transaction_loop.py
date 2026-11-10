"""Offline guards for Tapro's direct-entry transaction harness."""
from pathlib import Path
import sys
import unittest
from unittest.mock import patch, Mock
import xml.etree.ElementTree as ET
import io
import tempfile
import threading

sys.path.insert(0, str(Path(__file__).parents[1]))
import tapro_transaction_loop as direct


def log(tag, body, tid=123):
    return f"11-09 22:48:00.123  31489 {tid:5d} I [B] {tag}: {body}\n"


def result_data(request="LOCAL_1", status="S", code="000", source="null", amount="350"):
    return (f"TransactionData(txnStatus={status}, txnType=SALE, txnAmount={amount}, orderAmount=350, "
            f"tipAmount=null, surchargeAmount=null, taxAmount=null, serviceFee=null, cashbackAmount=null, cashDiscountAmount=null, "
            f"txnResultCode={code}, txnReqId={request}, dataSource={source}, canRetry=false)")


class DirectParserTests(unittest.TestCase):
    def test_required_staff_is_an_entry_block_not_an_unknown_payment(self):
        parser = direct.DirectParser()
        parser.feed(log("TransactionHandler", "ValidationResult: TransactionValidationResult(isValid=false, shouldShowClerkDialog=true, errorMessage=null)"))
        self.assertIn("no transaction was created", parser.entry_block)
        self.assertEqual(parser.requests, [])
        parser.feed(log("TransactionHandler", "ValidationResult: TransactionValidationResult(isValid=true, shouldShowClerkDialog=false, errorMessage=null)"))
        self.assertIsNone(parser.entry_block)

    def test_local_start_captures_unique_id(self):
        parser = direct.DirectParser()
        line = log("TransactionHandler", "(create) createTransactionData: txnReqId: LOCAL_1")
        parser.feed(line)
        parser.feed(line)
        self.assertEqual(parser.requests, ["LOCAL_1"])

    def test_split_receipt_data_preserves_correlation(self):
        parser = direct.DirectParser()
        text = "parseBankCardData transactionData: " + result_data()
        split = text.index("txnReqId") + 5
        parser.feed(log("ParseBankCardData", text[:split]))
        self.assertEqual(parser.results, {})
        parser.feed(log("ParseBankCardData", text[split:]))
        result = parser.results["LOCAL_1"]
        self.assertEqual((result.amount, result.source, result.outcome().kind), (350, "null", "success"))

    def test_interleaved_threads_do_not_mix_transactions(self):
        parser = direct.DirectParser()
        a = result_data("A").split("txnReqId")
        b = result_data("B", status="F", code="T10").split("txnReqId")
        parser.feed(log("ParseBankCardData", "parseBankCardData transactionData: " + a[0], 1))
        parser.feed(log("ParseBankCardData", "parseBankCardData transactionData: " + b[0], 2))
        parser.feed(log("ParseBankCardData", "txnReqId" + a[1], 1))
        parser.feed(log("ParseBankCardData", "txnReqId" + b[1], 2))
        self.assertEqual(parser.results["A"].outcome().kind, "success")
        self.assertEqual(parser.results["B"].outcome().kind, "failed")

    def test_other_tag_and_unanchored_fields_are_ignored(self):
        parser = direct.DirectParser()
        parser.feed(log("Other", result_data()))
        parser.feed(log("ParseBankCardData", "txnStatus=S, txnReqId=LOCAL_1, dataSource=null,"))
        self.assertEqual(parser.results, {})

    def test_sem_integrated_data_does_not_pass_direct_guard(self):
        result = direct.DirectResult("A", "S", "000", "SALE", "APP_TO_APP", 350, 350)
        with self.assertRaises(direct.StopRun):
            result.outcome()

    def test_pending_timeout_and_non_sale_do_not_pass(self):
        for status, code, transaction_type in [("P", "000", "SALE"), ("F", "306", "SALE"), ("S", "999", "SALE"), ("S", "000", "REFUND")]:
            with self.subTest(status=status, code=code, transaction_type=transaction_type):
                result = direct.DirectResult("A", status, code, transaction_type, "null", 350, 350)
                with self.assertRaises(direct.StopRun):
                    result.outcome()

    def test_same_id_can_progress_from_pending_to_success(self):
        parser = direct.DirectParser()
        for status in ("P", "S"):
            parser.feed(log("CardTransProcessModel", "transResultProcessing transResult: " + result_data(status=status)))
        self.assertEqual(parser.results["LOCAL_1"].outcome().kind, "success")


class ReadOnlyRecoveryTests(unittest.TestCase):
    def test_read_transport_disconnect_recovers_without_input(self):
        with patch.object(direct.shared.Adb, 'call', side_effect=[direct.StopRun("device 'test' not found"), '31489']) as call, patch.object(direct.time, 'sleep'):
            adb = direct.DirectAdb('adb', 'test')
            self.assertEqual(adb.shell('pidof', '-s', direct.TAPRO), '31489')
            self.assertEqual(call.call_count, 2)
            self.assertTrue(all(c.args[0] == 'shell' and c.args[1].startswith('pidof ') for c in call.call_args_list))

    def test_payment_tap_transport_failure_is_never_retried(self):
        with patch.object(direct.shared.Adb, 'call', side_effect=direct.StopRun("device 'test' not found")) as call:
            with self.assertRaises(direct.StopRun):
                direct.DirectAdb('adb', 'test').shell('input', 'tap', '100', '200')
            self.assertEqual(call.call_count, 1)

    def test_log_eof_retains_request_and_can_resume_same_pid(self):
        logs = direct.DirectLogs.__new__(direct.DirectLogs)
        logs.parser = direct.DirectParser()
        logs.lock = threading.Lock()
        logs.fatal = None
        logs.cursor = None
        logs.expected_close = False
        logs.stream_ended = False
        logs.processes, logs.threads = [], []
        process = Mock(stdout=io.StringIO(log('TransactionHandler', 'createTransactionData: txnReqId: LOCAL_1')))
        with tempfile.TemporaryDirectory() as path:
            logs._read('tapro', process, Path(path))
            self.assertTrue(logs.stream_ended)
            self.assertIsNone(logs.fatal)
            adb = Mock(base=['adb', '-s', 'test'])
            adb.pid.return_value = '31489'
            with patch.object(direct.shared.subprocess, 'Popen') as popen, patch.object(direct.shared.threading, 'Thread'):
                cursor = logs.reconnect(adb, '31489', Path(path))
                self.assertEqual(cursor, '11-09 22:47:58.123')
                self.assertIn('--pid=31489', popen.call_args.args[0])
            self.assertEqual(logs.parser.requests, ['LOCAL_1'])
            self.assertFalse(logs.stream_ended)

    def test_log_reconnect_rejects_new_process(self):
        logs = direct.DirectLogs.__new__(direct.DirectLogs)
        adb = Mock()
        adb.pid.return_value = '999'
        with patch.object(direct.shared.subprocess, 'Popen') as popen:
            with self.assertRaises(direct.StopRun):
                logs.reconnect(adb, '31489', Path('/tmp'))
            popen.assert_not_called()

    def test_replayed_pending_record_does_not_replace_receipt(self):
        parser = direct.DirectParser()
        parser.feed(log('ParseBankCardData', 'parseBankCardData transactionData: ' + result_data()))
        parser.feed(log('CardTransProcessModel', 'transResultProcessing transResult: ' + result_data(status='P')))
        self.assertTrue(parser.results['LOCAL_1'].final_receipt)
        self.assertEqual(parser.results['LOCAL_1'].outcome().kind, 'success')

    def test_empty_ui_snapshot_is_retried_without_taps(self):
        root = ET.fromstring('<hierarchy/>')
        with patch.object(direct.shared.Adb, 'ui', side_effect=[direct.StopRun('UI hierarchy unavailable'), root]) as read, patch.object(direct.time, 'sleep'):
            self.assertIs(direct.DirectAdb('adb', 'test').ui(), root)
            self.assertEqual(read.call_count, 2)

    def test_ui_retry_is_bounded(self):
        with patch.object(direct.shared.Adb, 'ui', side_effect=direct.StopRun('UI hierarchy unavailable')) as read, patch.object(direct.time, 'sleep'):
            with self.assertRaises(direct.StopRun):
                direct.DirectAdb('adb', 'test').ui()
            self.assertEqual(read.call_count, 3)

    def test_other_ui_errors_still_stop(self):
        with patch.object(direct.shared.Adb, 'ui', side_effect=direct.StopRun('device offline')) as read:
            with self.assertRaises(direct.StopRun):
                direct.DirectAdb('adb', 'test').ui()
            self.assertEqual(read.call_count, 1)

    def test_empty_pid_is_retried_and_new_pid_is_not_hidden(self):
        with patch.object(direct.shared.Adb, 'pid', side_effect=['', 'new-pid']) as read, patch.object(direct.time, 'sleep'):
            self.assertEqual(direct.DirectAdb('adb', 'test').pid(direct.TAPRO), 'new-pid')
            self.assertEqual(read.call_count, 2)


class AmountUiTests(unittest.TestCase):
    def setUp(self):
        self.root = ET.parse(Path(__file__).parent / "fixtures" / "tapro_amount.xml").getroot()

    def test_observed_keypad_and_unlabelled_credit(self):
        self.assertTrue(direct.keypad_ready(self.root))
        self.assertEqual(direct.displayed_amount(self.root), 0)
        self.assertEqual(direct.credit_button(self.root, 0), (628, 714))

    def test_amount_mismatch_stops_before_credit(self):
        with self.assertRaises(direct.StopRun):
            direct.credit_button(self.root, 350)

    def test_credit_fee_mismatch_stops(self):
        for node in self.root.iter("node"):
            if node.get("text") == "$0.00" and direct.bounds(node)[1] < 300:
                node.set("text", "$3.50")
        with self.assertRaises(direct.StopRun):
            direct.credit_button(self.root, 350)

    def test_missing_ebt_anchor_rejects_unlabelled_payment(self):
        for node in self.root.iter("node"):
            if node.get("text") == "EBT":
                node.set("text", "Cash")
        with self.assertRaises(direct.StopRun):
            direct.credit_button(self.root, 0)

    def test_disabled_credit_rejects_payment(self):
        for node in self.root.iter("node"):
            if node.get("bounds") == "[529,676][728,752]":
                node.set("enabled", "false")
        with self.assertRaises(direct.StopRun):
            direct.credit_button(self.root, 0)


class TipAmountTests(unittest.TestCase):
    def test_order_tip_and_configured_surcharge_are_separate(self):
        result = direct.DirectResult("A", "S", "000", "SALE", "null", 350, 430, tip_amount=70, surcharge_amount=10)
        direct.validate_amounts(result, 350, 70, 10)
        self.assertEqual(direct.expected_tip(350, 20), 70)

    def test_wrong_tip_surcharge_or_total_stops(self):
        for amount, tip, surcharge in [(360, 0, 10), (435, 70, 15), (999, 70, 10)]:
            with self.subTest(amount=amount, tip=tip, surcharge=surcharge):
                result = direct.DirectResult("A", "S", "000", "SALE", "null", 350, amount, tip_amount=tip, surcharge_amount=surcharge)
                with self.assertRaises(direct.StopRun):
                    direct.validate_amounts(result, 350, 70, 10)

    def test_receipt_provenance_differs_from_online_result(self):
        parser = direct.DirectParser()
        parser.feed(log("CardTransProcessModel", "transResultProcessing transResult: " + result_data()))
        self.assertFalse(parser.results["LOCAL_1"].final_receipt)
        parser.feed(log("ParseBankCardData", "parseBankCardData transactionData: " + result_data()))
        self.assertTrue(parser.results["LOCAL_1"].final_receipt)

    def test_tip_summary_rejects_no_tip_when_twenty_percent_expected(self):
        root = ET.parse(Path(__file__).parent / "fixtures" / "tapro_tip.xml").getroot()
        self.assertEqual(direct.tip_summary_total(root, 350, 0), 350)
        with self.assertRaises(direct.StopRun):
            direct.tip_summary_total(root, 350, 70)

    def test_tip_summary_accepts_twenty_percent_only_with_correct_total(self):
        root = ET.parse(Path(__file__).parent / "fixtures" / "tapro_tip.xml").getroot()
        for node in root.iter("node"):
            if node.get("text") == "$3.50" and direct.bounds(node)[1] == 306:
                node.set("text", "$4.20")
            if node.get("text") == "$0.00" and direct.bounds(node)[1] == 442:
                node.set("text", "$0.70")
        self.assertEqual(direct.tip_summary_total(root, 350, 70), 420)


class ResultPageTests(unittest.TestCase):
    def test_skip_is_limited_to_the_explicit_receipt_prompt(self):
        root = ET.fromstring('<hierarchy><node package="com.sunmi.tapro" text="Print Receipt"/>'
                             '<node package="com.sunmi.tapro" text="Do you want to print Customer Copy?"/>'
                             '<node package="com.sunmi.tapro" text="Skip" clickable="true" enabled="true" bounds="[0,0][100,100]"/></hierarchy>')
        self.assertEqual(direct.receipt_skip_button(root), (50, 50))
        root[0].set('text', 'Signature')
        self.assertIsNone(direct.receipt_skip_button(root))

    def page(self, title, done=True):
        return ET.fromstring(f'<hierarchy><node package="com.sunmi.tapro" text="{title}"/>'
                             f'<node package="com.sunmi.tapro" text="{"Done" if done else "Next"}" clickable="true" enabled="true" bounds="[0,0][100,100]"/></hierarchy>')

    def test_success_requires_final_page_and_done(self):
        outcome = direct.shared.Outcome("A", "success", "SUCCESS", "100")
        self.assertTrue(direct.result_page_matches(self.page("Success"), outcome))
        self.assertFalse(direct.result_page_matches(self.page("Processing"), outcome))
        self.assertFalse(direct.result_page_matches(self.page("Success", done=False), outcome))

    def test_failed_page_does_not_approve_success_record(self):
        outcome = direct.shared.Outcome("A", "success", "SUCCESS", "100")
        self.assertFalse(direct.result_page_matches(self.page("Declined"), outcome))


if __name__ == "__main__":
    unittest.main()
