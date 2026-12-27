# Database challenge: simultaneous reservations

## Problem
Two employees book the same vehicle for overlapping dates at the same moment. Each one checks availability, both see the car as free, and both insert. Checking in Java is not enough, because neither transaction sees the other's uncommitted row.

## Solution
1. Every reservation and maintenance is one row in `vehicle_allocations`, so there is a single place to check.
2. The trigger `trg_prevent_overlap` locks the vehicle row before checking. The second transaction waits for the first to commit, then sees its allocation and is rejected.
3. The exclusion constraint `no_double_booking` is a second protection, even if the trigger is disabled.
4. The allocation and the reservation are inserted in one Java transaction. If the customer is rejected, both are rolled back.

## Overlap condition
Two periods overlap when `start1 < end2 AND end1 > start2`. A rental ending at 10:00 and another starting at 10:00 do not overlap.

## Same idea for payments
`PaymentService` locks the contract row, then checks for a duplicate and for the remaining balance before inserting.

## How to test
Open two `psql` sessions. In both, run `BEGIN;`, then insert an allocation for the same vehicle and dates. The second insert waits. Run `COMMIT;` in the first: the second fails.
