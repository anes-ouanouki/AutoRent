# Business rules

| Rule | Enforced by |
|---|---|
| A vehicle cannot have two active allocations (reservation or maintenance) that overlap | trigger + exclusion constraint |
| End time is after start time | trigger + constraint |
| A new reservation cannot start before today | trigger |
| Out of service and retired vehicles cannot be reserved | trigger |
| The customer is active, not blacklisted and at least 18 | trigger |
| The license is valid until the planned end of the rental | trigger (create, pickup), service (reschedule) |
| Pickup happens inside the reserved period, with the customer's own license | trigger |
| A vehicle not yet returned cannot be picked up again | trigger |
| Pickup mileage is not lower than the vehicle mileage | trigger |
| Return mileage and time are not lower than at pickup | constraint |
| Only a reservation that is not picked up can be edited or cancelled | service (+ trigger for cancel) |
| A cancelled reservation cannot be restored, and frees the vehicle | trigger |
| Returning a car closes the allocation and updates the mileage | trigger |
| Completing maintenance frees the vehicle | trigger |
| A payment is positive and not above the remaining balance | constraint, service |
| The same amount and method cannot be paid twice within one minute | service |

Allowed values expected in the schema:

- Allocation type: `RESERVATION`, `MAINTENANCE`
- Allocation status: `ACTIVE`, `COMPLETED`, `CANCELLED`
- Contract status: `ACTIVE`, `COMPLETED`
- Payment status: `PENDING`, `PAID`, `FAILED`, `REFUNDED`
- Payment method: `CASH`, `CARD`, `BANK_TRANSFER`, `CHEQUE`
- Vehicle operational status: `ACTIVE`, `OUT_OF_SERVICE`, `RETIRED`
