package app.mintara.domain.subscriptions

import app.mintara.core.money.CurrencyCode
import app.mintara.core.money.Money
import app.mintara.core.money.RoundingMode
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant

/**
 * Calendar- and time-zone-aware recurrence calculator.
 * Uses civil LocalDate arithmetic + IANA TimeZone conversion so DST spring-forward/fall-back
 * transitions never drift billing dates by +/- 1 day.
 */
object RecurrenceEngine {

    fun nextOccurrence(
        fromDateIso: String,
        unit: BillingIntervalUnit,
        count: Int = 1,
    ): String {
        require(count > 0) { "Recurrence count must be > 0" }
        val date = LocalDate.parse(fromDateIso)
        val next = when (unit) {
            BillingIntervalUnit.WEEKLY -> date.plus(DatePeriod(days = 7 * count))
            BillingIntervalUnit.MONTHLY -> date.plus(DatePeriod(months = count))
            BillingIntervalUnit.QUARTERLY -> date.plus(DatePeriod(months = 3 * count))
            BillingIntervalUnit.SEMIANNUAL -> date.plus(DatePeriod(months = 6 * count))
            BillingIntervalUnit.ANNUAL -> date.plus(DatePeriod(years = count))
            BillingIntervalUnit.CUSTOM_DAYS -> date.plus(DatePeriod(days = count))
        }
        return next.toString()
    }

    /**
     * Converts a civil billing date + local reminder time in an IANA TimeZone to a UTC Instant.
     */
    fun billingInstantUtc(
        dateIso: String,
        timeZoneId: String,
        localHour: Int = 9,
        localMinute: Int = 0,
    ): Instant {
        val date = LocalDate.parse(dateIso)
        val tz = TimeZone.of(timeZoneId)
        return date.atTime(LocalTime(localHour, localMinute)).toInstant(tz)
    }

    /**
     * Exact integer-rounded annual equivalent for a subscription (using 365-day year for custom days,
     * 52 weeks for weekly, 12 months for monthly).
     */
    fun annualEquivalent(subscription: Subscription): Money {
        val minor = subscription.amount.minorUnits
        val count = subscription.intervalCount.toLong()
        val annualMinor = when (subscription.intervalUnit) {
            BillingIntervalUnit.WEEKLY -> Money.divideWithRounding(minor * 52L, count, RoundingMode.HALF_EVEN)
            BillingIntervalUnit.MONTHLY -> Money.divideWithRounding(minor * 12L, count, RoundingMode.HALF_EVEN)
            BillingIntervalUnit.QUARTERLY -> Money.divideWithRounding(minor * 4L, count, RoundingMode.HALF_EVEN)
            BillingIntervalUnit.SEMIANNUAL -> Money.divideWithRounding(minor * 2L, count, RoundingMode.HALF_EVEN)
            BillingIntervalUnit.ANNUAL -> Money.divideWithRounding(minor, count, RoundingMode.HALF_EVEN)
            BillingIntervalUnit.CUSTOM_DAYS -> Money.divideWithRounding(minor * 365L, count, RoundingMode.HALF_EVEN)
        }
        return Money(annualMinor, subscription.amount.currency)
    }

    fun monthlyEquivalent(subscription: Subscription): Money {
        val annual = annualEquivalent(subscription)
        return Money(
            Money.divideWithRounding(annual.minorUnits, 12L, RoundingMode.HALF_EVEN),
            subscription.amount.currency,
        )
    }

    fun summarizeActiveByCurrency(subscriptions: List<Subscription>): Map<CurrencyCode, SubscriptionCostSummary> {
        val active = subscriptions.filter { it.status == SubscriptionStatus.ACTIVE }
        val result = linkedMapOf<CurrencyCode, SubscriptionCostSummary>()
        for ((currency, items) in active.groupBy { it.amount.currency }) {
            var monthly = Money.zero(currency)
            var annual = Money.zero(currency)
            for (sub in items) {
                monthly += monthlyEquivalent(sub)
                annual += annualEquivalent(sub)
            }
            result[currency] = SubscriptionCostSummary(
                currency = currency,
                monthlyEquivalent = monthly,
                annualEquivalent = annual,
                activeCount = items.size,
            )
        }
        return result
    }
}
