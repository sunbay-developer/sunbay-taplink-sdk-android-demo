# Cloud API examples for the Compose demo

Use the APIs through the demo's payment workflow.

- In **Settings → Terminal Profile**, refresh the merchant's terminals, select a device, and choose **Use for payments**. This applies the Cloud connection settings. Discovery uses the current App ID and Merchant ID and works before a terminal SN is configured.
- In **Settings → Tips and Tax**, set **Allow tip adjustment on Sale**. Changes are saved and applied immediately, independently of tip collection settings.
- **Orders** keeps one local transaction history across connections. Each order shows its recorded connection mode. **All modes** filters that history by mode, alongside the existing status/date filters. Older records without a stored mode appear as **Unknown**.
- With Cloud connected, **Orders** syncs the configured terminal's last 24 hours through the transaction-list API. **Sync Cloud** refreshes the local records, and **Sync filters** selects another time range, status, transaction types or batch. **Next page** syncs the next page into the same local history. Sync merges by transaction ID or request ID, retains local order content and omitted fields, and preserves known SDK origins and older unknown modes. A failed page leaves existing records available.
- Select any local order to open its details. Cloud results update amounts, status, batch and related-transaction status. Use **Query** to refresh a full result before the existing Refund, Void and Tip Adjust actions. Operations use the original terminal and check the saved Cloud merchant/app identity.
- In **Orders → Batches**, review **Pending** statistics before closing a batch. **Closed** shows settlement history. **View orders** opens that batch's transaction list. After a successful close, dismissing the result refreshes the closed-batch history.

| Query | HTTP request | Inputs and response |
| --- | --- | --- |
| [Transactions](https://docs.sunbay-dev.com/en/refspec/transactions/query/list-transactions) | `GET /v1/transaction/list` | Choose a batch number or a time range of up to 7 days. Filters include transaction status, one or more transaction types, and terminal SN. Each type is sent as a separate `txnTypeArray` parameter. |
| [Pending batches](https://docs.sunbay-dev.com/en/refspec/transactions/in-person/batch-query) | `GET /v1/settlement/batch-query` | Requires terminal SN. Each item in `data.batchList` is a pending batch summary grouped by channel and currency. |
| [Closed batches](https://docs.sunbay-dev.com/en/refspec/transactions/in-person/batch-close-list) | `GET /v1/settlement/batch-close-list` | Requires terminal SN. Optionally specify a channel and a time range of up to 30 days. Read closed batches from `data.batchCloseList`. |
| [Merchant terminals v2](https://docs.sunbay-dev.com/en/refspec/merchants/list-merchant-terminals) | `GET /v2/merchant/terminals/query` | Uses the configured `appId` and `merchantId`. Each item in `data.records` includes terminal identity and its processor TIDs. |

For transaction and terminal lists, **Next page** sends the server's `data.nextToken` with the same filters. Business pages request 100 records per page. A new search or filter change starts from the first page.

Both batch queries display the fields returned by the API, including `saleCount` / `saleAmount`, `forceAuthCount` / `forceAuthAmount`, `postAuthCount` / `postAuthAmount`, `refundCount` / `refundAmount`, and `voidCount` / `voidAmount`. Amounts use the currency's minor unit. An omitted field stays absent and a reported zero appears as zero.

## Merchant terminals v2

Use the v2 route for merchant terminal discovery. The first request sends the normal Cloud authentication headers and the configured app and merchant IDs.

```http
GET /v2/merchant/terminals/query?appId={appId}&merchantId={merchantId}&size=100
```

The following `data` object shows a terminal with one assigned processor TID.

```json
{
  "records": [
    {
      "terminalId": "T00012346",
      "sn": "P3-SN12346",
      "vendor": "SUNMI",
      "model": "P3",
      "createTime": "2026-09-04T12:00:00-07:00",
      "tidList": [{ "channelCode": "TSYS", "channelName": "TSYS", "tid": "80001234" }]
    }
  ],
  "nextToken": "opaque-next-page-token"
}
```

Use `sn` as the terminal serial number when sending a terminal request. A terminal can have multiple processor TIDs, or an empty `tidList`. Pagination ends when the response omits the cursor or returns an empty cursor.

## Sale and follow-up requests

**Allow tip adjustment on Sale** is enabled by default in the Compose demo. The switch in **Tips and Tax** sends `tipConfig.allowTipAdjustment` on **Sale**, independently of on-screen tip collection. Configure the switch before sending the original Sale.

- When enabled, a channel without native tip adjustment can use Auth to wrap the Sale. The demo calls Sale once and the Cloud/terminal handles channel routing.
- When the original Sale used Auth wrapping with adjustment disabled, Tip Adjust returns the service error. The original Sale's setting governs that adjustment. TSYS MultiPass supports native tip adjustment with the switch off.
- Incremental Auth, Post Auth, Refund and Void send `pushToTerminal`. With `true`, configure a terminal SN. With `false`, the request omits `terminalSn`.
- Tip Adjust identifies the original transaction by its transaction ID or request ID. The demo omits the deprecated `terminalSn` field and displays the returned adjustment result.

[Sale API](https://docs.sunbay-dev.com/en/refspec/transactions/in-person/sale) · [Tip Adjust API](https://docs.sunbay-dev.com/en/refspec/transactions/in-person/tip-adjust)
