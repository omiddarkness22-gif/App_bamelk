package com.example.util

import com.example.data.Buyer
import com.example.data.MatchResult
import com.example.data.Property
import com.example.data.TransactionType
import kotlin.math.roundToInt

object MatchingEngine {
    data class CalculationOutcome(
        val isMatch: Boolean,
        val score: Int,
        val reasons: List<String>
    )

    fun calculateMatchDetails(
        buyer: Buyer,
        property: Property,
        tolerancePercent: Int
    ): CalculationOutcome {
        if (buyer.transactionType != property.transactionType) {
            return CalculationOutcome(false, 0, emptyList())
        }
        if (buyer.preferredType.isNotEmpty() && !buyer.preferredType.contains(property.type)) {
            return CalculationOutcome(false, 0, emptyList())
        }

        val reasons = mutableListOf("نوع معامله", "نوع ملک")
        val toleranceFactor = tolerancePercent / 100.0
        val priceScore: Double

        if (buyer.transactionType == TransactionType.SALE) {
            val price = property.price.toDouble()
            val budget = buyer.budget.toDouble()
            if (budget <= 0.0 || price <= 0.0) {
                return CalculationOutcome(false, 0, emptyList())
            }
            val maxAllowed = budget * (1.0 + toleranceFactor)
            val minAllowed = budget * 0.6
            if (price > maxAllowed || price < minAllowed) {
                return CalculationOutcome(false, 0, emptyList())
            }
            priceScore = if (price <= budget) {
                reasons.add("در محدوده بودجه")
                50.0 * ((price - minAllowed) / (budget - minAllowed).coerceAtLeast(1.0))
            } else {
                reasons.add("محدوده مذاکره (${PersianFormatters.formatInt(tolerancePercent)}٪)")
                val excess = price - budget
                val maxExcess = (budget * toleranceFactor).coerceAtLeast(1.0)
                50.0 * (1.0 - (excess / maxExcess))
            }
        } else {
            val deposit = (property.deposit ?: 0L).toDouble()
            val rent = (property.rent ?: 0L).toDouble()
            val maxDep = (buyer.maxDeposit ?: 0L).toDouble()
            val maxRent = (buyer.maxRent ?: 0L).toDouble()

            if (maxDep == 0.0 && maxRent == 0.0) {
                return CalculationOutcome(false, 0, emptyList())
            }

            val depScore: Double
            if (maxDep > 0.0) {
                val minAllowed = maxDep * 0.6
                val maxAllowed = maxDep * (1.0 + toleranceFactor)
                if (deposit > maxAllowed || deposit < minAllowed) {
                    return CalculationOutcome(false, 0, emptyList())
                }
                depScore = if (deposit <= maxDep) {
                    reasons.add("رهن عالی")
                    25.0 * ((deposit - minAllowed) / (maxDep - minAllowed).coerceAtLeast(1.0))
                } else {
                    reasons.add("رهن نزدیک بودجه")
                    val excess = deposit - maxDep
                    val maxExcess = (maxDep * toleranceFactor).coerceAtLeast(1.0)
                    25.0 * (1.0 - (excess / maxExcess))
                }
            } else {
                if (deposit > 0.0) return CalculationOutcome(false, 0, emptyList())
                depScore = 25.0
            }

            val rentScore: Double
            if (maxRent > 0.0) {
                val minAllowed = maxRent * 0.6
                val maxAllowed = maxRent * (1.0 + toleranceFactor)
                if (rent > maxAllowed || rent < minAllowed) {
                    return CalculationOutcome(false, 0, emptyList())
                }
                rentScore = if (rent <= maxRent) {
                    reasons.add("اجاره عالی")
                    25.0 * ((rent - minAllowed) / (maxRent - minAllowed).coerceAtLeast(1.0))
                } else {
                    reasons.add("اجاره نزدیک بودجه")
                    val excess = rent - maxRent
                    val maxExcess = (maxRent * toleranceFactor).coerceAtLeast(1.0)
                    25.0 * (1.0 - (excess / maxExcess))
                }
            } else {
                if (rent > 0.0) return CalculationOutcome(false, 0, emptyList())
                rentScore = 25.0
            }

            priceScore = depScore + rentScore
        }

        return CalculationOutcome(
            isMatch = true,
            score = (50.0 + priceScore).roundToInt().coerceIn(0, 100),
            reasons = reasons
        )
    }

    fun computeMatches(
        buyers: List<Buyer>,
        properties: List<Property>,
        dismissedMatchIds: List<String>,
        tolerancePercent: Int
    ): List<MatchResult> {
        val results = mutableListOf<MatchResult>()
        val dismissedSet = dismissedMatchIds.toSet()
        for (buyer in buyers) {
            for (property in properties) {
                val matchId = "${buyer.id}-${property.id}"
                if (matchId in dismissedSet) continue
                val outcome = calculateMatchDetails(buyer, property, tolerancePercent)
                if (outcome.isMatch) {
                    results.add(
                        MatchResult(
                            id = matchId,
                            buyer = buyer,
                            property = property,
                            matchPercentage = outcome.score,
                            matchReasons = outcome.reasons
                        )
                    )
                }
            }
        }
        return results.sortedByDescending { it.matchPercentage }
    }
}
