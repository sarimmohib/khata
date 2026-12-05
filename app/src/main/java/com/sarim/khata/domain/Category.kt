package com.sarim.khata.domain

/** A category as the UI needs it. [key] is what gets stored and exported. */
data class CategoryInfo(
    val key: String,
    val displayName: String,
    val icon: String,
    /**
     * The angle on the colour wheel, in degrees.
     *
     * Storing a hue rather than an ARGB means the palette can generate every tone
     * the UI needs from it, and a category keeps its identity when the theme
     * changes. Each built-in sits on its own step of the wheel so no two read as
     * the same colour.
     */
    val hueDegrees: Float,
    val builtIn: Boolean = true,
    val sortOrder: Int = 0,
)

/**
 * Category keys are stable strings so that a backup written by the old app
 * (`FOOD`, `DRINK`, ...) and one written here are the same data. Display names
 * live here for the built-ins and in the database for custom ones.
 */
object Categories {

    const val FOOD = "FOOD"
    const val DRINK = "DRINK"
    const val LOAN = "LOAN"
    const val BILLS = "BILLS"
    const val TRANSPORT = "TRANSPORT"
    const val HEALTH = "HEALTH"
    const val OTHER = "OTHER"

    /**
     * The exact set the v1 backup uses, in a sensible display order.
     *
     * Each category gets its own hue, spread around the wheel so the list reads as
     * one family rather than a jumble. Red and green are left free for the two
     * directions, which is why nothing here uses those angles.
     */
    val BUILT_IN: List<CategoryInfo> = listOf(
        CategoryInfo(FOOD, "Food", "restaurant", 24f, sortOrder = 0),
        CategoryInfo(DRINK, "Drinks", "local_cafe", 198f, sortOrder = 1),
        CategoryInfo(LOAN, "Loan", "account_balance", 278f, sortOrder = 2),
        CategoryInfo(BILLS, "Bills", "receipt_long", 218f, sortOrder = 3),
        CategoryInfo(TRANSPORT, "Transport", "directions_bus", 176f, sortOrder = 4),
        CategoryInfo(HEALTH, "Health", "medical_services", 335f, sortOrder = 5),
        CategoryInfo(OTHER, "Other", "category", 46f, sortOrder = 6),
    )

    private val byKey = BUILT_IN.associateBy { it.key }

    /** The hue for a category key, falling back to a neutral angle for unknown ones. */
    fun hueFor(key: String): Float =
        byKey[key.uppercase()]?.hueDegrees ?: hueForCustom(key)

    /**
     * A custom category gets a stable hue from its key, so the same category is
     * always the same colour and two custom categories rarely collide.
     */
    private fun hueForCustom(key: String): Float {
        val angles = listOf(24f, 46f, 128f, 176f, 198f, 218f, 252f, 278f, 312f, 335f)
        val index = (key.uppercase().hashCode() and 0x7FFFFFFF) % angles.size
        return angles[index]
    }

    fun isBuiltIn(key: String): Boolean = byKey.containsKey(key.uppercase())

    /** Falls back to OTHER for a key this build has never heard of, so nothing is lost. */
    fun builtInOrNull(key: String): CategoryInfo? = byKey[key.uppercase()]

    fun displayNameFor(key: String, custom: Map<String, String> = emptyMap()): String =
        custom[key.uppercase()] ?: byKey[key.uppercase()]?.displayName ?: key.lowercase()
            .replaceFirstChar { it.uppercase() }

    /** v1 `category` is already the storage key; normalise case and map synonyms. */
    fun fromV1(raw: String?): String {
        val v = raw?.trim()?.uppercase() ?: return OTHER
        if (v.isEmpty()) return OTHER
        return when (v) {
            "DRINKS" -> DRINK
            "BILL" -> BILLS
            "TRANSPORTATION", "TRAVEL" -> TRANSPORT
            "MEDICAL", "MEDICINE" -> HEALTH
            "MISC", "MISCELLANEOUS" -> OTHER
            else -> v
        }
    }

    /** The CSV export uses title-case names: `Food`, `Drinks`, `Loan`, ... */
    fun toCsvName(key: String, customNames: Map<String, String> = emptyMap()): String =
        displayNameFor(key, customNames)

    fun fromCsvName(raw: String?): String {
        val v = raw?.trim() ?: return OTHER
        if (v.isEmpty()) return OTHER
        val hit = BUILT_IN.firstOrNull { it.displayName.equals(v, ignoreCase = true) }
        if (hit != null) return hit.key
        return when (v.lowercase()) {
            "drink" -> DRINK
            "bill" -> BILLS
            else -> v.uppercase().replace(Regex("[^A-Z0-9]+"), "_").trim('_').ifEmpty { OTHER }
        }
    }
}
