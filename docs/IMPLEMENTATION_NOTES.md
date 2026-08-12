# Implementation Notes

## Batch generation model

Batch generation must be deterministic once previewed. Random values are resolved into immutable planned records before any write starts.

Suggested model:

```text
BatchRequest
  -> validate
  -> GenerationPlanner
  -> GenerationPlan(records = PlannedCall[])
  -> preview/confirm
  -> CallLogWriter
  -> ExecutionReport
```

Each `PlannedCall` contains:

- number
- timestamp
- durationSeconds
- callType
- resolved SIM/PhoneAccount metadata
- batchId

## Random rules

- Quantity: 1..300
- Interval: min <= max
- Duration: min <= max
- Date range: start <= end
- Time ranges must not be empty or reversed
- `RANGE_UNIQUE`: allocate timestamps without duplicates across the whole eligible pool
- `REPEAT_DAILY`: apply selected time windows independently to each eligible date
- `START_INTERVAL_RANDOM`: choose a start point and advance by a random interval between min/max

## History and rollback

Android CallLog does not provide an app-owned batch identifier column guaranteed across vendors. Therefore CallTest should store generated-record metadata locally after each verified insert:

- batchId
- inserted row id
- number
- timestamp
- type
- duration
- createdAt
- verification state

Rollback uses stored row IDs and must re-query before delete so a reused/mismatched row ID is not deleted blindly.
