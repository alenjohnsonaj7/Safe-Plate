package com.example.data.model

enum class Allergen(val key: String, val label: String) {
    MILK("milk", "Milk"),
    EGG("egg", "Egg"),
    PEANUT("peanut", "Peanut"),
    TREE_NUT("tree_nut", "Tree nut"),
    SOY("soy", "Soy"),
    GLUTEN("gluten", "Gluten"),
    FISH("fish", "Fish"),
    SHELLFISH("shellfish", "Shellfish"),
    SESAME("sesame", "Sesame"),
    MUSTARD("mustard", "Mustard");

    companion object {
        fun fromKey(raw: String?): Allergen? = entries.firstOrNull { it.key == raw }
    }
}

enum class Condition(val key: String, val label: String) {
    DIABETES("diabetes", "Diabetes"),
    HYPERTENSION("hypertension", "Hypertension"),
    HIGH_CHOLESTEROL("high_cholesterol", "High cholesterol"),
    CELIAC("celiac", "Celiac"),
    LACTOSE_INTOLERANCE("lactose_intolerance", "Lactose intolerance");

    companion object {
        fun fromKey(raw: String?): Condition? = entries.firstOrNull { it.key == raw }
    }
}

enum class Diet(val key: String, val label: String) {
    VEGETARIAN("vegetarian", "Vegetarian"),
    VEGAN("vegan", "Vegan"),
    NO_PORK("no_pork", "No pork"),
    NO_BEEF("no_beef", "No beef");

    companion object {
        fun fromKey(raw: String?): Diet? = entries.firstOrNull { it.key == raw }
    }
}

enum class IngredientFlag(val key: String, val label: String) {
    MEAT("meat", "Meat"),
    PORK("pork", "Pork"),
    BEEF("beef", "Beef"),
    ANIMAL_PRODUCT("animal_product", "Animal product");

    companion object {
        fun fromKey(raw: String?): IngredientFlag? = entries.firstOrNull { it.key == raw }
    }
}

enum class UserRole(val key: String) {
    USER("user"),
    ADMIN("admin");

    companion object {
        fun fromKey(raw: String?): UserRole = entries.firstOrNull { it.key == raw } ?: USER
    }
}

/**
 * Verdict priority (worst first): UNSAFE > UNVERIFIED > CAUTION > SAFE.
 */
enum class Verdict(val key: String, val severity: Int) {
    SAFE("SAFE", 0),
    CAUTION("CAUTION", 1),
    UNVERIFIED("UNVERIFIED", 2),
    UNSAFE("UNSAFE", 3);

    companion object {
        fun fromKey(raw: String?): Verdict = entries.firstOrNull { it.key == raw } ?: UNVERIFIED
    }
}

enum class OrderStatus(val key: String, val label: String) {
    PLACED("PLACED", "Placed"),
    CONFIRMED("CONFIRMED", "Confirmed"),
    PREPARING("PREPARING", "Preparing"),
    OUT_FOR_DELIVERY("OUT_FOR_DELIVERY", "Out for delivery"),
    DELIVERED("DELIVERED", "Delivered"),
    CANCELLED("CANCELLED", "Cancelled");

    companion object {
        fun fromKey(raw: String?): OrderStatus = entries.firstOrNull { it.key == raw } ?: PLACED

        val activePipeline: List<OrderStatus> = listOf(
            PLACED,
            CONFIRMED,
            PREPARING,
            OUT_FOR_DELIVERY,
            DELIVERED,
        )
    }

    val isTerminal: Boolean get() = this == DELIVERED || this == CANCELLED

    /** Cancellation is strictly permitted only before OUT_FOR_DELIVERY. */
    val canCancel: Boolean get() = this == PLACED || this == CONFIRMED || this == PREPARING

    fun nextPrimaryStatus(): OrderStatus? = when (this) {
        PLACED -> CONFIRMED
        CONFIRMED -> PREPARING
        PREPARING -> OUT_FOR_DELIVERY
        OUT_FOR_DELIVERY -> DELIVERED
        DELIVERED, CANCELLED -> null
    }

    fun nextAllowedStatuses(): List<OrderStatus> = buildList {
        nextPrimaryStatus()?.let { add(it) }
        if (canCancel) add(CANCELLED)
    }
}

data class NutrientLimitSpec(
    val condition: Condition,
    val nutrientKey: String,
    val nutrientLabel: String,
    val unit: String,
    val cautionAbove: Double,
    val unsafeAbove: Double,
)

/**
 * IMPORTANT: These are demo values, NOT clinical guidance.
 * Centralized in one config object for the deterministic health rule engine and the Safety screen.
 */
object NutrientLimitsConfig {
    val perServingLimits: List<NutrientLimitSpec> = listOf(
        NutrientLimitSpec(Condition.DIABETES, "sugarG", "Sugar", "g", cautionAbove = 10.0, unsafeAbove = 25.0),
        NutrientLimitSpec(Condition.DIABETES, "carbsG", "Carbs", "g", cautionAbove = 45.0, unsafeAbove = 75.0),
        NutrientLimitSpec(Condition.HYPERTENSION, "sodiumMg", "Sodium", "mg", cautionAbove = 600.0, unsafeAbove = 1000.0),
        NutrientLimitSpec(Condition.HIGH_CHOLESTEROL, "satFatG", "Saturated fat", "g", cautionAbove = 5.0, unsafeAbove = 10.0),
    )
}
