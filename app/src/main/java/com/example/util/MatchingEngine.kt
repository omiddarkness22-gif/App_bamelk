package com.example.util

import com.example.data.Buyer
import com.example.data.MatchResult
import com.example.data.Property
import com.example.data.PropertyStatus
import com.example.data.TransactionType
import kotlin.math.abs
import kotlin.math.roundToInt

object MatchingEngine {
    data class CalculationOutcome(
        val isMatch: Boolean,
        val score: Int,
        val reasons: List<String>
    )

    private fun evaluateBand(
        actual: Double,
        target: Double,
        toleranceFactor: Double,
        maxPoints: Double,
        label: String,
        reasons: MutableList<String>
    ): Double? {
        if (target <= 0.0) {
            return if (actual <= 0.0) maxPoints else null
        }
        if (actual <= 0.0) return null

        val minAllowed = target * (1.0 - toleranceFactor).coerceAtLeast(0.0)
        val maxAllowed = target * (1.0 + toleranceFactor)
        // Small epsilon avoids floating-point boundary misses like 100 * 1.1 = 110.00000000000001
        val eps = (target * 1e-6).coerceAtLeast(1.0)
        if (actual < minAllowed - eps || actual > maxAllowed + eps) {
            return null
        }

        val diff = actual - target
        val absDiffRatio = abs(diff) / target
        val diffPercent = (absDiffRatio * 100.0).roundToInt()

        when {
            absDiffRatio <= 0.005 -> reasons.add("$label دقیقاً مطابق بودجه")
            diff < 0 -> reasons.add("$label ${PersianFormatters.formatInt(diffPercent)}٪ کمتر از بودجه")
            else -> reasons.add("$label ${PersianFormatters.formatInt(diffPercent)}٪ بیشتر از بودجه")
        }

        if (toleranceFactor <= 0.0) {
            return maxPoints
        }

        val closeness = (1.0 - (absDiffRatio / toleranceFactor)).coerceIn(0.0, 1.0)
        // 20%..100% of this band's points based on closeness inside the active tolerance window
        return maxPoints * (0.2 + 0.8 * closeness)
    }

    fun calculateMatchDetails(
        buyer: Buyer,
        property: Property,
        tolerancePercent: Int
    ): CalculationOutcome {
        if (property.status != PropertyStatus.AVAILABLE) {
            return CalculationOutcome(false, 0, emptyList())
        }
        if (buyer.transactionType != property.transactionType) {
            return CalculationOutcome(false, 0, emptyList())
        }
        if (buyer.preferredType.isNotEmpty() && !buyer.preferredType.contains(property.type)) {
            return CalculationOutcome(false, 0, emptyList())
        }

        val safeTolerance = tolerancePercent.coerceIn(0, 100)
        val toleranceFactor = safeTolerance / 100.0
        val reasons = mutableListOf("نوع معامله", "نوع ملک")
        val priceScore: Double

        if (buyer.transactionType == TransactionType.SALE) {
            val price = property.price.toDouble()
            val budget = buyer.budget.toDouble()
            if (budget <= 0.0 || price <= 0.0) {
                return CalculationOutcome(false, 0, emptyList())
            }
            priceScore = evaluateBand(
                actual = price,
                target = budget,
                toleranceFactor = toleranceFactor,
                maxPoints = 50.0,
                label = "قیمت",
                reasons = reasons
            ) ?: return CalculationOutcome(false, 0, emptyList())
        } else {
            val deposit = (property.deposit ?: 0L).toDouble()
            val rent = (property.rent ?: 0L).toDouble()
            val maxDep = (buyer.maxDeposit ?: 0L).toDouble()
            val maxRent = (buyer.maxRent ?: 0L).toDouble()

            if (maxDep <= 0.0 && maxRent <= 0.0) {
                return CalculationOutcome(false, 0, emptyList())
            }

            val depScore = evaluateBand(
                actual = deposit,
                target = maxDep,
                toleranceFactor = toleranceFactor,
                maxPoints = 25.0,
                label = "رهن",
                reasons = reasons
            ) ?: return CalculationOutcome(false, 0, emptyList())

            val rentScore = evaluateBand(
                actual = rent,
                target = maxRent,
                toleranceFactor = toleranceFactor,
                maxPoints = 25.0,
                label = "اجاره",
                reasons = reasons
            ) ?: return CalculationOutcome(false, 0, emptyList())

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
