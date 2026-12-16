package com.akadi.studenthub.ui.screens.home

/** The cards Home can show, in their default order. Don't reorder: saved layouts store these positions. */
enum class HomeCard(val label: String) {
    Subjects("Subjects"), Gwa("GWA"), Streak("Streak"), Upcoming("Upcoming"),
}

/** Which Home cards show, and in what order; the student changes it by holding a card. */
data class HomeLayout(val order: List<HomeCard>, val hidden: Set<HomeCard> = emptySet()) {
    val shown get() = order.filter { it !in hidden }

    /** Moves [card] [by] places among the shown cards; hidden cards keep their spots. */
    fun move(card: HomeCard, by: Int): HomeLayout {
        val vis = shown
        val i = vis.indexOf(card)
        val j = (i + by).coerceIn(vis.indices)
        if (i < 0 || i == j) return this
        val rest = order - card
        val at = rest.indexOf(vis[j]) + if (by > 0) 1 else 0
        return copy(order = rest.subList(0, at) + card + rest.subList(at, rest.size))
    }

    fun hide(card: HomeCard) = copy(hidden = hidden + card)
    fun show(card: HomeCard) = copy(hidden = hidden - card)

    /** Packed for two Int prefs: the order as one digit per card (1-based), hidden cards as bits. */
    fun encode(): Pair<Int, Int> =
        order.fold(0) { n, c -> n * 10 + c.ordinal + 1 } to hidden.fold(0) { m, c -> m or (1 shl c.ordinal) }

    companion object {
        val DEFAULT = HomeLayout(HomeCard.entries)

        /**
         * Reads what [encode] wrote. An unreadable order (0 = never saved, or one saved for a different
         * set of cards) gives the usual layout; its hidden bits are dropped too, as they'd name other cards.
         */
        fun decode(order: Int, hidden: Int): HomeLayout {
            val cards = order.toString().map { HomeCard.entries.getOrNull(it - '1') }
            val valid = cards.size == HomeCard.entries.size && cards.toSet() == HomeCard.entries.toSet()
            if (!valid) return DEFAULT
            return HomeLayout(cards.filterNotNull(), HomeCard.entries.filter { hidden and (1 shl it.ordinal) != 0 }.toSet())
        }
    }
}
