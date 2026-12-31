package com.instantaxtion.hunters.organizer

/** Folder order and artwork share the same palette on both boards and in the widgets. */
internal object FolderColors {
    private val palette = linkedMapOf(
        "Food & Delivery" to 0xfffa6659,
        "Shopping" to 0xfffe9149,
        "Productivity" to 0xffedb444,
        "Health & Fitness" to 0xff91c94c,
        "Finance & Banking" to 0xff34c488,
        "Travel & Navigation" to 0xff15bfbf,
        "Entertainment" to 0xff3cbafa,
        "Social & Communication" to 0xff518afa,
        "Samsung & System Apps" to 0xff697dea,
        Groups.HUNTERS to 0xff9a76ff,
        "AI Tools" to 0xffbd71f2,
        "Gaming" to 0xffdf64be,
        "Photography" to 0xfff46c98,
        "Utilities" to 0xff8699b7
    )
    private val names = palette.keys.toList()
    fun order(name: String?) = names.indexOf(name).let { if (it < 0) names.size else it }
    fun color(name: String) = (palette[name] ?: palette.getValue(names[Math.floorMod(name.hashCode(), names.size)])).toInt()

    fun shortName(name: String) = when (name) {
        "Social & Communication" -> "Social"
        "Samsung & System Apps" -> "System"
        "Travel & Navigation" -> "Travel"
        "Food & Delivery" -> "Food"
        "Finance & Banking" -> "Finance"
        "Health & Fitness" -> "Health"
        else -> name
    }
}
