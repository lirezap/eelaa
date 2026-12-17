# REST API Documentation

## Overview

The eelaa server listens on a TCP port by default. Clients can connect through a TCP socket and exchange the specified
binary frames.

The server can also run in HTTP mode, allowing clients to communicate using standard HTTP requests.
See [HTTP Server Enablement](#http-server-enablement) for instructions.

## HTTP Server Enablement

To enable the HTTP server, set the following environment variable before starting the server:

```bash
SERVERS_TCP_HTTP_SERVER_CONFIG_ENABLED=true
```

## Common Request Requirements

The following requirements apply to the request operations documented below:

- Each request sent through an HTTP client's connection must include a unique `sequenceId`.
- Each request must include a valid current timestamp in the `ts` field.
- The `sequenceId` and `ts` validations exist for security and idempotency reasons. They can be disabled using the
  corresponding environment variables.

The Ping operation is documented with an empty request body and does not require these fields.

## Error Handling

HTTP responses with status codes outside the 2xx range (for example, 4xx and 5xx responses) are treated as error
responses. The response body contains both a `code` field and a `message` field.

See [Possible Errors](#possible-errors) for the list of documented error codes.

### Error Response Example

```json
{
  "code": "resource.not_found",
  "message": "requested resource not found"
}
```

## API Operations

### Ping

#### Endpoint

`POST /messages?numericType=1`

#### Description

Checks whether the HTTP server is ready to handle incoming HTTP requests.

#### Headers

| Header         | Required | Description        |
|----------------|----------|--------------------|
| `Content-Type` | Yes      | `application/json` |

#### Request Body

```json
{}
```

#### Successful Response (200 OK)

The response body is empty.

### Fetch Account

#### Endpoint

`POST /messages?numericType=100`

#### Description

Fetches an account and all of its related wallets.

#### Headers

| Header         | Required | Description        |
|----------------|----------|--------------------|
| `Content-Type` | Yes      | `application/json` |

#### Request Body

```json
{
  "sequenceId": 1,
  "ts": "1785862936000",
  "data": {
    "ledger": 1,
    "account": 1
  }
}
```

#### Successful Response (200 OK)

```json
[
  {
    "ledger": 1,
    "account": 1,
    "wallet": 1,
    "currency": "USD",
    "balance": -2000
  },
  {
    "ledger": 1,
    "account": 1,
    "wallet": 2,
    "currency": "USD",
    "balance": 2000
  }
]
```

#### Notes

- A `ledger` is a collection of accounts. A ledger has a positive integer identifier.
- An `account` is a collection of wallets. An account has a positive integer identifier.
- A wallet is a currency/balance pair. A wallet has a non-zero integer identifier.

### Fetch Wallet

#### Endpoint

`POST /messages?numericType=200`

#### Description

Fetches a specific wallet belonging to an account.

#### Headers

| Header         | Required | Description        |
|----------------|----------|--------------------|
| `Content-Type` | Yes      | `application/json` |

#### Request Body

```json
{
  "sequenceId": 5,
  "ts": "1786005152532",
  "data": {
    "ledger": 1,
    "account": 1,
    "wallet": 1
  }
}
```

#### Successful Response (200 OK)

```json
{
  "ledger": 1,
  "account": 1,
  "wallet": 1,
  "currency": "USD",
  "balance": -2000
}
```

#### Notes

- A `ledger` is a collection of accounts. A ledger has a positive integer identifier.
- An `account` is a collection of wallets. An account has a positive integer identifier.
- A `wallet` is a currency/balance pair. A wallet has a non-zero integer identifier.

### Submit a Batch of Transfers

#### Endpoint

`POST /messages?numericType=300`

#### Description

Submits a batch containing at least one transfer. The transfers are processed individually; if one or more transfers
fail, the response includes the failure reason for each failed transfer.

#### Headers

| Header         | Required | Description        |
|----------------|----------|--------------------|
| `Content-Type` | Yes      | `application/json` |

#### Request Body

```json
{
  "sequenceId": 1,
  "ts": "1786269247957",
  "data": [
    {
      "ledger": 1,
      "sourceAccount": 1,
      "sourceWallet": 1,
      "destinationAccount": 1,
      "destinationWallet": 2,
      "id": "1786269247998:1",
      "currency": "USD",
      "amount": 1000,
      "maxOverdraftAmount": 10000,
      "metadata": "{\"key\":\"value\"}"
    },
    {
      "ledger": 1,
      "sourceAccount": 1,
      "sourceWallet": 1,
      "destinationAccount": 1,
      "destinationWallet": 2,
      "id": "1786269248923:2",
      "currency": "USD",
      "amount": 5000,
      "maxOverdraftAmount": 10000,
      "metadata": "{\"anotherKey\":\"anotherValue\"}"
    }
  ]
}
```

#### Successful Response (200 OK)

```json
[]
```

#### Failure Response Example

If one or more transfers fail, the response includes the ID and failure reason of each failed transfer:

```json
[
  {
    "id": "1786269458479:1",
    "reason": "balance.not_enough"
  }
]
```

#### Field Descriptions

| Field                | Description                                                                                                            |
|----------------------|------------------------------------------------------------------------------------------------------------------------|
| `ledger`             | The ID of the ledger to which the transfer belongs.                                                                    |
| `sourceAccount`      | The ID of the source account.                                                                                          |
| `sourceWallet`       | The ID of the source wallet belonging to the source account.                                                           |
| `destinationAccount` | The ID of the destination account.                                                                                     |
| `destinationWallet`  | The ID of the destination wallet belonging to the destination account.                                                 |
| `id`                 | A two-part transfer ID that should follow the `timestamp:string` pattern. This field can be used for transfer inquiry. |
| `currency`           | The currency of the wallets.                                                                                           |
| `amount`             | The transfer amount.                                                                                                   |
| `maxOverdraftAmount` | The maximum overdraft amount allowed for the source wallet when processing the transfer.                               |
| `metadata`           | Additional information attached to the transfer, provided as a raw string.                                             |

### Submit an Atomic (All-or-None) Batch of Transfers

#### Endpoint

`POST /messages?numericType=301`

#### Description

Submits an atomic batch of transfers. Either all transfers in the batch succeed or the entire batch fails.

#### Headers

| Header         | Required | Description        |
|----------------|----------|--------------------|
| `Content-Type` | Yes      | `application/json` |

#### Request Body

```json
{
  "sequenceId": 1,
  "ts": "1786269247957",
  "data": [
    {
      "ledger": 1,
      "sourceAccount": 1,
      "sourceWallet": 1,
      "destinationAccount": 1,
      "destinationWallet": 2,
      "id": "1786269247998:1",
      "currency": "USD",
      "amount": 1000,
      "maxOverdraftAmount": 10000,
      "metadata": "{\"key\":\"value\"}"
    },
    {
      "ledger": 1,
      "sourceAccount": 1,
      "sourceWallet": 1,
      "destinationAccount": 1,
      "destinationWallet": 2,
      "id": "1786269248923:2",
      "currency": "USD",
      "amount": 5000,
      "maxOverdraftAmount": 10000,
      "metadata": "{\"anotherKey\":\"anotherValue\"}"
    }
  ]
}
```

#### Successful Response (200 OK)

```json
[]
```

#### Failure Response Example

If one or more transfers fail, the entire batch fails. The response includes the ID and failure reason of the first
failed transfer:

```json
[
  {
    "id": "1786269458479:1",
    "reason": "balance.not_enough"
  }
]
```

#### Field Descriptions

| Field                | Description                                                                                                            |
|----------------------|------------------------------------------------------------------------------------------------------------------------|
| `ledger`             | The ID of the ledger to which the transfer belongs.                                                                    |
| `sourceAccount`      | The ID of the source account.                                                                                          |
| `sourceWallet`       | The ID of the source wallet belonging to the source account.                                                           |
| `destinationAccount` | The ID of the destination account.                                                                                     |
| `destinationWallet`  | The ID of the destination wallet belonging to the destination account.                                                 |
| `id`                 | A two-part transfer ID that should follow the `timestamp:string` pattern. This field can be used for transfer inquiry. |
| `currency`           | The currency of the wallets.                                                                                           |
| `amount`             | The transfer amount.                                                                                                   |
| `maxOverdraftAmount` | The maximum overdraft amount allowed for the source wallet when processing the transfer.                               |
| `metadata`           | Additional information attached to the transfer, provided as a raw string.                                             |

### Transfer Inquiry

#### Endpoint

`POST /messages?numericType=400`

#### Description

Retrieves information about a specific transfer using its ID.

#### Headers

| Header         | Required | Description        |
|----------------|----------|--------------------|
| `Content-Type` | Yes      | `application/json` |

#### Request Body

```json
{
  "sequenceId": 10,
  "ts": "1786273336750",
  "data": {
    "ledger": 1,
    "id": "1786273315084:1"
  }
}
```

#### Successful Response (200 OK)

```json
{
  "ledger": 1,
  "sourceAccount": 1,
  "sourceWallet": 1,
  "destinationAccount": 1,
  "destinationWallet": 2,
  "id": "1786273315084:1",
  "currency": "BTC",
  "amount": 1000,
  "maxOverdraftAmount": 10000,
  "metadata": "{\"key\":\"value\"}",
  "sourceWalletNewBalance": -2000,
  "destinationWalletNewBalance": 2000,
  "ts": 1786273317518
}
```

#### Notes

- `ledger` is the ID of the ledger to which the transfer belongs.
- `id` is the ID of the transfer to retrieve.

### Fetch Records Statement

#### Endpoint

`POST /messages?numericType=500`

#### Description

Fetches transaction records across all ledgers, starting at record 1 and continuing through record N, subject to the
requested range.

#### Headers

| Header         | Required | Description        |
|----------------|----------|--------------------|
| `Content-Type` | Yes      | `application/json` |

#### Request Body

```json
{
  "sequenceId": 1,
  "ts": "1792867007000",
  "data": {
    "fromRecord": 1,
    "size": 10
  }
}
```

#### Successful Response (200 OK)

```json
[
  {
    "ledger": 1,
    "sourceAccount": 1,
    "sourceWallet": 1,
    "destinationAccount": 1,
    "destinationWallet": 2,
    "id": "1792867007000:1",
    "currency": "BTC",
    "amount": 1000,
    "maxOverdraftAmount": 10000,
    "metadata": "{\"key\":\"value\"}",
    "sourceWalletNewBalance": -1000,
    "destinationWalletNewBalance": 1000,
    "ts": 1792867012820
  },
  {
    "ledger": 1,
    "sourceAccount": 1,
    "sourceWallet": 1,
    "destinationAccount": 1,
    "destinationWallet": 2,
    "id": "1792867007000:2",
    "currency": "BTC",
    "amount": 1000,
    "maxOverdraftAmount": 10000,
    "metadata": "{\"anotherKey\":\"anotherValue\"}",
    "sourceWalletNewBalance": -2000,
    "destinationWalletNewBalance": 2000,
    "ts": 1792867012820
  }
]
```

#### Field Descriptions

| Field        | Description                                                                      |
|--------------|----------------------------------------------------------------------------------|
| `fromRecord` | The record number of the first item to fetch. Records are counted starting at 1. |
| `size`       | The number of records to fetch.                                                  |

## Possible Errors

| Code                   | Message                                                 |
|------------------------|---------------------------------------------------------|
| `method.not_supported` | HTTP method not supported.                              |
| `handler.not_found`    | HTTP handler not found.                                 |
| `content_type.invalid` | Empty or invalid content type header provided.          |
| `sequenceId.invalid`   | Invalid sequence ID provided.                           |
| `ts.invalid`           | Invalid timestamp provided.                             |
| `data.is_required`     | The `data` object is required in the JSON request body. |
| `resource.not_found`   | Requested resource not found.                           |
| `server.error`         | Internal server error occurred.                         |
