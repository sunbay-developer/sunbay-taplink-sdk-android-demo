# Cloud API examples for the Compose demo

Select **Settings → Connection → Cloud**, configure the merchant and connect. Under **Orders → Cloud queries**, select an endpoint and tap **Query**. In portrait, **Cloud queries** is in the overflow menu. The demo sends queries on demand and keeps the results separate from local orders.

| Query | HTTP request | Inputs and response |
| --- | --- | --- |
| [Transactions](https://docs.sunbay-dev.com/en/refspec/transactions/query/list-transactions) | `GET /v1/transaction/list` | Choose a batch number or a time range of up to 7 days. Filters include transaction status, one or more transaction types, and terminal SN. Each type is sent as a separate `txnTypeArray` parameter. |
| [Pending batches](https://docs.sunbay-dev.com/en/refspec/transactions/in-person/batch-query) | `GET /v1/settlement/batch-query` | Requires terminal SN. Each item in `data.batchList` is a pending batch summary grouped by channel and currency. |
| [Closed batches](https://docs.sunbay-dev.com/en/refspec/transactions/in-person/batch-close-list) | `GET /v1/settlement/batch-close-list` | Requires terminal SN. Optionally specify a channel and a time range of up to 30 days. Read closed batches from `data.batchCloseList`. |
| [Merchant terminals v2](https://docs.sunbay-dev.com/en/refspec/merchants/list-merchant-terminals) | `GET /v2/merchant/terminals/query` | Uses the configured `appId` and `merchantId`. Each item in `data.records` includes terminal identity and its processor TIDs. |

For transaction and terminal lists, **Next page** sends the server's `data.nextToken` with the same filters. Page size defaults to 100 and accepts 1–200. A new search or filter change starts from the first page.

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

**Allow tip adjustment on Sale** is enabled by default in the Compose demo. The setting sends `tipConfig.allowTipAdjustment` on **Sale**, independently of on-screen tip collection. Configure the switch before sending the original Sale.

- When enabled, a channel without native tip adjustment can use Auth to wrap the Sale. The demo calls Sale once and the Cloud/terminal handles channel routing.
- When the original Sale used Auth wrapping with adjustment disabled, Tip Adjust returns the service error. The original Sale's setting governs that adjustment. TSYS MultiPass supports native tip adjustment with the switch off.
- Incremental Auth, Post Auth, Refund and Void send `pushToTerminal`. With `true`, configure a terminal SN. With `false`, the request omits `terminalSn`.
- Tip Adjust identifies the original transaction by its transaction ID or request ID. The demo omits the deprecated `terminalSn` field and displays the returned adjustment result.

[Sale API](https://docs.sunbay-dev.com/en/refspec/transactions/in-person/sale) · [Tip Adjust API](https://docs.sunbay-dev.com/en/refspec/transactions/in-person/tip-adjust)
