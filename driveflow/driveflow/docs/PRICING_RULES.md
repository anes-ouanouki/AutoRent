# Pricing rules

**Total = base + extra mileage + late penalty + damage charges**

**Balance = total - payments with status PAID**

- Prices (daily rate, km per day, extra km rate) are copied into the reservation, so later price changes do not affect it. Changing the vehicle applies the new vehicle's prices.
- **Billed days:** every started 24 hours of the booked period counts, minimum 1. Early return gives no discount.
- **Base:** booked days x daily rate.
- **Included km:** km per day x the larger of booked days and actually used days.
- **Extra mileage:** km above the allowance x extra km rate (calculated at return).
- **Late penalty:** nothing for the first hour. After that, each started day after the planned end costs 150% of the daily rate.
- **Damages:** the sum of `customer_charge`. `repair_cost` is the agency's cost and is not billed.

While a car is still out, the total is an estimate.

## Example

3 booked days at 4000 DZD, 250 km per day, 25 DZD per extra km. The car returns on time after 2000 km, with a 3000 DZD damage charge.

- Base: 3 x 4000 = 12000
- Extra km: (2000 - 750) x 25 = 31250
- Damage: 3000
- **Total: 46250 DZD**
