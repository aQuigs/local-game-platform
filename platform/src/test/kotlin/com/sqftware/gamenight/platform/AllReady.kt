package com.sqftware.gamenight.platform

/** Every seat acts at once: each says it is ready, in any order. It never ends, so it is no use to the contract. */
internal object AllReady : Game<Set<Seat>, Unit, Int> {
    override val name = "All ready"
    override val players = 2..8
    override val options = emptyList<RuleOption<*>>()

    override fun howToPlay(rules: Rules) = listOf("Say when you are ready.")

    override fun start(players: Int, rules: Rules, seed: Long) = emptySet<Seat>()

    override fun legalMoves(state: Set<Seat>, seat: Seat) = if (seat in state) emptyList() else listOf(Unit)

    override fun play(state: Set<Seat>, seat: Seat, move: Unit) = state + seat

    override fun view(state: Set<Seat>, seat: Seat) = state.size

    override fun outcome(state: Set<Seat>): Outcome? = null
}
